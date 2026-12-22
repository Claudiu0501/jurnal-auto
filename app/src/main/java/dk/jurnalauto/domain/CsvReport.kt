package dk.jurnalauto.domain

import java.util.Locale
import java.util.TimeZone

object CsvReport {
    fun build(
        rows: List<ReportTripRow>,
        profile: CompanyProfile,
        periodLabel: String,
        locale: Locale = Locale("da"),
        timeZone: TimeZone = TimeZone.getDefault(),
        businessOnly: Boolean = false,
        language: String = locale.language.ifBlank { "da" },
    ): String {
        val labels = ReportLabels.forLanguage(language)
        val delimiter = ReportFormat.csvDelimiter(language)
        val filtered = if (businessOnly) {
            rows.filter { it.classification == TripClassification.BUSINESS }
        } else {
            rows
        }.sortedBy { it.startedAtMs }

        val sb = StringBuilder()
        sb.appendLine(labels.title)
        if (profile.companyName.isNotBlank()) {
            sb.appendLine(csvLine(delimiter, labels.company, profile.companyName))
        }
        if (profile.cvr.isNotBlank()) sb.appendLine(csvLine(delimiter, labels.cvr, profile.cvr))
        if (profile.driverName.isNotBlank()) {
            sb.appendLine(csvLine(delimiter, labels.driver, profile.driverName))
        }
        if (profile.plateNumber.isNotBlank()) {
            sb.appendLine(csvLine(delimiter, labels.plate, profile.plateNumber))
        }
        sb.appendLine(csvLine(delimiter, labels.period, periodLabel))
        sb.appendLine(csvLine(delimiter, labels.rate, ReportFormat.rate(profile.ratePerKm, labels)))
        sb.appendLine()
        sb.appendLine(
            listOf(
                labels.colDate,
                labels.colFrom,
                labels.colTo,
                labels.colPurpose,
                labels.colType,
                labels.colKm,
                labels.colAmount,
            ).joinToString(delimiter.toString()) { csv(it, delimiter) },
        )
        filtered.forEach { row ->
            val amount = ReportMath.amountFor(row.distanceMeters, profile.ratePerKm)
            sb.appendLine(
                listOf(
                    ReportFormat.date(row.startedAtMs, language, timeZone),
                    row.startLabel,
                    row.endLabel,
                    ReportFormat.purposeNote(row.purpose, row.notes),
                    labels.typeLabel(row.classification),
                    ReportFormat.km(row.distanceMeters, language),
                    ReportFormat.money(amount, language),
                ).joinToString(delimiter.toString()) { csv(it, delimiter) },
            )
        }
        val totals = ReportMath.totals(filtered, profile.ratePerKm)
        sb.appendLine()
        sb.appendLine(
            csvLine(
                delimiter,
                labels.businessKm,
                ReportFormat.km(totals.businessMeters, language),
                ReportFormat.money(totals.businessAmount, language),
            ),
        )
        sb.appendLine(
            csvLine(
                delimiter,
                labels.privateKm,
                ReportFormat.km(totals.privateMeters, language),
                ReportFormat.money(totals.privateAmount, language),
            ),
        )
        sb.appendLine(
            csvLine(
                delimiter,
                labels.totalKm,
                ReportFormat.km(totals.totalMeters, language),
            ),
        )
        sb.appendLine(
            csvLine(
                delimiter,
                labels.reimbursement,
                ReportFormat.money(totals.businessAmount, language),
                labels.currencySuffix,
            ),
        )
        sb.appendLine(
            csvLine(
                delimiter,
                labels.totalRow,
                "",
                "",
                "",
                "",
                ReportFormat.km(totals.totalMeters, language),
                ReportFormat.money(if (businessOnly) totals.businessAmount else totals.totalAmount, language),
            ),
        )
        return sb.toString()
    }

    internal fun csv(value: String, delimiter: Char = ','): String {
        val needsQuotes = value.contains(delimiter) || value.contains('"') || value.contains('\n')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun csvLine(delimiter: Char, vararg values: String): String {
        return values.joinToString(delimiter.toString()) { csv(it, delimiter) }
    }
}
