package dk.jurnalauto.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object ReportFormat {
    fun locale(language: String): Locale = Locale(language.ifBlank { "da" })

    fun usesCommaDecimal(language: String): Boolean = language == "da" || language == "ro"

    fun csvDelimiter(language: String): Char = if (language == "da") ';' else ','

    fun decimal(value: Double, digits: Int, language: String): String {
        val raw = "%.${digits}f".format(Locale.US, value)
        return if (usesCommaDecimal(language)) raw.replace('.', ',') else raw
    }

    fun km(meters: Double, language: String, digits: Int = 1): String {
        return decimal(Geo.metersToKm(meters), digits, language)
    }

    fun money(amount: Double, language: String): String = decimal(amount, 2, language)

    fun rate(ratePerKm: Double, labels: ReportLabels): String {
        return "${decimal(ratePerKm, 2, labels.language)} ${labels.rateUnit}"
    }

    fun date(timestampMs: Long, language: String, timeZone: TimeZone = TimeZone.getDefault()): String {
        val pattern = if (language == "en") "dd-MM-yyyy" else "dd.MM.yyyy"
        return SimpleDateFormat(pattern, locale(language)).apply { this.timeZone = timeZone }
            .format(Date(timestampMs))
    }

    fun dateTime(timestampMs: Long, language: String, timeZone: TimeZone = TimeZone.getDefault()): String {
        val pattern = if (language == "en") "dd-MM-yyyy HH:mm" else "dd.MM.yyyy HH:mm"
        return SimpleDateFormat(pattern, locale(language)).apply { this.timeZone = timeZone }
            .format(Date(timestampMs))
    }

    fun monthPeriod(timestampMs: Long, language: String, timeZone: TimeZone = TimeZone.getDefault()): String {
        return SimpleDateFormat("LLLL yyyy", locale(language)).apply { this.timeZone = timeZone }
            .format(Date(timestampMs))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale(language)) else it.toString() }
    }

    fun purposeNote(purpose: String, notes: String): String {
        return listOf(purpose.trim(), notes.trim()).filter { it.isNotEmpty() }.joinToString(" / ")
    }
}
