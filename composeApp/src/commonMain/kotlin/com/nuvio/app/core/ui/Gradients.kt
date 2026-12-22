package com.nuvio.app.core.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

fun nuvioOverlayGradientBrush(): Brush = Brush.linearGradient(
    colorStops = arrayOf(
        0f to Color(0xFF21113B),
        0.12f to Color(0xFF21113B),
        0.24f to Color(0xFF232A35),
        0.34f to Color(0xFF232A35),
        0.44f to Color(0xFF232A35),
        0.58f to Color(0xFF232A35),
        0.64f to SoftShade,
        1f to SoftShade,
    ),
    start = Offset(0f, 0f),
    end = Offset(1000f, 1600f),
)

internal val SurfaceEdge = Brush.verticalGradient(
    listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f)),
)
