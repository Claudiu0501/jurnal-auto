package dk.jurnalauto.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.domain.ReportMath
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.export.ReportExporter
import dk.jurnalauto.ui.AppLanguage
import dk.jurnalauto.ui.Formatters
import dk.jurnalauto.ui.components.AnimatedTabularValue
import dk.jurnalauto.ui.components.HeroSummaryCard
import dk.jurnalauto.ui.components.JurnalFilterChip
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SecondaryButton
import dk.jurnalauto.ui.components.SectionLabel
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.TabularText
import dk.jurnalauto.ui.theme.LocalJurnalPalette
import java.util.Calendar

@Composable
fun ReportsScreen(
    settings: AppSettings,
    trips: List<TripEntity>,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    val context = LocalContext.current
    val locale = Formatters.locale(settings.language)
    val palette = LocalJurnalPalette.current
    val exportLanguage = AppLanguage.export(settings.exportLanguage)
    var monthOffset by remember { mutableStateOf(0) }
    var businessOnly by remember { mutableStateOf(true) }
    val calendar = Calendar.getInstance().apply {
        add(Calendar.MONTH, monthOffset)
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val from = calendar.timeInMillis
    calendar.add(Calendar.MONTH, 1)
    val to = calendar.timeInMillis - 1
    val periodTrips = trips.filter { it.startedAtMs in from..to }
    val visible = if (businessOnly) periodTrips.filter { it.classification == TripClassification.BUSINESS } else periodTrips
    val rows = ReportExporter.tripsToRows(visible)
    val totals = ReportMath.totals(rows, settings.ratePerKm)
    val periodLabel = Formatters.monthTitle(from, locale)
    val amount = if (businessOnly) totals.businessAmount else totals.totalAmount

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.reports_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.ink)
        Text(stringResource(R.string.reports_subtitle), color = palette.muted)
        SoftCard(hero = true) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthOffset -= 1 }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = null, tint = palette.ink)
                }
                TabularText(periodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { monthOffset += 1 }) {
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = palette.ink)
                }
            }
            Spacer(Modifier.height(8.dp))
            ScrollableChipRow {
                JurnalFilterChip(selected = businessOnly, label = stringResource(R.string.business_only), onClick = { businessOnly = true })
                JurnalFilterChip(selected = !businessOnly, label = stringResource(R.string.filter_all), onClick = { businessOnly = false })
            }
        }
        HeroSummaryCard {
            Text(stringResource(R.string.this_month_caps), style = MaterialTheme.typography.labelSmall, color = palette.micro, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            AnimatedTabularValue(
                target = amount.toFloat(),
                formatter = { Formatters.moneyValueUi(it, settings.currency) },
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.business), color = palette.muted, style = MaterialTheme.typography.labelMedium)
                    AnimatedTabularValue(
                        target = (totals.businessMeters / 1000.0).toFloat(),
                        formatter = { "${Formatters.kmValueUi(it)} km" },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.private_trip), color = palette.muted, style = MaterialTheme.typography.labelMedium)
                    AnimatedTabularValue(
                        target = (totals.privateMeters / 1000.0).toFloat(),
                        formatter = { "${Formatters.kmValueUi(it)} km" },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.stat_trips), color = palette.muted, style = MaterialTheme.typography.labelMedium)
                    AnimatedTabularValue(
                        target = visible.size.toFloat(),
                        formatter = { it.toInt().toString() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.rate_line, "%.2f".format(settings.ratePerKm).replace('.', ','), settings.currency),
                color = palette.muted,
            )
        }
        SoftCard {
            SectionLabel(stringResource(R.string.company_profile))
            Spacer(Modifier.height(8.dp))
            if (settings.companyName.isNotBlank()) Text(settings.companyName, fontWeight = FontWeight.SemiBold)
            if (settings.cvr.isNotBlank()) TabularText("CVR ${settings.cvr}", color = palette.muted)
            if (settings.driverName.isNotBlank()) Text(stringResource(R.string.driver_line, settings.driverName))
            if (settings.plateNumber.isNotBlank()) Text(settings.plateNumber)
            Text(stringResource(R.string.trips_count, visible.size), color = palette.muted)
        }
        SoftCard {
            SectionLabel(stringResource(R.string.export_language))
            Spacer(Modifier.height(8.dp))
            ScrollableChipRow {
                JurnalFilterChip(selected = exportLanguage == "da", label = stringResource(R.string.export_language_da), onClick = { onUpdate { it.copy(exportLanguage = "da") } })
                JurnalFilterChip(selected = exportLanguage == "ro", label = "Română", onClick = { onUpdate { it.copy(exportLanguage = "ro") } })
            }
        }
        PrimaryButton(
            text = stringResource(R.string.export_pdf_cta),
            icon = Icons.Outlined.PictureAsPdf,
            onClick = {
                val file = ReportExporter.writePdf(
                    context = context,
                    trips = periodTrips,
                    profile = settings.companyProfile(),
                    periodLabel = ReportExporter.exportPeriodLabel(from, exportLanguage),
                    businessOnly = businessOnly,
                    language = exportLanguage,
                )
                ReportExporter.share(context, file, "application/pdf")
            },
        )
        SecondaryButton(
            text = stringResource(R.string.export_csv_cta),
            icon = Icons.Outlined.TableChart,
            onClick = {
                val file = ReportExporter.writeCsv(
                    context = context,
                    trips = periodTrips,
                    profile = settings.companyProfile(),
                    periodLabel = ReportExporter.exportPeriodLabel(from, exportLanguage),
                    businessOnly = businessOnly,
                    language = exportLanguage,
                )
                ReportExporter.share(context, file, "text/csv")
            },
        )
        Spacer(Modifier.height(108.dp))
    }
}
