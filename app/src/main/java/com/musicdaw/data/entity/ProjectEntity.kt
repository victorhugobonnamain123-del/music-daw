package com.musicdaw.data.entity

import androidx.room.*
import com.musicdaw.domain.model.TrackType
import kotlinx.serialization.Serializable

@Entity(tableName = "projects")
@Serializable
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val tempo: Double = 120.0,
    val timeSignatureNum: Int = 4,
    val timeSignatureDen: Int = 4,
    val masterVolume: Float = 1.0f,
    // JSON serialized tracks data
    val tracksJson: String = "[]"
)

@Entity(tableName = "tracks")
@Serializable
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val trackIndex: Int,
    val name: String,
    val type: TrackType = TrackType.AUDIO,
    val isMuted: Boolean = false,
    val isSoloed: Boolean = false,
    val isArmed: Boolean = false,
    val volume: Float = 1.0f,
    val pan: Float = 0.0f,
    val color: Int = 0xFF2196F3,
    // Audio specific
    val audioFilePath: String? = null,
    val audioStartFrame: Long = 0,
    val audioLengthFrames: Long = 0,
    // MIDI specific
    val midiDataJson: String = "[]"
)

@Entity(tableName = "midi_events")
@Serializable
data class MidiEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    val framePosition: Long,
    val status: Int,
    val data1: Int,
    val data2: Int
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun getAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun getProjectById(id: Long): Flow<ProjectEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity): Int

    @Delete
    suspend fun deleteProject(project: ProjectEntity): Int

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: Long): Int
}

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE projectId = :projectId ORDER BY trackIndex")
    fun getTracksForProject(projectId: Long): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id")
    fun getTrackById(id: Long): Flow<TrackEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<TrackEntity>): List<Long>

    @Update
    suspend fun updateTrack(track: TrackEntity): Int

    @Delete
    suspend fun deleteTrack(track: TrackEntity): Int

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteTrackById(id: Long): Int

    @Query("DELETE FROM tracks WHERE projectId = :projectId")
    suspend fun deleteAllTracksForProject(projectId: Long): Int
}

@Dao
interface MidiEventDao {
    @Query("SELECT * FROM midi_events WHERE trackId = :trackId ORDER BY framePosition")
    fun getMidiEventsForTrack(trackId: Long): Flow<List<MidiEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMidiEvents(events: List<MidiEventEntity>): List<Long>

    @Query("DELETE FROM midi_events WHERE trackId = :trackId")
    suspend fun deleteMidiEventsForTrack(trackId: Long): Int
}

@Database(
    entities = [ProjectEntity::class, TrackEntity::class, MidiEventEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun trackDao(): TrackDao
    abstract fun midiEventDao(): MidiEventDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: android.content.Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "musicdaw.db"
                ).fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}