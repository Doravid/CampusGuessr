package wpics.campusguessr.ui.screens.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Privacy by Design",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "CampusGuessr processes all sensor and location data locally on your device. No account, analytics, or remote server is used.",
            style = MaterialTheme.typography.bodyMedium
        )

        PrivacyCard(
            title = "ACCESS_FINE_LOCATION & ACCESS_COARSE_LOCATION",
            body = "Required to measure walking distance to the target campus landmark and detect vehicle speeds above 7.5 m/s. Raw latitude and longitude are kept in memory during a round and never stored in history or transmitted off-device."
        )

        PrivacyCard(
            title = "FOREGROUND_SERVICE & FOREGROUND_SERVICE_LOCATION",
            body = "Used only during an active game or manual test session so GPS and stillness detection continue while the screen is locked. The service stops automatically when a 3-round game ends or when you tap Stop Service in Settings."
        )

        PrivacyCard(
            title = "POST_NOTIFICATIONS",
            body = "Required on Android 13+ to show the ongoing foreground tracking notification. This ensures background location sensing is always visible and transparent."
        )

        PrivacyCard(
            title = "On-Device Storage Only",
            body = "Guess history (spot name, distance, score, submission type, vehicle flag, timestamp) is saved locally in a private Room SQLite database. Theme and auto-submit toggles are stored in Preferences DataStore. You can clear all history at any time from the History tab."
        )
    }
}

@Composable
private fun PrivacyCard(title: String, body: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}