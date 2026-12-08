// David Peterson + Thanh Ho
package wpics.campusguessr.sensor

// Linear Acceleration (configurable stillness), Gyroscope (pan offset), Compass (true-north bearing)

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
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

    private val appContext = context.applicationContext

    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val gyroscope =
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val rotationVector =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val linearAcceleration =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)

    // Fallback raw accelerometer if composite TYPE_LINEAR_ACCELERATION is absent
    private val accelerometerFallback =
        if (linearAcceleration == null) {
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else {
            null
        }

    private val gravityEstimate = FloatArray(3)
    private var hasGravitySeed = false
    private var isListening = false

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
    private val adjustedRotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val compassAlpha = 0.15f
    private var filteredAzimuth: Float? = null

    // Stillness detection (0.95 m/s² absorbs natural in-hand micro-tremor while catching steps)
    private val stillnessThreshold = 0.95f
    @Volatile
    var stillnessDurationRequired: Float = 10f
    private var stillnessStartTime = 0L

    // Sensor availability
    val hasGyroscope: Boolean
        get() = gyroscope != null

    val hasCompass: Boolean
        get() = rotationVector != null

    val hasLinearAcceleration: Boolean
        get() = linearAcceleration != null || accelerometerFallback != null

    /**
     * Start listening to all available sensors.
     */
    fun start() {
        if (isListening) return
        isListening = true
        hasGravitySeed = false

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

        if (linearAcceleration != null) {
            sensorManager.registerListener(
                this, linearAcceleration, SensorManager.SENSOR_DELAY_GAME
            )
        } else {
            accelerometerFallback?.let {
                sensorManager.registerListener(
                    this, it, SensorManager.SENSOR_DELAY_GAME
                )
            }
        }

        lastGyroTimestamp = 0L
    }

    /**
     * Stop listening when the active round is no longer playing.
     */
    fun stop() {
        if (!isListening) return
        isListening = false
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
                updateStillnessFromLinearAccel(
                    event.values[0],
                    event.values[1],
                    event.values[2]
                )
            }

            Sensor.TYPE_ACCELEROMETER -> {
                processAccelerometerFallback(event)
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

        val angularVelocityZ = event.values[1]
        val deltaAngle = angularVelocityZ * deltaTime
        val normalizedDelta =
            (deltaAngle / PI.toFloat()) * gyroPanSensitivity

        val newPanOffset = (
                _motionState.value.panOffset + normalizedDelta
                ).coerceIn(-1f, 1f)

        _motionState.value = _motionState.value.copy(
            panOffset = newPanOffset
        )
    }

    fun resetPan() {
        _motionState.value = _motionState.value.copy(
            panOffset = 0f
        )
    }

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

        @Suppress("DEPRECATION")
        val displayRotation = windowManager.defaultDisplay?.rotation ?: Surface.ROTATION_0
        val matrixToUse = when (displayRotation) {
            Surface.ROTATION_90 -> {
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_Y,
                    SensorManager.AXIS_MINUS_X,
                    adjustedRotationMatrix
                )
                adjustedRotationMatrix
            }
            Surface.ROTATION_180 -> {
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_MINUS_X,
                    SensorManager.AXIS_MINUS_Y,
                    adjustedRotationMatrix
                )
                adjustedRotationMatrix
            }
            Surface.ROTATION_270 -> {
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_MINUS_Y,
                    SensorManager.AXIS_X,
                    adjustedRotationMatrix
                )
                adjustedRotationMatrix
            }
            else -> rotationMatrix
        }

        SensorManager.getOrientation(
            matrixToUse,
            orientationAngles
        )

        // Azimuth: direction the top of the screen is facing relative to magnetic north.
        val rawAzimuth = Math.toDegrees(
            orientationAngles[0].toDouble()
        ).toFloat()

        // Normalize to [0, 360).
        val normalizedAzimuth = normalize360(rawAzimuth)

        // Circular low-pass filter to avoid the 359° -> 0° jump.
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
     * Calculate the angle between the phone's true-north heading
     * and the bearing from the current location to the target.
     */
    private fun updateRelativeDirection() {
        val current = currentLocation
        val target = targetLocation
        val azimuth = filteredAzimuth
        if (current == null || target == null || azimuth == null) {
            if (_motionState.value.relativeDirection != null) {
                _motionState.value = _motionState.value.copy(relativeDirection = null)
            }
            return
        }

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

    private fun processAccelerometerFallback(event: SensorEvent) {
        val alpha = 0.8f
        if (!hasGravitySeed) {
            gravityEstimate[0] = event.values[0]
            gravityEstimate[1] = event.values[1]
            gravityEstimate[2] = event.values[2]
            hasGravitySeed = true
        } else {
            gravityEstimate[0] = alpha * gravityEstimate[0] + (1f - alpha) * event.values[0]
            gravityEstimate[1] = alpha * gravityEstimate[1] + (1f - alpha) * event.values[1]
            gravityEstimate[2] = alpha * gravityEstimate[2] + (1f - alpha) * event.values[2]
        }
        updateStillnessFromLinearAccel(
            event.values[0] - gravityEstimate[0],
            event.values[1] - gravityEstimate[1],
            event.values[2] - gravityEstimate[2]
        )
    }

    private fun updateStillnessFromLinearAccel(x: Float, y: Float, z: Float) {
        val magnitude = sqrt(x * x + y * y + z * z)
        val now = SystemClock.elapsedRealtimeNanos()

        if (magnitude < stillnessThreshold) {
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
     * Keeps stillness duration advancing smoothly even if the OS or emulator
     * throttles/batches identical 0 m/s² sensor events while motionless or screen-off.
     */
    fun refreshStillnessElapsed() {
        val start = stillnessStartTime
        if (!isListening || start == 0L || !_motionState.value.isStationary) return

        val elapsedSeconds = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000_000f
        _motionState.value = _motionState.value.copy(
            stillDurationSeconds = elapsedSeconds,
            isStillFor10Seconds = elapsedSeconds >= stillnessDurationRequired
        )
    }

    fun resetStillness() {
        stillnessStartTime = 0L

        _motionState.value = _motionState.value.copy(
            stillDurationSeconds = 0f,
            isStationary = false,
            isStillFor10Seconds = false
        )
    }
}