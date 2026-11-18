package wpics.campusguessr

import android.os.Bundle
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import wpics.campusguessr.config.GameConfig
import wpics.campusguessr.data.repository.CampusSpotRepository
import wpics.campusguessr.ui.navigation.AppNavHost
import wpics.campusguessr.ui.theme.CampusGuessrTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val spotRepo = CampusSpotRepository()
        val testDistances = listOf(5.0, 15.0, 65.0, 185.0, 400.0)

        setContent {
            var currentRoundSpots by remember { mutableStateOf(spotRepo.getRandomRoundSpots()) }

            CampusGuessrTheme(isDarkTheme = false) {
                AppNavHost(applicationContext)


//                Surface(
//                    modifier = Modifier.fillMaxSize(),
//                    color = MaterialTheme.colorScheme.background
//                ) {
//                    Column(
//                        modifier = Modifier
//                            .fillMaxSize()
//                            .padding(24.dp),
//                        verticalArrangement = Arrangement.spacedBy(10.dp)
//                    ) {
//                        Spacer(modifier = Modifier.height(24.dp))
//                        Text(
//                            text = "CG-5 Dataset & Scoring Test",
//                            style = MaterialTheme.typography.headlineSmall
//                        )
//
//                        Button(onClick = { currentRoundSpots = spotRepo.getRandomRoundSpots() }) {
//                            Text("Draw ${GameConfig.ROUNDS_PER_GAME} Random Spots")
//                        }
//
//                        currentRoundSpots.forEachIndexed { index, spot ->
//                            Text("Round ${index + 1}: ${spot.name} (${spot.targetLat}, ${spot.targetLng})")
//                        }
//
//                        Spacer(modifier = Modifier.height(16.dp))
//                        Text(
//                            text = "Exponential Score Curve",
//                            style = MaterialTheme.typography.titleMedium
//                        )
//
//                        testDistances.forEach { dist ->
//                            Text("${dist}m away -> ${GameConfig.calculateScore(dist)} pts")
//                        }
//                    }
//                }
            }
        }
    }
}