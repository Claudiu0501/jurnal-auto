package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TripAutoClassifierTest {
    private val zone = TimeZone.getTimeZone("Europe/Copenhagen")
    private val home = SavedPlace(1, "Acasă", 55.6761, 12.5683, 200.0, PlaceKind.HOME)
    private val client = SavedPlace(2, "Familia Hansen", 55.6861, 12.5683, 200.0, PlaceKind.CLIENT)

    @Test
    fun weekdayTripIsBusinessWhenToggleOn() {
        val monday = atLocal(2026, Calendar.DECEMBER, 21, 9, 0)
        assertTrue(TripAutoClassifier.isWeekday(monday, zone))
        assertEquals(
            TripClassification.BUSINESS,
            TripAutoClassifier.classify(
                startedAtMs = monday,
                start = home,
                end = home,
                autoClassifyWork = true,
                autoClassifyWeekdays = true,
                timeZone = zone,
            ),
        )
    }

    @Test
    fun weekendTripStaysUnclassifiedWithoutClientPlace() {
        val saturday = atLocal(2026, Calendar.DECEMBER, 19, 11, 0)
        assertFalse(TripAutoClassifier.isWeekday(saturday, zone))
        assertEquals(
            TripClassification.UNCLASSIFIED,
            TripAutoClassifier.classify(
                startedAtMs = saturday,
                start = home,
                end = home,
                autoClassifyWork = true,
                autoClassifyWeekdays = true,
                timeZone = zone,
            ),
        )
    }

    @Test
    fun weekendTripToSavedClientIsBusiness() {
        val sunday = atLocal(2026, Calendar.DECEMBER, 20, 14, 30)
        assertEquals(
            TripClassification.BUSINESS,
            TripAutoClassifier.classify(
                startedAtMs = sunday,
                start = home,
                end = client,
                autoClassifyWork = true,
                autoClassifyWeekdays = true,
                timeZone = zone,
            ),
        )
        assertEquals("Familia Hansen", PlaceMatcher.purposeFromPlaces(home, client))
    }

    @Test
    fun weekdayToggleOffLeavesTripUnclassifiedUnlessClientPlace() {
        val friday = atLocal(2026, Calendar.DECEMBER, 18, 8, 15)
        assertEquals(
            TripClassification.UNCLASSIFIED,
            TripAutoClassifier.classify(
                startedAtMs = friday,
                start = home,
                end = home,
                autoClassifyWork = true,
                autoClassifyWeekdays = false,
                timeZone = zone,
            ),
        )
        assertEquals(
            TripClassification.BUSINESS,
            TripAutoClassifier.classify(
                startedAtMs = friday,
                start = home,
                end = client,
                autoClassifyWork = true,
                autoClassifyWeekdays = false,
                timeZone = zone,
            ),
        )
    }

    private fun atLocal(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val calendar = Calendar.getInstance(zone)
        calendar.set(year, month, day, hour, minute, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}
