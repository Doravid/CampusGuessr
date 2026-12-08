// David Peterson + Thanh Ho
package wpics.campusguessr.sensor

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import wpics.campusguessr.config.GameConfig
import wpics.campusguessr.data.local.AppDatabase
import wpics.campusguessr.data.local.GuessHistoryDao
import wpics.campusguessr.data.local.GuessHistoryEntity
import wpics.campusguessr.data.local.SubmissionType
import wpics.campusguessr.data.local.UserPreferences
import wpics.campusguessr.data.local.UserPreferencesRepo
import wpics.campusguessr.data.model.CampusSpot
import wpics.campusguessr.data.model.PerimeterSpotGenerator
import wpics.campusguessr.data.repository.CampusSpotRepository
import wpics.campusguessr.ui.screens.dashboard.GamePhase
import wpics.campusguessr.ui.screens.dashboard.GameUiState
import wpics.campusguessr.ui.screens.dashboard.LocationUiState
import wpics.campusguessr.ui.screens.dashboard.RoundSummary
import kotlin.time.Duration.Companion.milliseconds

/**
 * Single source of truth for active game rounds, sensor/GPS state, user preferences,
 * and foreground service lifecycle across all screens and background execution.
 */
class GameSessionManager private constructor(context: Context) {

    companion object {
        const val VEHICLE_SPEED_THRESHOLD_MPS = 7.5f

        @Volatile
        private var INSTANCE: GameSessionManager? = null

        fun getInstance(context: Context): GameSessionManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GameSessionManager(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }

    private val appContext: Context = context.applicationContext
    private val sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val motionSensing = MotionSensing(appContext)
    private val locationClient = LocationClient(appContext)
    private val spotRepository = CampusSpotRepository()
    private val historyDao: GuessHistoryDao = AppDatabase.getInstance(appContext).guessHistoryDao()
    private val preferencesRepo = UserPreferencesRepo(appContext)

    val motionState: StateFlow<MotionState> = motionSensing.motionState

    val userPreferences: StateFlow<UserPreferences> = preferencesRepo.userPreferencesFlow.stateIn(
        scope = sessionScope,
        started = SharingStarted.Eagerly,
        initialValue = UserPreferences(
            isDarkMode = false,
            isSmartSubmitEnabled = false,
            stillnessThresholdSeconds = 10
        )
    )

    private val _locationState = MutableStateFlow(LocationUiState())
    val locationState: StateFlow<LocationUiState> = _locationState.asStateFlow()

    private val _gameState = MutableStateFlow(GameUiState())
    val gameState: StateFlow<GameUiState> = _gameState.asStateFlow()

    private var locationJob: Job? = null
    private var stillnessTickerJob: Job? = null
    private val submitLock = Any()

    init {
        sessionScope.launch {
            userPreferences.collect { prefs ->
                motionSensing.stillnessDurationRequired =
                    prefs.stillnessThresholdSeconds.coerceAtLeast(1).toFloat()
            }
        }

        sessionScope.launch {
            combine(
                _gameState,
                userPreferences,
                motionSensing.motionState,
                _locationState
            ) { game, prefs, motion, loc ->
                val threshold = prefs.stillnessThresholdSeconds.coerceAtLeast(1)
                game.phase == GamePhase.PLAYING &&
                        prefs.isSmartSubmitEnabled &&
                        motion.stillDurationSeconds >= threshold &&
                        loc.latitude != null &&
                        loc.longitude != null
            }.collect { shouldAutoSubmit ->
                if (shouldAutoSubmit) {
                    submitGuess(SubmissionType.SMART_AUTO)
                }
            }
        }
    }

    fun hasFineLocationPermission(): Boolean = locationClient.hasFineLocationPermission()



    fun onPhotoDrag(deltaX: Float, photoWidth: Float) {
        motionSensing.onPhotoDrag(deltaX, photoWidth)
    }

    fun resetPan() {
        motionSensing.resetPan()
    }

    fun startLocationTracking() {
        if (locationJob?.isActive == true) return
        locationJob = sessionScope.launch {
            _locationState.update { it.copy(isTracking = true, errorMessage = null) }
            locationClient.getLocationUpdates()
                .catch { e ->
                    _locationState.update { it.copy(isTracking = false, errorMessage = e.message) }
                }
                .collect { data ->
                    _locationState.update { current ->
                        val flagged = current.vehicleDetectedFlag ||
                                (_gameState.value.phase == GamePhase.PLAYING &&
                                        data.speedMps > VEHICLE_SPEED_THRESHOLD_MPS)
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

    private fun beginActiveRoundTracking() {
        motionSensing.start()
        if (stillnessTickerJob?.isActive != true) {
            stillnessTickerJob = sessionScope.launch {
                while (isActive) {
                    delay(250L.milliseconds)
                    if (_gameState.value.phase == GamePhase.PLAYING) {
                        motionSensing.refreshStillnessElapsed()
                    }
                }
            }
        }
        startLocationTracking()
        syncCompassTarget()
        startTrackingServiceIfPermitted()
    }

    private fun endActiveRoundTracking() {
        stillnessTickerJob?.cancel()
        stillnessTickerJob = null
        motionSensing.stop()
        motionSensing.resetStillness()
        motionSensing.updateLocations(null, null)
        stopLocationTracking()
        stopTrackingService()
    }

    private fun startTrackingServiceIfPermitted() {
        if (!hasFineLocationPermission()) return
        val game = _gameState.value
        if (game.phase != GamePhase.PLAYING) return

        val roundNum = game.currentRoundIndex + 1
        val totalRounds = game.spots.size.coerceAtLeast(GameConfig.ROUNDS_PER_GAME)
        val intent = Intent(appContext, CampusTrackingService::class.java).apply {
            action = CampusTrackingService.ACTION_START
            putExtra(CampusTrackingService.EXTRA_ROUND_TEXT, "Round $roundNum / $totalRounds")
        }
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    private fun stopTrackingService() {
        runCatching {
            appContext.stopService(Intent(appContext, CampusTrackingService::class.java))
        }
    }

    fun startNewGame() {
        val roundSpots = spotRepository.getRandomRoundSpots(GameConfig.ROUNDS_PER_GAME)
        motionSensing.resetPan()
        motionSensing.resetStillness()
        _locationState.update { it.copy(vehicleDetectedFlag = false, errorMessage = null) }
        _gameState.value = GameUiState(
            phase = GamePhase.PLAYING,
            spots = roundSpots,
            currentRoundIndex = 0,
            completedRounds = emptyList(),
            showCompassHint = false,
            isGeneratingSpots = false,
            generationError = null
        )
        beginActiveRoundTracking()
    }

    fun startNearbyGame(
        maxRadiusMeters: Double,
        onStarted: () -> Unit = {}
    ) {
        if (_gameState.value.isGeneratingSpots) return
        startLocationTracking()
        sessionScope.launch {
            _gameState.update {
                it.copy(isGeneratingSpots = true, generationError = null)
            }
            val fix = withTimeoutOrNull(15_000L.milliseconds) {
                locationState.first { it.latitude != null && it.longitude != null }
            }
            val lat = fix?.latitude
            val lng = fix?.longitude
            if (lat == null || lng == null) {
                if (_gameState.value.phase != GamePhase.PLAYING) {
                    stopLocationTracking()
                }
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
                if (_gameState.value.phase != GamePhase.PLAYING) {
                    stopLocationTracking()
                }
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
            _locationState.update { it.copy(vehicleDetectedFlag = false, errorMessage = null) }
            _gameState.value = GameUiState(
                phase = GamePhase.PLAYING,
                spots = spots,
                currentRoundIndex = 0,
                completedRounds = emptyList(),
                showCompassHint = false,
                isGeneratingSpots = false,
                generationError = null
            )
            beginActiveRoundTracking()
            onStarted()
        }
    }

    fun returnToMenu() {
        cancelActiveGame()
    }

    fun cancelActiveGame() {
        endActiveRoundTracking()
        motionSensing.resetPan()
        _locationState.update { it.copy(vehicleDetectedFlag = false) }
        _gameState.value = GameUiState()
    }

    fun toggleCompassHint() {
        _gameState.update { it.copy(showCompassHint = !it.showCompassHint) }
    }

    fun submitGuess(submissionType: SubmissionType = SubmissionType.MANUAL) {
        val summary: RoundSummary
        val historyEntry: GuessHistoryEntity

        synchronized(submitLock) {
            val game = _gameState.value
            if (game.phase != GamePhase.PLAYING) return
            val spot = game.currentSpot ?: return
            val loc = _locationState.value
            val userLat = loc.latitude ?: return
            val userLng = loc.longitude ?: return

            val results = FloatArray(1)
            Location.distanceBetween(userLat, userLng, spot.targetLat, spot.targetLng, results)
            val distanceMeters = results[0].toDouble()
            val score = GameConfig.calculateScore(distanceMeters)
            val vehicleFlagged = loc.vehicleDetectedFlag

            summary = RoundSummary(
                roundNumber = game.currentRoundIndex + 1,
                spot = spot,
                guessLat = userLat,
                guessLng = userLng,
                distanceMeters = distanceMeters,
                score = score,
                submissionType = submissionType,
                vehicleFlagged = vehicleFlagged
            )

            historyEntry = GuessHistoryEntity(
                spotName = spot.name,
                distanceMeters = distanceMeters,
                score = score,
                submissionType = submissionType,
                vehicleFlagged = vehicleFlagged
            )

            _gameState.update { current ->
                current.copy(
                    phase = GamePhase.ROUND_RESULT,
                    completedRounds = current.completedRounds + summary
                )
            }
        }

        endActiveRoundTracking()

        sessionScope.launch(Dispatchers.IO) {
            historyDao.insertEntry(historyEntry)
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
            beginActiveRoundTracking()
        } else {
            endActiveRoundTracking()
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
}