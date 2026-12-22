package dk.jurnalauto.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import dk.jurnalauto.tracking.PermissionHelper
import dk.jurnalauto.ui.components.JurnalFilterChip
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SecondaryButton
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.TabularText
import dk.jurnalauto.ui.theme.LocalJurnalPalette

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
    val palette = LocalJurnalPalette.current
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
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (existing == null) R.string.add_place else R.string.edit_place)) },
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
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SoftCard {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.place_name)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(address, { address = it }, label = { Text(stringResource(R.string.address)) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                ScrollableChipRow {
                    JurnalFilterChip(selected = kind == PlaceKind.CLIENT, label = stringResource(R.string.place_client), onClick = { kind = PlaceKind.CLIENT })
                    JurnalFilterChip(selected = kind == PlaceKind.HOME, label = stringResource(R.string.place_home), onClick = { kind = PlaceKind.HOME })
                    JurnalFilterChip(selected = kind == PlaceKind.OTHER, label = stringResource(R.string.place_other), onClick = { kind = PlaceKind.OTHER })
                }
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.radius_m, radius.toInt()), color = palette.ink)
                Slider(value = radius, onValueChange = { radius = it }, valueRange = 80f..400f)
                TabularText("%.5f, %.5f".format(lat, lng), color = palette.muted)
            }
            SecondaryButton(
                text = stringResource(R.string.use_current_location),
                onClick = {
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
                },
            )
            PrimaryButton(
                text = stringResource(R.string.save),
                onClick = {
                    if (name.isBlank()) return@PrimaryButton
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
            )
            if (existing != null && onDelete != null) {
                SecondaryButton(
                    text = stringResource(R.string.delete_place),
                    onClick = { onDelete(existing); onBack() },
                )
            }
        }
    }
}
