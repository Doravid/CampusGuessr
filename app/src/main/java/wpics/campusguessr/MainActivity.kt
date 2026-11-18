package wpics.campusguessr

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import wpics.campusguessr.data.local.AppDatabase
import wpics.campusguessr.data.local.UserPreferencesRepo
import wpics.campusguessr.ui.screens.history.HistoryScreen
import wpics.campusguessr.ui.screens.history.HistoryScreenViewModel
import wpics.campusguessr.ui.screens.history.HistoryViewModelFactory
import wpics.campusguessr.ui.screens.settings.SettingsViewModel
import wpics.campusguessr.ui.theme.CampusGuessrTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val db = AppDatabase.getInstance(applicationContext)
        val historyFactory = HistoryViewModelFactory(db.guessHistoryDao())

        val repo = UserPreferencesRepo(applicationContext)

        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(repo) as T
            }
        }

        setContent {
            val viewModel: SettingsViewModel = viewModel(factory = factory)
            val prefs by viewModel.uiState.collectAsState()
            val historyViewModel: HistoryScreenViewModel = viewModel(factory = historyFactory);


            CampusGuessrTheme(isDarkTheme = prefs.isDarkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Settings Test",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Spacer(modifier = Modifier.height(32.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dark Mode")
                            Switch(
                                checked = prefs.isDarkMode,
                                onCheckedChange = { viewModel.setDarkMode(it) }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Smart Auto-Submit")
                            Switch(
                                checked = prefs.isSmartSubmitEnabled,
                                onCheckedChange = { viewModel.setSmartSubmit(it) }
                            )
                        }
                        HistoryScreen(viewModel = historyViewModel)
                    }
                }
            }
        }
    }
}