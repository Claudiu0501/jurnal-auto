package dk.jurnalauto.domain

import java.util.Calendar
import java.util.TimeZone

data class DayBucket<T>(
    val dayStartMs: Long,
    val items: List<T>,
    val totalMeters: Double,
)

object DayGrouping {
    fun dayStartMs(timestampMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = timestampMs
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    fun lastSevenDayStarts(nowMs: Long, timeZone: TimeZone = TimeZone.getDefault()): List<Long> {
        val today = dayStartMs(nowMs, timeZone)
        val calendar = Calendar.getInstance(timeZone)
        return (6 downTo 0).map { offset ->
            calendar.timeInMillis = today
            calendar.add(Calendar.DAY_OF_YEAR, -offset)
            calendar.timeInMillis
        }
    }

    fun monthStartMs(timestampMs: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = timestampMs
        calendar.set(Calendar.DAY_OF_MONTH, 1)
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    fun <T> groupByDay(
        items: List<T>,
        timestampOf: (T) -> Long,
        metersOf: (T) -> Double,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<DayBucket<T>> {
        return items
            .groupBy { dayStartMs(timestampOf(it), timeZone) }
            .toSortedMap(compareByDescending { it })
            .map { (day, dayItems) ->
                val ordered = dayItems.sortedByDescending(timestampOf)
                DayBucket(
                    dayStartMs = day,
                    items = ordered,
                    totalMeters = ordered.sumOf(metersOf),
                )
            }
    }

    fun relativeDayKind(dayStartMs: Long, nowMs: Long, timeZone: TimeZone = TimeZone.getDefault()): RelativeDay {
        val today = dayStartMs(nowMs, timeZone)
        val yesterdayCalendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return when (dayStartMs) {
            today -> RelativeDay.TODAY
            yesterdayCalendar.timeInMillis -> RelativeDay.YESTERDAY
            else -> RelativeDay.OTHER
        }
    }
}

enum class RelativeDay { TODAY, YESTERDAY, OTHER }
