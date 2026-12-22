package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripDetectorTest {
    private val originLat = 55.6761
    private val originLng = 12.5683

    @Test
    fun briefSpeedSpikeDoesNotStartTrip() {
        val detector = TripDetector()
        detector.onSample(sample(0, originLat, originLng, speedKmh = 0.0))
        val event = detector.onSample(sample(2_000, originLat + 0.0002, originLng, speedKmh = 22.0))
        assertEquals(DetectorEvent.None, event)
        assertFalse(detector.isRecording)
    }

    @Test
    fun sustainedSpeedStartsTrip() {
        val detector = TripDetector()
        var t = 0L
        var lat = originLat
        detector.onSample(sample(t, lat, originLng, 0.0))
        var started = false
        repeat(8) {
            t += 2_000
            lat += 0.00012
            val event = detector.onSample(sample(t, lat, originLng, 20.0))
            if (event == DetectorEvent.TripStarted) started = true
        }
        assertTrue(started)
        assertTrue(detector.isRecording)
    }

    @Test
    fun hysteresisKeepsRecordingUntilStopTimeout() {
        val detector = TripDetector(DetectorConfig(stopTimeoutMs = 10_000L, startConfirmMs = 4_000L))
        startTrip(detector)
        assertTrue(detector.isRecording)

        // Slow but above stop speed keeps recording.
        var event = detector.onSample(sample(20_000, originLat + 0.002, originLng, 12.0))
        assertTrue(event is DetectorEvent.TripProgress)
        assertTrue(detector.isRecording)

        // Stationary, but not yet timed out.
        event = detector.onSample(sample(22_000, originLat + 0.002, originLng, 1.0))
        assertTrue(detector.isRecording)
        event = detector.onSample(sample(28_000, originLat + 0.002, originLng, 0.5))
        assertTrue(detector.isRecording)

        event = detector.onSample(sample(33_000, originLat + 0.002, originLng, 0.4))
        assertTrue(event is DetectorEvent.TripCompleted || event == DetectorEvent.TripDiscarded)
        assertFalse(detector.isRecording)
    }

    @Test
    fun movementDuringStopWindowCancelsTimeout() {
        val detector = TripDetector(DetectorConfig(stopTimeoutMs = 10_000L, startConfirmMs = 4_000L))
        startTrip(detector)
        detector.onSample(sample(20_000, originLat + 0.002, originLng, 1.0))
        detector.onSample(sample(24_000, originLat + 0.0021, originLng, 14.0))
        val event = detector.onSample(sample(30_000, originLat + 0.0024, originLng, 16.0))
        assertTrue(detector.isRecording)
        assertTrue(event is DetectorEvent.TripProgress)
    }

    @Test
    fun inaccurateAndTeleportSamplesAreIgnored() {
        val detector = TripDetector()
        detector.onSample(sample(0, originLat, originLng, 0.0, accuracy = 8f))
        val inaccurate = detector.onSample(sample(2_000, originLat, originLng, 0.0, accuracy = 80f))
        assertEquals(DetectorEvent.None, inaccurate)

        val teleport = detector.onSample(sample(3_000, originLat + 1.0, originLng, 20.0, accuracy = 8f))
        assertEquals(DetectorEvent.None, teleport)
        assertFalse(detector.isRecording)
    }

    @Test
    fun shortTripIsDiscarded() {
        val detector = TripDetector(DetectorConfig(minTripMeters = 300.0, stopTimeoutMs = 5_000L, startConfirmMs = 2_000L))
        detector.onSample(sample(0, originLat, originLng, 0.0))
        detector.onSample(sample(2_000, originLat + 0.00005, originLng, 20.0))
        detector.onSample(sample(4_000, originLat + 0.00008, originLng, 20.0))
        assertTrue(detector.isRecording)
        detector.onSample(sample(6_000, originLat + 0.00008, originLng, 0.0))
        val event = detector.onSample(sample(12_000, originLat + 0.00008, originLng, 0.0))
        assertEquals(DetectorEvent.TripDiscarded, event)
    }

    @Test
    fun completedTripAccumulatesDistance() {
        val detector = TripDetector(DetectorConfig(stopTimeoutMs = 5_000L, startConfirmMs = 2_000L, minTripMeters = 50.0))
        detector.onSample(sample(0, originLat, originLng, 0.0))
        detector.onSample(sample(2_000, originLat + 0.0004, originLng, 25.0))
        detector.onSample(sample(4_000, originLat + 0.0008, originLng, 25.0))
        detector.onSample(sample(6_000, originLat + 0.0012, originLng, 25.0))
        detector.onSample(sample(8_000, originLat + 0.0016, originLng, 25.0))
        detector.onSample(sample(10_000, originLat + 0.0024, originLng, 25.0))
        detector.onSample(sample(12_000, originLat + 0.0032, originLng, 25.0))
        detector.onSample(sample(14_000, originLat + 0.0032, originLng, 0.0))
        val event = detector.onSample(sample(20_000, originLat + 0.0032, originLng, 0.0))
        assertTrue(event is DetectorEvent.TripCompleted)
        val trip = (event as DetectorEvent.TripCompleted).trip
        assertTrue("distance=${trip.distanceMeters}", trip.distanceMeters > 100.0)
    }

    private fun startTrip(detector: TripDetector) {
        detector.onSample(sample(0, originLat, originLng, 0.0))
        detector.onSample(sample(2_000, originLat + 0.0002, originLng, 22.0))
        detector.onSample(sample(4_000, originLat + 0.0005, originLng, 22.0))
        detector.onSample(sample(6_000, originLat + 0.0009, originLng, 22.0))
        detector.onSample(sample(8_000, originLat + 0.0013, originLng, 22.0))
        detector.onSample(sample(10_000, originLat + 0.0017, originLng, 22.0))
        detector.onSample(sample(12_000, originLat + 0.0021, originLng, 22.0))
    }

    private fun sample(
        t: Long,
        lat: Double,
        lng: Double,
        speedKmh: Double,
        accuracy: Float = 8f,
    ) = GeoPointSample(
        timestampMs = t,
        latitude = lat,
        longitude = lng,
        speedMps = (speedKmh / 3.6).toFloat(),
        accuracyM = accuracy,
    )
}
