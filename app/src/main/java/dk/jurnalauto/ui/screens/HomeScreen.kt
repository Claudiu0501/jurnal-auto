package dk.jurnalauto.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.content.Intent
import android.net.Uri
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
import dk.jurnalauto.domain.DayGrouping
import dk.jurnalauto.domain.ReportMath
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.tracking.TrackingUiState
import dk.jurnalauto.ui.Formatters
import dk.jurnalauto.ui.components.ChipLabel
import dk.jurnalauto.ui.components.MapPoint
import dk.jurnalauto.ui.components.MiniRoutePreview
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.StatusPill
import dk.jurnalauto.ui.components.SummaryRow
import java.util.Calendar

enum class TripFilter { ALL, UNCLASSIFIED, BUSINESS, PRIVATE }

@Composable
fun HomeScreen(
    settings: AppSettings,
    trips: List<TripEntity>,
    routePreviews: Map<Long, List<MapPoint>>,
    tracking: TrackingUiState,
    unclassifiedCount: Int,
    onToggleAuto: (Boolean) -> Unit,
    onStartManual: () -> Unit,
    onStopManual: () -> Unit,
    onOpenTrip: (Long) -> Unit,
    onClassify: (Long, TripClassification) -> Unit,
    onSaveAsClient: (TripEntity) -> Unit,
    onAddManual: () -> Unit,
    updateVersionLabel: String? = null,
    updateDownloadUrl: String? = null,
    onDismissUpdate: () -> Unit = {},
) {
    val context = LocalContext.current
    val locale = Formatters.locale(settings.language)
    var filter by remember { mutableStateOf(TripFilter.ALL) }
    val now = System.currentTimeMillis()
    val monthStart = DayGrouping.monthStartMs(now)
    val monthTrips = trips.filter { it.startedAtMs >= monthStart }
    val monthRows = monthTrips.map {
        dk.jurnalauto.domain.ReportTripRow(
            startedAtMs = it.startedAtMs,
            startLabel = it.startAddress,
            endLabel = it.endAddress,
            classification = it.classification,
            purpose = it.purpose,
            notes = it.notes,
            distanceMeters = it.distanceMeters,
        )
    }
    val totals = ReportMath.totals(monthRows, settings.ratePerKm)
    val filtered = trips.filter {
        when (filter) {
            TripFilter.ALL -> true
            TripFilter.UNCLASSIFIED -> it.classification == TripClassification.UNCLASSIFIED
            TripFilter.BUSINESS -> it.classification == TripClassification.BUSINESS
            TripFilter.PRIVATE -> it.classification == TripClassification.PRIVATE
        }
    }
    val groupedMonths = filtered.groupBy { DayGrouping.monthStartMs(it.startedAtMs) }
        .toSortedMap(compareByDescending { it })

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = onAddManual) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.add_trip))
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!updateVersionLabel.isNullOrBlank() && !updateDownloadUrl.isNullOrBlank()) {
                item {
                    SoftCard {
                        Text(
                            stringResource(R.string.update_available, updateVersionLabel),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateDownloadUrl)))
                            }) { Text(stringResource(R.string.update_download)) }
                            TextButton(onClick = onDismissUpdate) {
                                Text(stringResource(R.string.update_dismiss))
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    text = stringResource(R.string.hello_driver, settings.driverName.ifBlank { "Andreea" }),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.home_subtitle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                SoftCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.auto_tracking), fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            val (label, color) = when {
                                tracking.recording -> stringResource(R.string.status_recording) to MaterialTheme.colorScheme.secondary
                                tracking.autoTrackingOn -> stringResource(R.string.status_active) to MaterialTheme.colorScheme.primary
                                else -> stringResource(R.string.status_paused) to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            StatusPill(label, color)
                        }
                        Switch(checked = settings.autoTrackingEnabled, onCheckedChange = onToggleAuto)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.auto_tracking_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SoftCard {
                    if (tracking.recording) {
                        Text(stringResource(R.string.live_trip), fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(12.dp))
                        SummaryRow(
                            stringResource(R.string.distance),
                            "${Formatters.km(tracking.distanceMeters)} km",
                            stringResource(R.string.duration),
                            Formatters.duration(tracking.elapsedMs),
                            stringResource(R.string.speed),
                            "${tracking.speedKmh.toInt()} km/h",
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onStopManual, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.stop_trip))
                        }
                    } else {
                        Text(stringResource(R.string.ready_to_drive), fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.manual_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onStartManual, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.start_trip))
                        }
                    }
                }
            }
            if (unclassifiedCount > 0) {
                item {
                    SoftCard {
                        Text(
                            stringResource(R.string.unclassified_banner, unclassifiedCount),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            stringResource(R.string.unclassified_hint),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                SoftCard {
                    Text(stringResource(R.string.this_month), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    SummaryRow(
                        stringResource(R.string.business),
                        "${Formatters.km(totals.businessMeters)} km",
                        stringResource(R.string.private_trip),
                        "${Formatters.km(totals.privateMeters)} km",
                        settings.currency,
                        Formatters.money(totals.businessAmount, settings.currency),
                    )
                }
            }
            item {
                ScrollableChipRow {
                    FilterChip(selected = filter == TripFilter.ALL, onClick = { filter = TripFilter.ALL }, label = { ChipLabel(stringResource(R.string.filter_all)) })
                    FilterChip(selected = filter == TripFilter.UNCLASSIFIED, onClick = { filter = TripFilter.UNCLASSIFIED }, label = { ChipLabel(stringResource(R.string.unclassified)) })
                    FilterChip(selected = filter == TripFilter.BUSINESS, onClick = { filter = TripFilter.BUSINESS }, label = { ChipLabel(stringResource(R.string.business)) })
                    FilterChip(selected = filter == TripFilter.PRIVATE, onClick = { filter = TripFilter.PRIVATE }, label = { ChipLabel(stringResource(R.string.private_trip)) })
                }
            }
            groupedMonths.forEach { (monthStartMs, monthItems) ->
                item {
                    Text(
                        Formatters.monthTitle(monthStartMs, locale),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                val days = DayGrouping.groupByDay(monthItems, { it.startedAtMs }, { it.distanceMeters })
                days.forEach { day ->
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                Formatters.dayTitle(context, day.dayStartMs, locale),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${Formatters.km(day.totalMeters)} km",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(day.items, key = { it.id }) { trip ->
                        TripCard(
                            trip = trip,
                            routePoints = routePreviews[trip.id].orEmpty(),
                            settings = settings,
                            localeLanguage = settings.language,
                            onOpen = { onOpenTrip(trip.id) },
                            onClassify = onClassify,
                            onSaveAsClient = { onSaveAsClient(trip) },
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.no_trips),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
fun TripCard(
    trip: TripEntity,
    routePoints: List<MapPoint>,
    settings: AppSettings,
    localeLanguage: String,
    onOpen: () -> Unit,
    onClassify: (Long, TripClassification) -> Unit,
    onSaveAsClient: () -> Unit,
) {
    val locale = Formatters.locale(localeLanguage)
    val amount = ReportMath.amountFor(trip.distanceMeters, settings.ratePerKm)
    val previewPoints = routePoints.ifEmpty {
        if (trip.startLatitude != 0.0 || trip.startLongitude != 0.0 || trip.endLatitude != 0.0 || trip.endLongitude != 0.0) {
            listOf(
                MapPoint(trip.startLatitude, trip.startLongitude),
                MapPoint(trip.endLatitude, trip.endLongitude),
            )
        } else {
            emptyList()
        }
    }
    SoftCard(modifier = Modifier.clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Formatters.time(trip.startedAtMs, locale), fontWeight = FontWeight.SemiBold)
            Text("${Formatters.km(trip.distanceMeters)} km", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        MiniRoutePreview(
            points = previewPoints,
            placeholder = stringResource(R.string.route_preview_missing),
        )
        Spacer(Modifier.height(8.dp))
        Text("${trip.startPlaceName ?: trip.startAddress}  →  ${trip.endPlaceName ?: trip.endAddress}")
        if (trip.purpose.isNotBlank()) {
            Text(trip.purpose, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalButton(onClick = { onClassify(trip.id, TripClassification.BUSINESS) }) {
                Text(stringResource(R.string.business))
            }
            OutlinedButton(onClick = { onClassify(trip.id, TripClassification.PRIVATE) }) {
                Text(stringResource(R.string.private_trip))
            }
            Spacer(Modifier.weight(1f))
            Text(Formatters.money(amount, settings.currency), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trip.classification == TripClassification.UNCLASSIFIED) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onSaveAsClient, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save_as_client))
            }
        }
    }
}
