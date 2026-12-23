package com.nuvio.app.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Lets a picture in the top corner melt into the page: towards the words beside it when [sideways],
 * and at its foot. It only paints the page's colour over the edges, which costs a television little.
 */
internal fun Modifier.meltsInto(page: Color, sideways: Boolean, isRtl: Boolean): Modifier = drawWithContent {
    drawContent()
    if (sideways) {
        drawRect(
            Brush.horizontalGradient(
                0.00f to page,
                0.16f to page.copy(alpha = 0.78f),
                0.38f to page.copy(alpha = 0.22f),
                0.54f to page.copy(alpha = 0f),
                startX = if (isRtl) size.width else 0f,
                endX = if (isRtl) 0f else size.width,
            ),
        )
    }
    drawRect(
        Brush.verticalGradient(
            0.58f to page.copy(alpha = 0f),
            0.80f to page.copy(alpha = 0.55f),
            1.00f to page,
        ),
    )
}
