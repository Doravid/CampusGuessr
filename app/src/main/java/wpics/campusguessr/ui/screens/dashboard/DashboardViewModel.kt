// David Peterson + Thanh Ho
package wpics.campusguessr.ui.screens.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.StateFlow
import wpics.campusguessr.config.GameConfig
import wpics.campusguessr.data.local.SubmissionType
import wpics.campusguessr.data.local.UserPreferences
import wpics.campusguessr.data.model.CampusSpot
import wpics.campusguessr.sensor.GameSessionManager
import wpics.campusguessr.sensor.MotionState

enum class GameMode {
    CAMPUS,
    NEARBY_STREET_VIEW
}

enum class GamePhase {
    IDLE,
    PLAYING,
    ROUND_RESULT,
    GAME_SUMMARY
}

data class RoundSummary(
    val roundNumber: Int,
    val spot: CampusSpot,
    val guessLat: Double,
    val guessLng: Double,
    val distanceMeters: Double,
    val score: Int,
    val submissionType: SubmissionType,
    val vehicleFlagged: Boolean,
    val hintUsed: Boolean = false
)

data class LocationUiState(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float = 0f,
    val vehicleDetectedFlag: Boolean = false,
    val isTracking: Boolean = false,
    val errorMessage: String? = null
)

data class GameUiState(
    val phase: GamePhase = GamePhase.IDLE,
    val spots: List<CampusSpot> = emptyList(),
    val currentRoundIndex: Int = 0,
    val completedRounds: List<RoundSummary> = emptyList(),
    val hintUsedInRound: Boolean = false,
    val hintRemainingSeconds: Int = 0,
    val isGeneratingSpots: Boolean = false,
    val generationError: String? = null
) {
    val currentSpot: CampusSpot?
        get() = spots.getOrNull(currentRoundIndex)

    val isCompassHintActive: Boolean
        get() = hintRemainingSeconds > 0

    val showCompassHint: Boolean
        get() = isCompassHintActive

    val totalScore: Int
        get() = completedRounds.sumOf { it.score }

    val maxPossibleScore: Int
        get() = spots.size * GameConfig.MAX_SCORE
}

class DashboardViewModel(
    private val sessionManager: GameSessionManager
) : ViewModel() {

    companion object {
        const val VEHICLE_SPEED_THRESHOLD_MPS = GameSessionManager.VEHICLE_SPEED_THRESHOLD_MPS
    }

    val motionState: StateFlow<MotionState> = sessionManager.motionState
    val userPreferences: StateFlow<UserPreferences> = sessionManager.userPreferences
    val locationState: StateFlow<LocationUiState> = sessionManager.locationState
    val gameState: StateFlow<GameUiState> = sessionManager.gameState

    fun onPhotoDrag(deltaX: Float, photoWidth: Float) {
        sessionManager.onPhotoDrag(deltaX, photoWidth)
    }

    fun resetPan() {
        sessionManager.resetPan()
    }

    fun hasFineLocationPermission(): Boolean = sessionManager.hasFineLocationPermission()

    fun startLocationTracking() {
        sessionManager.startLocationTracking()
    }

    fun stopLocationTracking() {
        sessionManager.stopLocationTracking()
    }

    fun startNewGame() {
        sessionManager.startNewGame()
    }

    fun startNearbyGame(
        maxRadiusMeters: Double,
        onStarted: () -> Unit = {}
    ) {
        sessionManager.startNearbyGame(
            maxRadiusMeters = maxRadiusMeters,
            onStarted = onStarted
        )
    }

    fun returnToMenu() {
        sessionManager.returnToMenu()
    }

    fun activateCompassHint() {
        sessionManager.activateCompassHint()
    }

    fun toggleCompassHint() {
        sessionManager.activateCompassHint()
    }

    fun submitGuess(submissionType: SubmissionType = SubmissionType.MANUAL) {
        sessionManager.submitGuess(submissionType)
    }

    fun advanceRound() {
        sessionManager.advanceRound()
    }
}

class DashboardViewModelFactory(
    private val sessionManager: GameSessionManager
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DashboardViewModel(sessionManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}