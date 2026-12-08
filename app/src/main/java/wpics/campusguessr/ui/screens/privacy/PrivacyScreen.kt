// David Peterson + Thanh Ho
package wpics.campusguessr.ui.screens.privacy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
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
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Privacy by Design",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "CampusGuessr requires no user account, analytics SDK, or custom backend server. Sensor fusion, scoring, and history storage happen locally on your device.",
            style = MaterialTheme.typography.bodyMedium
        )

        PrivacyCard(
            title = "Precise & Coarse Location (ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION)",
            body = "Required to measure walking distance to the target landmark, compute true-north bearing during a 10-second Compass Hint, and detect vehicle speeds above 7.5 m/s. Raw GPS coordinates are held in memory only during active gameplay and are never saved to your Room history database."
        )

        PrivacyCard(
            title = "Foreground Location Service & Notifications (FOREGROUND_SERVICE_LOCATION, POST_NOTIFICATIONS)",
            body = "Used strictly during an active round so stillness auto-submit and vehicle detection keep working while your phone is locked in your pocket. An ongoing notification stays visible whenever background tracking is active and stops immediately between rounds and when the game ends."
        )

        PrivacyCard(
            title = "Internet Access (INTERNET)",
            body = "Used solely to load Google Maps result views and query the Google Street View Static Metadata API for nearby outdoor panorama IDs when you start Nearby Street View Mode. No personal identifiers or gameplay history are transmitted."
        )

        PrivacyCard(
            title = "Motion & Orientation Sensors (No Special Permission)",
            body = "Linear acceleration and rotation-vector compass readings are processed purely in volatile memory to drive Smart Auto-Submit and the 10-second Compass Hint, then discarded immediately."
        )

        PrivacyCard(
            title = "On-Device Storage & User Control",
            body = "Round history (spot name, distance, final score, submission type, vehicle flag, compass hint flag, and timestamp) is stored locally in Room and can be cleared anytime on the History tab. Theme and auto-submit settings are stored locally in Preferences DataStore."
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