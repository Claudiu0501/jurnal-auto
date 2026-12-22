package dk.jurnalauto.backup

import android.content.Context
import android.os.Build
import android.util.Base64
import dk.jurnalauto.BuildConfig
import dk.jurnalauto.data.db.AppDatabase
import dk.jurnalauto.data.db.PlaceEntity
import dk.jurnalauto.data.db.RoutePointEntity
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.data.prefs.SettingsStore
import dk.jurnalauto.data.prefs.ThemeMode
import dk.jurnalauto.domain.BackupJson
import dk.jurnalauto.domain.BackupPlace
import dk.jurnalauto.domain.BackupPostPayload
import dk.jurnalauto.domain.BackupRoutePoint
import dk.jurnalauto.domain.BackupSettings
import dk.jurnalauto.domain.BackupSnapshot
import dk.jurnalauto.domain.BackupTrip
import dk.jurnalauto.domain.CsvReport
import dk.jurnalauto.domain.PlaceKind
import dk.jurnalauto.domain.RegnskabDeletionTracker
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.export.ReportExporter
import kotlinx.coroutines.flow.first

class BackupRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val settingsStore: SettingsStore,
) {
    suspend fun createSnapshot(): BackupSnapshot {
        val settings = settingsStore.settings.first()
        val trips = database.tripDao().getAll()
        val points = database.routePointDao().getAll().groupBy { it.tripId }
        val places = database.placeDao().getAll()
        return BackupSnapshot(
            exportedAtMs = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            settings = settings.toBackupSettings(),
            trips = trips.map { trip ->
                BackupTrip(
                    id = trip.id,
                    startedAtMs = trip.startedAtMs,
                    endedAtMs = trip.endedAtMs,
                    startLatitude = trip.startLatitude,
                    startLongitude = trip.startLongitude,
                    endLatitude = trip.endLatitude,
                    endLongitude = trip.endLongitude,
                    startAddress = trip.startAddress,
                    endAddress = trip.endAddress,
                    startPlaceName = trip.startPlaceName,
                    endPlaceName = trip.endPlaceName,
                    distanceMeters = trip.distanceMeters,
                    classification = trip.classification.name,
                    purpose = trip.purpose,
                    vehicle = trip.vehicle,
                    notes = trip.notes,
                    isManual = trip.isManual,
                    routePoints = points[trip.id].orEmpty().map { point ->
                        BackupRoutePoint(
                            id = point.id,
                            tripId = point.tripId,
                            timestampMs = point.timestampMs,
                            latitude = point.latitude,
                            longitude = point.longitude,
                            speedMps = point.speedMps,
                            accuracyM = point.accuracyM,
                        )
                    },
                )
            },
            places = places.map { place ->
                BackupPlace(
                    id = place.id,
                    name = place.name,
                    latitude = place.latitude,
                    longitude = place.longitude,
                    radiusMeters = place.radiusMeters,
                    kind = place.kind.name,
                    address = place.address,
                )
            },
        )
    }

    suspend fun createBackupJson(): String = BackupJson.encode(createSnapshot())

    suspend fun createPostPayload(): BackupPostPayload {
        val snapshot = createSnapshot()
        val trips = database.tripDao().getAll()
        val settings = settingsStore.settings.first()
        val profile = settings.companyProfile()
        val csv = CsvReport.build(
            rows = ReportExporter.tripsToRows(trips),
            profile = profile,
            periodLabel = "Alle ture",
            language = "da",
        )
        val pdfFile = ReportExporter.writePdf(
            context = context,
            trips = trips,
            profile = profile,
            periodLabel = "Alle ture",
            businessOnly = false,
            language = "da",
        )
        val pdfBase64 = Base64.encodeToString(pdfFile.readBytes(), Base64.NO_WRAP)
        return BackupPostPayload(
            deviceName = listOf(Build.MANUFACTURER, Build.MODEL).filter { it.isNotBlank() }.joinToString(" "),
            timestamp = snapshot.exportedAtMs,
            appVersion = BuildConfig.VERSION_NAME,
            backupJson = BackupJson.encode(snapshot),
            danishCsv = csv,
            danishPdfBase64 = pdfBase64,
        )
    }

    suspend fun restoreFromJson(json: String) {
        val snapshot = BackupJson.decode(json)
        val previousTrips = database.tripDao().getAll()
        database.routePointDao().deleteAll()
        database.tripDao().deleteAll()
        database.placeDao().deleteAll()
        snapshot.places.forEach { place ->
            database.placeDao().insert(
                PlaceEntity(
                    id = place.id,
                    name = place.name,
                    latitude = place.latitude,
                    longitude = place.longitude,
                    radiusMeters = place.radiusMeters,
                    kind = runCatching { PlaceKind.valueOf(place.kind) }.getOrDefault(PlaceKind.OTHER),
                    address = place.address,
                ),
            )
        }
        snapshot.trips.forEach { trip ->
            database.tripDao().insertReplace(
                TripEntity(
                    id = trip.id,
                    startedAtMs = trip.startedAtMs,
                    endedAtMs = trip.endedAtMs,
                    startLatitude = trip.startLatitude,
                    startLongitude = trip.startLongitude,
                    endLatitude = trip.endLatitude,
                    endLongitude = trip.endLongitude,
                    startAddress = trip.startAddress,
                    endAddress = trip.endAddress,
                    startPlaceName = trip.startPlaceName,
                    endPlaceName = trip.endPlaceName,
                    distanceMeters = trip.distanceMeters,
                    classification = runCatching { TripClassification.valueOf(trip.classification) }
                        .getOrDefault(TripClassification.UNCLASSIFIED),
                    purpose = trip.purpose,
                    vehicle = trip.vehicle,
                    notes = trip.notes,
                    isManual = trip.isManual,
                ),
            )
            if (trip.routePoints.isNotEmpty()) {
                database.routePointDao().insertAll(
                    trip.routePoints.map { point ->
                        RoutePointEntity(
                            id = point.id,
                            tripId = trip.id,
                            timestampMs = point.timestampMs,
                            latitude = point.latitude,
                            longitude = point.longitude,
                            speedMps = point.speedMps,
                            accuracyM = point.accuracyM,
                        )
                    },
                )
            }
        }
        val restored = snapshot.settings
        settingsStore.update { current ->
            current.copy(
                language = dk.jurnalauto.ui.AppLanguage.ui(restored.language),
                currency = restored.currency,
                ratePerKm = restored.ratePerKm,
                autoTrackingEnabled = restored.autoTrackingEnabled,
                startSpeedKmh = restored.startSpeedKmh,
                stopTimeoutMinutes = restored.stopTimeoutMinutes,
                minTripMeters = restored.minTripMeters,
                bluetoothAutoTrigger = restored.bluetoothAutoTrigger,
                bluetoothAddresses = restored.bluetoothAddresses.toSet(),
                autoClassifyWork = restored.autoClassifyWork,
                autoClassifyWeekdays = restored.autoClassifyWeekdays,
                themeMode = runCatching { ThemeMode.valueOf(restored.themeMode) }.getOrDefault(ThemeMode.SYSTEM),
                defaultVehicle = restored.defaultVehicle,
                onboardingDone = true,
                companyName = restored.companyName,
                cvr = restored.cvr,
                driverName = restored.driverName,
                plateNumber = restored.plateNumber,
                exportLanguage = dk.jurnalauto.ui.AppLanguage.export(restored.exportLanguage),
                wifiBackupEnabled = restored.wifiBackupEnabled,
                backupKey = restored.backupKey,
                manualPcAddresses = restored.manualPcAddresses,
                ibeaconEnabled = restored.ibeaconEnabled,
                ibeaconMac = restored.ibeaconMac,
                ibeaconUuid = restored.ibeaconUuid,
                ibeaconMajor = restored.ibeaconMajor,
                ibeaconMinor = restored.ibeaconMinor,
                ibeaconLabel = restored.ibeaconLabel,
                recordOnlyNearBeacon = restored.recordOnlyNearBeacon,
            )
        }
        val restoredTrips = snapshot.trips.map { trip ->
            trip.id to runCatching { TripClassification.valueOf(trip.classification) }
                .getOrDefault(TripClassification.UNCLASSIFIED)
        }
        val pending = settingsStore.pendingDeletes.first()
        settingsStore.setPendingDeletes(
            RegnskabDeletionTracker.afterRestore(
                pending = pending,
                previous = previousTrips.map { it.id to it.classification },
                restored = restoredTrips,
            ),
        )
    }

    suspend fun recordBackupSuccess(pcName: String) {
        settingsStore.update {
            it.copy(
                lastBackupAtMs = System.currentTimeMillis(),
                lastBackupPcName = pcName,
                lastBackupError = "",
            )
        }
    }

    suspend fun recordBackupFailure(message: String) {
        settingsStore.update { it.copy(lastBackupError = message) }
    }
}

