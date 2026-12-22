package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceMatcherTest {
    private val home = SavedPlace(1, "Acasă", 55.6761, 12.5683, 200.0, PlaceKind.HOME)
    private val client = SavedPlace(2, "Familia Hansen", 55.6861, 12.5683, 200.0, PlaceKind.CLIENT)
    private val places = listOf(home, client)

    @Test
    fun matchesPlaceInsideRadius() {
        val match = PlaceMatcher.match(55.6763, 12.5683, places)
        assertEquals("Acasă", match?.name)
    }

    @Test
    fun ignoresPlaceOutsideRadius() {
        val match = PlaceMatcher.match(55.7000, 12.5683, places)
        assertNull(match)
    }

    @Test
    fun clientTripIsClassifiedAsBusinessAndNamed() {
        val start = PlaceMatcher.match(home.latitude, home.longitude, places)
        val end = PlaceMatcher.match(client.latitude, client.longitude, places)
        assertEquals(TripClassification.BUSINESS, PlaceMatcher.autoClassification(start, end, true))
        assertEquals("Familia Hansen", PlaceMatcher.purposeFromPlaces(start, end))
    }

    @Test
    fun homeToHomeStaysUnclassified() {
        val start = PlaceMatcher.match(home.latitude, home.longitude, places)
        val end = PlaceMatcher.match(home.latitude, home.longitude, places)
        assertEquals(TripClassification.UNCLASSIFIED, PlaceMatcher.autoClassification(start, end, true))
        assertEquals("", PlaceMatcher.purposeFromPlaces(start, end))
    }
}
