package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BeaconTripDetectorTest {
    private val originLat = 55.6761
    private val originLng = 12.5683

    @Test
    fun beaconNearbyAndMovementStartsPromptly() {
        val detector = beaconDetector()
        detector.onBeaconSeen(0)
        detector.onSample(sample(0, originLat, originLng, 0.0))
        detector.onSample(sample(1_000, originLat + 0.0002, originLng, 22.0))
        val event = detector.onSample(sample(3_000, originLat + 0.0005, originLng, 22.0))
        assertEquals(DetectorEvent.TripStarted, event)
        assertTrue(detector.isRecording)
    }

    @Test
    fun recordOnlyNearBeaconBlocksGpsStartWithoutSensor() {
        val detector = beaconDetector()
        detector.onSample(sample(0, originLat, originLng, 0.0))
        var t = 0L
        var lat = originLat
        repeat(8) {
            t += 2_000
            lat += 0.00012
            detector.onSample(sample(t, lat, originLng, 22.0))
        }
        assertFalse(detector.isRecording)
    }

    @Test
    fun lostBeaconKeepsRecordingWhileCarIsMoving() {
        val detector = beaconDetector()
        detector.beaconLostTimeoutMs = 10_000L
        detector.onBeaconSeen(0)
        startMoving(detector)
        assertTrue(detector.isRecording)
        detector.onBeaconSeen(4_000)
        detector.onSample(sample(12_000, originLat + 0.0040, originLng, 72.0))
        val event = detector.onBeaconTick(15_000)
        assertEquals(DetectorEvent.None, event)
        assertTrue(detector.isRecording)
        val gpsEvent = detector.onSample(sample(16_000, originLat + 0.0052, originLng, 74.0))
        assertTrue(gpsEvent is DetectorEvent.TripProgress)
        assertTrue(detector.isRecording)
    }

    @Test
    fun lostBeaconStopsAfterCarBecomesStationary() {
        val detector = beaconDetector()
        detector.beaconLostTimeoutMs = 10_000L
        detector.onBeaconSeen(0)
        startMoving(detector)
        assertTrue(detector.isRecording)
        detector.onBeaconSeen(12_000)
        detector.onSample(sample(13_000, originLat + 0.0032, originLng, 0.4))
        detector.onSample(sample(16_000, originLat + 0.0032, originLng, 0.2))
        assertTrue(detector.isRecording)
        val event = detector.onBeaconTick(23_000)
        assertTrue(event is DetectorEvent.TripCompleted)
        assertFalse(detector.isRecording)
    }

    @Test
    fun lostBeaconStopsAndSavesTrip() {
        val detector = beaconDetector()
        detector.beaconLostTimeoutMs = 10_000L
        detector.onBeaconSeen(0)
        startMoving(detector)
        assertTrue(detector.isRecording)
        detector.onBeaconSeen(12_000)
        detector.onSample(sample(13_000, originLat + 0.0032, originLng, 0.3))
        val event = detector.onBeaconTick(23_000)
        assertTrue(event is DetectorEvent.TripCompleted)
        assertFalse(detector.isRecording)
    }

    @Test
    fun gpsAutoTrackingStillWorksWhenBeaconModeIsOff() {
        val detector = TripDetector()
        detector.onSample(sample(0, originLat, originLng, 0.0))
        var started = false
        var t = 0L
        var lat = originLat
        repeat(8) {
            t += 2_000
            lat += 0.00012
            if (detector.onSample(sample(t, lat, originLng, 22.0)) == DetectorEvent.TripStarted) started = true
        }
        assertTrue(started)
        assertTrue(detector.isRecording)
    }

    private fun beaconDetector() = TripDetector(DetectorConfig(minTripMeters = 40.0)).apply {
        beaconAssistEnabled = true
        recordOnlyNearBeacon = true
    }

    private fun startMoving(detector: TripDetector) {
        detector.onSample(sample(0, originLat, originLng, 0.0))
        detector.onSample(sample(1_000, originLat + 0.0003, originLng, 22.0))
        detector.onSample(sample(3_000, originLat + 0.0008, originLng, 22.0))
        detector.onSample(sample(5_000, originLat + 0.0016, originLng, 24.0))
        detector.onSample(sample(7_000, originLat + 0.0024, originLng, 24.0))
        detector.onSample(sample(9_000, originLat + 0.0032, originLng, 24.0))
    }

    private fun sample(t: Long, lat: Double, lng: Double, speedKmh: Double) = GeoPointSample(
        timestampMs = t,
        latitude = lat,
        longitude = lng,
        speedMps = (speedKmh / 3.6).toFloat(),
        accuracyM = 8f,
    )
}
