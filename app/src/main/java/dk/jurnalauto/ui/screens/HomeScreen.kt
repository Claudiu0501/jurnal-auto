package dk.jurnalauto.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import dk.jurnalauto.ui.components.AnimatedTabularValue
import dk.jurnalauto.ui.components.CategoryBadge
import dk.jurnalauto.ui.components.HairlineDivider
import dk.jurnalauto.ui.components.HeroSummaryCard
import dk.jurnalauto.ui.components.IconBadge
import dk.jurnalauto.ui.components.JurnalFilterChip
import dk.jurnalauto.ui.components.MapPoint
import dk.jurnalauto.ui.components.MiniRoutePreview
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.PulsingRadar
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SecondaryButton
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.StatusPill
import dk.jurnalauto.ui.components.TabularText
import dk.jurnalauto.ui.components.hapticClick
import dk.jurnalauto.ui.components.pressScale
import dk.jurnalauto.ui.components.rememberPressInteraction
import dk.jurnalauto.ui.theme.LocalJurnalPalette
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
    val palette = LocalJurnalPalette.current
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
    val monthCaption = Formatters.monthTitle(now, locale)
    val sensorLabel = settings.ibeaconLabel.ifBlank { settings.ibeaconMac }
    val trackingSubtitle = when {
        settings.ibeaconEnabled && sensorLabel.isNotBlank() -> stringResource(R.string.sensor_active, sensorLabel)
        else -> stringResource(R.string.auto_start_hint)
    }
    val statusLabel = when {
        tracking.recording -> stringResource(R.string.status_recording)
        settings.autoTrackingEnabled -> stringResource(R.string.status_active)
        else -> stringResource(R.string.status_off)
    }
    val statusColor = when {
        tracking.recording || settings.autoTrackingEnabled -> palette.emerald
        else -> palette.muted
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            val interaction = rememberPressInteraction()
            FloatingActionButton(
                onClick = hapticClick(onClick = onAddManual),
                interactionSource = interaction,
                modifier = Modifier.pressScale(interaction),
                shape = RoundedCornerShape(16.dp),
                containerColor = palette.emerald,
                contentColor = palette.onEmerald,
            ) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.add_trip))
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.app_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        TabularText(
                            text = monthCaption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                        )
                    }
                    StatusPill(
                        text = statusLabel,
                        color = statusColor,
                        pulsing = tracking.recording || settings.autoTrackingEnabled,
                        onClick = { onToggleAuto(!settings.autoTrackingEnabled) },
                    )
                }
            }
            item {
                AnimatedVisibility(
                    visible = !updateVersionLabel.isNullOrBlank() && !updateDownloadUrl.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    SoftCard(modifier = Modifier.animateContentSize(spring())) {
                        Text(
                            stringResource(R.string.update_available, updateVersionLabel.orEmpty()),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            PrimaryButton(
                                text = stringResource(R.string.update_download),
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateDownloadUrl)))
                                },
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onDismissUpdate) {
                                Text(stringResource(R.string.update_dismiss))
                            }
                        }
                    }
                }
            }
            item {
                HeroSummaryCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.this_month_caps),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            fontWeight = FontWeight.SemiBold,
                        )
                        IconBadge(Icons.Outlined.DirectionsCar, size = 32.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    AnimatedTabularValue(
                        target = totals.businessAmount.toFloat(),
                        formatter = { Formatters.moneyValueUi(it, settings.currency) },
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.ink,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(palette.emerald))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.business), style = MaterialTheme.typography.labelMedium, color = palette.muted, maxLines = 1)
                            }
                            Spacer(Modifier.height(4.dp))
                            AnimatedTabularValue(
                                target = (totals.businessMeters / 1000.0).toFloat(),
                                formatter = { "${Formatters.kmValueUi(it)} km" },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Box(Modifier.width(1.dp).height(36.dp).background(palette.hairlineStrong))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(palette.slate))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.private_trip), style = MaterialTheme.typography.labelMedium, color = palette.muted, maxLines = 1)
                            }
                            Spacer(Modifier.height(4.dp))
                            AnimatedTabularValue(
                                target = (totals.privateMeters / 1000.0).toFloat(),
                                formatter = { "${Formatters.kmValueUi(it)} km" },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Box(Modifier.width(1.dp).height(36.dp).background(palette.hairlineStrong))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(stringResource(R.string.stat_trips), style = MaterialTheme.typography.labelMedium, color = palette.muted)
                            Spacer(Modifier.height(4.dp))
                            AnimatedTabularValue(
                                target = monthTrips.size.toFloat(),
                                formatter = { it.toInt().toString() },
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
            item {
                SoftCard(
                    modifier = Modifier.animateContentSize(spring()),
                    hero = true,
                ) {
                    AnimatedContent(
                        targetState = tracking.recording,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "trackingCard",
                    ) { recording ->
                        if (recording) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PulsingRadar(active = true, color = palette.emerald)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.live_trip), fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(stringResource(R.string.duration), color = palette.muted, style = MaterialTheme.typography.labelMedium)
                                        TabularText(Formatters.duration(tracking.elapsedMs), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(stringResource(R.string.distance), color = palette.muted, style = MaterialTheme.typography.labelMedium)
                                        TabularText("${Formatters.kmUi(tracking.distanceMeters)} km", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                PrimaryButton(
                                    text = stringResource(R.string.stop_trip),
                                    onClick = onStopManual,
                                    icon = Icons.Outlined.Stop,
                                    danger = true,
                                )
                            }
                        } else {
                            Column {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(stringResource(R.string.auto_tracking), fontWeight = FontWeight.SemiBold)
                                        Spacer(Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (settings.ibeaconEnabled && sensorLabel.isNotBlank()) {
                                                PulsingRadar(active = settings.autoTrackingEnabled, color = palette.emerald, dotSize = 7.dp)
                                                Spacer(Modifier.width(6.dp))
                                            }
                                            Text(
                                                trackingSubtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.muted,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = settings.autoTrackingEnabled,
                                        onCheckedChange = onToggleAuto,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = palette.onEmerald,
                                            checkedTrackColor = palette.emerald,
                                            uncheckedThumbColor = palette.muted,
                                            uncheckedTrackColor = palette.surfaceElevated,
                                        ),
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                HairlineDivider()
                                Spacer(Modifier.height(12.dp))
                                PrimaryButton(
                                    text = stringResource(R.string.start_trip_manual),
                                    onClick = onStartManual,
                                    icon = Icons.Outlined.PlayArrow,
                                )
                            }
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
                            color = palette.amber,
                        )
                        Text(
                            stringResource(R.string.unclassified_hint),
                            color = palette.muted,
                        )
                    }
                }
            }
            item {
                ScrollableChipRow {
                    JurnalFilterChip(selected = filter == TripFilter.ALL, label = stringResource(R.string.filter_all), onClick = { filter = TripFilter.ALL })
                    JurnalFilterChip(selected = filter == TripFilter.UNCLASSIFIED, label = stringResource(R.string.unclassified), onClick = { filter = TripFilter.UNCLASSIFIED })
                    JurnalFilterChip(selected = filter == TripFilter.BUSINESS, label = stringResource(R.string.business), onClick = { filter = TripFilter.BUSINESS })
                    JurnalFilterChip(selected = filter == TripFilter.PRIVATE, label = stringResource(R.string.private_trip), onClick = { filter = TripFilter.PRIVATE })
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
                            TabularText(
                                "${Formatters.kmUi(day.totalMeters)} km",
                                color = palette.muted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    items(day.items, key = { it.id }) { trip ->
                        TripCard(
                            modifier = Modifier.animateItem(),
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
                    SoftCard(hero = true) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            IconBadge(Icons.Outlined.DirectionsCar, size = 56.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(stringResource(R.string.empty_trips_title), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.empty_trips_subtitle),
                                color = palette.muted,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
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
    modifier: Modifier = Modifier,
) {
    val locale = Formatters.locale(localeLanguage)
    val palette = LocalJurnalPalette.current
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
    val interaction = rememberPressInteraction()
    val open = hapticClick(onClick = onOpen)
    SoftCard(
        modifier = modifier
            .pressScale(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = open),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                TabularText(Formatters.time(trip.startedAtMs, locale), style = MaterialTheme.typography.labelLarge, color = palette.muted)
                Spacer(Modifier.height(10.dp))
                RouteStops(
                    start = trip.startPlaceName ?: trip.startAddress,
                    end = trip.endPlaceName ?: trip.endAddress,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                TabularText("${Formatters.kmUi(trip.distanceMeters)} km", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                TabularText(Formatters.moneyUi(amount, settings.currency), color = palette.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(10.dp))
        MiniRoutePreview(
            points = previewPoints,
            placeholder = stringResource(R.string.route_preview_missing),
        )
        if (trip.purpose.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(trip.purpose, color = palette.emerald, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(10.dp))
        ScrollableChipRow {
            CategoryBadge(
                classification = TripClassification.BUSINESS,
                label = stringResource(R.string.business),
                selected = trip.classification == TripClassification.BUSINESS,
                onClick = { onClassify(trip.id, TripClassification.BUSINESS) },
            )
            CategoryBadge(
                classification = TripClassification.PRIVATE,
                label = stringResource(R.string.private_trip),
                selected = trip.classification == TripClassification.PRIVATE,
                onClick = { onClassify(trip.id, TripClassification.PRIVATE) },
            )
            CategoryBadge(
                classification = TripClassification.UNCLASSIFIED,
                label = stringResource(R.string.unclassified_badge),
                selected = trip.classification == TripClassification.UNCLASSIFIED,
                onClick = { onClassify(trip.id, TripClassification.UNCLASSIFIED) },
            )
        }
        if (trip.classification == TripClassification.UNCLASSIFIED) {
            Spacer(Modifier.height(8.dp))
            SecondaryButton(text = stringResource(R.string.save_as_client), onClick = onSaveAsClient)
        }
    }
}

@Composable
private fun RouteStops(start: String, end: String) {
    val palette = LocalJurnalPalette.current
    Row {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 5.dp, end = 10.dp)) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(palette.emerald))
            Box(Modifier.width(1.dp).height(18.dp).background(palette.hairlineStrong))
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(palette.sky))
        }
        Column {
            Text(start, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Spacer(Modifier.height(8.dp))
            Text(end, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
    }
}
