package dk.jurnalauto.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.domain.DayGrouping
import dk.jurnalauto.domain.ReportMath
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.tracking.TrackingUiState
import dk.jurnalauto.ui.Formatters
import dk.jurnalauto.ui.components.AnimatedTabularValue
import dk.jurnalauto.ui.components.ClassificationSplitBar
import dk.jurnalauto.ui.components.EmptyRouteIllustration
import dk.jurnalauto.ui.components.GradientCta
import dk.jurnalauto.ui.components.HeroCardShape
import dk.jurnalauto.ui.components.HeroRouteBackdrop
import dk.jurnalauto.ui.components.JurnalAutoLogoMark
import dk.jurnalauto.ui.components.JurnalFilterChip
import dk.jurnalauto.ui.components.ListCardShape
import dk.jurnalauto.ui.components.MapPoint
import dk.jurnalauto.ui.components.MiniRoutePreview
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.PulsingRadar
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SecondaryButton
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.TabularText
import dk.jurnalauto.ui.components.hapticClick
import dk.jurnalauto.ui.components.pressScale
import dk.jurnalauto.ui.components.rememberPressInteraction
import dk.jurnalauto.ui.theme.LocalJurnalPalette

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
    var selectedDayStartMs by remember { mutableStateOf<Long?>(null) }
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
    val categoryFiltered = trips.filter {
        when (filter) {
            TripFilter.ALL -> true
            TripFilter.UNCLASSIFIED -> it.classification == TripClassification.UNCLASSIFIED
            TripFilter.BUSINESS -> it.classification == TripClassification.BUSINESS
            TripFilter.PRIVATE -> it.classification == TripClassification.PRIVATE
        }
    }
    val filtered = selectedDayStartMs?.let { day ->
        categoryFiltered.filter { DayGrouping.dayStartMs(it.startedAtMs) == day }
    } ?: categoryFiltered
    val groupedMonths = filtered.groupBy { DayGrouping.monthStartMs(it.startedAtMs) }
        .toSortedMap(compareByDescending { it })
    val monthCaption = Formatters.monthTitle(now, locale).uppercase(locale)
    val sensorShort = settings.ibeaconLabel.ifBlank { settings.ibeaconMac }
        .substringBefore(' ')
        .ifBlank { "Saphe" }
    val autoLabel = when {
        !settings.autoTrackingEnabled -> stringResource(R.string.status_off)
        settings.ibeaconEnabled && (settings.ibeaconLabel.isNotBlank() || settings.ibeaconMac.isNotBlank()) ->
            stringResource(R.string.auto_pill_sensor, if (sensorShort.contains("Saphe", ignoreCase = true)) "Saphe" else sensorShort)
        else -> stringResource(R.string.auto_pill)
    }
    val weekDays = remember(now / 60_000L) { DayGrouping.lastSevenDayStarts(now) }
    val dayMeters = weekDays.associateWith { day ->
        categoryFiltered.filter { DayGrouping.dayStartMs(it.startedAtMs) == day }.sumOf { it.distanceMeters }
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            val interaction = rememberPressInteraction()
            FloatingActionButton(
                onClick = hapticClick(onClick = onAddManual),
                interactionSource = interaction,
                modifier = Modifier.pressScale(interaction).padding(bottom = 8.dp),
                shape = RoundedCornerShape(16.dp),
                containerColor = palette.cobalt,
                contentColor = palette.onCobalt,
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        JurnalAutoLogoMark(28.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.app_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.ink,
                        )
                    }
                    AutoTrackingPill(
                        label = autoLabel,
                        active = settings.autoTrackingEnabled || tracking.recording,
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
                            color = palette.ink,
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
                                Text(stringResource(R.string.update_dismiss), color = palette.cobalt)
                            }
                        }
                    }
                }
            }
            item {
                HeroStage(
                    recording = tracking.recording,
                    monthCaption = monthCaption,
                    amount = totals.businessAmount.toFloat(),
                    currency = settings.currency,
                    businessKm = (totals.businessMeters / 1000.0).toFloat(),
                    privateKm = (totals.privateMeters / 1000.0).toFloat(),
                    tripCount = monthTrips.size,
                    elapsedMs = tracking.elapsedMs,
                    distanceMeters = tracking.distanceMeters,
                    onStart = onStartManual,
                    onStop = onStopManual,
                )
            }
            if (unclassifiedCount > 0) {
                item {
                    Text(
                        stringResource(R.string.unclassified_banner, unclassifiedCount),
                        color = palette.amber,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            item {
                DayStrip(
                    days = weekDays,
                    dayMeters = dayMeters,
                    selectedDayStartMs = selectedDayStartMs,
                    language = settings.language,
                    nowMs = now,
                    onSelectMonth = { selectedDayStartMs = null },
                    onSelectDay = { selectedDayStartMs = it },
                )
            }
            item {
                ScrollableChipRow {
                    JurnalFilterChip(selected = filter == TripFilter.ALL, label = stringResource(R.string.filter_all), onClick = { filter = TripFilter.ALL })
                    JurnalFilterChip(selected = filter == TripFilter.UNCLASSIFIED, label = stringResource(R.string.unclassified), onClick = { filter = TripFilter.UNCLASSIFIED })
                    JurnalFilterChip(selected = filter == TripFilter.BUSINESS, label = stringResource(R.string.business), onClick = { filter = TripFilter.BUSINESS })
                    JurnalFilterChip(selected = filter == TripFilter.PRIVATE, label = stringResource(R.string.private_trip), onClick = { filter = TripFilter.PRIVATE })
                }
            }
            item {
                AnimatedContent(
                    targetState = selectedDayStartMs to filter,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                    label = "dayTrips",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        groupedMonths.forEach { (monthStartMs, monthItems) ->
                            if (selectedDayStartMs == null) {
                                Text(
                                    Formatters.monthTitle(monthStartMs, locale),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.ink,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            val days = DayGrouping.groupByDay(monthItems, { it.startedAtMs }, { it.distanceMeters })
                            days.forEach { day ->
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        Formatters.dayTitle(context, day.dayStartMs, locale),
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.ink,
                                    )
                                    TabularText(
                                        "${Formatters.kmUi(day.totalMeters)} km",
                                        color = palette.muted,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                day.items.forEach { trip ->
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
                            Column(
                                Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                EmptyRouteIllustration()
                                Spacer(Modifier.height(16.dp))
                                Text(
                                    stringResource(R.string.empty_trips_title),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.ink,
                                )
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
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
}

@Composable
private fun DayStrip(
    days: List<Long>,
    dayMeters: Map<Long, Double>,
    selectedDayStartMs: Long?,
    language: String,
    nowMs: Long,
    onSelectMonth: () -> Unit,
    onSelectDay: (Long) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DayStripPill(
            title = stringResource(R.string.day_strip_month),
            subtitle = null,
            selected = selectedDayStartMs == null,
            onClick = onSelectMonth,
        )
        days.forEach { day ->
            DayStripPill(
                title = "${Formatters.dayStripWeekday(day, language, nowMs)} ${Formatters.dayStripNumber(day)}",
                subtitle = "${Formatters.kmUi(dayMeters[day] ?: 0.0)} km",
                selected = selectedDayStartMs == day,
                onClick = { onSelectDay(day) },
            )
        }
    }
}

@Composable
private fun DayStripPill(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val background by animateColorAsState(
        targetValue = if (selected) palette.chipSelected else palette.surface,
        animationSpec = tween(220),
        label = "dayBg",
    )
    val titleColor by animateColorAsState(
        targetValue = if (selected) palette.onChipSelected else palette.ink,
        animationSpec = tween(220),
        label = "dayTitle",
    )
    val subtitleColor by animateColorAsState(
        targetValue = if (selected) palette.onChipSelected.copy(alpha = 0.86f) else palette.muted,
        animationSpec = tween(220),
        label = "daySub",
    )
    val click = hapticClick(onClick = onClick)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .pressScale(interaction)
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .border(1.dp, if (selected) palette.chipSelected else palette.hairline, RoundedCornerShape(18.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = click)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = title,
            color = titleColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            TabularText(
                subtitle,
                color = subtitleColor,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun AutoTrackingPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val click = hapticClick(onClick = onClick)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressScale(interaction)
            .clip(RoundedCornerShape(50))
            .background(if (active) palette.emeraldTint else palette.mistTint)
            .clickable(interactionSource = interaction, indication = null, onClick = click)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        PulsingRadar(active = active, color = if (active) palette.emerald else palette.muted, dotSize = 7.dp)
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            color = if (active) palette.emerald else palette.muted,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
private fun HeroStage(
    recording: Boolean,
    monthCaption: String,
    amount: Float,
    currency: String,
    businessKm: Float,
    privateKm: Float,
    tripCount: Int,
    elapsedMs: Long,
    distanceMeters: Double,
    onStart: () -> Unit,
    onStop: () -> Unit,
) {
    val palette = LocalJurnalPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, HeroCardShape, ambientColor = palette.shadowAmbient, spotColor = palette.shadowSpot)
            .clip(HeroCardShape)
            .background(palette.surface)
            .border(1.dp, palette.hairline, HeroCardShape)
            .animateContentSize(spring()),
    ) {
        HeroRouteBackdrop(
            recording = recording,
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp),
        )
        Column(Modifier.padding(22.dp)) {
            AnimatedContent(
                targetState = recording,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "heroStage",
            ) { live ->
                if (live) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PulsingRadar(active = true, color = palette.emerald)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.live_badge),
                                color = palette.emerald,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                        TabularText(
                            Formatters.duration(elapsedMs),
                            style = MaterialTheme.typography.displayLarge,
                            color = palette.ink,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(8.dp))
                        TabularText(
                            "${Formatters.kmUi(distanceMeters)} km",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.muted,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(22.dp))
                        GradientCta(
                            text = stringResource(R.string.stop_trip),
                            onClick = onStop,
                            icon = Icons.Outlined.Stop,
                            danger = true,
                        )
                    }
                } else {
                    Column {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.cobaltSoft)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                monthCaption,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.cobalt,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        AnimatedTabularValue(
                            target = amount,
                            formatter = { Formatters.heroMoneyUi(it, currency) },
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp),
                            color = palette.ink,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatInline(palette.emerald, businessKm, stringResource(R.string.firma_short))
                            Text("  ·  ", color = palette.micro)
                            StatInline(palette.slate, privateKm, stringResource(R.string.privat_short))
                            Text("  ·  ", color = palette.micro)
                            TabularText(
                                tripCount.toString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.ink,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.stat_trips).lowercase(), color = palette.muted, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(22.dp))
                        GradientCta(
                            text = stringResource(R.string.start_trip_cta),
                            onClick = onStart,
                            icon = Icons.Outlined.PlayArrow,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatInline(dot: Color, km: Float, label: String) {
    val palette = LocalJurnalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(dot))
        Spacer(Modifier.width(6.dp))
        AnimatedTabularValue(
            target = km,
            formatter = { Formatters.kmValueUi(it) },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.ink,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(4.dp))
        Text("km $label", color = palette.muted, style = MaterialTheme.typography.bodyMedium)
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
    val destination = trip.endPlaceName ?: trip.endAddress
    val origin = trip.startPlaceName ?: trip.startAddress
    val durationMs = (trip.endedAtMs - trip.startedAtMs).coerceAtLeast(0)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction)
            .shadow(10.dp, ListCardShape, ambientColor = palette.shadowAmbient, spotColor = palette.shadowSpot)
            .clip(ListCardShape)
            .background(palette.surface)
            .border(1.dp, palette.hairline, ListCardShape)
            .clickable(interactionSource = interaction, indication = null, onClick = open),
    ) {
        MiniRoutePreview(
            points = previewPoints,
            placeholder = stringResource(R.string.route_preview_missing),
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .padding(10.dp),
            compact = true,
        )
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            Text(
                destination,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.ink,
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.from_origin, origin),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                maxLines = 1,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TabularText(
                    "${Formatters.kmUi(trip.distanceMeters)} km",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                )
                TabularText(
                    "${Formatters.duration(durationMs)} · ${Formatters.tripWindow(trip.startedAtMs, trip.endedAtMs, locale)}",
                    color = palette.muted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (trip.purpose.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(trip.purpose, color = palette.cobalt, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
            ClassificationSplitBar(
                classification = trip.classification,
                businessLabel = stringResource(R.string.classify_business),
                privateLabel = stringResource(R.string.classify_private),
                onClassify = { onClassify(trip.id, it) },
            )
            if (trip.classification == TripClassification.UNCLASSIFIED) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton(text = stringResource(R.string.save_as_client), onClick = onSaveAsClient)
            }
        }
    }
}
