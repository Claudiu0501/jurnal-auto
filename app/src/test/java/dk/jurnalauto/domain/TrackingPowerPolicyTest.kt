package dk.jurnalauto.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingPowerPolicyTest {
    @Test
    fun sensorOnlyIdleKeepsGpsOffUntilBeaconOrCarBluetooth() {
        val idle = TrackingPowerPolicy.gpsMode(
            input(autoOn = true, sensorGated = true, beaconNearby = false, bluetoothCarConnected = false),
        )
        assertEquals(GpsPowerMode.OFF, idle)

        val nearBeacon = TrackingPowerPolicy.gpsMode(
            input(autoOn = true, sensorGated = true, beaconNearby = true),
        )
        assertEquals(GpsPowerMode.HIGH_ACCURACY, nearBeacon)

        val carBt = TrackingPowerPolicy.gpsMode(
            input(autoOn = true, sensorGated = true, bluetoothCarConnected = true),
        )
        assertEquals(GpsPowerMode.HIGH_ACCURACY, carBt)
    }

    @Test
    fun recordingAlwaysUsesHighAccuracyAndStoppedAutoTurnsGpsOff() {
        assertEquals(
            GpsPowerMode.HIGH_ACCURACY,
            TrackingPowerPolicy.gpsMode(input(autoOn = true, recording = true, sensorGated = true)),
        )
        assertEquals(
            GpsPowerMode.OFF,
            TrackingPowerPolicy.gpsMode(input(autoOn = false, recording = false)),
        )
        assertEquals(
            GpsPowerMode.HIGH_ACCURACY,
            TrackingPowerPolicy.gpsMode(input(autoOn = false, manualSession = true)),
        )
    }

    @Test
    fun pureAutoTrackingUsesLowPowerUntilDrivingSpeed() {
        assertEquals(
            GpsPowerMode.IDLE_LOW,
            TrackingPowerPolicy.gpsMode(input(autoOn = true, lastSpeedKmh = 0.0)),
        )
        assertEquals(
            GpsPowerMode.HIGH_ACCURACY,
            TrackingPowerPolicy.gpsMode(input(autoOn = true, lastSpeedKmh = 16.0)),
        )
    }

    @Test
    fun sensorGateRequiresWorkingBeaconScanOrSavedCarBluetooth() {
        assertTrue(
            TrackingPowerPolicy.sensorGated(
                beaconAssistActive = true,
                recordOnlyNearBeacon = true,
                bluetoothAutoTrigger = false,
                bluetoothAddresses = emptySet(),
                beaconScanAvailable = true,
            ),
        )
        assertFalse(
            TrackingPowerPolicy.sensorGated(
                beaconAssistActive = true,
                recordOnlyNearBeacon = true,
                bluetoothAutoTrigger = false,
                bluetoothAddresses = emptySet(),
                beaconScanAvailable = false,
            ),
        )
        assertTrue(
            TrackingPowerPolicy.sensorGated(
                beaconAssistActive = false,
                recordOnlyNearBeacon = false,
                bluetoothAutoTrigger = true,
                bluetoothAddresses = setOf("DA:89:C8:08:84:87"),
                beaconScanAvailable = false,
            ),
        )
    }

    @Test
    fun idleBleDutyCycleIsShortAndInfrequent() {
        assertEquals(3_000L, BleScanDuty.scanMs(recording = false))
        assertEquals(22_000L, BleScanDuty.waitMs(recording = false))
        assertEquals(3_000L, BleScanDuty.scanMs(recording = true))
        assertEquals(17_000L, BleScanDuty.waitMs(recording = true))
        assertTrue(TrackingPowerPolicy.BEACON_NEARBY_WINDOW_MS > BleScanDuty.IDLE_SCAN_MS + BleScanDuty.IDLE_WAIT_MS)
    }

    @Test
    fun iBeaconHardwareFilterMatchesUuidMajorMinor() {
        val data = BleAdvertisementFilter.iBeaconManufacturerData(
            "E2C56DB5-DFFB-48D2-B060-D0F5A71096E0",
            major = 1,
            minor = 2,
        )!!
        assertEquals(0x02, data[0].toInt() and 0xFF)
        assertEquals(0x15, data[1].toInt() and 0xFF)
        assertEquals(0xE2, data[2].toInt() and 0xFF)
        assertEquals(1, data[19].toInt() and 0xFF)
        assertEquals(2, data[21].toInt() and 0xFF)
        val mask = BleAdvertisementFilter.iBeaconManufacturerMask(matchMajorMinor = true)
        assertArrayEquals(ByteArray(22) { 0xFF.toByte() } + byteArrayOf(0), mask)
    }

    private fun input(
        autoOn: Boolean = false,
        recording: Boolean = false,
        manualSession: Boolean = false,
        sensorGated: Boolean = false,
        beaconNearby: Boolean = false,
        bluetoothCarConnected: Boolean = false,
        lastSpeedKmh: Double = 0.0,
    ) = TrackingPowerInput(
        autoOn = autoOn,
        recording = recording,
        manualSession = manualSession,
        sensorGated = sensorGated,
        beaconNearby = beaconNearby,
        bluetoothCarConnected = bluetoothCarConnected,
        lastSpeedKmh = lastSpeedKmh,
    )
}
