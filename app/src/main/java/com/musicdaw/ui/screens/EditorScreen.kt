package com.musicdaw.ui.screens

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.animation.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.tap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Colors
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Loop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PorterDuff
import androidx.compose.ui.graphics.PorterDuffColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.px
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.musicdaw.R
import com.musicdaw.domain.model.MidiEvent
import com.musicdaw.domain.model.Track
import com.musicdaw.domain.model.TrackType
import com.musicdaw.presentation.viewmodel.EditorViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay

@AndroidEntryPoint
class EditorActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            com.musicdaw.ui.theme.MusicDawTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val projectId = intent.getLongExtra("PROJECT_ID", -1L)
                    if (projectId != -1L) {
                        EditorScreen(projectId = projectId)
                    } else {
                        Text("Invalid project", style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun EditorScreen(projectId: Long, viewModel: EditorViewModel = viewModel()) {
    viewModel.loadProject(projectId)

    val project by viewModel.project.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val playhead by viewModel.playhead.collectAsStateWithLifecycle()
    val currentTime by viewModel.currentTime.collectAsStateWithLifecycle()
    val tempo by viewModel.tempo.collectAsStateWithLifecycle()
    val masterVolume by viewModel.masterVolume.collectAsStateWithLifecycle()
    val trackInfos by viewModel.trackInfos.collectAsStateWithLifecycle()
    val selectedTrackId by viewModel.selectedTrackId.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    // Auto-save
    LaunchedEffect(project) {
        if (project != null) {
            while (true) {
                delay(30_000) // 30 seconds
                viewModel.saveProject()
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top App Bar
            TopAppBar(
                title = {
                    Text(project?.name ?: "Loading...", fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                actions = {
                    IconButton(onClick = { /* tempo dialog */ }) {
                        Text("${tempo.toInt()} BPM", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = { /* time sig dialog */ }) {
                        Text("4/4", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = { /* settings */ }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )

            // Main content area
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            } else {
                project?.let { project ->
                    Column(modifier = Modifier.fillMaxSize().weight(1f)) {
                        // Track headers + Timeline
                        TrackTimelineArea(
                            project = project,
                            trackInfos = trackInfos,
                            playhead = playhead,
                            isPlaying = isPlaying,
                            selectedTrackId = selectedTrackId,
                            onTrackClick = { trackId -> viewModel.selectTrack(trackId) },
                            onTrackLongClick = { trackId -> viewModel.toggleTrackOptions(trackId) },
                            onAddTrack = { viewModel.addAudioTrack() },
                            onAddMidiTrack = { viewModel.addMidiTrack() }
                        )
                    }
                }
            }

            // Transport Bar
            TransportBar(
                isPlaying = isPlaying,
                currentTime = currentTime,
                duration = project?.durationSeconds ?: 0.0,
                tempo = tempo,
                masterVolume = masterVolume,
                onPlayPause = { if (isPlaying) viewModel.pause() else viewModel.play() },
                onStop = { viewModel.stop() },
                onRewind = { viewModel.seekToTime(0.0) },
                onForward = { /* jump forward 1 bar */ },
                onRecord = { /* record on armed tracks */ },
                onTempoChange = { viewModel.setTempo(it) },
                onVolumeChange = { viewModel.setMasterVolume(it) }
            )

            error?.let { msg ->
                androidx.compose.material3.Snackbar(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    action = { /* dismiss */ },
                    dismissAction = { /* dismiss */ }
                ) {
                    Text(msg)
                }
            }
        }
    }
}

@Composable
fun TrackTimelineArea(
    project: com.musicdaw.domain.model.Project,
    trackInfos: List<com.musicdaw.audio.TrackInfo>,
    playhead: Long,
    isPlaying: Boolean,
    selectedTrackId: Long?,
    onTrackClick: (Long) -> Unit,
    onTrackLongClick: (Long) -> Unit,
    onAddTrack: () -> Unit,
    onAddMidiTrack: () -> Unit
) {
    val sampleRate = 48000
    val pixelsPerSecond = 100f // Zoom level
    val playheadPosition = (playhead.toFloat() / sampleRate) * pixelsPerSecond

    Row(modifier = Modifier.fillMaxSize()) {
        // Track Headers
        Column(modifier = Modifier.width(180.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainer)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                items(trackInfos) { trackInfo ->
                    TrackHeader(
                        track = trackInfo,
                        isSelected = selectedTrackId == trackInfo.id.toLong(),
                        onClick = { onTrackClick(trackInfo.id.toLong()) },
                        onLongClick = { onTrackLongClick(trackInfo.id.toLong()) }
                    )
                }
                item {
                    AddTrackButtons(onAddAudio = onAddTrack, onAddMidi = onAddMidiTrack)
                }
            }
        }

        // Timeline
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            // Grid lines
            TimelineGrid(
                duration = project.durationSeconds,
                pixelsPerSecond = pixelsPerSecond,
                playheadPosition = playheadPosition
            )

            // Track clips
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                items(trackInfos) { trackInfo ->
                    val track = project.tracks.find { it.id == trackInfo.id.toLong() }
                    track?.let { t ->
                        TrackLane(
                            track = t,
                            trackInfo = trackInfo,
                            pixelsPerSecond = pixelsPerSecond,
                            playheadPosition = playheadPosition,
                            isPlaying = isPlaying
                        )
                    }
                }
            }

            // Playhead line
            if (isPlaying || playhead > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(2.dp)
                        .graphicsLayer { translationX = playheadPosition }
                        .background(Color.Red)
                )
            }
        }
    }
}

@Composable
fun TrackHeader(
    track: com.musicdaw.audio.TrackInfo,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val trackColor = Color(track.color)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (isSelected) trackColor.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        onClick = onClick
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Color indicator
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(trackColor)
            )

            // Track info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.name,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
                )
                Text(
                    text = if (track.isMidi) "MIDI" else "AUDIO",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Controls
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { /* mute */ }) {
                    Icon(
                        imageVector = if (track.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = "Mute",
                        tint = if (track.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { /* solo */ }) {
                    Icon(
                        imageVector = Icons.Default.Loop, // placeholder for solo
                        contentDescription = "Solo",
                        tint = if (track.isSoloed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = { /* arm */ }) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Record Arm",
                        tint = if (track.isArmed) Color.Red else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun AddTrackButtons(onAddAudio: () -> Unit, onAddMidi: () -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onAddAudio,
            modifier = Modifier.weight(1f),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.width(8.dp))
            Text("Audio Track")
        }

        Button(
            onClick = onAddMidi,
            modifier = Modifier.weight(1f),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Spacer(Modifier.width(8.dp))
            Text("MIDI Track")
        }
    }
}

@Composable
fun TimelineGrid(
    duration: Double,
    pixelsPerSecond: Float,
    playheadPosition: Float
) {
    val totalWidth = (duration * pixelsPerSecond).toFloat()
    val barWidth = pixelsPerSecond * 4f // 4 beats per bar at 120 BPM = 2 seconds per bar

    // This would be better as a Canvas for performance
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp) // Ruler height
            .padding(top = 8.dp)
    ) {
        items((totalWidth / barWidth).toInt() + 1) { bar ->
            val x = bar * barWidth
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            ) {
                Text(
                    text = "${bar + 1}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(4.dp)
                )
            }
        }
    }
}

@Composable
fun TrackLane(
    track: Track,
    trackInfo: com.musicdaw.audio.TrackInfo,
    pixelsPerSecond: Float,
    playheadPosition: Float,
    isPlaying: Boolean
) {
    val sampleRate = 48000
    val trackColor = Color(track.color)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .background(if (trackInfo.isMuted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surface)
    ) {
        if (track.type == TrackType.AUDIO) {
            // Audio waveform placeholder
            AudioWaveformView(
                track = track,
                pixelsPerSecond = pixelsPerSecond,
                color = trackColor
            )
        } else {
            // MIDI notes
            MidiNotesView(
                track = track,
                pixelsPerSecond = pixelsPerSecond,
                color = trackColor
            )
        }
    }
}

@Composable
fun AudioWaveformView(
    track: Track,
    pixelsPerSecond: Float,
    color: Color
) {
    // Placeholder - real implementation would draw waveform from audio data
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(color.copy(alpha = 0.1f))
    ) {
        // Draw waveform bars
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            (1..50).forEach { i ->
                val height = (Math.random() * 0.8 + 0.2) * 60
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(height.dp)
                        .align(Alignment.BottomCenter)
                        .background(color.copy(alpha = 0.6f))
                        .clip(RoundedCornerShape(1.dp))
                )
            }
        }
    }
}

