package dk.jurnalauto.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.domain.DayGrouping
import dk.jurnalauto.domain.ReportMath
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.export.ReportExporter
import dk.jurnalauto.ui.Formatters
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.SummaryRow
import java.util.Calendar

@Composable
fun ReportsScreen(
    settings: AppSettings,
    trips: List<TripEntity>,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    val context = LocalContext.current
    val locale = Formatters.locale(settings.language)
    val exportLanguage = settings.exportLanguage.ifBlank { "da" }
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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.reports_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.reports_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        SoftCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { monthOffset -= 1 }) { Text("‹") }
                Text(periodLabel, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                OutlinedButton(onClick = { monthOffset += 1 }) { Text("›") }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = businessOnly, onClick = { businessOnly = true }, label = { Text(stringResource(R.string.business_only)) })
                FilterChip(selected = !businessOnly, onClick = { businessOnly = false }, label = { Text(stringResource(R.string.filter_all)) })
            }
            Spacer(Modifier.height(16.dp))
            SummaryRow(
                stringResource(R.string.business),
                "${Formatters.km(totals.businessMeters)} km",
                stringResource(R.string.private_trip),
                "${Formatters.km(totals.privateMeters)} km",
                settings.currency,
                Formatters.money(if (businessOnly) totals.businessAmount else totals.totalAmount, settings.currency),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.rate_line, "%.2f".format(settings.ratePerKm), settings.currency),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SoftCard {
            Text(stringResource(R.string.company_profile), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (settings.companyName.isNotBlank()) Text(settings.companyName)
            if (settings.cvr.isNotBlank()) Text("CVR ${settings.cvr}")
            if (settings.driverName.isNotBlank()) Text(stringResource(R.string.driver_line, settings.driverName))
            if (settings.plateNumber.isNotBlank()) Text(settings.plateNumber)
            Text(stringResource(R.string.trips_count, visible.size), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SoftCard {
            Text(stringResource(R.string.export_language), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = exportLanguage == "da", onClick = { onUpdate { it.copy(exportLanguage = "da") } }, label = { Text(stringResource(R.string.export_language_da)) })
                FilterChip(selected = exportLanguage == "ro", onClick = { onUpdate { it.copy(exportLanguage = "ro") } }, label = { Text("Română") })
                FilterChip(selected = exportLanguage == "en", onClick = { onUpdate { it.copy(exportLanguage = "en") } }, label = { Text("English") })
            }
        }
        Button(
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
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.export_pdf)) }
        OutlinedButton(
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
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.export_csv)) }
        Spacer(Modifier.height(24.dp))
    }
}
