package dk.jurnalauto.domain

import java.util.Calendar
import java.util.TimeZone

object TripAutoClassifier {
    fun isWeekday(
        startedAtMs: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Boolean {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = startedAtMs
        return calendar.get(Calendar.DAY_OF_WEEK) in Calendar.MONDAY..Calendar.FRIDAY
    }

    fun classify(
        startedAtMs: Long,
        start: SavedPlace?,
        end: SavedPlace?,
        autoClassifyWork: Boolean,
        autoClassifyWeekdays: Boolean,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): TripClassification {
        if (autoClassifyWeekdays && isWeekday(startedAtMs, timeZone)) {
            return TripClassification.BUSINESS
        }
        return PlaceMatcher.autoClassification(start, end, autoClassifyWork)
    }
}
