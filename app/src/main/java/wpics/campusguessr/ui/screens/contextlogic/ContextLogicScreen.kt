// David Peterson + Thanh Ho
package wpics.campusguessr.ui.screens.contextlogic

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
import wpics.campusguessr.config.GameConfig

@Composable
fun ContextLogicScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Context Logic",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "How CampusGuessr combines hardware sensors, Google Maps, and background execution to run gameplay.",
            style = MaterialTheme.typography.bodyMedium
        )
        LogicSectionCard(
            title = "Smart Auto-Submit",
            body = "Computes the 3D magnitude of TYPE_LINEAR_ACCELERATION (with a high-pass gravity-filtered TYPE_ACCELEROMETER fallback). " +
                    "When acceleration stays below 0.95 m/s² for the configured delay (1s to 30s, default 10s in Settings) and Smart Auto-Submit is enabled, " +
                    "GameSessionManager submits the active round automatically even while on another tab or with the screen locked."
        )

        LogicSectionCard(
            title = "GPS Accuracy & Vehicle Detection",
            body = "FusedLocationProviderClient streams high-accuracy GPS updates every 2 seconds. " +
                    "Accuracy is grouped into Good (<10m), Okay (10m to 20m), and Poor (>20m) tiers on the Dashboard. " +
                    "If instantaneous speed exceeds 7.5 m/s during a round, a vehicle flag is attached and saved in Room."
        )

        LogicSectionCard(
            title = "10-Second Compass Hint & Orientation",
            body = "Uses TYPE_ROTATION_VECTOR remapped for portrait/landscape orientation and smoothed with a circular low-pass filter (alpha = 0.15) to avoid 359° to 0° jumps, " +
                    "adjusted to true north via GeomagneticField declination. Activating the Compass Hint fuses your live heading with the GPS bearing to the target landmark " +
                    "for 10 seconds, attaches a Hint Used flag to the round in Room, and applies a 0.9x score multiplier."
        )

        LogicSectionCard(
            title = "Game Modes, 2D Photo Viewer & Street View",
            body = "WPI Campus Mode uses 2D touch-pannable landmark photos with a full-screen viewer. " +
                    "Nearby Street View Mode queries the Google Street View Metadata endpoint (source=outdoor) around your current location within a 150m to 600m radius, snaps targets to public roads, and loads interactive 360° panoramas."
        )

        LogicSectionCard(
            title = "Exponential Scoring & Map Results",
            body = "Guesses within ${GameConfig.FULL_SCORE_RADIUS_M.toInt()}m receive the full ${GameConfig.MAX_SCORE} points, " +
                    "decreasing exponentially beyond ${GameConfig.FULL_SCORE_RADIUS_M.toInt()}m (multiplied by 0.9x if the 10-second Compass Hint was used). " +
                    "Round results and the 3-round summary display interactive Google Maps with guess pins, target pins, and distance polylines."
        )

        LogicSectionCard(
            title = "Foreground Service Lifecycle",
            body = "CampusTrackingService runs with foregroundServiceType=\"location\" strictly during active rounds, coordinated by GameSessionManager so GPS, vehicle speed checks, and stillness tracking continue while you walk with the screen locked. " +
                    "The ongoing notification reflects your live Settings delay and round flags, opens the Dashboard when tapped, and stops automatically between rounds and when the game finishes."
        )
    }
}

@Composable
private fun LogicSectionCard(title: String, body: String) {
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