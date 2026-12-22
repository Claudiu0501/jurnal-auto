package dk.jurnalauto.ui

import android.content.Context
import dk.jurnalauto.R
import dk.jurnalauto.domain.DayGrouping
import dk.jurnalauto.domain.RelativeDay
import dk.jurnalauto.domain.TripClassification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object Formatters {
    fun locale(language: String): Locale = Locale(language)

    fun time(ms: Long, locale: Locale): String =
        SimpleDateFormat("HH:mm", locale).format(Date(ms))

    fun dateTime(ms: Long, locale: Locale): String =
        SimpleDateFormat("d MMM yyyy, HH:mm", locale).format(Date(ms))

    fun monthTitle(ms: Long, locale: Locale): String =
        SimpleDateFormat("LLLL yyyy", locale).format(Date(ms)).replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(locale) else it.toString()
        }

    fun dayTitle(context: Context, dayStartMs: Long, locale: Locale, nowMs: Long = System.currentTimeMillis()): String {
        return when (DayGrouping.relativeDayKind(dayStartMs, nowMs)) {
            RelativeDay.TODAY -> context.getString(R.string.today)
            RelativeDay.YESTERDAY -> context.getString(R.string.yesterday)
            RelativeDay.OTHER -> SimpleDateFormat("EEEE, d MMM", locale).format(Date(dayStartMs))
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        }
    }

    fun duration(ms: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(ms)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        return if (hours > 0) "%d h %02d min".format(hours, minutes) else "%d min".format(minutes.coerceAtLeast(1))
    }

    fun km(meters: Double): String = "%.1f".format(Locale.US, meters / 1000.0)

    fun money(amount: Double, currency: String): String =
        "%.2f %s".format(Locale.US, amount, currency)

    fun kmUi(meters: Double): String = km(meters).replace('.', ',')

    fun moneyUi(amount: Double, currency: String): String = money(amount, currency).replace('.', ',')

    fun kmValueUi(km: Float): String = "%.1f".format(Locale.US, km).replace('.', ',')

    fun moneyValueUi(amount: Float, currency: String): String =
        "%.2f %s".format(Locale.US, amount, currency).replace('.', ',')

    fun classificationLabel(context: Context, classification: TripClassification): String {
        return when (classification) {
            TripClassification.BUSINESS -> context.getString(R.string.business)
            TripClassification.PRIVATE -> context.getString(R.string.private_trip)
            TripClassification.UNCLASSIFIED -> context.getString(R.string.unclassified)
        }
    }
}
