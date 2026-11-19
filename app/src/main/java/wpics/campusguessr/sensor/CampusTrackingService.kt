package wpics.campusguessr.sensor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import wpics.campusguessr.data.local.AppDatabase
import wpics.campusguessr.data.local.GuessHistoryEntity
import wpics.campusguessr.data.local.SubmissionType

class CampusTrackingService : Service() {

    companion object {
        const val CHANNEL_ID = "campus_tracking_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "wpics.campusguessr.action.START"
        const val ACTION_STOP = "wpics.campusguessr.action.STOP"
        const val ACTION_SIMULATE_TRIGGER = "wpics.campusguessr.action.SIMULATE_TRIGGER"
        const val EXTRA_ROUND_TEXT = "extra_round_text"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var locationClient: LocationClient
    private lateinit var motionSensing: MotionSensing
    private var sensorJob: Job? = null
    private var locationJob: Job? = null
    private var roundText: String = "Round 1 / 3"

    override fun onCreate() {
        super.onCreate()
        locationClient = LocationClient(applicationContext)
        motionSensing = MotionSensing(applicationContext)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SIMULATE_TRIGGER -> {
                ensureForeground("Simulating background context trigger...")
                simulateContextTrigger()
                return START_STICKY
            }
            else -> {
                roundText = intent?.getStringExtra(EXTRA_ROUND_TEXT) ?: roundText
                ensureForeground("$roundText | Stillness: 0 / 10s")
                startTracking()
                return START_STICKY
            }
        }
    }

    private fun ensureForeground(contentText: String) {
        val notification = buildNotification(contentText)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        )
        _isRunning.value = true
    }

    private fun startTracking() {
        if (sensorJob?.isActive == true) return
        motionSensing.start()

        locationJob = serviceScope.launch {
            locationClient.getLocationUpdates()
                .catch { }
                .collect { }
        }

        sensorJob = serviceScope.launch {
            var lastReportedSecond = -1
            motionSensing.motionState.collect { state ->
                val sec = state.stillDurationSeconds.toInt().coerceAtMost(10)
                if (sec != lastReportedSecond) {
                    lastReportedSecond = sec
                    val status = if (state.isStillFor10Seconds) {
                        "$roundText | Stillness: 10 / 10s (Ready)"
                    } else {
                        "$roundText | Stillness: $sec / 10s"
                    }
                    updateNotification(status)
                }
            }
        }
    }

    private fun simulateContextTrigger() {
        serviceScope.launch {
            val dao = AppDatabase.getInstance(applicationContext).guessHistoryDao()
            dao.insertEntry(
                GuessHistoryEntity(
                    spotName = "Simulated Background Trigger",
                    distanceMeters = 14.2,
                    score = 5000,
                    submissionType = SubmissionType.DEBUG_SIMULATED,
                    vehicleFlagged = false
                )
            )
            updateNotification("$roundText | Logged simulated trigger to History")
        }
    }

    private fun stopTracking() {
        sensorJob?.cancel()
        locationJob?.cancel()
        motionSensing.stop()
        _isRunning.value = false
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
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("CampusGuessr Active")
            .setContentText(contentText)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(contentText: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    override fun onDestroy() {
        stopTracking()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}