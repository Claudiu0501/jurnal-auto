package dk.jurnalauto.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "jurnalauto_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

const val DEFAULT_COMPANY_NAME = "Andreea Rengøring"

data class AppSettings(
    val language: String = "ro",
    val currency: String = "kr",
    val ratePerKm: Double = 3.94,
    val autoTrackingEnabled: Boolean = false,
    val startSpeedKmh: Double = 18.0,
    val stopTimeoutMinutes: Int = 4,
    val minTripMeters: Double = 300.0,
    val bluetoothAutoTrigger: Boolean = false,
    val bluetoothAddresses: Set<String> = emptySet(),
    val autoClassifyWork: Boolean = true,
    val autoClassifyWeekdays: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultVehicle: String = "EB56889",
    val onboardingDone: Boolean = false,
    val companyName: String = DEFAULT_COMPANY_NAME,
    val cvr: String = "42483028",
    val driverName: String = "",
    val plateNumber: String = "EB56889",
    val exportLanguage: String = "da",
    val wifiBackupEnabled: Boolean = true,
    val backupKey: String = "jurnalauto-backup",
    val manualPcAddresses: String = "",
    val lastBackupAtMs: Long = 0L,
    val lastBackupPcName: String = "",
    val lastBackupError: String = "",
    val ibeaconEnabled: Boolean = false,
    val ibeaconMac: String = "",
    val ibeaconUuid: String = "",
    val ibeaconMajor: Int = -1,
    val ibeaconMinor: Int = -1,
    val ibeaconLabel: String = "",
    val recordOnlyNearBeacon: Boolean = true,
    val regnskabUrl: String = dk.jurnalauto.domain.DEFAULT_REGNSKAB_URL,
    val regnskabToken: String = "",
    val regnskabAutoSync: Boolean = true,
    val regnskabLastSyncAtMs: Long = 0L,
    val regnskabLastSyncMessage: String = "",
    val regnskabLastSyncError: String = "",
    val regnskabLastMonthKm: Double = 0.0,
    val lastUpdateCheckAtMs: Long = 0L,
    val dismissedUpdateTag: String = "",
    val availableUpdateTag: String = "",
    val availableUpdateUrl: String = "",
) {
    fun savedBeacon() = dk.jurnalauto.domain.SavedBeacon(
        macAddress = ibeaconMac,
        uuid = ibeaconUuid,
        major = ibeaconMajor,
        minor = ibeaconMinor,
        label = ibeaconLabel,
    )

    fun beaconAssistActive(): Boolean = ibeaconEnabled && savedBeacon().isConfigured

    fun companyProfile() = dk.jurnalauto.domain.CompanyProfile(
        companyName = companyName.ifBlank { DEFAULT_COMPANY_NAME },
        cvr = cvr,
        driverName = driverName,
        plateNumber = plateNumber.ifBlank { defaultVehicle },
        currency = currency,
        ratePerKm = ratePerKm,
    )
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val language = stringPreferencesKey("language")
        val currency = stringPreferencesKey("currency")
        val ratePerKm = doublePreferencesKey("rate_per_km")
        val autoTracking = booleanPreferencesKey("auto_tracking")
        val startSpeed = doublePreferencesKey("start_speed_kmh")
        val stopTimeout = intPreferencesKey("stop_timeout_min")
        val minTrip = doublePreferencesKey("min_trip_m")
        val bluetoothAuto = booleanPreferencesKey("bluetooth_auto")
        val bluetoothAddresses = stringSetPreferencesKey("bluetooth_addresses")
        val autoClassifyWork = booleanPreferencesKey("auto_classify_work")
        val autoClassifyWeekdays = booleanPreferencesKey("auto_classify_weekdays")
        val theme = stringPreferencesKey("theme")
        val vehicle = stringPreferencesKey("vehicle")
        val onboarding = booleanPreferencesKey("onboarding_done")
        val activeTripJson = stringPreferencesKey("active_trip_json")
        val companyName = stringPreferencesKey("company_name")
        val cvr = stringPreferencesKey("cvr")
        val driverName = stringPreferencesKey("driver_name")
        val plateNumber = stringPreferencesKey("plate_number")
        val exportLanguage = stringPreferencesKey("export_language")
        val wifiBackup = booleanPreferencesKey("wifi_backup")
        val backupKey = stringPreferencesKey("backup_key")
        val manualPc = stringPreferencesKey("manual_pc")
        val lastBackupAt = androidx.datastore.preferences.core.longPreferencesKey("last_backup_at")
        val lastBackupPc = stringPreferencesKey("last_backup_pc")
        val lastBackupError = stringPreferencesKey("last_backup_error")
        val ibeaconEnabled = booleanPreferencesKey("ibeacon_enabled")
        val ibeaconMac = stringPreferencesKey("ibeacon_mac")
        val ibeaconUuid = stringPreferencesKey("ibeacon_uuid")
        val ibeaconMajor = intPreferencesKey("ibeacon_major")
        val ibeaconMinor = intPreferencesKey("ibeacon_minor")
        val ibeaconLabel = stringPreferencesKey("ibeacon_label")
        val recordOnlyNearBeacon = booleanPreferencesKey("record_only_near_beacon")
        val regnskabUrl = stringPreferencesKey("regnskab_url")
        val regnskabToken = stringPreferencesKey("regnskab_token")
        val regnskabAutoSync = booleanPreferencesKey("regnskab_auto_sync")
        val regnskabLastSyncAt = androidx.datastore.preferences.core.longPreferencesKey("regnskab_last_sync_at")
        val regnskabLastSyncMessage = stringPreferencesKey("regnskab_last_sync_message")
        val regnskabLastSyncError = stringPreferencesKey("regnskab_last_sync_error")
        val regnskabLastMonthKm = doublePreferencesKey("regnskab_last_month_km")
        val regnskabPendingDeletes = stringSetPreferencesKey("regnskab_pending_deletes")
        val lastUpdateCheckAt = androidx.datastore.preferences.core.longPreferencesKey("last_update_check_at")
        val dismissedUpdateTag = stringPreferencesKey("dismissed_update_tag")
        val availableUpdateTag = stringPreferencesKey("available_update_tag")
        val availableUpdateUrl = stringPreferencesKey("available_update_url")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs -> prefs.toAppSettings() }

    val activeTripJson: Flow<String?> = context.dataStore.data.map { it[Keys.activeTripJson] }

    val pendingDeletes: Flow<Set<String>> = context.dataStore.data.map { it[Keys.regnskabPendingDeletes] ?: emptySet() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val next = transform(prefs.toAppSettings())
            prefs[Keys.language] = dk.jurnalauto.ui.AppLanguage.ui(next.language)
            prefs[Keys.currency] = next.currency
            prefs[Keys.ratePerKm] = next.ratePerKm
            prefs[Keys.autoTracking] = next.autoTrackingEnabled
            prefs[Keys.startSpeed] = next.startSpeedKmh
            prefs[Keys.stopTimeout] = next.stopTimeoutMinutes
            prefs[Keys.minTrip] = next.minTripMeters
            prefs[Keys.bluetoothAuto] = next.bluetoothAutoTrigger
            prefs[Keys.bluetoothAddresses] = next.bluetoothAddresses
            prefs[Keys.autoClassifyWork] = next.autoClassifyWork
            prefs[Keys.autoClassifyWeekdays] = next.autoClassifyWeekdays
            prefs[Keys.theme] = next.themeMode.name
            prefs[Keys.vehicle] = next.defaultVehicle
            prefs[Keys.onboarding] = next.onboardingDone
            prefs[Keys.companyName] = next.companyName
            prefs[Keys.cvr] = next.cvr
            prefs[Keys.driverName] = next.driverName
            prefs[Keys.plateNumber] = next.plateNumber
            prefs[Keys.exportLanguage] = dk.jurnalauto.ui.AppLanguage.export(next.exportLanguage)
            prefs[Keys.wifiBackup] = next.wifiBackupEnabled
            prefs[Keys.backupKey] = next.backupKey
            prefs[Keys.manualPc] = next.manualPcAddresses
            prefs[Keys.lastBackupAt] = next.lastBackupAtMs
            prefs[Keys.lastBackupPc] = next.lastBackupPcName
            prefs[Keys.lastBackupError] = next.lastBackupError
            prefs[Keys.ibeaconEnabled] = next.ibeaconEnabled
            prefs[Keys.ibeaconMac] = next.ibeaconMac
            prefs[Keys.ibeaconUuid] = next.ibeaconUuid
            prefs[Keys.ibeaconMajor] = next.ibeaconMajor
            prefs[Keys.ibeaconMinor] = next.ibeaconMinor
            prefs[Keys.ibeaconLabel] = next.ibeaconLabel
            prefs[Keys.recordOnlyNearBeacon] = next.recordOnlyNearBeacon
            prefs[Keys.regnskabUrl] = next.regnskabUrl.trim().ifBlank { dk.jurnalauto.domain.DEFAULT_REGNSKAB_URL }
            prefs[Keys.regnskabToken] = next.regnskabToken.trim()
            prefs[Keys.regnskabAutoSync] = next.regnskabAutoSync
            prefs[Keys.regnskabLastSyncAt] = next.regnskabLastSyncAtMs
            prefs[Keys.regnskabLastSyncMessage] = next.regnskabLastSyncMessage
            prefs[Keys.regnskabLastSyncError] = next.regnskabLastSyncError
            prefs[Keys.regnskabLastMonthKm] = next.regnskabLastMonthKm
            prefs[Keys.lastUpdateCheckAt] = next.lastUpdateCheckAtMs
            prefs[Keys.dismissedUpdateTag] = next.dismissedUpdateTag
            prefs[Keys.availableUpdateTag] = next.availableUpdateTag
            prefs[Keys.availableUpdateUrl] = next.availableUpdateUrl
        }
    }

    suspend fun addPendingDelete(externalId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.regnskabPendingDeletes] = (prefs[Keys.regnskabPendingDeletes] ?: emptySet()) + externalId
        }
    }

    suspend fun setPendingDeletes(ids: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.regnskabPendingDeletes] = ids
        }
    }

    suspend fun removePendingDeletes(ids: Set<String>) {
        if (ids.isEmpty()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.regnskabPendingDeletes] = (prefs[Keys.regnskabPendingDeletes] ?: emptySet()) - ids
        }
    }

    suspend fun setActiveTripJson(json: String?) {
        context.dataStore.edit { prefs ->
            if (json == null) prefs.remove(Keys.activeTripJson) else prefs[Keys.activeTripJson] = json
        }
    }

    private fun Preferences.toAppSettings() = AppSettings(
        language = dk.jurnalauto.ui.AppLanguage.ui(this[Keys.language] ?: "ro"),
        currency = this[Keys.currency] ?: "kr",
        ratePerKm = this[Keys.ratePerKm] ?: 3.94,
        autoTrackingEnabled = this[Keys.autoTracking] ?: false,
        startSpeedKmh = this[Keys.startSpeed] ?: 18.0,
        stopTimeoutMinutes = this[Keys.stopTimeout] ?: 4,
        minTripMeters = this[Keys.minTrip] ?: 300.0,
        bluetoothAutoTrigger = this[Keys.bluetoothAuto] ?: false,
        bluetoothAddresses = this[Keys.bluetoothAddresses] ?: emptySet(),
        autoClassifyWork = this[Keys.autoClassifyWork] ?: true,
        autoClassifyWeekdays = this[Keys.autoClassifyWeekdays] ?: true,
        themeMode = runCatching { ThemeMode.valueOf(this[Keys.theme] ?: "SYSTEM") }
            .getOrDefault(ThemeMode.SYSTEM),
        defaultVehicle = this[Keys.vehicle]?.takeIf { it.isNotBlank() } ?: "EB56889",
        onboardingDone = this[Keys.onboarding] ?: false,
        companyName = this[Keys.companyName]?.takeIf { it.isNotBlank() } ?: DEFAULT_COMPANY_NAME,
        cvr = this[Keys.cvr] ?: "42483028",
        driverName = this[Keys.driverName] ?: "",
        plateNumber = this[Keys.plateNumber]?.takeIf { it.isNotBlank() } ?: "EB56889",
        exportLanguage = dk.jurnalauto.ui.AppLanguage.export(this[Keys.exportLanguage] ?: "da"),
        wifiBackupEnabled = this[Keys.wifiBackup] ?: true,
        backupKey = this[Keys.backupKey] ?: "jurnalauto-backup",
        manualPcAddresses = this[Keys.manualPc] ?: "",
        lastBackupAtMs = this[Keys.lastBackupAt] ?: 0L,
        lastBackupPcName = this[Keys.lastBackupPc] ?: "",
        lastBackupError = this[Keys.lastBackupError] ?: "",
        ibeaconEnabled = this[Keys.ibeaconEnabled] ?: false,
        ibeaconMac = this[Keys.ibeaconMac] ?: "",
        ibeaconUuid = this[Keys.ibeaconUuid] ?: "",
        ibeaconMajor = this[Keys.ibeaconMajor] ?: -1,
        ibeaconMinor = this[Keys.ibeaconMinor] ?: -1,
        ibeaconLabel = this[Keys.ibeaconLabel] ?: "",
        recordOnlyNearBeacon = this[Keys.recordOnlyNearBeacon] ?: true,
        regnskabUrl = this[Keys.regnskabUrl]?.trim()?.ifBlank { null } ?: dk.jurnalauto.domain.DEFAULT_REGNSKAB_URL,
        regnskabToken = this[Keys.regnskabToken] ?: "",
        regnskabAutoSync = this[Keys.regnskabAutoSync] ?: true,
        regnskabLastSyncAtMs = this[Keys.regnskabLastSyncAt] ?: 0L,
        regnskabLastSyncMessage = this[Keys.regnskabLastSyncMessage] ?: "",
        regnskabLastSyncError = this[Keys.regnskabLastSyncError] ?: "",
        regnskabLastMonthKm = this[Keys.regnskabLastMonthKm] ?: 0.0,
        lastUpdateCheckAtMs = this[Keys.lastUpdateCheckAt] ?: 0L,
        dismissedUpdateTag = this[Keys.dismissedUpdateTag] ?: "",
        availableUpdateTag = this[Keys.availableUpdateTag] ?: "",
        availableUpdateUrl = this[Keys.availableUpdateUrl] ?: "",
    )
}
