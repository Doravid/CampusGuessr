package wpics.campusguessr.ui.screens.dashboard

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier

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
        modifier = Modifier.fillMaxSize()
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
    }
}