package dk.jurnalauto.ui.vm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dk.jurnalauto.JurnalAutoApp
import dk.jurnalauto.backup.BackupCoordinator
import dk.jurnalauto.backup.BackupScheduler
import dk.jurnalauto.backup.PcBackupResult
import dk.jurnalauto.data.db.PlaceEntity
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.regnskab.RegnskabActionResult
import dk.jurnalauto.regnskab.RegnskabSyncCoordinator
import dk.jurnalauto.regnskab.RegnskabSyncScheduler
import dk.jurnalauto.BuildConfig
import dk.jurnalauto.domain.SemanticVersion
import dk.jurnalauto.domain.UpdateCheckThrottle
import dk.jurnalauto.tracking.TrackingController
import dk.jurnalauto.tracking.TrackingRuntime
import dk.jurnalauto.tracking.TrackingUiState
import dk.jurnalauto.update.UpdateCheckResult
import dk.jurnalauto.update.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import dk.jurnalauto.ui.components.MapPoint
import dk.jurnalauto.ui.components.downsampleRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JurnalAutoApp
    private val container = app.container

    val settings: StateFlow<AppSettings> = container.settingsStore.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings(),
    )
    val trips: StateFlow<List<TripEntity>> = container.tripRepository.observeTrips().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val places: StateFlow<List<PlaceEntity>> = container.placeRepository.observePlaces().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )
    val routePreviews: StateFlow<Map<Long, List<MapPoint>>> = container.tripRepository.observeAllRoutes()
        .map { points ->
            points.groupBy { it.tripId }.mapValues { (_, tripPoints) ->
                downsampleRoute(tripPoints.map { MapPoint(it.latitude, it.longitude) })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    val unclassifiedCount: StateFlow<Int> = container.tripRepository.observeUnclassifiedCount().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        0,
    )
    val tracking: StateFlow<TrackingUiState> = TrackingRuntime.state

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            container.settingsStore.update(transform)
            val settings = container.settingsStore.settings.first()
            BackupScheduler.sync(app, settings.wifiBackupEnabled)
            RegnskabSyncScheduler.syncPeriodic(
                app,
                settings.regnskabAutoSync && settings.regnskabToken.isNotBlank(),
            )
        }
    }

    suspend fun checkForUpdates(manual: Boolean): UpdateCheckResult = withContext(Dispatchers.IO) {
        val current = container.settingsStore.settings.first()
        if (!manual && !UpdateCheckThrottle.shouldRunAutomatic(System.currentTimeMillis(), current.lastUpdateCheckAtMs)) {
            val existing = visibleUpdate(current)
            return@withContext if (existing != null) {
                UpdateCheckResult.Available(existing)
            } else {
                UpdateCheckResult.UpToDate(currentVersionLabel())
            }
        }
        val result = UpdateChecker().check(BuildConfig.VERSION_NAME)
        container.settingsStore.update { settings ->
            when (result) {
                is UpdateCheckResult.Available -> settings.copy(
                    lastUpdateCheckAtMs = System.currentTimeMillis(),
                    availableUpdateTag = result.update.tagName,
                    availableUpdateUrl = result.update.downloadUrl,
                )
                is UpdateCheckResult.UpToDate -> settings.copy(
                    lastUpdateCheckAtMs = System.currentTimeMillis(),
                    availableUpdateTag = "",
                    availableUpdateUrl = "",
                )
                UpdateCheckResult.Failed -> settings.copy(
                    lastUpdateCheckAtMs = if (manual) settings.lastUpdateCheckAtMs else System.currentTimeMillis(),
                )
            }
        }
        result
    }

    fun dismissUpdate(tagName: String) {
        viewModelScope.launch {
            container.settingsStore.update { it.copy(dismissedUpdateTag = tagName) }
        }
    }

    fun visibleUpdate(settings: AppSettings) = settings.availableUpdateTag.takeIf { tag ->
        tag.isNotBlank() &&
            tag != settings.dismissedUpdateTag &&
            SemanticVersion.isNewer(tag, BuildConfig.VERSION_NAME) &&
            settings.availableUpdateUrl.isNotBlank()
    }?.let { tag ->
        dk.jurnalauto.update.AvailableUpdate(
            tagName = tag,
            versionLabel = "v${SemanticVersion.parse(tag)?.label() ?: tag.removePrefix("v")}",
            downloadUrl = settings.availableUpdateUrl,
        )
    }

    fun currentVersionLabel(): String =
        "v${SemanticVersion.parse(BuildConfig.VERSION_NAME)?.label() ?: BuildConfig.VERSION_NAME}"

    suspend fun testRegnskabConnection(): RegnskabActionResult =
        RegnskabSyncCoordinator.testConnection(app)

    suspend fun syncRegnskabNow(): RegnskabActionResult =
        RegnskabSyncCoordinator.syncNow(app, manual = true)

    fun setWifiBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.update { it.copy(wifiBackupEnabled = enabled) }
            BackupScheduler.sync(app, enabled)
        }
    }

    suspend fun backupToPcNow(): PcBackupResult = BackupCoordinator.backupToPc(app)

    suspend fun createBackupJson(): String = BackupCoordinator.exportJson(app)

    suspend fun restoreBackupJson(json: String) = BackupCoordinator.restoreJson(app, json)

    fun setAutoTracking(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.update { it.copy(autoTrackingEnabled = enabled) }
            if (enabled) TrackingController.startAuto(app) else TrackingController.stopAuto(app)
        }
    }

    fun startManualTrip() = TrackingController.startManual(app)
    fun stopManualTrip() = TrackingController.stopManual(app)

    fun classify(id: Long, classification: TripClassification) {
        viewModelScope.launch { container.tripRepository.classify(id, classification) }
    }

    fun deleteTrip(trip: TripEntity) {
        viewModelScope.launch { container.tripRepository.delete(trip) }
    }

    fun saveTrip(trip: TripEntity) {
        viewModelScope.launch {
            if (trip.id == 0L) {
                container.tripRepository.insertManual(
                    trip = trip,
                    autoClassifyWork = settings.value.autoClassifyWork,
                    autoClassifyWeekdays = settings.value.autoClassifyWeekdays,
                )
            } else {
                container.tripRepository.update(trip)
            }
        }
    }

    fun savePlace(place: PlaceEntity) {
        viewModelScope.launch {
            container.placeRepository.save(place)
            container.tripRepository.rematchTripsAgainstPlaces(
                autoClassifyWork = settings.value.autoClassifyWork,
                autoClassifyWeekdays = settings.value.autoClassifyWeekdays,
            )
        }
    }

    fun deletePlace(place: PlaceEntity) {
        viewModelScope.launch { container.placeRepository.delete(place) }
    }

    fun saveTripStopAsClient(
        trip: TripEntity,
        name: String,
        useEnd: Boolean,
        radiusMeters: Double = 200.0,
    ) {
        viewModelScope.launch {
            val lat = if (useEnd) trip.endLatitude else trip.startLatitude
            val lng = if (useEnd) trip.endLongitude else trip.startLongitude
            val address = if (useEnd) trip.endAddress else trip.startAddress
            container.placeRepository.saveClientFromTrip(name, lat, lng, address, radiusMeters)
            container.tripRepository.rematchTripsAgainstPlaces(
                autoClassifyWork = settings.value.autoClassifyWork,
                autoClassifyWeekdays = settings.value.autoClassifyWeekdays,
            )
        }
    }

    suspend fun tripById(id: Long) = container.tripRepository.getTrip(id)
    fun observeTrip(id: Long) = container.tripRepository.observeTrip(id)
    fun observeRoute(id: Long) = container.tripRepository.observeRoute(id)
    suspend fun placeById(id: Long) = container.placeRepository.getById(id)
    suspend fun tripsBetween(from: Long, to: Long) = container.tripRepository.getBetween(from, to)

    fun completeOnboarding() {
        updateSettings { it.copy(onboardingDone = true) }
    }
}
