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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.ui.components.JurnalFilterChip
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.theme.LocalJurnalPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripEditScreen(
    existing: TripEntity?,
    defaultVehicle: String,
    onBack: () -> Unit,
    onSave: (TripEntity) -> Unit,
) {
    val now = System.currentTimeMillis()
    val palette = LocalJurnalPalette.current
    var startAddress by remember { mutableStateOf(existing?.startAddress ?: "") }
    var endAddress by remember { mutableStateOf(existing?.endAddress ?: "") }
    var distanceKm by remember { mutableStateOf(existing?.let { "%.1f".format(it.distanceMeters / 1000.0) } ?: "") }
    var purpose by remember { mutableStateOf(existing?.purpose ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var vehicle by remember { mutableStateOf(existing?.vehicle ?: defaultVehicle) }
    var classification by remember { mutableStateOf(existing?.classification ?: TripClassification.UNCLASSIFIED) }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (existing == null) R.string.add_trip else R.string.edit_trip)) },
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
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SoftCard {
                OutlinedTextField(startAddress, { startAddress = it }, label = { Text(stringResource(R.string.start_address)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(endAddress, { endAddress = it }, label = { Text(stringResource(R.string.end_address)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(distanceKm, { distanceKm = it }, label = { Text(stringResource(R.string.distance_km)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(purpose, { purpose = it }, label = { Text(stringResource(R.string.purpose)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(vehicle, { vehicle = it }, label = { Text(stringResource(R.string.vehicle)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.notes)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                ScrollableChipRow {
                    JurnalFilterChip(selected = classification == TripClassification.BUSINESS, label = stringResource(R.string.business), onClick = { classification = TripClassification.BUSINESS })
                    JurnalFilterChip(selected = classification == TripClassification.PRIVATE, label = stringResource(R.string.private_trip), onClick = { classification = TripClassification.PRIVATE })
                    JurnalFilterChip(selected = classification == TripClassification.UNCLASSIFIED, label = stringResource(R.string.unclassified), onClick = { classification = TripClassification.UNCLASSIFIED })
                }
            }
            PrimaryButton(
                text = stringResource(R.string.save),
                onClick = {
                    val km = distanceKm.replace(',', '.').toDoubleOrNull() ?: 0.0
                    val trip = (existing ?: TripEntity(
                        startedAtMs = now,
                        endedAtMs = now,
                        startLatitude = 0.0,
                        startLongitude = 0.0,
                        endLatitude = 0.0,
                        endLongitude = 0.0,
                        startAddress = startAddress,
                        endAddress = endAddress,
                        startPlaceName = null,
                        endPlaceName = null,
                        distanceMeters = km * 1000.0,
                        classification = classification,
                        purpose = purpose,
                        vehicle = vehicle,
                        notes = notes,
                        isManual = true,
                    )).copy(
                        startAddress = startAddress,
                        endAddress = endAddress,
                        distanceMeters = km * 1000.0,
                        classification = classification,
                        purpose = purpose,
                        vehicle = vehicle,
                        notes = notes,
                    )
                    onSave(trip)
                    onBack()
                },
            )
        }
    }
}
