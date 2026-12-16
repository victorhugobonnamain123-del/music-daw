package com.musicdaw.audio

import android.content.Context
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.*
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Kotlin wrapper para o AudioEngine C++ (Oboe).
 * Expõe API idiomática Kotlin com StateFlow para UI.
 */
class AudioEngine(private val context: Context) {
    companion object {
        private const val TAG = "MusicDAW_AudioEngine"
        private var sNativeLibLoaded = false

        fun loadNativeLib() {
            if (!sNativeLibLoaded) {
                System.loadLibrary("musicdaw_audio_engine")
                sNativeLibLoaded = true
            }
        }
    }

    // Native handle
    private var nativeHandle: Long = 0

    // State
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _playhead = MutableStateFlow(0L)
    val playhead: StateFlow<Long> = _playhead

    private val _currentTime = MutableStateFlow(0.0)
    val currentTime: StateFlow<Double> = _currentTime

    private val _tempo = MutableStateFlow(120.0)
    val tempo: StateFlow<Double> = _tempo

    private val _tracks = MutableStateFlow<List<TrackInfo>>(emptyList())
    val tracks: StateFlow<List<TrackInfo>> = _tracks

    private val _masterVolume = MutableStateFlow(1.0f)
    val masterVolume: StateFlow<Float> = _masterVolume

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning

    // Coroutines
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playheadJob: Job? = null

    // Recording
    private var mediaRecorder: MediaRecorder? = null
    private var recordingTrackId: Int = -1
    private var recordingFile: File? = null

    init {
        AudioEngine.loadNativeLib()
        nativeHandle = nativeCreate()
        Log.d(TAG, "AudioEngine created, nativeHandle=$nativeHandle")
    }

    // ============ Lifecycle ============

    fun initialize(sampleRate: Int = 48000, framesPerCallback: Int = 0): Boolean {
        val result = nativeInitialize(nativeHandle, sampleRate, framesPerCallback)
        if (result) {
            _isRunning.value = true
            // Start playhead observer
            startPlayheadObserver()
        }
        return result
    }

    fun shutdown() {
        stopPlayheadObserver()
        nativeShutdown(nativeHandle)
        nativeDestroy(nativeHandle)
        nativeHandle = 0
        _isRunning.value = false
        scope.cancel()
        Log.d(TAG, "AudioEngine shutdown complete")
    }

    // ============ Transport ============

    fun play() {
        nativePlay(nativeHandle)
        _isPlaying.value = true
    }

    fun pause() {
        nativePause(nativeHandle)
        _isPlaying.value = false
    }

    fun stop() {
        nativeStop(nativeHandle)
        _isPlaying.value = false
        _playhead.value = 0
        _currentTime.value = 0.0
    }

    fun seekTo(framePosition: Long) {
        nativeSetPlayhead(nativeHandle, framePosition)
        _playhead.value = framePosition
        _currentTime.value = nativeGetCurrentTimeSeconds(nativeHandle)
    }

    fun seekToTime(seconds: Double) {
        val sampleRate = 48000 // TODO: get from engine
        val frames = (seconds * sampleRate).toLong()
        seekTo(frames)
    }

    // ============ Track Management ============

    @Suppress("UNUSED_PARAMETER")
    fun addAudioTrack(name: String): Int {
        val id = nativeAddAudioTrack(nativeHandle, name)
        refreshTracks()
        return id
    }

    @Suppress("UNUSED_PARAMETER")
    fun addMidiTrack(name: String): Int {
        val id = nativeAddMidiTrack(nativeHandle, name)
        refreshTracks()
        return id
    }

    fun removeTrack(trackId: Int) {
        nativeRemoveTrack(nativeHandle, trackId)
        refreshTracks()
    }

    private fun refreshTracks() {
        // TODO: Get track list from native
        // For now, we'll maintain a local list in the ViewModel
    }

    // ============ Audio Track Operations ============

    /**
     * Carrega arquivo de áudio (WAV/MP3/OGG) para um track.
     * Usa MediaExtractor para decode.
     */
    suspend fun loadAudioFile(trackId: Int, audioFile: File): Boolean = withContext(Dispatchers.IO) {
        try {
            // Simple WAV loader for now (48kHz, stereo, float)
            // TODO: Use MediaExtractor for MP3/OGG/AAC
            val buffer = loadWavFile(audioFile)
            if (buffer.isEmpty()) return@withContext false

            val floatArray = buffer.toFloatArray()
            val result = nativeLoadAudioToTrack(
                nativeHandle,
                trackId,
                floatArray,
                (buffer.size / 2).toLong(), // frames
                2, // channels (stereo)
                48000 // sample rate
            )
            return@withContext result
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load audio file", e)
            false
        }
    }

    private fun loadWavFile(file: File): FloatArray {
        // Simplified WAV loader - assumes 48kHz stereo float
        // TODO: Proper WAV parsing with header
        val fis = FileInputStream(file)
        val channel = fis.channel
        val size = channel.size()
        val buffer = ByteBuffer.allocateDirect(size.toInt()).order(ByteOrder.LITTLE_ENDIAN)
        channel.read(buffer)
        buffer.rewind()

        // Skip WAV header (44 bytes typical)
        buffer.position(44)

        val floatBuffer = buffer.asFloatBuffer()
        val floatArray = FloatArray(floatBuffer.remaining())
        floatBuffer.get(floatArray)

        fis.close()
        return floatArray
    }

