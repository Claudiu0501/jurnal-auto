package dk.jurnalauto.domain

enum class GpsPowerMode {
    OFF,
    IDLE_LOW,
    HIGH_ACCURACY,
}

data class TrackingPowerInput(
    val autoOn: Boolean,
    val recording: Boolean,
    val manualSession: Boolean,
    val sensorGated: Boolean,
    val beaconNearby: Boolean,
    val bluetoothCarConnected: Boolean,
    val lastSpeedKmh: Double,
)

object TrackingPowerPolicy {
    const val DRIVE_SPEED_KMH = 15.0
    const val IDLE_INTERVAL_MS = 60_000L
    const val IDLE_MIN_DISTANCE_M = 100f
    const val HIGH_INTERVAL_MS = 4_000L
    const val HIGH_MIN_INTERVAL_MS = 3_000L
    const val HIGH_MIN_DISTANCE_M = 10f
    const val BEACON_NEARBY_WINDOW_MS = 50_000L
    const val PERSIST_INTERVAL_MS = 15_000L

    fun gpsMode(input: TrackingPowerInput): GpsPowerMode {
        if (input.recording || input.manualSession) return GpsPowerMode.HIGH_ACCURACY
        if (!input.autoOn) return GpsPowerMode.OFF
        if (input.sensorGated) {
            val nearby = input.beaconNearby || input.bluetoothCarConnected
            return if (nearby) GpsPowerMode.HIGH_ACCURACY else GpsPowerMode.OFF
        }
        return if (input.lastSpeedKmh >= DRIVE_SPEED_KMH) {
            GpsPowerMode.HIGH_ACCURACY
        } else {
            GpsPowerMode.IDLE_LOW
        }
    }

    fun sensorGated(
        beaconAssistActive: Boolean,
        recordOnlyNearBeacon: Boolean,
        bluetoothAutoTrigger: Boolean,
        bluetoothAddresses: Set<String>,
        beaconScanAvailable: Boolean,
    ): Boolean {
        val beaconGate = beaconAssistActive && recordOnlyNearBeacon && beaconScanAvailable
        val bluetoothGate = bluetoothAutoTrigger && bluetoothAddresses.isNotEmpty()
        return beaconGate || bluetoothGate
    }
}

object BleScanDuty {
    const val IDLE_SCAN_MS = 3_000L
    const val IDLE_WAIT_MS = 22_000L
    const val TRIP_SCAN_MS = 3_000L
    const val TRIP_WAIT_MS = 17_000L

    fun scanMs(recording: Boolean): Long = if (recording) TRIP_SCAN_MS else IDLE_SCAN_MS

    fun waitMs(recording: Boolean): Long = if (recording) TRIP_WAIT_MS else IDLE_WAIT_MS
}

object BleAdvertisementFilter {
    fun uuidBytes(uuid: String): ByteArray? {
        val hex = uuid.replace("-", "").uppercase()
        if (hex.length != 32 || hex.any { it !in "0123456789ABCDEF" }) return null
        return ByteArray(16) { index ->
            hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    fun iBeaconManufacturerData(uuid: String, major: Int, minor: Int): ByteArray? {
        val uuidBytes = uuidBytes(uuid) ?: return null
        val data = ByteArray(23)
        data[0] = 0x02
        data[1] = 0x15
        uuidBytes.copyInto(data, destinationOffset = 2)
        if (major >= 0) {
            data[18] = ((major shr 8) and 0xFF).toByte()
            data[19] = (major and 0xFF).toByte()
        }
        if (minor >= 0) {
            data[20] = ((minor shr 8) and 0xFF).toByte()
            data[21] = (minor and 0xFF).toByte()
        }
        return data
    }

    fun iBeaconManufacturerMask(matchMajorMinor: Boolean): ByteArray {
        val mask = ByteArray(23) { 0xFF.toByte() }
        if (!matchMajorMinor) {
            mask[18] = 0
            mask[19] = 0
            mask[20] = 0
            mask[21] = 0
        }
        mask[22] = 0
        return mask
    }
}
