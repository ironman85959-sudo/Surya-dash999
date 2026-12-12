package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Surya Runner",
    val coins: Long = 150L,
    val highScore: Long = 0L,
    val bestDistanceMeters: Long = 0L,
    val totalRuns: Long = 0L,
    val selectedRunnerId: String = "aarav",
    val unlockedRunnerIdsCsv: String = "aarav",
    val magnetLevel: Long = 1L,
    val shieldLevel: Long = 1L,
    val boostLevel: Long = 1L,
    val multiplierLevel: Long = 1L,
    val completedMissionIdsCsv: String = "",
    val tiltEnabled: Boolean = false,
    val soundEnabled: Boolean = true
)

@Entity(tableName = "run_history")
data class RunHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val score: Long,
    val distanceMeters: Long,
    val coinsCollected: Long,
    val runnerId: String,
    val realmShifts: Long,
    val endedReason: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface SuryaDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Query("SELECT * FROM run_history ORDER BY createdAtMillis DESC LIMIT 20")
    fun observeRecentRuns(): Flow<List<RunHistoryEntity>>

    @Query("SELECT * FROM run_history ORDER BY score DESC LIMIT 25")
    fun observeTopRuns(): Flow<List<RunHistoryEntity>>

    @Insert
    suspend fun insertRun(run: RunHistoryEntity)
}

@Database(
    entities = [PlayerProfileEntity::class, RunHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SuryaDatabase : RoomDatabase() {
    abstract fun suryaDao(): SuryaDao

    companion object {
        @Volatile
        private var instance: SuryaDatabase? = null

        fun getInstance(context: Context): SuryaDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SuryaDatabase::class.java,
                    "surya_dash_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
