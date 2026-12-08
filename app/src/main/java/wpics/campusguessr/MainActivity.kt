// David Peterson + Thanh Ho
package wpics.campusguessr

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import wpics.campusguessr.data.local.UserPreferencesRepo
import wpics.campusguessr.sensor.CampusTrackingService
import wpics.campusguessr.ui.navigation.AppNavHost
import wpics.campusguessr.ui.screens.settings.SettingsViewModel
import wpics.campusguessr.ui.screens.settings.SettingsViewModelFactory
import wpics.campusguessr.ui.theme.CampusGuessrTheme

class MainActivity : ComponentActivity() {

    private val _openDashboardTrigger = MutableStateFlow(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        consumeDashboardIntent(intent)
        addOnNewIntentListener { newIntent ->
            consumeDashboardIntent(newIntent)
        }

        val settingsFactory = SettingsViewModelFactory(UserPreferencesRepo(applicationContext))

        setContent {
            val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory)
            val prefs by settingsViewModel.uiState.collectAsState()

            CampusGuessrTheme(isDarkTheme = prefs.isDarkMode) {
                AppNavHost(
                    applicationContext = applicationContext,
                    settingsViewModel = settingsViewModel,
                    openDashboardTrigger = _openDashboardTrigger.asStateFlow()
                )
            }
        }
    }

    private fun consumeDashboardIntent(incoming: Intent?) {
        if (incoming?.getBooleanExtra(CampusTrackingService.EXTRA_OPEN_DASHBOARD, false) == true) {
            _openDashboardTrigger.value += 1
            incoming.removeExtra(CampusTrackingService.EXTRA_OPEN_DASHBOARD)
        }
    }
}