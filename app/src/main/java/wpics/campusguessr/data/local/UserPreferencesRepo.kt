// David Peterson + Thanh Ho
package wpics.campusguessr.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_prefs")

data class UserPreferences(
    val isDarkMode: Boolean,
    val isSmartSubmitEnabled: Boolean,
    val stillnessThresholdSeconds: Int
)

class UserPreferencesRepo(private val context: Context) {
    private object Keys {
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val IS_SMART_SUBMIT = booleanPreferencesKey("is_smart_submit")
        val STILLNESS_THRESH = intPreferencesKey("stillness_threshold")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            isDarkMode = prefs[Keys.IS_DARK_MODE] ?: false,
            isSmartSubmitEnabled = prefs[Keys.IS_SMART_SUBMIT] ?: false,
            stillnessThresholdSeconds = prefs[Keys.STILLNESS_THRESH] ?: 10
        )
    }

    suspend fun updateTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_MODE] = isDark }
    }

    suspend fun updateSmartSubmit(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_SMART_SUBMIT] = enabled }
    }

    suspend fun updateStillnessThreshold(seconds: Int) {
        context.dataStore.edit { it[Keys.STILLNESS_THRESH] = seconds }
    }
}