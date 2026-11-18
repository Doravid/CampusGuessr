package wpics.campusguessr.sensor

// Accelerometer (10s stillness), Gyroscope (pan offset), Compass (azimuth)

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.GeomagneticField
import android.location.Location
import android.os.SystemClock

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.sqrt

data class MotionState(
    val panOffset: Float = 0f,
    val azimuth: Float = 0f,
    val relativeDirection: Float? = null,
    val accelerationMagnitude: Float = 0f,
    val stillDurationSeconds: Float = 0f,
    val isStationary: Boolean = false,
    val isStillFor10Seconds: Boolean = false
)

class MotionSensing(context: Context) : SensorEventListener {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE)
                as SensorManager

    private val gyroscope =
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val rotationVector =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val linearAcceleration =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    // Observable sensor state
    private val _motionState = MutableStateFlow(MotionState())
    val motionState: StateFlow<MotionState> = _motionState.asStateFlow()

    // Current locations for compass calculations
    private var currentLocation: Location? = null
    private var targetLocation: Location? = null

    // Gyroscope
    private var lastGyroTimestamp = 0L
    private val gyroPanSensitivity = 1.5f

    // Compass
    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val compassAlpha = 0.15f
    private var filteredAzimuth: Float? = null

    // Stillness detection
    private val stillnessThreshold = 0.35f
    private val stillnessDurationRequired = 10f
    private var stillnessStartTime = 0L

    // Sensor availability
    val hasGyroscope: Boolean
        get() = gyroscope != null

    val hasCompass: Boolean
        get() = rotationVector != null

    val hasLinearAcceleration: Boolean
        get() = linearAcceleration != null

    /**
     * Start listening to all available sensors.
     */
    fun start() {
        gyroscope?.let {
            sensorManager.registerListener(
                this, it, SensorManager.SENSOR_DELAY_GAME
            )
        }

        rotationVector?.let {
            sensorManager.registerListener(
                this, it, SensorManager.SENSOR_DELAY_GAME
            )
        }

        linearAcceleration?.let {
            sensorManager.registerListener(
                this, it, SensorManager.SENSOR_DELAY_GAME
            )
        }

        lastGyroTimestamp = 0L
    }

    /**
     * Stop listening when the game is no longer active.
     */
    fun stop() {
        sensorManager.unregisterListener(this)
        lastGyroTimestamp = 0L
    }

    /**
     * Update the current and target locations.
     */
    fun updateLocations(
        current: Location?,
        target: Location?
    ) {
        currentLocation = current
        targetLocation = target

        updateRelativeDirection()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        when (event.sensor.type) {

            Sensor.TYPE_GYROSCOPE -> {
                processGyroscope(event)
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
                processCompass(event)
            }

            Sensor.TYPE_LINEAR_ACCELERATION -> {
                processLinearAcceleration(event)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not required for current implementation.
    }

    // --------------------------------------------------
    // 1. GYROSCOPE: Horizontal photo panning
    // --------------------------------------------------

    private fun processGyroscope(event: SensorEvent) {

        val timestamp = event.timestamp

        if (lastGyroTimestamp == 0L) {
            lastGyroTimestamp = timestamp
            return
        }

        val deltaTime =
            (timestamp - lastGyroTimestamp) / 1_000_000_000f

        lastGyroTimestamp = timestamp

        // Z-axis = rotation around the device's perpendicular axis
        // (appropriate for a phone held upright in portrait).
        val angularVelocityZ = event.values[1]

        // Integrate angular velocity over elapsed time.
        val deltaAngle = angularVelocityZ * deltaTime

        // Convert rotation into normalized photo pan movement.
        val normalizedDelta =
            (deltaAngle / PI.toFloat()) * gyroPanSensitivity

        val newPanOffset = (
                _motionState.value.panOffset + normalizedDelta
                ).coerceIn(-1f, 1f)

        _motionState.value = _motionState.value.copy(
            panOffset = newPanOffset
        )
    }

    /**
     * Reset the photo to its initial position.
     */
    fun resetPan() {
        _motionState.value = _motionState.value.copy(
            panOffset = 0f
        )
    }

    /**
     * Touch-drag fallback when gyroscope is unavailable.
     *
     * deltaX: horizontal drag distance in pixels.
     * photoWidth: width of the photo in pixels.
     */
    fun onPhotoDrag(deltaX: Float, photoWidth: Float) {

        if (photoWidth <= 0f) return

        val normalizedDelta = (deltaX / photoWidth) * 2f

        val newPanOffset = (
                _motionState.value.panOffset + normalizedDelta
                ).coerceIn(-1f, 1f)

        _motionState.value = _motionState.value.copy(
            panOffset = newPanOffset
        )
    }

    // --------------------------------------------------
    // 2. COMPASS: Azimuth and relative target direction
    // --------------------------------------------------

    private fun processCompass(event: SensorEvent) {

        SensorManager.getRotationMatrixFromVector(
            rotationMatrix,
            event.values
        )

        SensorManager.getOrientation(
            rotationMatrix,
            orientationAngles
        )

        // Azimuth: direction the phone is facing relative to magnetic north.
        val rawAzimuth = Math.toDegrees(
            orientationAngles[0].toDouble()
        ).toFloat()

        // Normalize to [0, 360).
        val normalizedAzimuth = normalize360(rawAzimuth)

        // Circular low-pass filter to avoid the 359° -> 0° problem.
        val previousAzimuth = filteredAzimuth

        filteredAzimuth = if (previousAzimuth == null) {
            normalizedAzimuth
        } else {
            normalize360(
                previousAzimuth +
                        normalize180(normalizedAzimuth - previousAzimuth) *
                        compassAlpha
            )
        }

        _motionState.value = _motionState.value.copy(
            azimuth = filteredAzimuth!!
        )

        updateRelativeDirection()
    }

    /**
     * Calculate the angle between the phone's heading
     * and the bearing from the current location to the target.
     */
    private fun updateRelativeDirection() {

        val current = currentLocation ?: return
        val target = targetLocation ?: return
        val azimuth = filteredAzimuth ?: return

        val targetBearing = current.bearingTo(target)

        // Positive = clockwise/right of current heading.
        // Negative = counterclockwise/left of current heading.
        val field = GeomagneticField(
            current.latitude.toFloat(),
            current.longitude.toFloat(),
            current.altitude.toFloat(),
            System.currentTimeMillis()
        )

        val trueAzimuth = normalize360(
            azimuth + field.declination
        )

        val relativeAngle = normalize180(
            targetBearing - trueAzimuth
        )
        _motionState.value = _motionState.value.copy(
            relativeDirection = relativeAngle
        )


    }

    private fun normalize360(angle: Float): Float {
        return ((angle % 360f) + 360f) % 360f
    }

    private fun normalize180(angle: Float): Float {
        return ((angle + 180f) % 360f + 360f) % 360f - 180f
    }

    // --------------------------------------------------
    // 3. LINEAR ACCELERATION: Stillness detection
    // --------------------------------------------------

    private fun processLinearAcceleration(event: SensorEvent) {

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        // Magnitude of linear acceleration (m/s²).
        val magnitude = sqrt(
            x * x + y * y + z * z
        )

        val now = SystemClock.elapsedRealtimeNanos()

        if (magnitude < stillnessThreshold) {

            // Start timer when stillness is first detected.
            if (stillnessStartTime == 0L) {
                stillnessStartTime = now
            }

            val elapsedSeconds =
                (now - stillnessStartTime) / 1_000_000_000f

            _motionState.value = _motionState.value.copy(
                accelerationMagnitude = magnitude,
                stillDurationSeconds = elapsedSeconds,
                isStationary = true,
                isStillFor10Seconds =
                    elapsedSeconds >= stillnessDurationRequired
            )

        } else {

            // Movement detected: reset consecutive stillness timer.
            stillnessStartTime = 0L

            _motionState.value = _motionState.value.copy(
                accelerationMagnitude = magnitude,
                stillDurationSeconds = 0f,
                isStationary = false,
                isStillFor10Seconds = false
            )
        }
    }

    /**
     * Reset stillness timer manually.
     */
    fun resetStillness() {
        stillnessStartTime = 0L

        _motionState.value = _motionState.value.copy(
            stillDurationSeconds = 0f,
            isStationary = false,
            isStillFor10Seconds = false
        )
    }
}