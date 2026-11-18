package wpics.campusguessr.ui.navigation
// NavigationSuiteScaffold + NavHost

import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.tooling.preview.Preview

import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

import wpics.campusguessr.ui.screens.dashboard.DashboardScreen
import wpics.campusguessr.ui.screens.contextlogic.ContextLogicScreen
import wpics.campusguessr.ui.screens.privacy.PrivacyScreen
import wpics.campusguessr.ui.screens.settings.SettingsScreen
import wpics.campusguessr.ui.screens.history.HistoryScreen

@Preview
@Composable
fun AppNavHost() {

    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination?.route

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

        NavHost(
            navController = navController,
            startDestination = Destinations.DASHBOARD,
            modifier = Modifier.fillMaxSize()
        ) {

            composable(Destinations.DASHBOARD) {
                DashboardScreen()
            }

            composable(Destinations.CONTEXT_LOGIC) {
                ContextLogicScreen()
            }

            composable(Destinations.PRIVACY) {
                PrivacyScreen()
            }

            composable(Destinations.SETTINGS) {
                SettingsScreen()
            }

            composable(Destinations.HISTORY) {
                HistoryScreen()
            }
        }
    }
}