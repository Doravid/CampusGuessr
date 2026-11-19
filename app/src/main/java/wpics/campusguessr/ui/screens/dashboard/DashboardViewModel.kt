package wpics.campusguessr.ui.screens.dashboard

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import wpics.campusguessr.sensor.LocationClient
import wpics.campusguessr.sensor.MotionSensing
import wpics.campusguessr.sensor.MotionState

data class LocationUiState(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMps: Float = 0f,
    val vehicleDetectedFlag: Boolean = false,
    val isTracking: Boolean = false,
    val errorMessage: String? = null
)

class DashboardViewModel(
    private val motionSensing: MotionSensing,
    private val locationClient: LocationClient
) : ViewModel() {

    companion object {
        const val VEHICLE_SPEED_THRESHOLD_MPS = 7.5f
    }

    val motionState: StateFlow<MotionState> = motionSensing.motionState

    private val _locationState = MutableStateFlow(LocationUiState())
    val locationState: StateFlow<LocationUiState> = _locationState.asStateFlow()

    private var locationJob: Job? = null

    fun startSensors() {
        motionSensing.start()
    }

    fun stopSensors() {
        motionSensing.stop()
    }

    fun updateLocations(
        current: Location?,
        target: Location?
    ) {
        motionSensing.updateLocations(current, target)
    }

    fun resetPan() {
        motionSensing.resetPan()
    }

    fun onPhotoDrag(deltaX: Float, photoWidth: Float) {
        motionSensing.onPhotoDrag(deltaX, photoWidth)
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
                                data.speedMps > VEHICLE_SPEED_THRESHOLD_MPS
                        current.copy(
                            latitude = data.latitude,
                            longitude = data.longitude,
                            accuracyMeters = data.accuracyMeters,
                            speedMps = data.speedMps,
                            vehicleDetectedFlag = flagged
                        )
                    }
                }
        }
    }

    fun stopLocationTracking() {
        locationJob?.cancel()
        locationJob = null
        _locationState.update { it.copy(isTracking = false) }
    }

    fun simulateSpeedSpike(speedMps: Float = 10.0f) {
        _locationState.update { current ->
            val flagged = current.vehicleDetectedFlag || speedMps > VEHICLE_SPEED_THRESHOLD_MPS
            current.copy(
                speedMps = speedMps,
                vehicleDetectedFlag = flagged
            )
        }
    }

    fun resetVehicleFlag() {
        _locationState.update { it.copy(vehicleDetectedFlag = false, speedMps = 0f) }
    }

    override fun onCleared() {
        super.onCleared()
        motionSensing.stop()
        locationJob?.cancel()
    }
}

class DashboardViewModelFactory(
    private val motionSensing: MotionSensing,
    private val locationClient: LocationClient
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {
        if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DashboardViewModel(motionSensing, locationClient) as T
        }

        throw IllegalArgumentException("Unknown ViewModel class")
    }
}