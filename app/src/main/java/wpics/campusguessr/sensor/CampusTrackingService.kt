// David Peterson + Thanh Ho
package wpics.campusguessr.sensor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import wpics.campusguessr.MainActivity
import wpics.campusguessr.config.GameConfig
import wpics.campusguessr.data.local.AppDatabase
import wpics.campusguessr.data.local.GuessHistoryEntity
import wpics.campusguessr.data.local.SubmissionType
import wpics.campusguessr.ui.screens.dashboard.GamePhase

class CampusTrackingService : Service() {

    companion object {
        const val CHANNEL_ID = "campus_tracking_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "wpics.campusguessr.action.START"
        const val ACTION_STOP = "wpics.campusguessr.action.STOP"
        const val ACTION_SIMULATE_TRIGGER = "wpics.campusguessr.action.SIMULATE_TRIGGER"
        const val EXTRA_ROUND_TEXT = "extra_round_text"
        const val EXTRA_OPEN_DASHBOARD = "extra_open_dashboard"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var sessionManager: GameSessionManager
    private var observerJob: Job? = null
    @Volatile
    private var isSimulatingTrigger = false

    override fun onCreate() {
        super.onCreate()
        sessionManager = GameSessionManager.getInstance(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }

            ACTION_SIMULATE_TRIGGER -> {
                isSimulatingTrigger = true
                if (sessionManager.hasFineLocationPermission()) {
                    ensureForeground("Simulating background context trigger...")
                }
                simulateContextTrigger()
                return START_NOT_STICKY
            }

            else -> {
                val game = sessionManager.gameState.value
                if (game.phase != GamePhase.PLAYING || !sessionManager.hasFineLocationPermission()) {
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }

                val prefs = sessionManager.userPreferences.value
                val motion = sessionManager.motionState.value
                val loc = sessionManager.locationState.value
                val initialText = formatStatusText(
                    roundNumber = game.currentRoundIndex + 1,
                    totalRounds = game.spots.size.coerceAtLeast(GameConfig.ROUNDS_PER_GAME),
                    isSmartSubmitEnabled = prefs.isSmartSubmitEnabled,
                    thresholdSeconds = prefs.stillnessThresholdSeconds.coerceAtLeast(1),
                    stillSeconds = motion.stillDurationSeconds,
                    hasGpsFix = loc.latitude != null && loc.longitude != null,
                    vehicleFlagged = loc.vehicleDetectedFlag,
                    hintUsed = game.hintUsedInRound
                )

                if (!ensureForeground(initialText)) {
                    return START_NOT_STICKY
                }
                observeSession()
                return START_NOT_STICKY
            }
        }
    }

    private fun ensureForeground(contentText: String): Boolean {
        if (!sessionManager.hasFineLocationPermission()) {
            stopForegroundAndSelf()
            return false
        }
        return try {
            val notification = buildNotification(contentText)
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
            _isRunning.value = true
            true
        } catch (_: Exception) {
            stopForegroundAndSelf()
            false
        }
    }

    private fun observeSession() {
        if (observerJob?.isActive == true) return
        observerJob = serviceScope.launch {
            combine(
                sessionManager.gameState,
                sessionManager.userPreferences,
                sessionManager.motionState,
                sessionManager.locationState
            ) { game, prefs, motion, loc ->
                if (game.phase != GamePhase.PLAYING) {
                    null
                } else {
                    formatStatusText(
                        roundNumber = game.currentRoundIndex + 1,
                        totalRounds = game.spots.size.coerceAtLeast(GameConfig.ROUNDS_PER_GAME),
                        isSmartSubmitEnabled = prefs.isSmartSubmitEnabled,
                        thresholdSeconds = prefs.stillnessThresholdSeconds.coerceAtLeast(1),
                        stillSeconds = motion.stillDurationSeconds,
                        hasGpsFix = loc.latitude != null && loc.longitude != null,
                        vehicleFlagged = loc.vehicleDetectedFlag,
                        hintUsed = game.hintUsedInRound
                    )
                }
            }
                .distinctUntilChanged()
                .collect { statusText ->
                    if (statusText == null) {
                        if (!isSimulatingTrigger) {
                            stopForegroundAndSelf()
                        }
                    } else {
                        updateNotification(statusText)
                    }
                }
        }
    }

    private fun formatStatusText(
        roundNumber: Int,
        totalRounds: Int,
        isSmartSubmitEnabled: Boolean,
        thresholdSeconds: Int,
        stillSeconds: Float,
        hasGpsFix: Boolean,
        vehicleFlagged: Boolean,
        hintUsed: Boolean
    ): String {
        val roundLabel = "Round $roundNumber / $totalRounds"
        val flagsSuffix = buildString {
            if (hintUsed) append(" | Hint (0.9x)")
            if (vehicleFlagged) append(" | Vehicle flagged")
        }

        if (!hasGpsFix) {
            return "$roundLabel | Waiting for GPS fix...$flagsSuffix"
        }

        return if (isSmartSubmitEnabled) {
            val clampedSec = stillSeconds.toInt().coerceIn(0, thresholdSeconds)
            "$roundLabel | Auto-submit: $clampedSec / ${thresholdSeconds}s$flagsSuffix"
        } else {
            "$roundLabel | GPS active (Manual submit)$flagsSuffix"
        }
    }

    private fun simulateContextTrigger() {
        serviceScope.launch(Dispatchers.IO) {
            val dao = AppDatabase.getInstance(applicationContext).guessHistoryDao()
            dao.insertEntry(
                GuessHistoryEntity(
                    spotName = "Simulated Background Trigger",
                    distanceMeters = 14.2,
                    score = 5000,
                    submissionType = SubmissionType.DEBUG_SIMULATED,
                    vehicleFlagged = false,
                    hintUsed = false
                )
            )
            isSimulatingTrigger = false
            launch(Dispatchers.Main.immediate) {
                if (sessionManager.gameState.value.phase != GamePhase.PLAYING) {
                    stopForegroundAndSelf()
                }
            }
        }
    }

    private fun stopForegroundAndSelf() {
        observerJob?.cancel()
        observerJob = null
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Campus Tracking",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(contentText: String): Notification {
        val tapIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DASHBOARD, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("CampusGuessr Active")
            .setContentText(contentText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification(contentText: String) {
        if (!_isRunning.value) return
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        sessionManager.cancelActiveGame()
        stopForegroundAndSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        observerJob?.cancel()
        observerJob = null
        _isRunning.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}