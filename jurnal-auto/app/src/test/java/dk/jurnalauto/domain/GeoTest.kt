package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {
    @Test
    fun haversineCopenhagenToNearbyPoint() {
        // Roughly 1 km north of Copenhagen City Hall area.
        val meters = Geo.haversineMeters(55.6761, 12.5683, 55.6851, 12.5683)
        assertTrue("Expected about 1 km, got $meters", meters in 950.0..1050.0)
    }

    @Test
    fun zeroDistanceForSamePoint() {
        assertEquals(0.0, Geo.haversineMeters(55.67, 12.56, 55.67, 12.56), 0.001)
    }

    @Test
    fun speedKmhFromDistanceAndTime() {
        // 1000 m in 60 seconds = 60 km/h
        assertEquals(60.0, Geo.speedKmh(1000.0, 60_000L), 0.01)
    }
}
