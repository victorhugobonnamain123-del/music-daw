package com.musicdaw.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFBB86FC),       // purple_200
    primaryVariant = Color(0xFF7B1FA2), // purple_700
    secondary = Color(0xFF03DAC5),     // teal_200
    secondaryVariant = Color(0xFF03DAC5),
    background = Color(0xFF121212),    // daw_background
    surface = Color(0xFF1E1E1E),       // daw_surface
    surfaceVariant = Color(0xFF282828), // daw_surface_variant
    error = Color(0xFFCF6679),         // red_400
    onPrimary = Color(0xFF000000),
    onSecondary = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onError = Color(0xFF000000),
    outline = Color(0xFF444444),       // daw_outline
    outlineVariant = Color(0xFF333333) // daw_outline_variant
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF7B1FA2),       // purple_700
    primaryVariant = Color(0xFFBB86FC),
    secondary = Color(0xFF006D77),
    secondaryVariant = Color(0xFF03DAC5),
    background = Color(0xFFF5F5F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE0E0E0),
    error = Color(0xFFB00020),
    onPrimary = Color(0xFFFFFFFF),
    onSecondary = Color(0xFFFFFFFF),
    onBackground = Color(0xFF000000),
    onSurface = Color(0xFF000000),
    onError = Color(0xFFFFFFFF),
    outline = Color(0xFF757575),
    outlineVariant = Color(0xFFBDBDBD)
)

@Composable
fun MusicDawTheme(
    darkTheme: Boolean = true, // Force dark for DAW
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}

// Custom DAW colors accessible via MaterialTheme
object DawColors {
    val TrackBlue = Color(0xFF2196F3)
    val TrackGreen = Color(0xFF4CAF50)
    val TrackOrange = Color(0xFFFF9800)
    val TrackRed = Color(0xFFF44336)
    val TrackPurple = Color(0xFF9C27B0)
    val TrackCyan = Color(0xFF00BCD4)
    val TrackPink = Color(0xFFE91E63)
    val TrackBrown = Color(0xFF795548)

    val Playhead = Color(0xFFFF0000)
    val GridMajor = Color(0xFF444444)
    val GridMinor = Color(0xFF2A2A2A)
    val Selection = Color(0xFF3D5AFE)
    val SelectionTransparent = Color(0x443D5AFE)

    val allTrackColors = listOf(TrackBlue, TrackGreen, TrackOrange, TrackRed,
                                 TrackPurple, TrackCyan, TrackPink, TrackBrown)
}