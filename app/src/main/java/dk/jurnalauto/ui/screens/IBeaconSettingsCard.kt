package dk.jurnalauto.ui.screens

import android.Manifest
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.domain.IBeaconParser
import dk.jurnalauto.domain.NearbyBeacon
import dk.jurnalauto.tracking.BleBeaconScanner
import dk.jurnalauto.tracking.PermissionHelper
import dk.jurnalauto.ui.components.SoftCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun IBeaconSettingsCard(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scanner = remember { BleBeaconScanner(context) }
    val found = remember { mutableStateMapOf<String, NearbyBeacon>() }
    var scanning by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.all { it }) {
            Toast.makeText(context, context.getString(R.string.ibeacon_scan_ready), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, context.getString(R.string.ibeacon_permission_needed), Toast.LENGTH_LONG).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose { scanner.stop() }
    }

    fun neededPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= 31) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasScanPermission(): Boolean {
        return neededPermissions().all { PermissionHelper.granted(context, it) }
    }

    fun startScan() {
        if (!hasScanPermission()) {
            permissionLauncher.launch(neededPermissions())
            return
        }
        if (!scanner.isBluetoothOn) {
            Toast.makeText(context, context.getString(R.string.ibeacon_bluetooth_off), Toast.LENGTH_LONG).show()
            return
        }
        found.clear()
        scanning = true
        val started = scanner.start(lowPower = false) { beacon ->
            if (beacon.macAddress.isBlank()) return@start
            mainHandler.post {
                val previous = found[beacon.macAddress]
                if (previous == null || beacon.rssi >= previous.rssi || (previous.iBeacon == null && beacon.iBeacon != null)) {
                    found[beacon.macAddress] = beacon.copy(
                        name = beacon.name ?: previous?.name,
                        iBeacon = beacon.iBeacon ?: previous?.iBeacon,
                    )
                }
            }
        }
        if (!started) {
            scanning = false
            Toast.makeText(context, context.getString(R.string.ibeacon_scan_failed), Toast.LENGTH_LONG).show()
            return
        }
        scope.launch {
            delay(12_000)
            scanner.stop()
            scanning = false
        }
    }

    val sorted = IBeaconParser.sortForPicker(found.values.toList())
    val saved = settings.savedBeacon()

    SoftCard {
        Text(stringResource(R.string.ibeacon_section), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.ibeacon_hint),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.ibeacon_toggle), modifier = Modifier.weight(1f).padding(end = 12.dp))
            Switch(
                checked = settings.ibeaconEnabled,
                onCheckedChange = { checked ->
                    if (checked && !saved.isConfigured) {
                        Toast.makeText(context, context.getString(R.string.ibeacon_pair_first), Toast.LENGTH_LONG).show()
                    } else {
                        if (checked && !hasScanPermission()) permissionLauncher.launch(neededPermissions())
                        onUpdate { it.copy(ibeaconEnabled = checked) }
                    }
                },
            )
        }
        if (saved.isConfigured) {
            Spacer(Modifier.height(8.dp))
            Text(saved.label.ifBlank { saved.macAddress }, fontWeight = FontWeight.SemiBold)
            val details = buildList {
                if (saved.macAddress.isNotBlank()) add(saved.macAddress)
                if (saved.isIBeacon) add("${saved.uuid} · ${saved.major}/${saved.minor}")
            }.joinToString(" · ")
            if (details.isNotBlank()) {
                Text(details, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ibeacon_only_near), modifier = Modifier.weight(1f).padding(end = 12.dp))
                Switch(
                    checked = settings.recordOnlyNearBeacon,
                    onCheckedChange = { checked -> onUpdate { it.copy(recordOnlyNearBeacon = checked) } },
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    onUpdate {
                        it.copy(
                            ibeaconEnabled = false,
                            ibeaconMac = "",
                            ibeaconUuid = "",
                            ibeaconMajor = -1,
                            ibeaconMinor = -1,
                            ibeaconLabel = "",
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.ibeacon_remove)) }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { startScan() }, modifier = Modifier.fillMaxWidth(), enabled = !scanning) {
            Text(stringResource(if (scanning) R.string.ibeacon_scanning else R.string.ibeacon_scan))
        }
        if (sorted.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            sorted.forEach { beacon ->
                val title = beacon.iBeacon?.let { "iBeacon ${it.major}/${it.minor}" }
                    ?: beacon.name
                    ?: stringResource(R.string.ibeacon_unnamed)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            val label = IBeaconParser.defaultLabel(beacon, settings.plateNumber)
                            onUpdate {
                                it.copy(
                                    ibeaconEnabled = true,
                                    ibeaconMac = beacon.macAddress,
                                    ibeaconUuid = beacon.iBeacon?.uuid.orEmpty(),
                                    ibeaconMajor = beacon.iBeacon?.major ?: -1,
                                    ibeaconMinor = beacon.iBeacon?.minor ?: -1,
                                    ibeaconLabel = label,
                                    recordOnlyNearBeacon = true,
                                )
                            }
                            scanner.stop()
                            scanning = false
                            found.clear()
                        }
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        title,
                        fontWeight = if (beacon.isIBeacon) FontWeight.Bold else FontWeight.Medium,
                        color = if (beacon.isIBeacon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "${beacon.macAddress} · RSSI ${beacon.rssi}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    beacon.iBeacon?.let {
                        Text(it.uuid, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
