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
            title = "Precise Location",
            body = "Required to measure walking distance to the target campus landmark and detect vehicle speeds above 7.5 m/s. Raw latitude and longitude are kept in memory during a round and never stored in history or transmitted off-device."
        )

        PrivacyCard(
            title = "Post Notifications",
            body = "Required to show the ongoing foreground tracking notification. This ensures background location sensing is always visible and transparent."
        )

        PrivacyCard(
            title = "On-Device Storage Only",
            body = "Guess history (spot name, distance, score, submission type, vehicle flag, timestamp) is saved locally in a private database, you can view the saved data any time in the History screen. \nTheme and auto-submit toggles are stored in Preferences DataStore. You can clear all history at any time from the History tab."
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