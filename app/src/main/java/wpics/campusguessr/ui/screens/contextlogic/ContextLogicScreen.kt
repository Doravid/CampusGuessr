package wpics.campusguessr.ui.screens.contextlogic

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
import wpics.campusguessr.config.GameConfig

@Composable
fun ContextLogicScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Context Logic",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "How CampusGuessr combines device sensors and background execution to run gameplay.",
            style = MaterialTheme.typography.bodyMedium
        )
        LogicSectionCard(
            title = "1. Smart Auto-Submit",
            body = "Computes the 3D magnitude of TYPE_LINEAR_ACCELERATION. When acceleration is low for 10 consecutive seconds and Smart Auto-Submit is enabled in Settings, the round submits automatically and resets the timer."
        )

        LogicSectionCard(
            title = "2. Vehicle Speed Anti-Cheat",
            body = "FusedLocationProviderClient streams high-accuracy GPS updates every 2 seconds. If instantaneous speed exceeds 7.5 m/s (~16.8 mph) during an active round, a vehicleDetectedFlag latches to true for that round and is recorded in Room."
        )

        LogicSectionCard(
            title = "3. Compass",
            body = "Currently not used, but will be used to give the user hints in the future.\n Uses TYPE_ROTATION_VECTOR smoothed with a circular low-pass filter (alpha = 0.15) to avoid 359° to 0° jumps. GeomagneticField adjusts magnetic north to true north, then subtracts it from the GPS bearing to the target spot."
        )

        LogicSectionCard(
            title = "4. Exponential Scoring Curve",
            body = "Guesses within ${GameConfig.FULL_SCORE_RADIUS_M.toInt()}m receive the full ${GameConfig.MAX_SCORE} points. Beyond ${GameConfig.FULL_SCORE_RADIUS_M.toInt()}m, score decays by 5000 * e^(-0.014 * (distance - 15)), approaching 0 points around 400m."
        )

        LogicSectionCard(
            title = "5. Foreground Service Lifecycle",
            body = "CampusTrackingService runs with foregroundServiceType=\"location\" so GPS and linear acceleration remain active while the user walks with the screen locked. A persistent notification displays the active round and live stillness countdown."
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