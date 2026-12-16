package com.musicdaw.ui.theme

import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val Shapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
)

// Custom DAW shapes
val DawShapes = object {
    val trackClip = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
    val trackHeader = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
    val button = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
    val sliderThumb = androidx.compose.foundation.shape.RoundedCornerShape(50.dp)
    val dialog = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    val card = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
}