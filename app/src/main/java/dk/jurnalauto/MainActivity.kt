package dk.jurnalauto

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.tracking.TrackingController
import dk.jurnalauto.ui.LocaleHelper
import dk.jurnalauto.ui.screens.HomeScreen
import dk.jurnalauto.ui.screens.OnboardingScreen
import dk.jurnalauto.ui.screens.PlaceEditScreen
import dk.jurnalauto.ui.screens.PlacesScreen
import dk.jurnalauto.ui.screens.ReportsScreen
import dk.jurnalauto.ui.screens.SaveClientDialog
import dk.jurnalauto.ui.screens.SettingsScreen
import dk.jurnalauto.ui.screens.TripDetailScreen
import dk.jurnalauto.ui.screens.TripEditScreen
import dk.jurnalauto.ui.theme.JurnalAutoTheme
import dk.jurnalauto.ui.vm.AppViewModel

class MainActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("locale_boot", MODE_PRIVATE)
        val language = dk.jurnalauto.ui.AppLanguage.ui(prefs.getString("language", "ro"))
        super.attachBaseContext(LocaleHelper.wrap(newBase, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: AppViewModel = viewModel()
            val settings by vm.settings.collectAsState()
            LaunchedEffect(settings.language) {
                getSharedPreferences("locale_boot", MODE_PRIVATE).edit()
                    .putString("language", dk.jurnalauto.ui.AppLanguage.ui(settings.language))
                    .apply()
            }
            LaunchedEffect(settings.autoTrackingEnabled) {
                if (settings.autoTrackingEnabled) TrackingController.startAuto(this@MainActivity)
            }
            JurnalAutoTheme(settings.themeMode) {
                JurnalAutoRoot(
                    vm = vm,
                    onLanguageChanged = { language ->
                        val normalized = dk.jurnalauto.ui.AppLanguage.ui(language)
                        vm.updateSettings { it.copy(language = normalized) }
                        getSharedPreferences("locale_boot", MODE_PRIVATE).edit().putString("language", normalized).apply()
                        recreate()
                    },
                )
            }
        }
    }
}

@Composable
private fun JurnalAutoRoot(
    vm: AppViewModel,
    onLanguageChanged: (String) -> Unit,
) {
    val settings by vm.settings.collectAsState()
    val trips by vm.trips.collectAsState()
    val routePreviews by vm.routePreviews.collectAsState()
    val places by vm.places.collectAsState()
    val tracking by vm.tracking.collectAsState()
    val unclassified by vm.unclassifiedCount.collectAsState()
    val nav = rememberNavController()
    var saveClientTrip by remember { mutableStateOf<TripEntity?>(null) }
    val availableUpdate = vm.visibleUpdate(settings)
    LaunchedEffect(settings.onboardingDone) {
        if (settings.onboardingDone) {
            vm.checkForUpdates(manual = false)
        }
    }

    if (!settings.onboardingDone) {
        OnboardingScreen(onDone = { vm.completeOnboarding() })
        return
    }

    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "home"
    val showBar = route in setOf("home", "reports", "places", "settings")

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = route == "home",
                        onClick = { nav.navigate("home") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_home)) },
                    )
                    NavigationBarItem(
                        selected = route == "reports",
                        onClick = { nav.navigate("reports") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Assessment, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_reports)) },
                    )
                    NavigationBarItem(
                        selected = route == "places",
                        onClick = { nav.navigate("places") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Place, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_places)) },
                    )
                    NavigationBarItem(
                        selected = route == "settings",
                        onClick = { nav.navigate("settings") { launchSingleTop = true } },
                        icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                        label = { Text(stringResource(R.string.nav_settings)) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") {
                HomeScreen(
                    settings = settings,
                    trips = trips,
                    routePreviews = routePreviews,
                    tracking = tracking,
                    unclassifiedCount = unclassified,
                    onToggleAuto = vm::setAutoTracking,
                    onStartManual = vm::startManualTrip,
                    onStopManual = vm::stopManualTrip,
                    onOpenTrip = { nav.navigate("trip/$it") },
                    onClassify = vm::classify,
                    onSaveAsClient = { saveClientTrip = it },
                    onAddManual = { nav.navigate("trip/edit/0") },
                    updateVersionLabel = availableUpdate?.versionLabel,
                    updateDownloadUrl = availableUpdate?.downloadUrl,
                    onDismissUpdate = { availableUpdate?.tagName?.let(vm::dismissUpdate) },
                )
            }
            composable("reports") { ReportsScreen(settings, trips, vm::updateSettings) }
            composable("places") {
                PlacesScreen(
                    places = places,
                    onAdd = { nav.navigate("place/edit/0") },
                    onOpen = { nav.navigate("place/edit/$it") },
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = settings,
                    onUpdate = vm::updateSettings,
                    onLanguageChanged = onLanguageChanged,
                    onWifiBackupChanged = vm::setWifiBackupEnabled,
                    onBackupNow = vm::backupToPcNow,
                    onCreateBackupJson = vm::createBackupJson,
                    onRestoreBackupJson = vm::restoreBackupJson,
                    onTestRegnskab = vm::testRegnskabConnection,
                    onSyncRegnskabNow = vm::syncRegnskabNow,
                    currentVersionLabel = vm.currentVersionLabel(),
                    onCheckUpdates = { vm.checkForUpdates(manual = true) },
                )
            }
            composable("trip/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("id") ?: return@composable
                TripDetailScreen(
                    tripFlow = vm.observeTrip(id),
                    routeFlow = vm.observeRoute(id),
                    settings = settings,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("trip/edit/$it") },
                    onDelete = vm::deleteTrip,
                    onClassify = vm::classify,
                    onSaveAsClient = { trip, name, useEnd -> vm.saveTripStopAsClient(trip, name, useEnd) },
                )
            }
            composable("trip/edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                val existing = trips.firstOrNull { it.id == id }
                TripEditScreen(
                    existing = existing,
                    defaultVehicle = settings.plateNumber.ifBlank { settings.defaultVehicle },
                    onBack = { nav.popBackStack() },
                    onSave = vm::saveTrip,
                )
            }
            composable("place/edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                val existing = places.firstOrNull { it.id == id }
                PlaceEditScreen(
                    existing = existing,
                    lastLat = tracking.lastLatitude,
                    lastLng = tracking.lastLongitude,
                    onBack = { nav.popBackStack() },
                    onSave = vm::savePlace,
                    onDelete = vm::deletePlace,
                )
            }
        }
    }

    saveClientTrip?.let { trip ->
        SaveClientDialog(
            trip = trip,
            onDismiss = { saveClientTrip = null },
            onSave = { name, useEnd ->
                vm.saveTripStopAsClient(trip, name, useEnd)
                saveClientTrip = null
            },
        )
    }
}
