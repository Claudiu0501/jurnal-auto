package dk.jurnalauto

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.unit.dp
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
import dk.jurnalauto.ui.components.HairlineDivider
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
import dk.jurnalauto.ui.theme.LocalJurnalPalette
import dk.jurnalauto.ui.vm.AppViewModel

private val TabRoutes = listOf("home", "reports", "places", "settings")

class MainActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("locale_boot", MODE_PRIVATE)
        val language = dk.jurnalauto.ui.AppLanguage.ui(prefs.getString("language", "ro"))
        super.attachBaseContext(LocaleHelper.wrap(newBase, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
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
    val palette = LocalJurnalPalette.current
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
    val showBar = route in TabRoutes.toSet()

    fun openTab(destination: String) {
        nav.navigate(destination) {
            launchSingleTop = true
            restoreState = true
            popUpTo("home") { saveState = true }
        }
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBar) {
                Column(Modifier.background(palette.nav)) {
                    HairlineDivider()
                    NavigationBar(
                        containerColor = palette.nav,
                        tonalElevation = 0.dp,
                    ) {
                        val colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = palette.emerald,
                            selectedTextColor = palette.emerald,
                            indicatorColor = palette.emerald.copy(alpha = 0.13f),
                            unselectedIconColor = palette.navInactive,
                            unselectedTextColor = palette.navInactive,
                        )
                        NavigationBarItem(
                            selected = route == "home",
                            onClick = { openTab("home") },
                            icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_home)) },
                            colors = colors,
                        )
                        NavigationBarItem(
                            selected = route == "reports",
                            onClick = { openTab("reports") },
                            icon = { Icon(Icons.Outlined.Assessment, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_reports)) },
                            colors = colors,
                        )
                        NavigationBarItem(
                            selected = route == "places",
                            onClick = { openTab("places") },
                            icon = { Icon(Icons.Outlined.Place, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_places)) },
                            colors = colors,
                        )
                        NavigationBarItem(
                            selected = route == "settings",
                            onClick = { openTab("settings") },
                            icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_settings)) },
                            colors = colors,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(palette.background)) {
            if (showBar) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        val from = TabRoutes.indexOf(initialState).coerceAtLeast(0)
                        val to = TabRoutes.indexOf(targetState).coerceAtLeast(0)
                        val direction = if (to >= from) 1 else -1
                        (
                            fadeIn(tween(240)) + slideInHorizontally(tween(240)) { direction * it / 12 }
                            ) togetherWith (
                            fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -direction * it / 16 }
                            )
                    },
                    label = "tabs",
                    modifier = Modifier.fillMaxSize(),
                ) { tab ->
                    when (tab) {
                        "reports" -> ReportsScreen(settings, trips, vm::updateSettings)
                        "places" -> PlacesScreen(
                            places = places,
                            onAdd = { nav.navigate("place/edit/0") },
                            onOpen = { nav.navigate("place/edit/$it") },
                        )
                        "settings" -> SettingsScreen(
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
                        else -> HomeScreen(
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
                }
            }
            NavHost(
                navController = nav,
                startDestination = "home",
                modifier = if (showBar) Modifier.size(0.dp) else Modifier.fillMaxSize(),
            ) {
                composable("home") { }
                composable("reports") { }
                composable("places") { }
                composable("settings") { }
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
