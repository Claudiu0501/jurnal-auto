package dk.jurnalauto.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dk.jurnalauto.R
import dk.jurnalauto.tracking.PermissionHelper
import dk.jurnalauto.ui.components.JurnalAutoLogoMark
import dk.jurnalauto.ui.components.PrimaryButton
import dk.jurnalauto.ui.components.SecondaryButton
import dk.jurnalauto.ui.components.SoftCard
import dk.jurnalauto.ui.theme.LocalJurnalPalette

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalJurnalPalette.current
    var tick by remember { mutableStateOf(0) }
    val status = remember(tick) { PermissionHelper.status(context, bluetoothNeeded = false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { tick++ }
    val backgroundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { tick++ }

    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            JurnalAutoLogoMark(44.dp)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.app_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = palette.ink)
        }
        Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = palette.ink)
        Text(stringResource(R.string.onboarding_body), style = MaterialTheme.typography.bodyLarge, color = palette.muted)
        SoftCard(hero = true) {
            Text(stringResource(R.string.permissions_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            PermissionLine(stringResource(R.string.perm_location), status.fineLocation)
            PermissionLine(stringResource(R.string.perm_background), status.backgroundLocation)
            PermissionLine(stringResource(R.string.perm_notifications), status.notifications)
            PermissionLine(stringResource(R.string.perm_battery), status.batteryUnrestricted)
        }
        PrimaryButton(
            text = stringResource(R.string.grant_basic_permissions),
            onClick = {
                val needed = buildList {
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                }
                permissionLauncher.launch(needed.toTypedArray())
            },
        )
        if (Build.VERSION.SDK_INT >= 29) {
            SecondaryButton(
                text = stringResource(R.string.grant_background_location),
                onClick = {
                    if (Build.VERSION.SDK_INT >= 30) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null)),
                        )
                    } else {
                        backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                    tick++
                },
            )
        }
        SecondaryButton(
            text = stringResource(R.string.grant_battery),
            onClick = {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:${context.packageName}"))
                context.startActivity(intent)
                tick++
            },
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton(text = stringResource(R.string.continue_to_app), onClick = onDone)
    }
}

@Composable
private fun PermissionLine(label: String, granted: Boolean) {
    val palette = LocalJurnalPalette.current
    Text(
        text = if (granted) "✓  $label" else "○  $label",
        color = if (granted) palette.emerald else palette.muted,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}
