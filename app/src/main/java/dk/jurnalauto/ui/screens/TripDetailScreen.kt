package dk.jurnalauto.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.RoutePointEntity
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.domain.ReportMath
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.ui.Formatters
import dk.jurnalauto.ui.components.CategoryBadge
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.RouteMap
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SecondaryButton
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.SummaryRow
import dk.jurnalauto.ui.components.TabularText
import dk.jurnalauto.ui.theme.LocalJurnalPalette
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    tripFlow: Flow<TripEntity?>,
    routeFlow: Flow<List<RoutePointEntity>>,
    settings: AppSettings,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: (TripEntity) -> Unit,
    onClassify: (Long, TripClassification) -> Unit,
    onSaveAsClient: (TripEntity, String, Boolean) -> Unit,
) {
    val trip by tripFlow.collectAsState(initial = null)
    val route by routeFlow.collectAsState(initial = emptyList())
    var showSaveClient by remember { mutableStateOf(false) }
    val current = trip
    val palette = LocalJurnalPalette.current
    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.trip_details)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.ink,
                    navigationIconContentColor = palette.ink,
                ),
            )
        },
    ) { padding ->
        if (current == null) {
            Text(stringResource(R.string.trip_missing), modifier = Modifier.padding(padding).padding(20.dp))
            return@Scaffold
        }
        val locale = Formatters.locale(settings.language)
        val amount = ReportMath.amountFor(current.distanceMeters, settings.ratePerKm)
        val points = if (route.isNotEmpty()) {
            route.map { dk.jurnalauto.ui.components.MapPoint(it.latitude, it.longitude) }
        } else {
            listOf(
                dk.jurnalauto.ui.components.MapPoint(current.startLatitude, current.startLongitude),
                dk.jurnalauto.ui.components.MapPoint(current.endLatitude, current.endLongitude),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            RouteMap(points)
            SoftCard(hero = true) {
                TabularText(Formatters.dateTime(current.startedAtMs, locale), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                SummaryRow(
                    stringResource(R.string.distance),
                    "${Formatters.kmUi(current.distanceMeters)} km",
                    stringResource(R.string.duration),
                    Formatters.duration((current.endedAtMs - current.startedAtMs).coerceAtLeast(0)),
                    settings.currency,
                    Formatters.moneyUi(amount, settings.currency),
                )
            }
            SoftCard {
                Text(stringResource(R.string.start_point), color = palette.muted)
                Text(current.startPlaceName ?: current.startAddress, fontWeight = FontWeight.Medium)
                TabularText(Formatters.time(current.startedAtMs, locale), color = palette.muted)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.end_point), color = palette.muted)
                Text(current.endPlaceName ?: current.endAddress, fontWeight = FontWeight.Medium)
                TabularText(Formatters.time(current.endedAtMs, locale), color = palette.muted)
                if (current.purpose.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.purpose), color = palette.muted)
                    Text(current.purpose, fontWeight = FontWeight.Medium)
                }
                if (current.notes.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.notes), color = palette.muted)
                    Text(current.notes)
                }
            }
            SoftCard {
                Text(stringResource(R.string.classification), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                ScrollableChipRow {
                    CategoryBadge(
                        classification = TripClassification.BUSINESS,
                        label = stringResource(R.string.business),
                        selected = current.classification == TripClassification.BUSINESS,
                        onClick = { onClassify(current.id, TripClassification.BUSINESS) },
                    )
                    CategoryBadge(
                        classification = TripClassification.PRIVATE,
                        label = stringResource(R.string.private_trip),
                        selected = current.classification == TripClassification.PRIVATE,
                        onClick = { onClassify(current.id, TripClassification.PRIVATE) },
                    )
                    CategoryBadge(
                        classification = TripClassification.UNCLASSIFIED,
                        label = stringResource(R.string.unclassified_badge),
                        selected = current.classification == TripClassification.UNCLASSIFIED,
                        onClick = { onClassify(current.id, TripClassification.UNCLASSIFIED) },
                    )
                }
            }
            PrimaryButton(text = stringResource(R.string.save_as_client), onClick = { showSaveClient = true })
            SecondaryButton(text = stringResource(R.string.edit_trip), onClick = { onEdit(current.id) })
            SecondaryButton(
                text = stringResource(R.string.delete_trip),
                onClick = {
                    onDelete(current)
                    onBack()
                },
            )
        }
        if (showSaveClient) {
            SaveClientDialog(
                trip = current,
                onDismiss = { showSaveClient = false },
                onSave = { name, useEnd ->
                    onSaveAsClient(current, name, useEnd)
                    showSaveClient = false
                },
            )
        }
    }
}
