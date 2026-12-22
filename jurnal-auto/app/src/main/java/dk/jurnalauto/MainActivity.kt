package dk.jurnalauto

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dk.jurnalauto.ui.components.DockShape
import dk.jurnalauto.ui.components.PillShape
import dk.jurnalauto.ui.components.hapticClick
import dk.jurnalauto.ui.components.pressScale
import dk.jurnalauto.ui.components.rememberPressInteraction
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
                FloatingNavDock(
                    route = route,
                    onOpenTab = ::openTab,
                )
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
                            onAutoTrackingChanged = vm::setAutoTracking,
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

@Composable
private fun FloatingNavDock(
    route: String,
    onOpenTab: (String) -> Unit,
) {
    val palette = LocalJurnalPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .background(palette.background)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 12.dp,
                    shape = DockShape,
                    ambientColor = palette.shadowAmbient,
                    spotColor = palette.shadowSpot,
                )
                .clip(DockShape)
                .background(palette.nav)
                .border(1.dp, palette.hairline, DockShape)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockItem(route == "home", Icons.Outlined.Home, stringResource(R.string.nav_home)) { onOpenTab("home") }
            DockItem(route == "reports", Icons.Outlined.Assessment, stringResource(R.string.nav_reports)) { onOpenTab("reports") }
            DockItem(route == "places", Icons.Outlined.Place, stringResource(R.string.nav_places)) { onOpenTab("places") }
            DockItem(route == "settings", Icons.Outlined.Settings, stringResource(R.string.nav_settings)) { onOpenTab("settings") }
        }
    }
}

@Composable
private fun DockItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val click = hapticClick(onClick = onClick)
    val background by animateColorAsState(
        targetValue = if (selected) palette.cobaltSoft else palette.nav,
        animationSpec = tween(220),
        label = "dockBg",
    )
    val content by animateColorAsState(
        targetValue = if (selected) palette.cobalt else palette.navInactive,
        animationSpec = tween(220),
        label = "dockFg",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .pressScale(interaction)
            .clip(PillShape)
            .background(background)
            .clickable(interactionSource = interaction, indication = null, onClick = click)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = label, tint = content, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            color = content,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}
