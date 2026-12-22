package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DayGroupingTest {
    private val tz = TimeZone.getTimeZone("Europe/Copenhagen")

    @Test
    fun groupsTripsByDayWithTotals() {
        val mondayMorning = calendar(2026, Calendar.DECEMBER, 21, 8, 0)
        val mondayEvening = calendar(2026, Calendar.DECEMBER, 21, 16, 30)
        val tuesday = calendar(2026, Calendar.DECEMBER, 22, 9, 15)
        val trips = listOf(
            Triple(mondayMorning, 4000.0, "a"),
            Triple(mondayEvening, 3500.0, "b"),
            Triple(tuesday, 2200.0, "c"),
        )
        val groups = DayGrouping.groupByDay(trips, { it.first }, { it.second }, tz)
        assertEquals(2, groups.size)
        assertEquals(2200.0, groups[0].totalMeters, 0.01)
        assertEquals(7500.0, groups[1].totalMeters, 0.01)
        assertEquals(2, groups[1].items.size)
    }

    @Test
    fun lastSevenDaysEndsTodayAndStartsSixDaysEarlier() {
        val now = calendar(2026, Calendar.DECEMBER, 22, 12, 0)
        val days = DayGrouping.lastSevenDayStarts(now, tz)
        assertEquals(7, days.size)
        assertEquals(DayGrouping.dayStartMs(calendar(2026, Calendar.DECEMBER, 16, 0, 0), tz), days.first())
        assertEquals(DayGrouping.dayStartMs(now, tz), days.last())
        assertEquals(days.distinct().size, days.size)
    }

    @Test
    fun todayAndYesterdayLabels() {
        val now = calendar(2026, Calendar.DECEMBER, 22, 12, 0)
        val today = DayGrouping.dayStartMs(now, tz)
        val yesterday = today - 24 * 60 * 60 * 1000L
        assertEquals(RelativeDay.TODAY, DayGrouping.relativeDayKind(today, now, tz))
        assertEquals(RelativeDay.YESTERDAY, DayGrouping.relativeDayKind(yesterday, now, tz))
    }

    private fun calendar(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(tz).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
