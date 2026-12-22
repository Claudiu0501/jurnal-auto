package dk.jurnalauto.domain

import java.util.TimeZone

data class PdfReportModel(
    val title: String,
    val headerLines: List<String>,
    val summaryLines: List<String>,
    val columns: List<String>,
    val rows: List<List<String>>,
    val totalRow: List<String>,
    val footerLines: List<String>,
)

object PdfReportBuilder {
    fun build(
        rows: List<ReportTripRow>,
        profile: CompanyProfile,
        periodLabel: String,
        language: String = "da",
        businessOnly: Boolean = false,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): PdfReportModel {
        val labels = ReportLabels.forLanguage(language)
        val filtered = rows
            .filter { !businessOnly || it.classification == TripClassification.BUSINESS }
            .sortedBy { it.startedAtMs }
        val totals = ReportMath.totals(filtered, profile.ratePerKm)
        val header = buildList {
            if (profile.companyName.isNotBlank()) add("${labels.company}: ${profile.companyName}")
            if (profile.cvr.isNotBlank()) add("${labels.cvr}: ${profile.cvr}")
            if (profile.driverName.isNotBlank()) add("${labels.driver}: ${profile.driverName}")
            if (profile.plateNumber.isNotBlank()) add("${labels.plate}: ${profile.plateNumber}")
            add("${labels.period}: $periodLabel")
            add("${labels.rate}: ${ReportFormat.rate(profile.ratePerKm, labels)}")
        }
        val summary = listOf(
            "${labels.businessKm}: ${ReportFormat.km(totals.businessMeters, language)} km",
            "${labels.privateKm}: ${ReportFormat.km(totals.privateMeters, language)} km",
            "${labels.totalKm}: ${ReportFormat.km(totals.totalMeters, language)} km",
            "${labels.reimbursement}: ${ReportFormat.money(totals.businessAmount, language)} ${labels.currencySuffix}",
        )
        val tableRows = filtered.map { row ->
            listOf(
                ReportFormat.date(row.startedAtMs, language, timeZone),
                row.startLabel,
                row.endLabel,
                ReportFormat.purposeNote(row.purpose, row.notes),
                labels.typeLabel(row.classification),
                ReportFormat.km(row.distanceMeters, language),
                ReportFormat.money(ReportMath.amountFor(row.distanceMeters, profile.ratePerKm), language),
            )
        }
        val amountForTotal = if (businessOnly) totals.businessAmount else totals.totalAmount
        return PdfReportModel(
            title = labels.title,
            headerLines = header,
            summaryLines = summary,
            columns = listOf(
                labels.colDate,
                labels.colFrom,
                labels.colTo,
                labels.colPurpose,
                labels.colType,
                labels.colKm,
                labels.colAmount,
            ),
            rows = tableRows,
            totalRow = listOf(
                labels.totalRow,
                "",
                "",
                "",
                "",
                ReportFormat.km(totals.totalMeters, language),
                ReportFormat.money(amountForTotal, language),
            ),
            footerLines = listOf(
                "${labels.totalKm}: ${ReportFormat.km(totals.totalMeters, language)} km",
                "${labels.reimbursement}: ${ReportFormat.money(totals.businessAmount, language)} ${labels.currencySuffix}",
            ),
        )
    }
}
