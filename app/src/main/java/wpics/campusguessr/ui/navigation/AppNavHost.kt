package wpics.campusguessr.ui.navigation
// NavigationSuiteScaffold + NavHost

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.lifecycle.viewmodel.compose.viewModel

import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import wpics.campusguessr.data.local.AppDatabase

import wpics.campusguessr.ui.screens.contextlogic.ContextLogicScreen
import wpics.campusguessr.ui.screens.dashboard.DashboardScreen
import wpics.campusguessr.ui.screens.dashboard.DashboardViewModel
import wpics.campusguessr.ui.screens.privacy.PrivacyScreen
import wpics.campusguessr.ui.screens.settings.SettingsScreen
import wpics.campusguessr.ui.screens.history.HistoryScreen
import wpics.campusguessr.ui.screens.history.HistoryScreenViewModel
import wpics.campusguessr.ui.screens.history.HistoryViewModelFactory
import androidx.compose.runtime.remember
import wpics.campusguessr.data.local.UserPreferencesRepo
import wpics.campusguessr.data.repository.CampusSpotRepository
import wpics.campusguessr.sensor.LocationClient
import wpics.campusguessr.sensor.MotionSensing
import wpics.campusguessr.ui.screens.dashboard.DashboardViewModelFactory
import wpics.campusguessr.ui.screens.settings.SettingsViewModel
import wpics.campusguessr.ui.screens.settings.SettingsViewModelFactory
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar

//@Preview
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun AppNavHost(applicationContext: Context, settingsViewModel: SettingsViewModel) {

    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination?.route

    val db = AppDatabase.getInstance(applicationContext)
    val historyFactory = HistoryViewModelFactory(db.guessHistoryDao())

    val historyViewModel: HistoryScreenViewModel = viewModel(factory = historyFactory)

    val settingsFactory = remember(applicationContext) {
        SettingsViewModelFactory(UserPreferencesRepo(applicationContext))
    }
    val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory)

    val dashBoardFactory = remember(applicationContext) {
        DashboardViewModelFactory(
            MotionSensing(applicationContext),
            LocationClient(applicationContext),
            CampusSpotRepository(),
            db.guessHistoryDao(),
            UserPreferencesRepo(applicationContext)
        )
    }

    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = dashBoardFactory
    )
    NavigationSuiteScaffold(
        navigationSuiteItems = {

            val destinations = listOf(
                AppDestination.Dashboard,
                AppDestination.ContextLogic,
                AppDestination.Privacy,
                AppDestination.Settings,
                AppDestination.History
            )

            destinations.forEach { destination ->

                item(
                    icon = {
                        androidx.compose.material3.Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.destination
                        )
                    },
                    label = {
                        Text(destination.destination)
                    },
                    selected = currentDestination == destination.destination,
                    onClick = {
                        navController.navigate(destination.destination) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) {

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(currentDestination ?: "CampusGuessr") }
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Destinations.DASHBOARD,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {

            composable(Destinations.DASHBOARD) {
                DashboardScreen(viewModel = dashboardViewModel)
            }

            composable(Destinations.CONTEXT_LOGIC) {
                ContextLogicScreen()
            }

            composable(Destinations.PRIVACY) {
                PrivacyScreen()
            }

            composable(Destinations.SETTINGS) {
                SettingsScreen(viewModel = settingsViewModel)
            }

            composable(Destinations.HISTORY) {

                HistoryScreen(viewModel = historyViewModel)
            }
            }
        }
    }
}