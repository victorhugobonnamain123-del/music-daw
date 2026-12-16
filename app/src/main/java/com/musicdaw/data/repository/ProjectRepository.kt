package com.musicdaw.data.repository

import android.content.Context
import com.musicdaw.data.entity.AppDatabase
import com.musicdaw.data.entity.MidiEventEntity
import com.musicdaw.data.entity.ProjectEntity
import com.musicdaw.data.entity.TrackEntity
import com.musicdaw.domain.model.MidiEvent
import com.musicdaw.domain.model.Project
import com.musicdaw.domain.model.ProjectSummary
import com.musicdaw.domain.model.Track
import com.musicdaw.domain.model.TrackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class ProjectRepository(
    private val database: AppDatabase,
    private val context: Context
) {

    // ============ Projects ============

    fun getAllProjects(): Flow<List<ProjectSummary>> {
        return database.projectDao().getAllProjects().map { entities ->
            entities.map { entity ->
                val project = entity.toDomain()
                ProjectSummary(
                    id = project.id,
                    name = project.name,
                    updatedAt = project.updatedAt,
                    trackCount = project.tracks.size,
                    durationSeconds = project.durationSeconds
                )
            }
        }
    }

    suspend fun getProjectById(id: Long): Project? {
        return withContext(Dispatchers.IO) {
            database.projectDao().getProjectById(id).firstOrNull()?.toDomain()
        }
    }

    suspend fun getProjectWithTracks(id: Long): Project? {
        return withContext(Dispatchers.IO) {
            val projectEntity = database.projectDao().getProjectById(id).firstOrNull() ?: return@withContext null
            val tracks = database.trackDao().getTracksForProject(id).first()
            val project = projectEntity.toDomain().copyWith(tracks = tracks.map { it.toDomain() })

            // Load MIDI events for each track
            val tracksWithMidi = project.tracks.map { track ->
                if (track.type == TrackType.MIDI) {
                    val midiEntities = database.midiEventDao().getMidiEventsForTrack(track.id).first()
                    track.copyWith(midiEvents = midiEntities.map { it.toDomain() })
                } else track
            }

            project.copyWith(tracks = tracksWithMidi)
        }
    }

    suspend fun createProject(name: String = "Untitled Project"): Long {
        return withContext(Dispatchers.IO) {
            val project = Project(name = name)
            database.projectDao().insertProject(project.toEntity())
        }
    }

    suspend fun saveProject(project: Project): Long {
        return withContext(Dispatchers.IO) {
            val entity = project.toEntity()
            if (entity.id == 0L) {
                database.projectDao().insertProject(entity)
            } else {
                database.projectDao().updateProject(entity)
            }

            // Save tracks
            val trackEntities = project.tracks.mapIndexed { index, track ->
                track.copyWith(projectId = entity.id, index = index).toEntity(entity.id)
            }
            database.trackDao().insertTracks(trackEntities)

            // Save MIDI events
            project.tracks.filter { it.type == TrackType.MIDI }.forEach { track ->
                val midiEntities = track.midiEvents.map { it.toEntity(track.id) }
                database.midiEventDao().insertMidiEvents(midiEntities)
            }

            entity.id
        }
    }

    suspend fun deleteProject(id: Long) {
        withContext(Dispatchers.IO) {
            database.projectDao().deleteProjectById(id)
            database.trackDao().deleteAllTracksForProject(id)
            // MIDI events cascade deleted via track deletion
        }

        // Delete audio files
        deleteProjectAudioFiles(id)
    }

    // ============ Tracks ============

    suspend fun addTrack(projectId: Long, track: Track): Long {
        return withContext(Dispatchers.IO) {
            val currentTracks = database.trackDao().getTracksForProject(projectId).first()
            val newIndex = currentTracks.size
            val trackWithIndex = track.copyWith(projectId = projectId, index = newIndex)
            database.trackDao().insertTrack(trackWithIndex.toEntity(projectId))
        }
    }

    suspend fun updateTrack(track: Track) {
        withContext(Dispatchers.IO) {
            database.trackDao().updateTrack(track.toEntity(track.projectId))

            // Update MIDI events if MIDI track
            if (track.type == TrackType.MIDI) {
                database.midiEventDao().deleteMidiEventsForTrack(track.id)
                val midiEntities = track.midiEvents.map { it.toEntity(track.id) }
                database.midiEventDao().insertMidiEvents(midiEntities)
            }
        }
    }

    suspend fun deleteTrack(trackId: Long) {
        withContext(Dispatchers.IO) {
            database.trackDao().deleteTrackById(trackId)
            database.midiEventDao().deleteMidiEventsForTrack(trackId)
        }
    }

    suspend fun reorderTracks(projectId: Long, fromIndex: Int, toIndex: Int) {
        withContext(Dispatchers.IO) {
            val tracks = database.trackDao().getTracksForProject(projectId).first()
            if (fromIndex < 0 || fromIndex >= tracks.size || toIndex < 0 || toIndex >= tracks.size) return@withContext

            val track = tracks.removeAt(fromIndex)
            tracks.add(toIndex, track)

            // Update indices
            tracks.forEachIndexed { index, t ->
                database.trackDao().updateTrack(t.copy(trackIndex = index))
            }
        }
    }

    // ============ Audio Files ============

    fun getAudioFilePath(projectId: Long, trackId: Long): File {
        val dir = File(context.filesDir, "projects/$projectId/audio")
        dir.mkdirs()
        return File(dir, "track_$trackId.wav")
    }

    private fun deleteProjectAudioFiles(projectId: Long) {
        val dir = File(context.filesDir, "projects/$projectId")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }
}