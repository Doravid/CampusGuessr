package wpics.campusguessr.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GuessHistoryDao {
    @Query("SELECT * FROM guess_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<GuessHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: GuessHistoryEntity)

    @Query("DELETE FROM guess_history")
    suspend fun clearAll()
}