private fun AppSettings.toBackupSettings() = BackupSettings(
    language = language,
    currency = currency,
    ratePerKm = ratePerKm,
    autoTrackingEnabled = autoTrackingEnabled,
    startSpeedKmh = startSpeedKmh,
    stopTimeoutMinutes = stopTimeoutMinutes,
    minTripMeters = minTripMeters,
    bluetoothAutoTrigger = bluetoothAutoTrigger,
    bluetoothAddresses = bluetoothAddresses.toList(),
    autoClassifyWork = autoClassifyWork,
    autoClassifyWeekdays = autoClassifyWeekdays,
    themeMode = themeMode.name,
    defaultVehicle = defaultVehicle,
    onboardingDone = onboardingDone,
    companyName = companyName,
    cvr = cvr,
    driverName = driverName,
    plateNumber = plateNumber,
    exportLanguage = exportLanguage,
    wifiBackupEnabled = wifiBackupEnabled,
    backupKey = backupKey,
    manualPcAddresses = manualPcAddresses,
    ibeaconEnabled = ibeaconEnabled,
    ibeaconMac = ibeaconMac,
    ibeaconUuid = ibeaconUuid,
    ibeaconMajor = ibeaconMajor,
    ibeaconMinor = ibeaconMinor,
    ibeaconLabel = ibeaconLabel,
    recordOnlyNearBeacon = recordOnlyNearBeacon,
)