    fun startRecording(trackId: Int, overdub: Boolean = false) {
        recordingTrackId = trackId
        nativeStartRecording(nativeHandle, trackId, overdub)

        // Also start MediaRecorder for file backup
        startMediaRecorder(trackId)
    }

    fun stopRecording(trackId: Int) {
        nativeStopRecording(nativeHandle, trackId)
        stopMediaRecorder()
        recordingTrackId = -1
    }

    // ============ Mixer ============

    fun setTrackVolume(trackId: Int, volume: Float) {
        nativeSetTrackVolume(nativeHandle, trackId, volume.coerceIn(0f, 1f))
    }

    fun setTrackPan(trackId: Int, pan: Float) {
        nativeSetTrackPan(nativeHandle, trackId, pan.coerceIn(-1f, 1f))
    }

    fun setTrackMute(trackId: Int, muted: Boolean) {
        nativeSetTrackMute(nativeHandle, trackId, muted)
    }

    fun setTrackSolo(trackId: Int, soloed: Boolean) {
        nativeSetTrackSolo(nativeHandle, trackId, soloed)
    }

    fun setTrackArm(trackId: Int, armed: Boolean) {
        nativeSetTrackArm(nativeHandle, trackId, armed)
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        nativeSetMasterVolume(nativeHandle, clamped)
        _masterVolume.value = clamped
    }

    // ============ Tempo/Time ============

    fun setTempo(bpm: Double) {
        nativeSetTempo(nativeHandle, bpm.coerceIn(20.0, 300.0))
        _tempo.value = bpm
    }

    fun getTempo(): Double = nativeGetTempo(nativeHandle)

    fun setTimeSignature(numerator: Int, denominator: Int) {
        nativeSetTimeSignature(nativeHandle, numerator, denominator)
    }

    // ============ Recording Helpers ============

    private fun startMediaRecorder(trackId: Int) {
        recordingFile = File(context.cacheDir, "rec_${trackId}_${System.currentTimeMillis()}.wav")
        mediaRecorder = MediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.DEFAULT)
            setAudioEncoder(MediaRecorder.AudioEncoder.DEFAULT)
            setOutputFile(recordingFile!!.absolutePath)
            try {
                prepare()
                start()
            } catch (e: Exception) {
                Log.e(TAG, "MediaRecorder failed", e)
                mediaRecorder = null
            }
        }
    }

    private fun stopMediaRecorder() {
        mediaRecorder?.apply {
            try {
                stop()
                release()
            } catch (e: Exception) {
                Log.e(TAG, "MediaRecorder stop failed", e)
            }
        }
        mediaRecorder = null
    }

    // ============ Playhead Observer ============

    private fun startPlayheadObserver() {
        playheadJob?.cancel()
        playheadJob = scope.launch {
            while (isActive) {
                val ph = nativeGetPlayhead(nativeHandle)
                val time = nativeGetCurrentTimeSeconds(nativeHandle)
                _playhead.value = ph
                _currentTime.value = time
                delay(16) // ~60fps UI update
            }
        }
    }

    private fun stopPlayheadObserver() {
        playheadJob?.cancel()
        playheadJob = null
    }

    // ============ Native Declarations ============

    external fun nativeCreate(): Long
    external fun nativeDestroy(handle: Long)
    external fun nativeInitialize(handle: Long, sampleRate: Int, framesPerCallback: Int): Boolean
    external fun nativeShutdown(handle: Long)
    external fun nativeIsRunning(handle: Long): Boolean

    external fun nativePlay(handle: Long)
    external fun nativePause(handle: Long)
    external fun nativeStop(handle: Long)
    external fun nativeSetPlayhead(handle: Long, framePosition: Long)
    external fun nativeGetPlayhead(handle: Long): Long
    external fun nativeGetCurrentTimeSeconds(handle: Long): Double

    external fun nativeAddAudioTrack(handle: Long, name: String): Int
    external fun nativeAddMidiTrack(handle: Long, name: String): Int
    external fun nativeRemoveTrack(handle: Long, trackId: Int)

    external fun nativeLoadAudioToTrack(
        handle: Long,
        trackId: Int,
        data: FloatArray,
        frames: Long,
        channels: Int,
        sampleRate: Int
    ): Boolean

    external fun nativeStartRecording(handle: Long, trackId: Int, overdub: Boolean)
    external fun nativeStopRecording(handle: Long, trackId: Int)

    external fun nativeSetTrackVolume(handle: Long, trackId: Int, volume: Float)
    external fun nativeSetTrackPan(handle: Long, trackId: Int, pan: Float)
    external fun nativeSetTrackMute(handle: Long, trackId: Int, muted: Boolean)
    external fun nativeSetTrackSolo(handle: Long, trackId: Int, soloed: Boolean)
    external fun nativeSetTrackArm(handle: Long, trackId: Int, armed: Boolean)
    external fun nativeSetMasterVolume(handle: Long, volume: Float)

    external fun nativeSetTempo(handle: Long, bpm: Double)
    external fun nativeGetTempo(handle: Long): Double
    external fun nativeSetTimeSignature(handle: Long, numerator: Int, denominator: Int)
}

/**
 * Track info for UI
 */
data class TrackInfo(
    val id: Int,
    val name: String,
    val isMidi: Boolean,
    val isArmed: Boolean,
    val isMuted: Boolean,
    val isSoloed: Boolean,
    val volume: Float,
    val pan: Float,
    val color: Int = 0xFF000000 // ARGB
)