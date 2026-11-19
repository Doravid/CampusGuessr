package wpics.campusguessr.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel
) {
    val motionState by viewModel.motionState.collectAsState()

    DisposableEffect(Unit) {
        viewModel.startSensors()
        onDispose {
            viewModel.stopSensors()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Photo pan: ${motionState.panOffset}")

        Text("Compass: ${motionState.azimuth}°")

        Text(
            "Direction to target: ${
                motionState.relativeDirection ?: "Unknown"
            }"
        )

        Text(
            "Acceleration: ${
                motionState.accelerationMagnitude
            } m/s²"
        )

        Text(
            "Stillness: ${
                motionState.stillDurationSeconds.toInt()
            } / 10 seconds"
        )

        if (motionState.isStillFor10Seconds) {
            Text("Ready for automatic submission!")
        }

        Spacer(modifier = Modifier.height(8.dp))

        LocationSection(viewModel = viewModel)
    }
}