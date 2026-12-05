package wpics.campusguessr.ui.screens.dashboard

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import wpics.campusguessr.config.GameConfig
import wpics.campusguessr.data.local.GuessHistoryDao
import wpics.campusguessr.data.local.GuessHistoryEntity
import wpics.campusguessr.data.local.SubmissionType
import wpics.campusguessr.data.local.UserPreferences
import wpics.campusguessr.data.local.UserPreferencesRepo
import wpics.campusguessr.data.model.CampusSpot
import wpics.campusguessr.data.model.PerimeterSpotGenerator
import wpics.campusguessr.data.repository.CampusSpotRepository
import wpics.campusguessr.sensor.LocationClient
import wpics.campusguessr.sensor.MotionSensing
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
    val vehicleFlagged: Boolean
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
    val showCompassHint: Boolean = false,
    val isGeneratingSpots: Boolean = false,
    val generationError: String? = null
) {
    val currentSpot: CampusSpot?
        get() = spots.getOrNull(currentRoundIndex)

    val totalScore: Int
        get() = completedRounds.sumOf { it.score }

    val maxPossibleScore: Int
        get() = spots.size * GameConfig.MAX_SCORE
}

class DashboardViewModel(
    private val motionSensing: MotionSensing,
    private val locationClient: LocationClient,
    private val spotRepository: CampusSpotRepository,
    private val historyDao: GuessHistoryDao,
    private val preferencesRepo: UserPreferencesRepo
) : ViewModel() {

    companion object {
        const val VEHICLE_SPEED_THRESHOLD_MPS = 7.5f
    }

    val motionState: StateFlow<MotionState> = motionSensing.motionState

    val userPreferences: StateFlow<UserPreferences> = preferencesRepo.userPreferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences(false, false, 10)
    )

    private val _locationState = MutableStateFlow(LocationUiState())
    val locationState: StateFlow<LocationUiState> = _locationState.asStateFlow()

    private val _gameState = MutableStateFlow(GameUiState())
    val gameState: StateFlow<GameUiState> = _gameState.asStateFlow()

    private var locationJob: Job? = null

    init {
        viewModelScope.launch {
            motionSensing.motionState.collect { motion ->
                val game = _gameState.value
                val prefs = userPreferences.value
                val loc = _locationState.value
                if (
                    game.phase == GamePhase.PLAYING &&
                    prefs.isSmartSubmitEnabled &&
                    motion.stillDurationSeconds >= prefs.stillnessThresholdSeconds &&
                    loc.latitude != null &&
                    loc.longitude != null
                ) {
                    submitGuess(SubmissionType.SMART_AUTO)
                }
            }
        }
    }

    fun startSensors() {
        motionSensing.start()
    }

    fun stopSensors() {
        motionSensing.stop()
    }

    fun onPhotoDrag(deltaX: Float, photoWidth: Float) {
        motionSensing.onPhotoDrag(deltaX, photoWidth)
    }

    fun resetPan() {
        motionSensing.resetPan()
    }

    fun hasFineLocationPermission(): Boolean = locationClient.hasFineLocationPermission()

    fun startLocationTracking() {
        if (locationJob?.isActive == true) return
        locationJob = viewModelScope.launch {
            _locationState.update { it.copy(isTracking = true, errorMessage = null) }
            locationClient.getLocationUpdates()
                .catch { e ->
                    _locationState.update { it.copy(isTracking = false, errorMessage = e.message) }
                }
                .collect { data ->
                    _locationState.update { current ->
                        val flagged = current.vehicleDetectedFlag ||
                                (_gameState.value.phase == GamePhase.PLAYING && data.speedMps > VEHICLE_SPEED_THRESHOLD_MPS)
                        current.copy(
                            latitude = data.latitude,
                            longitude = data.longitude,
                            accuracyMeters = data.accuracyMeters,
                            speedMps = data.speedMps,
                            vehicleDetectedFlag = flagged
                        )
                    }
                    syncCompassTarget()
                }
        }
    }

    fun stopLocationTracking() {
        locationJob?.cancel()
        locationJob = null
        _locationState.update { it.copy(isTracking = false) }
    }

    fun startNewGame() {
        val roundSpots = spotRepository.getRandomRoundSpots(GameConfig.ROUNDS_PER_GAME)
        motionSensing.resetPan()
        motionSensing.resetStillness()
        _locationState.update { it.copy(vehicleDetectedFlag = false) }
        _gameState.value = GameUiState(
            phase = GamePhase.PLAYING,
            spots = roundSpots,
            currentRoundIndex = 0,
            completedRounds = emptyList(),
            showCompassHint = false,
            isGeneratingSpots = false,
            generationError = null
        )
        startLocationTracking()
        syncCompassTarget()
    }

    fun startNearbyGame(
        maxRadiusMeters: Double,
        onStarted: () -> Unit = {}
    ) {
        if (_gameState.value.isGeneratingSpots) return
        startLocationTracking()
        viewModelScope.launch {
            _gameState.update {
                it.copy(isGeneratingSpots = true, generationError = null)
            }
            val fix = withTimeoutOrNull(15_000L) {
                locationState.first { it.latitude != null && it.longitude != null }
            }
            val lat = fix?.latitude
            val lng = fix?.longitude
            if (lat == null || lng == null) {
                _gameState.update {
                    it.copy(
                        isGeneratingSpots = false,
                        generationError = "Unable to get a GPS fix. Step closer to a window or go outside and try again."
                    )
                }
                return@launch
            }

            val minRadius = (maxRadiusMeters * 0.25).coerceAtLeast(50.0)
            val generated = PerimeterSpotGenerator.generateSpots(
                centerLat = lat,
                centerLng = lng,
                count = GameConfig.ROUNDS_PER_GAME,
                minRadiusMeters = minRadius,
                maxRadiusMeters = maxRadiusMeters
            )

            if (generated.isEmpty()) {
                _gameState.update {
                    it.copy(
                        isGeneratingSpots = false,
                        generationError = "No outdoor Street View spots found within ${maxRadiusMeters.toInt()}m. Try increasing the radius."
                    )
                }
                return@launch
            }

            val spots = generated.map { spot ->
                CampusSpot(
                    id = spot.id,
                    name = spot.name,
                    imageResId = null,
                    targetLat = spot.targetLat,
                    targetLng = spot.targetLng,
                    panoId = spot.panoId
                )
            }

            motionSensing.resetPan()
            motionSensing.resetStillness()
            _locationState.update { it.copy(vehicleDetectedFlag = false) }
            _gameState.value = GameUiState(
                phase = GamePhase.PLAYING,
                spots = spots,
                currentRoundIndex = 0,
                completedRounds = emptyList(),
                showCompassHint = false,
                isGeneratingSpots = false,
                generationError = null
            )
            syncCompassTarget()
            onStarted()
        }
    }

    fun returnToMenu() {
        motionSensing.resetPan()
        motionSensing.resetStillness()
        _locationState.update { it.copy(vehicleDetectedFlag = false) }
        _gameState.value = GameUiState()
    }

    fun toggleCompassHint() {
        _gameState.update { it.copy(showCompassHint = !it.showCompassHint) }
    }

    fun submitGuess(submissionType: SubmissionType = SubmissionType.MANUAL) {
        val game = _gameState.value
        val spot = game.currentSpot ?: return
        val loc = _locationState.value
        val userLat = loc.latitude ?: return
        val userLng = loc.longitude ?: return

        if (game.phase != GamePhase.PLAYING) return

        val results = FloatArray(1)
        Location.distanceBetween(userLat, userLng, spot.targetLat, spot.targetLng, results)
        val distanceMeters = results[0].toDouble()
        val score = GameConfig.calculateScore(distanceMeters)
        val vehicleFlagged = loc.vehicleDetectedFlag

        val summary = RoundSummary(
            roundNumber = game.currentRoundIndex + 1,
            spot = spot,
            guessLat = userLat,
            guessLng = userLng,
            distanceMeters = distanceMeters,
            score = score,
            submissionType = submissionType,
            vehicleFlagged = vehicleFlagged
        )

        motionSensing.resetStillness()

        _gameState.update { current ->
            current.copy(
                phase = GamePhase.ROUND_RESULT,
                completedRounds = current.completedRounds + summary
            )
        }

        viewModelScope.launch {
            historyDao.insertEntry(
                GuessHistoryEntity(
                    spotName = spot.name,
                    distanceMeters = distanceMeters,
                    score = score,
                    submissionType = submissionType,
                    vehicleFlagged = vehicleFlagged
                )
            )
        }
    }

    fun advanceRound() {
        val game = _gameState.value
        val nextIndex = game.currentRoundIndex + 1
        motionSensing.resetPan()
        motionSensing.resetStillness()
        _locationState.update { it.copy(vehicleDetectedFlag = false) }

        if (nextIndex < game.spots.size) {
            _gameState.update {
                it.copy(
                    phase = GamePhase.PLAYING,
                    currentRoundIndex = nextIndex,
                    showCompassHint = false
                )
            }
            syncCompassTarget()
        } else {
            _gameState.update { it.copy(phase = GamePhase.GAME_SUMMARY) }
        }
    }

    private fun syncCompassTarget() {
        val loc = _locationState.value
        val spot = _gameState.value.currentSpot
        if (loc.latitude == null || loc.longitude == null || spot == null) {
            motionSensing.updateLocations(null, null)
            return
        }
        val currentLocation = Location("gps").apply {
            latitude = loc.latitude
            longitude = loc.longitude
        }
        val targetLocation = Location("target").apply {
            latitude = spot.targetLat
            longitude = spot.targetLng
        }
        motionSensing.updateLocations(currentLocation, targetLocation)
    }

    override fun onCleared() {
        super.onCleared()
        motionSensing.stop()
        locationJob?.cancel()
    }
}

class DashboardViewModelFactory(
    private val motionSensing: MotionSensing,
    private val locationClient: LocationClient,
    private val spotRepository: CampusSpotRepository,
    private val historyDao: GuessHistoryDao,
    private val preferencesRepo: UserPreferencesRepo
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {
        if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DashboardViewModel(
                motionSensing,
                locationClient,
                spotRepository,
                historyDao,
                preferencesRepo
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}