package com.nuvio.app.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec

/**
 * How a page follows the remote. The system moves the page on every step, which cuts the pictures
 * at the top and makes a slow television draw everything again. Here a page stays still while the
 * chosen thing is already in sight, and moves far enough for a few steps when it is not.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class TelevisionScroll(private val screenHeightPx: Int) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        // Rows of cards are wider than the screen is tall; they keep the system's steady place.
        if (containerSize > screenHeightPx) return offset - containerSize * PLACE
        // Something nearly as tall as the screen starts at its top.
        if (size >= containerSize * (BOTTOM - TOP)) {
            return offset - minOf(containerSize * TOP, (containerSize - size).coerceAtLeast(0f))
        }
        return when {
            offset < containerSize * TOP -> offset - minOf(containerSize * PLACE_FROM_ABOVE, containerSize * BOTTOM - size)
            offset + size > containerSize * BOTTOM -> offset - containerSize * PLACE
            else -> 0f
        }
    }

    private companion object {
        const val TOP = 0.16f
        const val BOTTOM = 0.9f
        const val PLACE = 0.3f
        const val PLACE_FROM_ABOVE = 0.6f
    }
}
