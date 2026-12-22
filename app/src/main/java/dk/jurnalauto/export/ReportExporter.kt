package dk.jurnalauto.export

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.domain.CompanyProfile
import dk.jurnalauto.domain.CsvReport
import dk.jurnalauto.domain.PdfReportBuilder
import dk.jurnalauto.domain.ReportFormat
import dk.jurnalauto.domain.ReportTripRow
import java.io.File
import java.util.Locale

object ReportExporter {
    fun tripsToRows(trips: List<TripEntity>): List<ReportTripRow> {
        return trips.map { trip ->
            ReportTripRow(
                startedAtMs = trip.startedAtMs,
                startLabel = trip.startPlaceName ?: trip.startAddress,
                endLabel = trip.endPlaceName ?: trip.endAddress,
                classification = trip.classification,
                purpose = trip.purpose,
                notes = trip.notes,
                distanceMeters = trip.distanceMeters,
            )
        }
    }

    fun writeCsv(
        context: Context,
        trips: List<TripEntity>,
        profile: CompanyProfile,
        periodLabel: String,
        businessOnly: Boolean,
        language: String,
    ): File {
        val csv = CsvReport.build(
            rows = tripsToRows(trips),
            profile = profile,
            periodLabel = periodLabel,
            locale = Locale(language),
            businessOnly = businessOnly,
            language = language,
        )
        val file = File(context.cacheDir, "korebog.csv")
        file.writeText(csv)
        return file
    }

    fun writePdf(
        context: Context,
        trips: List<TripEntity>,
        profile: CompanyProfile,
        periodLabel: String,
        businessOnly: Boolean,
        language: String,
    ): File {
        val model = PdfReportBuilder.build(
            rows = tripsToRows(trips),
            profile = profile,
            periodLabel = periodLabel,
            language = language,
            businessOnly = businessOnly,
        )
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val columnsX = floatArrayOf(32f, 92f, 168f, 244f, 360f, 430f, 478f)
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        val titlePaint = Paint().apply {
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            textSize = 10f
            isAntiAlias = true
        }
        val smallPaint = Paint().apply {
            textSize = 8.5f
            isAntiAlias = true
        }
        val headerPaint = Paint().apply {
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        var y = 46f

        fun newPage() {
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            canvas = page.canvas
            y = 46f
        }

        fun drawTableHeader() {
            model.columns.forEachIndexed { index, label ->
                canvas.drawText(label, columnsX[index], y, headerPaint)
            }
            y += 14f
        }

        canvas.drawText(model.title, margin, y, titlePaint)
        y += 22f
        model.headerLines.forEach { line ->
            canvas.drawText(line, margin, y, bodyPaint)
            y += 14f
        }
        y += 6f
        model.summaryLines.forEach { line ->
            canvas.drawText(line, margin, y, bodyPaint)
            y += 14f
        }
        y += 10f
        drawTableHeader()

        model.rows.forEach { row ->
            if (y > pageHeight - 56f) {
                newPage()
                drawTableHeader()
            }
            row.forEachIndexed { index, value ->
                val max = when (index) {
                    1, 2 -> 14
                    3 -> 18
                    else -> 16
                }
                canvas.drawText(ellipsize(value, max), columnsX[index], y, smallPaint)
            }
            y += 13f
        }

        y += 8f
        if (y > pageHeight - 56f) newPage()
        model.totalRow.forEachIndexed { index, value ->
            if (value.isNotBlank()) {
                canvas.drawText(value, columnsX[index], y, headerPaint)
            }
        }
        y += 18f
        model.footerLines.forEach { line ->
            canvas.drawText(line, margin, y, bodyPaint)
            y += 14f
        }
        document.finishPage(page)
        val file = File(context.cacheDir, "korebog.pdf")
        file.outputStream().use { document.writeTo(it) }
        document.close()
        return file
    }

    fun share(context: Context, file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun exportPeriodLabel(fromMs: Long, language: String): String {
        return ReportFormat.monthPeriod(fromMs, language)
    }

    private fun ellipsize(value: String, max: Int): String {
        return if (value.length <= max) value else value.take(max - 1) + "…"
    }
}
