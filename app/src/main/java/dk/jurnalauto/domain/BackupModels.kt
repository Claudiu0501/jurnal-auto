package dk.jurnalauto.domain

data class BackupRoutePoint(
    val id: Long,
    val tripId: Long,
    val timestampMs: Long,
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float?,
    val accuracyM: Float?,
)

data class BackupTrip(
    val id: Long,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val startLatitude: Double,
    val startLongitude: Double,
    val endLatitude: Double,
    val endLongitude: Double,
    val startAddress: String,
    val endAddress: String,
    val startPlaceName: String?,
    val endPlaceName: String?,
    val distanceMeters: Double,
    val classification: String,
    val purpose: String,
    val vehicle: String,
    val notes: String,
    val isManual: Boolean,
    val routePoints: List<BackupRoutePoint>,
)

data class BackupPlace(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val kind: String,
    val address: String,
)

data class BackupSettings(
    val language: String,
    val currency: String,
    val ratePerKm: Double,
    val autoTrackingEnabled: Boolean,
    val startSpeedKmh: Double,
    val stopTimeoutMinutes: Int,
    val minTripMeters: Double,
    val bluetoothAutoTrigger: Boolean,
    val bluetoothAddresses: List<String>,
    val autoClassifyWork: Boolean,
    val autoClassifyWeekdays: Boolean = true,
    val themeMode: String,
    val defaultVehicle: String,
    val onboardingDone: Boolean,
    val companyName: String,
    val cvr: String,
    val driverName: String,
    val plateNumber: String,
    val exportLanguage: String,
    val wifiBackupEnabled: Boolean,
    val backupKey: String,
    val manualPcAddresses: String,
    val ibeaconEnabled: Boolean = false,
    val ibeaconMac: String = "",
    val ibeaconUuid: String = "",
    val ibeaconMajor: Int = -1,
    val ibeaconMinor: Int = -1,
    val ibeaconLabel: String = "",
    val recordOnlyNearBeacon: Boolean = true,
)

data class BackupSnapshot(
    val format: String = BackupProtocol.FORMAT,
    val version: Int = BackupProtocol.VERSION,
    val exportedAtMs: Long,
    val appVersion: String,
    val settings: BackupSettings,
    val trips: List<BackupTrip>,
    val places: List<BackupPlace>,
)

data class DiscoveredPc(
    val host: String,
    val port: Int,
    val address: String,
)

data class BackupPostPayload(
    val deviceName: String,
    val timestamp: Long,
    val appVersion: String,
    val backupJson: String,
    val danishCsv: String,
    val danishPdfBase64: String = "",
)

object BackupProtocol {
    const val FORMAT = "jurnalauto-backup"
    const val VERSION = 1
    const val DISCOVER_PAYLOAD = "JURNALAUTO_DISCOVER"
    const val DISCOVER_PORT = 48765
    const val HTTP_PORT = 48766
    const val SERVICE_NAME = "jurnalauto-backup"
    const val DEFAULT_BACKUP_KEY = "jurnalauto-backup"
    const val DISCOVER_TIMEOUT_MS = 2500
}
