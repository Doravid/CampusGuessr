// David Peterson + Thanh Ho
package wpics.campusguessr.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SubmissionType {
    MANUAL,
    SMART_AUTO,
    DEBUG_SIMULATED
}

@Entity(tableName = "guess_history")
data class GuessHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val spotName: String,
    val distanceMeters: Double,
    val score: Int,
    val submissionType: SubmissionType,
    val vehicleFlagged: Boolean,
    val hintUsed: Boolean = false
)