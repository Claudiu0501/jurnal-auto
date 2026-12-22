package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class ReportAndCsvTest {
    private val rows = listOf(
        ReportTripRow(1_700_000_000_000, "Acasă", "Familia Hansen", TripClassification.BUSINESS, "Familia Hansen", "", 10_000.0),
        ReportTripRow(1_700_000_100_000, "Familia Hansen", "Acasă", TripClassification.BUSINESS, "Familia Hansen", "", 10_000.0),
        ReportTripRow(1_700_000_200_000, "Acasă", "Magazin", TripClassification.PRIVATE, "", "", 5_000.0),
    )
    private val profile = CompanyProfile(cvr = "42483028", driverName = "Andreea", ratePerKm = 3.94)

    @Test
    fun totalsAndSkatAmount() {
        val totals = ReportMath.totals(rows, 3.94)
        assertEquals(3, totals.tripCount)
        assertEquals(20_000.0, totals.businessMeters, 0.01)
        assertEquals(5_000.0, totals.privateMeters, 0.01)
        assertEquals(78.8, totals.businessAmount, 0.01)
        assertEquals(98.5, totals.totalAmount, 0.01)
    }

    @Test
    fun danishCsvUsesRevisorLabelsAndCommaDecimals() {
        val csv = CsvReport.build(
            rows = rows,
            profile = profile,
            periodLabel = "december 2026",
            locale = Locale("da"),
            timeZone = TimeZone.getTimeZone("UTC"),
            businessOnly = true,
            language = "da",
        )
        assertTrue(csv.startsWith("Kørebog"))
        assertTrue(csv.contains("CVR-nr.;42483028"))
        assertTrue(csv.contains("Chauffør;Andreea"))
        assertTrue(csv.contains("Sats;3,94 kr./km"))
        assertTrue(csv.contains("Dato;Fra;Til;Formål / Note;Type;Km;Beløb (kr.)"))
        assertTrue(csv.contains("Erhverv"))
        assertTrue(csv.contains("Erhvervskørsel"))
        assertTrue(csv.contains("Privat kørsel"))
        assertTrue(csv.contains("Samlet afstand"))
        assertTrue(csv.contains("Kørselsgodtgørelse"))
        assertTrue(csv.contains("I alt"))
        assertTrue(csv.contains("20,0") || csv.contains("10,0"))
        assertTrue(csv.contains("78,80"))
        assertFalse(csv.contains("Magazin"))
        assertFalse(csv.contains("Sofer"))
    }

    @Test
    fun csvOmitsChauffeurWhenDriverNameIsBlank() {
        val csv = CsvReport.build(
            rows = rows,
            profile = profile.copy(driverName = "", companyName = "Andreea Rengøring"),
            periodLabel = "december 2026",
            locale = Locale("da"),
            timeZone = TimeZone.getTimeZone("UTC"),
            businessOnly = true,
            language = "da",
        )
        assertTrue(csv.contains("Virksomhed;Andreea Rengøring"))
        assertTrue(csv.contains("CVR-nr.;42483028"))
        assertFalse(csv.contains("Chauffør"))
        assertTrue(csv.contains("Registreringsnummer") || profile.plateNumber.isBlank())
    }

    @Test
    fun danishPdfModelUsesSkatLabels() {
        val model = PdfReportBuilder.build(
            rows = rows,
            profile = profile,
            periodLabel = "december 2026",
            language = "da",
            businessOnly = true,
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        assertEquals("Kørebog", model.title)
        assertTrue(model.headerLines.any { it.startsWith("CVR-nr.: 42483028") })
        assertTrue(model.headerLines.any { it.startsWith("Chauffør: Andreea") })
        assertTrue(model.headerLines.any { it.contains("3,94 kr./km") })
        assertEquals(
            listOf("Dato", "Fra", "Til", "Formål / Note", "Type", "Km", "Beløb (kr.)"),
            model.columns,
        )
        assertTrue(model.summaryLines.any { it.startsWith("Erhvervskørsel:") })
        assertTrue(model.summaryLines.any { it.startsWith("Privat kørsel:") })
        assertTrue(model.summaryLines.any { it.startsWith("Samlet afstand:") })
        assertTrue(model.summaryLines.any { it.startsWith("Kørselsgodtgørelse:") })
        assertEquals("I alt", model.totalRow.first())
        assertTrue(model.rows.all { it[4] == "Erhverv" })
        assertTrue(model.rows.first()[0].matches(Regex("""\d{2}\.\d{2}\.\d{4}""")))
        assertTrue(model.rows.first()[5].contains(','))
    }

    @Test
    fun pdfOmitsChauffeurWhenDriverNameIsBlank() {
        val model = PdfReportBuilder.build(
            rows = rows,
            profile = profile.copy(driverName = "", companyName = "Andreea Rengøring"),
            periodLabel = "december 2026",
            language = "da",
            businessOnly = true,
            timeZone = TimeZone.getTimeZone("UTC"),
        )
        assertTrue(model.headerLines.any { it.startsWith("Virksomhed: Andreea Rengøring") })
        assertTrue(model.headerLines.any { it.startsWith("CVR-nr.: 42483028") })
        assertFalse(model.headerLines.any { it.startsWith("Chauffør") })
    }

    @Test
    fun defaultExportLanguageIsDanish() {
        assertEquals("da", ReportLabels.forLanguage("").language)
        assertEquals("Kørebog", ReportLabels.forLanguage("da").title)
        assertEquals("3,94", ReportFormat.decimal(3.94, 2, "da"))
        assertEquals("12,4", ReportFormat.km(12_400.0, "da"))
    }
}