@Composable
fun MidiNotesView(
    track: Track,
    pixelsPerSecond: Float,
    color: Color
) {
    val sampleRate = 48000
    val secondsPerFrame = 1.0 / sampleRate

    Box(modifier = Modifier.fillMaxSize()) {
        track.midiEvents.forEach { event ->
            val x = (event.framePosition * secondsPerFrame * pixelsPerSecond).toFloat()
            val noteWidth = 40f // Fixed width for now
            val noteHeight = 20f
            // Calculate Y position based on note number (MIDI 0-127)
            val noteY = (127 - event.noteNumber) / 127f * 60f // Inverted: higher notes at top

            Box(
                modifier = Modifier
                    .width(noteWidth.dp)
                    .height(noteHeight.dp)
                    .graphicsLayer {
                        translationX = x
                        translationY = noteY
                    }
                    .background(color.copy(alpha = 0.8f))
                    .clip(RoundedCornerShape(2.dp))
            ) {
                // Note label
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = noteNumberToName(event.noteNumber),
                        fontSize = 8.sp,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

fun noteNumberToName(note: Int): String {
    val names = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val octave = (note / 12) - 1
    val name = names[note % 12]
    return "$name$octave"
}

@Composable
fun TransportBar(
    isPlaying: Boolean,
    currentTime: Double,
    duration: Double,
    tempo: Double,
    masterVolume: Float,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onRecord: () -> Unit,
    onTempoChange: (Double) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .padding(16.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            // Time display + tempo
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatTime(currentTime)} / ${formatTime(duration)}",
                    fontSize = 16.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Medium
                )

                Text(
                    text = "${tempo.toInt()} BPM",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(8.dp))

            // Transport controls
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onRewind) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Rewind", tint = MaterialTheme.colorScheme.onSurface)
                }

                Button(
                    onClick = onPlayPause,
                    modifier = Modifier.size(56.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }

                IconButton(onClick = onStop) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop", tint = MaterialTheme.colorScheme.onSurface)
                }

                IconButton(onClick = onForward) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Forward", tint = MaterialTheme.colorScheme.onSurface)
                }

                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(16.dp))

                Button(
                    onClick = onRecord,
                    modifier = Modifier.size(40.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Color.Red.copy(alpha = 0.2f)
                    )
                ) {
                    Icon(Icons.Default.Mic, contentDescription = "Record", tint = Color.Red)
                }

                androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(16.dp).weight(1f))

                // Master volume
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (masterVolume > 0) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Volume",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.material3.Slider(
                        value = masterVolume,
                        onValueChange = onVolumeChange,
                        modifier = Modifier.width(100.dp),
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    }
}

fun formatTime(seconds: Double): String {
    if (seconds.isNaN() || seconds.isInfinite()) return "0:00"
    val totalSeconds = seconds.toInt()
    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    return String.format("%d:%02d", mins, secs)
}