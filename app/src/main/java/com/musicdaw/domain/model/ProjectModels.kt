package com.musicdaw.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackType {
    AUDIO, MIDI
}

@Serializable
data class Track(
    val id: Long = 0,
    val projectId: Long = 0,
    val index: Int = 0,
    val name: String = "Track",
    val type: TrackType = TrackType.AUDIO,
    val isMuted: Boolean = false,
    val isSoloed: Boolean = false,
    val isArmed: Boolean = false,
    val volume: Float = 1.0f,
    val pan: Float = 0.0f,
    val color: Int = 0xFF2196F3,
    // Audio
    val audioFilePath: String? = null,
    val audioStartFrame: Long = 0,
    val audioLengthFrames: Long = 0,
    // MIDI
    val midiEvents: List<MidiEvent> = emptyList()
) {
    fun copyWith(
        name: String? = null,
        isMuted: Boolean? = null,
        isSoloed: Boolean? = null,
        isArmed: Boolean? = null,
        volume: Float? = null,
        pan: Float? = null,
        color: Int? = null,
        audioFilePath: String? = null,
        audioStartFrame: Long? = null,
        audioLengthFrames: Long? = null,
        midiEvents: List<MidiEvent>? = null
    ) = Track(
        id = id,
        projectId = projectId,
        index = index,
        name = name ?: this.name,
        type = type,
        isMuted = isMuted ?: this.isMuted,
        isSoloed = isSoloed ?: this.isSoloed,
        isArmed = isArmed ?: this.isArmed,
        volume = volume ?: this.volume,
        pan = pan ?: this.pan,
        color = color ?: this.color,
        audioFilePath = audioFilePath ?: this.audioFilePath,
        audioStartFrame = audioStartFrame ?: this.audioStartFrame,
        audioLengthFrames = audioLengthFrames ?: this.audioLengthFrames,
        midiEvents = midiEvents ?: this.midiEvents
    )
}

@Serializable
data class MidiEvent(
    val framePosition: Long,
    val status: Int,    // Note on/off, CC, etc.
    val data1: Int,     // Note number / CC number
    val data2: Int      // Velocity / CC value
) {
    val isNoteOn: Boolean get() = (status & 0xF0) == 0x90 && data2 > 0
    val isNoteOff: Boolean get() = (status & 0xF0) == 0x80 || ((status & 0xF0) == 0x90 && data2 == 0)
    val channel: Int get() = status & 0x0F
    val noteNumber: Int get() = data1
    val velocity: Int get() = data2
}

@Serializable
data class Project(
    val id: Long = 0,
    val name: String = "Untitled Project",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val tempo: Double = 120.0,
    val timeSignatureNum: Int = 4,
    val timeSignatureDen: Int = 4,
    val masterVolume: Float = 1.0f,
    val tracks: List<Track> = emptyList()
) {
    fun copyWith(
        name: String? = null,
        tempo: Double? = null,
        timeSignatureNum: Int? = null,
        timeSignatureDen: Int? = null,
        masterVolume: Float? = null,
        tracks: List<Track>? = null,
        updatedAt: Long? = null
    ) = Project(
        id = id,
        name = name ?: this.name,
        createdAt = createdAt,
        updatedAt = updatedAt ?: System.currentTimeMillis(),
        tempo = tempo ?: this.tempo,
        timeSignatureNum = timeSignatureNum ?: this.timeSignatureNum,
        timeSignatureDen = timeSignatureDen ?: this.timeSignatureDen,
        masterVolume = masterVolume ?: this.masterVolume,
        tracks = tracks ?: this.tracks
    )

    val audioTracks: List<Track> get() = tracks.filter { it.type == TrackType.AUDIO }
    val midiTracks: List<Track> get() = tracks.filter { it.type == TrackType.MIDI }

    val durationFrames: Long get() = tracks.maxOfOrNull { it.audioStartFrame + it.audioLengthFrames } ?: 0
    val durationSeconds: Double get() = durationFrames / 48000.0 // Assuming 48kHz
}

@Serializable
data class ProjectSummary(
    val id: Long,
    val name: String,
    val updatedAt: Long,
    val trackCount: Int,
    val durationSeconds: Double
)

// Extension para converter Entity -> Domain
package com.musicdaw.domain.model

import com.musicdaw.data.entity.MidiEventEntity
import com.musicdaw.data.entity.ProjectEntity
import com.musicdaw.data.entity.TrackEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

private val json = Json { ignoreUnknownKeys = true }

fun ProjectEntity.toDomain(): Project {
    val tracks = json.decodeFromString<List<Track>>(tracksJson)
    return Project(
        id = id,
        name = name,
        createdAt = createdAt,
        updatedAt = updatedAt,
        tempo = tempo,
        timeSignatureNum = timeSignatureNum,
        timeSignatureDen = timeSignatureDen,
        masterVolume = masterVolume,
        tracks = tracks
    )
}

fun Project.toEntity(): ProjectEntity {
    return ProjectEntity(
        id = id,
        name = name,
        createdAt = createdAt,
        updatedAt = updatedAt,
        tempo = tempo,
        timeSignatureNum = timeSignatureNum,
        timeSignatureDen = timeSignatureDen,
        masterVolume = masterVolume,
        tracksJson = json.encodeToString(tracks)
    )
}

fun TrackEntity.toDomain(): Track {
    val midiEvents = json.decodeFromString<List<MidiEvent>>(midiDataJson)
    return Track(
        id = id,
        projectId = projectId,
        index = trackIndex,
        name = name,
        type = type,
        isMuted = isMuted,
        isSoloed = isSoloed,
        isArmed = isArmed,
        volume = volume,
        pan = pan,
        color = color,
        audioFilePath = audioFilePath,
        audioStartFrame = audioStartFrame,
        audioLengthFrames = audioLengthFrames,
        midiEvents = midiEvents
    )
}

fun Track.toEntity(projectId: Long): TrackEntity {
    return TrackEntity(
        id = id,
        projectId = projectId,
        trackIndex = index,
        name = name,
        type = type,
        isMuted = isMuted,
        isSoloed = isSoloed,
        isArmed = isArmed,
        volume = volume,
        pan = pan,
        color = color,
        audioFilePath = audioFilePath,
        audioStartFrame = audioStartFrame,
        audioLengthFrames = audioLengthFrames,
        midiDataJson = json.encodeToString(midiEvents)
    )
}

fun MidiEventEntity.toDomain(): MidiEvent {
    return MidiEvent(
        framePosition = framePosition,
        status = status,
        data1 = data1,
        data2 = data2
    )
}

fun MidiEvent.toEntity(trackId: Long): MidiEventEntity {
    return MidiEventEntity(
        id = 0,
        trackId = trackId,
        framePosition = framePosition,
        status = status,
        data1 = data1,
        data2 = data2
    )
}