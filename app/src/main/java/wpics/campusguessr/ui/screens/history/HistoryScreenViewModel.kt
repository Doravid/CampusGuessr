// David Peterson + Thanh Ho
package wpics.campusguessr.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import wpics.campusguessr.data.local.GuessHistoryDao
import wpics.campusguessr.data.local.GuessHistoryEntity
import wpics.campusguessr.data.local.SubmissionType

class HistoryScreenViewModel(private val dao: GuessHistoryDao) : ViewModel() {
    val historyList: StateFlow<List<GuessHistoryEntity>> = dao.getAllHistory().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun addTestEntry(vehicleFlagged: Boolean) {
        viewModelScope.launch {
            dao.insertEntry(
                GuessHistoryEntity(
                    spotName = if (vehicleFlagged) "Foisie Innovation Studio" else "Higgins House",
                    distanceMeters = if (vehicleFlagged) 12.4 else 42.8,
                    score = if (vehicleFlagged) 5000 else 3380,
                    submissionType = SubmissionType.DEBUG_SIMULATED,
                    vehicleFlagged = vehicleFlagged
                )
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            dao.clearAll()
        }
    }
}

class HistoryViewModelFactory(private val dao: GuessHistoryDao) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return HistoryScreenViewModel(dao) as T
    }
}