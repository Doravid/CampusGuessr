package wpics.campusguessr.ui.screens.dashboard

import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import wpics.campusguessr.sensor.MotionSensing
import wpics.campusguessr.sensor.MotionState

class DashboardViewModel(
    private val motionSensing: MotionSensing
) : ViewModel() {

    val motionState: StateFlow<MotionState> =
        motionSensing.motionState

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

    override fun onCleared() {
        super.onCleared()
        motionSensing.stop()
    }
}

class DashboardViewModelFactory(
    private val motionSensing: MotionSensing
) : ViewModelProvider.Factory {

    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {
        if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DashboardViewModel(motionSensing) as T
        }

        throw IllegalArgumentException("Unknown ViewModel class")
    }
}