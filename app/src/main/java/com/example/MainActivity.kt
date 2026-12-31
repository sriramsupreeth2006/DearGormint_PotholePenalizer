package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.MainViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RideHistoryScreen
import com.example.ui.screens.RideSummaryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.theme.DearGormintTheme

object Routes {
    const val TRACK = "track"
    const val STATS = "stats"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val SUMMARY = "summary/{rideId}"

    fun summary(rideId: String): String = "summary/$rideId"
}

private data class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopTabs = listOf(
    BottomNavTab(Routes.TRACK, R.string.nav_track, Icons.Rounded.Speed, Icons.Outlined.Speed, "nav_track_tab"),
    BottomNavTab(Routes.STATS, R.string.nav_stats, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats_tab"),
    BottomNavTab(Routes.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history_tab"),
    BottomNavTab(Routes.SETTINGS, R.string.nav_settings, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_settings_tab"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DearGormintTheme {
                DearGormintRoot()
            }
        }
    }
}

@Composable
fun DearGormintRoot(
    viewModel: MainViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val liveState by viewModel.liveRideState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val rides by viewModel.rides.collectAsStateWithLifecycle()
    val selectedRide by viewModel.selectedRide.collectAsStateWithLifecycle()
    val isGeneratingPdf by viewModel.isGeneratingPdf.collectAsStateWithLifecycle()

    // Automatically open Summary when a ride is stopped and saved
    LaunchedEffect(liveState.lastSavedRideId) {
        val savedId = liveState.lastSavedRideId ?: return@LaunchedEffect
        viewModel.refreshRides()
        viewModel.loadRide(savedId)
        viewModel.clearLastSavedRide()
        navController.navigate(Routes.summary(savedId))
    }

    val showChrome = currentRoute in TopTabs.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        TopTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (showChrome && useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        TopTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.TRACK,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                ) {
                    composable(Routes.TRACK) {
                        HomeScreen(
                            liveState = liveState,
                            settings = settings,
                            onDismissVivoTip = viewModel::dismissVivoTip,
                            onDismissOisWarning = viewModel::dismissOisWarning,
                            onClearError = viewModel::clearTrackingError,
                        )
                    }

                    composable(Routes.STATS) {
                        LaunchedEffect(Unit) { viewModel.refreshRides() }
                        StatisticsScreen(
                            rides = rides,
                            onRideSelected = { ride ->
                                viewModel.loadRide(ride.rideId)
                                navController.navigate(Routes.summary(ride.rideId))
                            },
                        )
                    }

                    composable(Routes.HISTORY) {
                        LaunchedEffect(Unit) { viewModel.refreshRides() }
                        RideHistoryScreen(
                            rides = rides,
                            onRideSelected = { ride ->
                                viewModel.loadRide(ride.rideId)
                                navController.navigate(Routes.summary(ride.rideId))
                            },
                            onDeleteRide = { rideId ->
                                viewModel.deleteRide(rideId)
                            },
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onSelectPreset = viewModel::applyMountPreset,
                            onUpdateConfig = viewModel::updateDetectorConfig,
                            onToggleHaptics = viewModel::setHapticFeedbackEnabled,
                            onToggleAudio = viewModel::setAudioFeedbackEnabled,
                            onSaveEmails = viewModel::updateEmailDefaults,
                            onResetDefaults = viewModel::resetDefaults,
                        )
                    }

                    composable(
                        route = Routes.SUMMARY,
                        arguments = listOf(navArgument("rideId") { type = NavType.StringType }),
                    ) { entry ->
                        val rideId = entry.arguments?.getString("rideId")
                        LaunchedEffect(rideId) {
                            if (!rideId.isNullOrBlank()) {
                                viewModel.loadRide(rideId)
                            }
                        }
                        RideSummaryScreen(
                            summary = selectedRide?.takeIf { it.rideId == rideId } ?: selectedRide,
                            settings = settings,
                            isGeneratingPdf = isGeneratingPdf,
                            getCsvFile = viewModel::getCsvFile,
                            onGeneratePdf = viewModel::generatePdf,
                            onDeleteRide = { id ->
                                viewModel.deleteRide(id) {
                                    navController.popBackStack()
                                }
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}
