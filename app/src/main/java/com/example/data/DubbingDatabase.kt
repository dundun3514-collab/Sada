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

@Entity(tableName = "dubbing_records")
data class DubbingRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val scriptPreview: String,
    val fullScript: String,
    val languageLabel: String,
    val voiceName: String,
    val vocalWeightLabel: String,
    val engineLabel: String,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val cueCount: Int,
    val createdAtMs: Long,
)

@Dao
interface DubbingDao {
    @Query("SELECT * FROM dubbing_records ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<DubbingRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DubbingRecord): Long

    @Query("DELETE FROM dubbing_records WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(entities = [DubbingRecord::class], version = 1, exportSchema = false)
abstract class DubbingDatabase : RoomDatabase() {
    abstract fun dubbingDao(): DubbingDao

    companion object {
        @Volatile
        private var instance: DubbingDatabase? = null

        fun getInstance(context: Context): DubbingDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DubbingDatabase::class.java,
                    "sada_dubbing.db",
                ).build().also { instance = it }
            }
    }
}
