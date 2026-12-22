package dk.jurnalauto.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.android.gms.location.LocationServices
import dk.jurnalauto.R
import dk.jurnalauto.data.db.PlaceEntity
import dk.jurnalauto.domain.PlaceKind
import dk.jurnalauto.ui.components.ChipLabel
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.tracking.PermissionHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceEditScreen(
    existing: PlaceEntity?,
    lastLat: Double?,
    lastLng: Double?,
    onBack: () -> Unit,
    onSave: (PlaceEntity) -> Unit,
    onDelete: ((PlaceEntity) -> Unit)? = null,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var lat by remember { mutableStateOf(existing?.latitude ?: lastLat ?: 55.6761) }
    var lng by remember { mutableStateOf(existing?.longitude ?: lastLng ?: 12.5683) }
    var kind by remember { mutableStateOf(existing?.kind ?: PlaceKind.CLIENT) }
    var radius by remember { mutableFloatStateOf((existing?.radiusMeters ?: 200.0).toFloat()) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            LocationServices.getFusedLocationProviderClient(context).lastLocation.addOnSuccessListener { location ->
                if (location != null) {
                    lat = location.latitude
                    lng = location.longitude
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (existing == null) R.string.add_place else R.string.edit_place)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.place_name)) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(address, { address = it }, label = { Text(stringResource(R.string.address)) }, modifier = Modifier.fillMaxWidth())
            ScrollableChipRow {
                FilterChip(selected = kind == PlaceKind.CLIENT, onClick = { kind = PlaceKind.CLIENT }, label = { ChipLabel(stringResource(R.string.place_client)) })
                FilterChip(selected = kind == PlaceKind.HOME, onClick = { kind = PlaceKind.HOME }, label = { ChipLabel(stringResource(R.string.place_home)) })
                FilterChip(selected = kind == PlaceKind.OTHER, onClick = { kind = PlaceKind.OTHER }, label = { ChipLabel(stringResource(R.string.place_other)) })
            }
            Text(stringResource(R.string.radius_m, radius.toInt()))
            Slider(value = radius, onValueChange = { radius = it }, valueRange = 80f..400f)
            Text("%.5f, %.5f".format(lat, lng))
            OutlinedButton(onClick = {
                if (PermissionHelper.granted(context, Manifest.permission.ACCESS_FINE_LOCATION)) {
                    LocationServices.getFusedLocationProviderClient(context).lastLocation.addOnSuccessListener { location ->
                        if (location != null) {
                            lat = location.latitude
                            lng = location.longitude
                        }
                    }
                } else {
                    permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.use_current_location))
            }
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    onSave(
                        PlaceEntity(
                            id = existing?.id ?: 0,
                            name = name.trim(),
                            latitude = lat,
                            longitude = lng,
                            radiusMeters = radius.toDouble(),
                            kind = kind,
                            address = address.trim(),
                        ),
                    )
                    onBack()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.save)) }
            if (existing != null && onDelete != null) {
                OutlinedButton(onClick = { onDelete(existing); onBack() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.delete_place))
                }
            }
        }
    }
}
