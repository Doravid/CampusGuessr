// David Peterson + Thanh Ho
package wpics.campusguessr.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import wpics.campusguessr.data.local.UserPreferences
import wpics.campusguessr.data.local.UserPreferencesRepo

class SettingsViewModel(private val repo: UserPreferencesRepo) : ViewModel() {
    val uiState = repo.userPreferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences(false, false, 10)
    )

    fun setDarkMode(enabled: Boolean) = viewModelScope.launch { repo.updateTheme(enabled) }
    fun setStillnessThreshold(seconds: Int) {
        viewModelScope.launch {
            repo.updateStillnessThreshold(seconds)
        }
    }
    fun setSmartSubmit(enabled: Boolean) = viewModelScope.launch { repo.updateSmartSubmit(enabled) }
}

class SettingsViewModelFactory(private val repo: UserPreferencesRepo) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return SettingsViewModel(repo) as T
    }
}