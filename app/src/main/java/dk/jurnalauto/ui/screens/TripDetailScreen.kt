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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import dk.jurnalauto.ui.components.RouteMap
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.SummaryRow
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.trip_details)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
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
            SoftCard {
                Text(Formatters.dateTime(current.startedAtMs, locale), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                SummaryRow(
                    stringResource(R.string.distance),
                    "${Formatters.km(current.distanceMeters)} km",
                    stringResource(R.string.duration),
                    Formatters.duration((current.endedAtMs - current.startedAtMs).coerceAtLeast(0)),
                    settings.currency,
                    Formatters.money(amount, settings.currency),
                )
            }
            SoftCard {
                Text(stringResource(R.string.start_point), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(current.startPlaceName ?: current.startAddress, fontWeight = FontWeight.Medium)
                Text(Formatters.time(current.startedAtMs, locale), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.end_point), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(current.endPlaceName ?: current.endAddress, fontWeight = FontWeight.Medium)
                Text(Formatters.time(current.endedAtMs, locale), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (current.purpose.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.purpose), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(current.purpose, fontWeight = FontWeight.Medium)
                }
                if (current.notes.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.notes), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(current.notes)
                }
            }
            SoftCard {
                Text(stringResource(R.string.classification), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { onClassify(current.id, TripClassification.BUSINESS) }) {
                        Text(stringResource(R.string.business))
                    }
                    OutlinedButton(onClick = { onClassify(current.id, TripClassification.PRIVATE) }) {
                        Text(stringResource(R.string.private_trip))
                    }
                }
            }
            Button(onClick = { showSaveClient = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save_as_client))
            }
            OutlinedButton(onClick = { onEdit(current.id) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.edit_trip))
            }
            OutlinedButton(
                onClick = {
                    onDelete(current)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.delete_trip)) }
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
