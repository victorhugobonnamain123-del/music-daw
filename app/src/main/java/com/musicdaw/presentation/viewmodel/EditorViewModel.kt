package com.musicdaw.presentation.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.musicdaw.audio.AudioEngine
import com.musicdaw.audio.TrackInfo
import com.musicdaw.domain.model.MidiEvent
import com.musicdaw.domain.model.Project
import com.musicdaw.domain.model.Track
import com.musicdaw.domain.model.TrackType
import com.musicdaw.domain.repository.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EditorViewModel @Inject constructor(
    application: Application,
    private val projectRepository: ProjectRepository,
    private val audioEngine: AudioEngine
) : AndroidViewModel(application) {

    // Project state
    private val _project = mutableStateFlow<Project?>(null)
    val project: StateFlow<Project?> = _project

    // Transport state (from audio engine)
    val isPlaying: StateFlow<Boolean> = audioEngine.isPlaying
    val playhead: StateFlow<Long> = audioEngine.playhead
    val currentTime: StateFlow<Double> = audioEngine.currentTime
    val tempo: StateFlow<Double> = audioEngine.tempo
    val masterVolume: StateFlow<Float> = audioEngine.masterVolume

    // UI state
    private val _selectedTrackId = mutableStateFlow<Long?>(null)
    val selectedTrackId: StateFlow<Long?> = _selectedTrackId

    private val _isLoading = mutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = mutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _showTrackOptions = mutableStateFlow<Long?>(null)
    val showTrackOptions: StateFlow<Long?> = _showTrackOptions

    // Computed
    val selectedTrack: StateFlow<Track?> = combine(_project, _selectedTrackId) { project, trackId ->
        trackId?.let { id -> project?.tracks.find { it.id == id } }
    }.distinctUntilChanged().asStateFlow()

    val trackInfos: StateFlow<List<TrackInfo>> = combine(_project, audioEngine.tracks) { project, engineTracks ->
        project?.tracks.map { track ->
            val engineTrack = engineTracks.find { it.id == track.id }
            TrackInfo(
                id = track.id.toInt(),
                name = track.name,
                isMidi = track.type == TrackType.MIDI,
                isArmed = track.isArmed,
                isMuted = track.isMuted,
                isSoloed = track.isSoloed,
                volume = track.volume,
                pan = track.pan,
                color = track.color
            )
        } ?: emptyList()
    }.distinctUntilChanged().asStateFlow()

    // ============ Project Loading ============

    fun loadProject(projectId: Long) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                val project = projectRepository.getProjectWithTracks(projectId)
                if (project != null) {
                    _project.value = project
                    syncAudioEngine(project)
                } else {
                    _error.value = "Project not found"
                }
            } catch (e: Exception) {
                _error.value = "Failed to load project: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun syncAudioEngine(project: Project) {
        // Initialize audio engine if needed
        if (!audioEngine.isRunning.value) {
            audioEngine.initialize()
        }

        // Add tracks to audio engine
        project.tracks.forEach { track ->
            when (track.type) {
                TrackType.AUDIO -> {
                    audioEngine.addAudioTrack(track.name)
                    // Load audio file if exists
                    track.audioFilePath?.let { path ->
                        viewModelScope.launch(Dispatchers.IO) {
                            val file = java.io.File(path)
                            if (file.exists()) {
                                audioEngine.loadAudioFile(track.id.toInt(), file)
                            }
                        }
                    }
                }
                TrackType.MIDI -> {
                    audioEngine.addMidiTrack(track.name)
                }
            }
        }

        // Set tempo
        audioEngine.setTempo(project.tempo)
        audioEngine.setTimeSignature(project.timeSignatureNum, project.timeSignatureDen)
        audioEngine.setMasterVolume(project.masterVolume)
    }

    // ============ Transport ============

    fun play() { audioEngine.play() }
    fun pause() { audioEngine.pause() }
    fun stop() { audioEngine.stop() }

    fun seekTo(framePosition: Long) { audioEngine.seekTo(framePosition) }
    fun seekToTime(seconds: Double) { audioEngine.seekToTime(seconds) }

    fun setTempo(bpm: Double) {
        audioEngine.setTempo(bpm)
        updateProject { it.copyWith(tempo = bpm) }
    }

    fun setTimeSignature(numerator: Int, denominator: Int) {
        audioEngine.setTimeSignature(numerator, denominator)
        updateProject { it.copyWith(timeSignatureNum = numerator, timeSignatureDen = denominator) }
    }

    fun setMasterVolume(volume: Float) {
        audioEngine.setMasterVolume(volume)
        updateProject { it.copyWith(masterVolume = volume) }
    }

    // ============ Track Operations ============

    fun addAudioTrack(name: String = "Audio Track") {
        _project.value?.let { project ->
            val newTrack = Track(
                projectId = project.id,
                index = project.tracks.size,
                name = name,
                type = TrackType.AUDIO,
                color = generateTrackColor()
            )
            val updatedProject = project.copyWith(tracks = project.tracks + newTrack)
            _project.value = updatedProject

            viewModelScope.launch {
                val trackId = projectRepository.addTrack(project.id, newTrack)
                val savedTrack = newTrack.copyWith(id = trackId)
                updateProjectTracks { tracks ->
                    tracks.map { if (it.index == newTrack.index) savedTrack else it }
                }
                audioEngine.addAudioTrack(name)
            }
        }
    }

    fun addMidiTrack(name: String = "MIDI Track") {
        _project.value?.let { project ->
            val newTrack = Track(
                projectId = project.id,
                index = project.tracks.size,
                name = name,
                type = TrackType.MIDI,
                color = generateTrackColor()
            )
            val updatedProject = project.copyWith(tracks = project.tracks + newTrack)
            _project.value = updatedProject

            viewModelScope.launch {
                val trackId = projectRepository.addTrack(project.id, newTrack)
                val savedTrack = newTrack.copyWith(id = trackId)
                updateProjectTracks { tracks ->
                    tracks.map { if (it.index == newTrack.index) savedTrack else it }
                }
                audioEngine.addMidiTrack(name)
            }
        }
    }

    fun removeTrack(trackId: Long) {
        updateProjectTracks { tracks ->
            tracks.filter { it.id != trackId }
                .mapIndexed { index, t -> t.copyWith(index = index) }
        }

        viewModelScope.launch {
            projectRepository.deleteTrack(trackId)
            audioEngine.removeTrack(trackId.toInt())
        }

        if (_selectedTrackId.value == trackId) {
            _selectedTrackId.value = null
        }
    }

    fun duplicateTrack(trackId: Long) {
        _project.value?.let { project ->
            val track = project.tracks.find { it.id == trackId } ?: return
            val newTrack = track.copyWith(
                id = 0,
                index = project.tracks.size,
                name = "${track.name} (copy)"
            )
            val updatedProject = project.copyWith(tracks = project.tracks + newTrack)
            _project.value = updatedProject

            viewModelScope.launch {
                val newTrackId = projectRepository.addTrack(project.id, newTrack)
                val savedTrack = newTrack.copyWith(id = newTrackId)
                updateProjectTracks { tracks ->
                    tracks.map { if (it.index == newTrack.index) savedTrack else it }
                }

                if (track.type == TrackType.AUDIO) {
                    audioEngine.addAudioTrack(savedTrack.name)
                } else {
                    audioEngine.addMidiTrack(savedTrack.name)
                }
            }
        }
    }

    fun reorderTracks(fromIndex: Int, toIndex: Int) {
        updateProjectTracks { tracks ->
            if (fromIndex < 0 || fromIndex >= tracks.size || toIndex < 0 || toIndex >= tracks.size) return@map tracks
            val track = tracks.removeAt(fromIndex)
            val newTracks = tracks.toMutableList()
            newTracks.add(toIndex, track)
            newTracks.mapIndexed { index, t -> t.copyWith(index = index) }
        }

        _project.value?.let { project ->
            viewModelScope.launch {
                projectRepository.reorderTracks(project.id, fromIndex, toIndex)
            }
        }
    }

    // ============ Track Properties ============

    fun setTrackName(trackId: Long, name: String) {
        updateTrack(trackId) { it.copyWith(name = name) }
    }

    fun setTrackVolume(trackId: Long, volume: Float) {
        audioEngine.setTrackVolume(trackId.toInt(), volume)
        updateTrack(trackId) { it.copyWith(volume = volume) }
    }

    fun setTrackPan(trackId: Long, pan: Float) {
        audioEngine.setTrackPan(trackId.toInt(), pan)
        updateTrack(trackId) { it.copyWith(pan = pan) }
    }

    fun setTrackMute(trackId: Long, muted: Boolean) {
        audioEngine.setTrackMute(trackId.toInt(), muted)
        updateTrack(trackId) { it.copyWith(isMuted = muted) }
    }

    fun setTrackSolo(trackId: Long, soloed: Boolean) {
        audioEngine.setTrackSolo(trackId.toInt(), soloed)
        updateTrack(trackId) { it.copyWith(isSoloed = soloed) }
    }

    fun setTrackArm(trackId: Long, armed: Boolean) {
        audioEngine.setTrackArm(trackId.toInt(), armed)
        updateTrack(trackId) { it.copyWith(isArmed = armed) }
    }

    fun setTrackColor(trackId: Long, color: Int) {
        updateTrack(trackId) { it.copyWith(color = color) }
    }

    // ============ Audio/MIDI Operations ============

    fun loadAudioFile(trackId: Long, file: java.io.File) {
        viewModelScope.launch(Dispatchers.IO) {
            val success = audioEngine.loadAudioFile(trackId.toInt(), file)
            if (success) {
                updateTrack(trackId) { it.copyWith(audioFilePath = file.absolutePath) }
            } else {
                _error.value = "Failed to load audio file"
            }
        }
    }

    fun startRecording(trackId: Long, overdub: Boolean = false) {
        audioEngine.startRecording(trackId.toInt(), overdub)
        updateTrack(trackId) { it.copyWith(isArmed = true) }
    }

    fun stopRecording(trackId: Long) {
        audioEngine.stopRecording(trackId.toInt())
        updateTrack(trackId) { it.copyWith(isArmed = false) }
    }

    fun addMidiEvent(trackId: Long, event: MidiEvent) {
        updateTrack(trackId) { track ->
            val newEvents = (track.midiEvents + event).sortedBy { it.framePosition }
            track.copyWith(midiEvents = newEvents)
        }
    }

    fun removeMidiEvent(trackId: Long, framePosition: Long, status: Int, data1: Int) {
        updateTrack(trackId) { track ->
            track.copyWith(midiEvents = track.midiEvents.filterNot {
                it.framePosition == framePosition && it.status == status && it.data1 == data1
            })
        }
    }

    fun quantizeMidiTrack(trackId: Long, gridResolution: Long) {
        updateTrack(trackId) { track ->
            if (track.type != TrackType.MIDI) return@updateTrack track
            val quantizedEvents = track.midiEvents.map { event ->
                val quantizedFrame = (event.framePosition / gridResolution) * gridResolution
                event.copy(framePosition = quantizedFrame)
            }
            track.copyWith(midiEvents = quantizedEvents)
        }
    }

    // ============ Save ============

    fun saveProject() {
        _project.value?.let { project ->
            viewModelScope.launch {
                try {
                    projectRepository.saveProject(project)
                    _error.value = null
                } catch (e: Exception) {
                    _error.value = "Failed to save: ${e.message}"
                }
            }
        }
    }

    // ============ Selection ============

    fun selectTrack(trackId: Long?) {
        _selectedTrackId.value = trackId
        _showTrackOptions.value = null
    }

    fun toggleTrackOptions(trackId: Long) {
        _showTrackOptions.value = if (_showTrackOptions.value == trackId) null else trackId
    }

    // ============ Helpers ============

    private fun updateProject(update: (Project) -> Project) {
        _project.value?.let { project ->
            val updated = update(project)
            _project.value = updated
        }
    }

    private fun updateProjectTracks(update: (List<Track>) -> List<Track>) {
        _project.value?.let { project ->
            val updatedTracks = update(project.tracks)
            _project.value = project.copyWith(tracks = updatedTracks)
        }
    }

    private fun updateTrack(trackId: Long, update: (Track) -> Track) {
        updateProjectTracks { tracks ->
            tracks.map { if (it.id == trackId) update(it) else it }
        }
    }

    private fun generateTrackColor(): Int {
        val colors = intArrayOf(
            0xFF2196F3, 0xFF4CAF50, 0xFFFF9800, 0xFFF44336,
            0xFF9C27B0, 0xFF00BCD4, 0xFFE91E63, 0xFF795548
        )
        val trackCount = _project.value?.tracks.size ?: 0
        return colors[trackCount % colors.size]
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.shutdown()
    }
}