package dk.jurnalauto.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import dk.jurnalauto.data.prefs.ThemeMode
import dk.jurnalauto.tracking.PermissionHelper
import dk.jurnalauto.backup.PcBackupResult
import dk.jurnalauto.domain.DEFAULT_REGNSKAB_URL
import dk.jurnalauto.regnskab.RegnskabActionResult
import dk.jurnalauto.ui.AppLanguage
import dk.jurnalauto.ui.Formatters
import dk.jurnalauto.ui.components.IconBadge
import dk.jurnalauto.ui.components.JurnalFilterChip
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.ScrollableChipRow
import dk.jurnalauto.ui.components.SecondaryButton
import dk.jurnalauto.ui.components.SectionLabel
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.components.StatusPill
import dk.jurnalauto.ui.theme.LocalJurnalPalette
import kotlinx.coroutines.launch
import java.util.Locale

@SuppressLint("MissingPermission")
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onLanguageChanged: (String) -> Unit,
    onWifiBackupChanged: (Boolean) -> Unit,
    onBackupNow: suspend () -> PcBackupResult,
    onCreateBackupJson: suspend () -> String,
    onRestoreBackupJson: suspend (String) -> Unit,
    onTestRegnskab: suspend () -> RegnskabActionResult,
    onSyncRegnskabNow: suspend () -> RegnskabActionResult,
    currentVersionLabel: String,
    onCheckUpdates: suspend () -> dk.jurnalauto.update.UpdateCheckResult,
    onAutoTrackingChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalJurnalPalette.current
    val scope = rememberCoroutineScope()
    var backupBusy by remember { mutableStateOf(false) }
    var regnskabTestBusy by remember { mutableStateOf(false) }
    var regnskabSyncBusy by remember { mutableStateOf(false) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateFeedback by remember { mutableStateOf("") }
    var updateDownloadUrl by remember { mutableStateOf("") }
    var rateText by remember(settings.ratePerKm) { mutableStateOf("%.2f".format(settings.ratePerKm)) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = onCreateBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.backup_export_ok), Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, it.message ?: context.getString(R.string.backup_export_fail), Toast.LENGTH_LONG).show()
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                onRestoreBackupJson(json)
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.backup_restore_ok), Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(context, it.message ?: context.getString(R.string.backup_restore_fail), Toast.LENGTH_LONG).show()
            }
        }
    }
    val bluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val bonded = remember(settings.bluetoothAutoTrigger) {
        val manager = context.getSystemService(BluetoothManager::class.java)
        runCatching { manager?.adapter?.bondedDevices?.toList().orEmpty() }.getOrDefault(emptyList())
    }
    val permission = PermissionHelper.status(context, settings.bluetoothAutoTrigger)
    val switchColors = SwitchDefaults.colors(
        checkedThumbColor = palette.onEmerald,
        checkedTrackColor = palette.emerald,
        uncheckedThumbColor = palette.muted,
        uncheckedTrackColor = palette.surfaceElevated,
    )

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = palette.ink)

        SectionLabel(stringResource(R.string.section_language))
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.Language)
                Spacer(Modifier.padding(start = 12.dp))
                Text(stringResource(R.string.language), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            ScrollableChipRow {
                JurnalFilterChip(selected = AppLanguage.ui(settings.language) == "ro", label = "Română", onClick = { onLanguageChanged("ro") })
                JurnalFilterChip(selected = AppLanguage.ui(settings.language) == "da", label = "Dansk", onClick = { onLanguageChanged("da") })
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.export_language), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            ScrollableChipRow {
                JurnalFilterChip(selected = AppLanguage.export(settings.exportLanguage) == "da", label = stringResource(R.string.export_language_da), onClick = { onUpdate { it.copy(exportLanguage = "da") } })
                JurnalFilterChip(selected = AppLanguage.export(settings.exportLanguage) == "ro", label = "Română", onClick = { onUpdate { it.copy(exportLanguage = "ro") } })
            }
        }

        SectionLabel(stringResource(R.string.section_company))
        SoftCard {
            Text(stringResource(R.string.company_profile), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                settings.companyName,
                { value -> onUpdate { it.copy(companyName = value) } },
                label = { Text(stringResource(R.string.company_name)) },
                placeholder = { Text("Andreea Rengøring") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(settings.cvr, { value -> onUpdate { it.copy(cvr = value) } }, label = { Text(stringResource(R.string.cvr)) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(settings.driverName, { value -> onUpdate { it.copy(driverName = value) } }, label = { Text(stringResource(R.string.driver_name)) }, modifier = Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.driver_name_optional)) })
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                settings.plateNumber,
                { value -> onUpdate { it.copy(plateNumber = value, defaultVehicle = value) } },
                label = { Text(stringResource(R.string.plate_number)) },
                placeholder = { Text(stringResource(R.string.plate_placeholder)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SoftCard {
            Text(stringResource(R.string.reimbursement), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(settings.currency, { value -> onUpdate { it.copy(currency = value) } }, label = { Text(stringResource(R.string.currency)) }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = rateText,
                onValueChange = {
                    rateText = it
                    it.replace(',', '.').toDoubleOrNull()?.let { rate -> onUpdate { s -> s.copy(ratePerKm = rate) } }
                },
                label = { Text(stringResource(R.string.rate_per_km)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SectionLabel(stringResource(R.string.section_tracking))
        SoftCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.auto_tracking), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Switch(
                    checked = settings.autoTrackingEnabled,
                    onCheckedChange = onAutoTrackingChanged,
                    colors = switchColors,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.auto_tracking_hint), color = palette.muted)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.start_speed, settings.startSpeedKmh.toInt()))
            Slider(
                value = settings.startSpeedKmh.toFloat(),
                onValueChange = { value -> onUpdate { it.copy(startSpeedKmh = value.toDouble()) } },
                valueRange = 12f..30f,
            )
            Text(stringResource(R.string.stop_timeout, settings.stopTimeoutMinutes))
            Slider(
                value = settings.stopTimeoutMinutes.toFloat(),
                onValueChange = { value -> onUpdate { it.copy(stopTimeoutMinutes = value.toInt()) } },
                valueRange = 3f..8f,
                steps = 4,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.auto_classify_weekdays), modifier = Modifier.weight(1f).padding(end = 12.dp))
                Switch(checked = settings.autoClassifyWeekdays, onCheckedChange = { checked -> onUpdate { it.copy(autoClassifyWeekdays = checked) } }, colors = switchColors)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.auto_classify_clients), modifier = Modifier.weight(1f).padding(end = 12.dp))
                Switch(checked = settings.autoClassifyWork, onCheckedChange = { checked -> onUpdate { it.copy(autoClassifyWork = checked) } }, colors = switchColors)
            }
        }

        SoftCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.bluetooth_trigger), fontWeight = FontWeight.SemiBold)
                Switch(
                    checked = settings.bluetoothAutoTrigger,
                    onCheckedChange = { checked ->
                        if (checked && Build.VERSION.SDK_INT >= 31 && !PermissionHelper.granted(context, Manifest.permission.BLUETOOTH_CONNECT)) {
                            bluetoothLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                        onUpdate { it.copy(bluetoothAutoTrigger = checked) }
                    },
                    colors = switchColors,
                )
            }
            Text(stringResource(R.string.bluetooth_hint), color = palette.muted)
            Spacer(Modifier.height(8.dp))
            bonded.forEach { device ->
                val address = device.address
                val selected = address in settings.bluetoothAddresses
                JurnalFilterChip(
                    selected = selected,
                    label = device.name ?: address,
                    onClick = {
                        onUpdate {
                            val next = it.bluetoothAddresses.toMutableSet()
                            if (selected) next.remove(address) else next.add(address)
                            it.copy(bluetoothAddresses = next)
                        }
                    },
                )
            }
        }

        SectionLabel(stringResource(R.string.section_sensor))
        IBeaconSettingsCard(settings = settings, onUpdate = onUpdate)

        SoftCard {
            Text(stringResource(R.string.theme), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            ScrollableChipRow {
                JurnalFilterChip(selected = settings.themeMode == ThemeMode.SYSTEM, label = stringResource(R.string.theme_system), onClick = { onUpdate { it.copy(themeMode = ThemeMode.SYSTEM) } })
                JurnalFilterChip(selected = settings.themeMode == ThemeMode.LIGHT, label = stringResource(R.string.theme_light), onClick = { onUpdate { it.copy(themeMode = ThemeMode.LIGHT) } })
                JurnalFilterChip(selected = settings.themeMode == ThemeMode.DARK, label = stringResource(R.string.theme_dark), onClick = { onUpdate { it.copy(themeMode = ThemeMode.DARK) } })
            }
        }

        SectionLabel(stringResource(R.string.section_backup))
        SoftCard(modifier = Modifier.animateContentSize(spring())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.Wifi, tint = palette.sky)
                Spacer(Modifier.padding(start = 12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.backup_pc_title), fontWeight = FontWeight.SemiBold)
                }
                if (settings.lastBackupAtMs > 0L && settings.lastBackupError.isBlank()) {
                    StatusPill(stringResource(R.string.status_connected), palette.emerald)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.backup_wifi_toggle), modifier = Modifier.weight(1f))
                Switch(checked = settings.wifiBackupEnabled, onCheckedChange = onWifiBackupChanged, colors = switchColors)
            }
            Spacer(Modifier.height(8.dp))
            val status = when {
                settings.lastBackupError.isNotBlank() && settings.lastBackupAtMs == 0L ->
                    stringResource(R.string.backup_status_error, settings.lastBackupError)
                settings.lastBackupAtMs > 0L && settings.lastBackupError.isNotBlank() ->
                    stringResource(
                        R.string.backup_status_error_after,
                        Formatters.dateTime(settings.lastBackupAtMs, Locale(settings.language)),
                        settings.lastBackupPcName,
                        settings.lastBackupError,
                    )
                settings.lastBackupAtMs > 0L ->
                    stringResource(
                        R.string.backup_status_ok,
                        Formatters.dateTime(settings.lastBackupAtMs, Locale(settings.language)),
                        settings.lastBackupPcName.ifBlank { "PC" },
                    )
                else -> stringResource(R.string.backup_status_never)
            }
            Text(status, color = palette.muted)
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = stringResource(if (backupBusy) R.string.backup_now_busy else R.string.backup_now),
                enabled = !backupBusy,
                onClick = {
                    if (backupBusy) return@PrimaryButton
                    backupBusy = true
                    scope.launch {
                        val result = runCatching { onBackupNow() }.getOrElse {
                            PcBackupResult(false, message = it.message ?: context.getString(R.string.backup_now_fail))
                        }
                        backupBusy = false
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = stringResource(R.string.backup_export_json),
                onClick = { exportLauncher.launch("JurnalAuto_backup.json") },
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = stringResource(R.string.backup_restore_json),
                onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                settings.backupKey,
                { value -> onUpdate { it.copy(backupKey = value) } },
                label = { Text(stringResource(R.string.backup_key)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                settings.manualPcAddresses,
                { value -> onUpdate { it.copy(manualPcAddresses = value) } },
                label = { Text(stringResource(R.string.backup_manual_pcs)) },
                placeholder = { Text("192.168.1.20, 192.168.1.21") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.backup_pc_hint), color = palette.muted)
        }

        SectionLabel(stringResource(R.string.section_sync))
        SoftCard(modifier = Modifier.animateContentSize(spring())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.CloudSync, tint = palette.sky)
                Spacer(Modifier.padding(start = 12.dp))
                Text(stringResource(R.string.regnskab_title), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (settings.regnskabToken.isNotBlank() && settings.regnskabLastSyncError.isBlank() && settings.regnskabLastSyncAtMs > 0L) {
                    StatusPill(stringResource(R.string.status_active), palette.emerald, pulsing = settings.regnskabAutoSync)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.regnskab_hint), color = palette.muted)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                settings.regnskabUrl,
                { value -> onUpdate { it.copy(regnskabUrl = value) } },
                label = { Text(stringResource(R.string.regnskab_url)) },
                placeholder = { Text(DEFAULT_REGNSKAB_URL) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                settings.regnskabToken,
                { value ->
                    onUpdate { current ->
                        val token = value.trim()
                        current.copy(
                            regnskabToken = token,
                            regnskabAutoSync = if (current.regnskabToken.isBlank() && token.isNotBlank()) true else current.regnskabAutoSync,
                        )
                    }
                },
                label = { Text(stringResource(R.string.regnskab_token)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = stringResource(if (regnskabTestBusy) R.string.regnskab_test_busy else R.string.regnskab_test),
                enabled = !regnskabTestBusy,
                onClick = {
                    if (regnskabTestBusy) return@SecondaryButton
                    regnskabTestBusy = true
                    scope.launch {
                        val result = runCatching { onTestRegnskab() }.getOrElse {
                            RegnskabActionResult(false, it.message ?: context.getString(R.string.regnskab_status_error, ""))
                        }
                        regnskabTestBusy = false
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.regnskab_auto), modifier = Modifier.weight(1f).padding(end = 12.dp))
                Switch(
                    checked = settings.regnskabAutoSync,
                    onCheckedChange = { checked -> onUpdate { it.copy(regnskabAutoSync = checked) } },
                    colors = switchColors,
                )
            }
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                text = stringResource(if (regnskabSyncBusy) R.string.regnskab_send_busy else R.string.regnskab_send_now),
                enabled = !regnskabSyncBusy,
                onClick = {
                    if (regnskabSyncBusy) return@PrimaryButton
                    regnskabSyncBusy = true
                    scope.launch {
                        val result = runCatching { onSyncRegnskabNow() }.getOrElse {
                            RegnskabActionResult(false, it.message ?: context.getString(R.string.regnskab_status_error, ""))
                        }
                        regnskabSyncBusy = false
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            val regnskabStatus = when {
                settings.regnskabLastSyncError.isNotBlank() && settings.regnskabLastSyncAtMs == 0L ->
                    stringResource(R.string.regnskab_status_error, settings.regnskabLastSyncError)
                settings.regnskabLastSyncAtMs > 0L && settings.regnskabLastSyncError.isNotBlank() ->
                    stringResource(
                        R.string.regnskab_status_error_after,
                        Formatters.dateTime(settings.regnskabLastSyncAtMs, Locale(settings.language)),
                        settings.regnskabLastSyncMessage,
                        settings.regnskabLastSyncError,
                    )
                settings.regnskabLastSyncAtMs > 0L ->
                    stringResource(
                        R.string.regnskab_status_ok,
                        Formatters.dateTime(settings.regnskabLastSyncAtMs, Locale(settings.language)),
                        settings.regnskabLastSyncMessage,
                    )
                else -> stringResource(R.string.regnskab_status_never)
            }
            Text(regnskabStatus, color = palette.muted)
        }

        SectionLabel(stringResource(R.string.section_updates))
        SoftCard(modifier = Modifier.animateContentSize(spring())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Outlined.SystemUpdate)
                Spacer(Modifier.padding(start = 12.dp))
                Text(stringResource(R.string.update_check_title), fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.update_current_version, currentVersionLabel), color = palette.muted)
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = stringResource(if (updateBusy) R.string.update_check_busy else R.string.update_check_now),
                enabled = !updateBusy,
                onClick = {
                    if (updateBusy) return@SecondaryButton
                    updateBusy = true
                    scope.launch {
                        val result = runCatching { onCheckUpdates() }.getOrElse { dk.jurnalauto.update.UpdateCheckResult.Failed }
                        updateBusy = false
                        when (result) {
                            is dk.jurnalauto.update.UpdateCheckResult.UpToDate -> {
                                updateFeedback = context.getString(R.string.update_up_to_date, result.currentLabel)
                                updateDownloadUrl = ""
                            }
                            is dk.jurnalauto.update.UpdateCheckResult.Available -> {
                                updateFeedback = context.getString(R.string.update_available, result.update.versionLabel)
                                updateDownloadUrl = result.update.downloadUrl
                            }
                            dk.jurnalauto.update.UpdateCheckResult.Failed -> {
                                updateFeedback = context.getString(R.string.update_check_failed)
                                updateDownloadUrl = ""
                            }
                        }
                    }
                },
            )
            if (updateFeedback.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(updateFeedback, color = palette.muted)
            }
            if (updateDownloadUrl.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                PrimaryButton(
                    text = stringResource(R.string.update_download),
                    onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateDownloadUrl))) },
                )
            }
        }

        SoftCard {
            Text(stringResource(R.string.permissions_title), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(if (permission.readyForAutoTracking) stringResource(R.string.permissions_ok) else stringResource(R.string.permissions_missing))
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = stringResource(R.string.open_app_settings),
                onClick = {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null)))
                },
            )
        }
        Spacer(Modifier.height(108.dp))
    }
}
