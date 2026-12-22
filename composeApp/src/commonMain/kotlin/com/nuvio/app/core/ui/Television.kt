package com.nuvio.app.core.ui

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The same app on a television: a remote moves between the buttons, so the one in focus must show. */
internal val LocalIsTelevision = staticCompositionLocalOf { false }

/** A television is watched from across the room, but its screen counts as a small one. */
internal const val TELEVISION_SCALE = 0.82f

/** Draws a frame in the accent colour around whatever the remote is on. */
internal class TelevisionFocusIndication(private val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        TelevisionFocusNode(interactionSource, color)

    override fun equals(other: Any?): Boolean = other is TelevisionFocusIndication && other.color == color

    override fun hashCode(): Int = color.hashCode()
}

private class TelevisionFocusNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
) : Modifier.Node(), DrawModifierNode {
    private var isFocused = false
    private var isPressed = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> isFocused = true
                    is FocusInteraction.Unfocus -> isFocused = false
                    is PressInteraction.Press -> isPressed = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> isPressed = false
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!isFocused && !isPressed) return
        val line = 3.dp.toPx()
        val corner = CornerRadius(minOf(12.dp.toPx(), size.minDimension / 2))
        drawRoundRect(color.copy(alpha = if (isPressed) 0.3f else 0.12f), cornerRadius = corner)
        drawRoundRect(
            color = color,
            topLeft = Offset(line / 2, line / 2),
            size = Size((size.width - line).coerceAtLeast(0f), (size.height - line).coerceAtLeast(0f)),
            cornerRadius = corner,
            style = Stroke(line),
        )
    }
}

/** For areas that only a finger needs, such as the shade behind a panel: the remote passes them by. */
@Composable
internal fun Modifier.touchOnly(): Modifier =
    if (LocalIsTelevision.current) focusProperties { canFocus = false } else this

/** A panel that opens over the page takes the remote with it, and keeps it until it closes. */
@Composable
internal fun Modifier.takesRemote(): Modifier {
    if (!LocalIsTelevision.current) return this
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) {
        delay(300)
        runCatching { requester.requestFocus() }
    }
    return focusRequester(requester)
        .focusProperties { onExit = { cancelFocusChange() } }
        .focusGroup()
}

/** A new page starts with nothing in focus; on a television something always has to be. */
@Composable
internal fun TelevisionFocusKeeper(content: @Composable () -> Unit) {
    if (!LocalIsTelevision.current) {
        content()
        return
    }
    val focusManager = LocalFocusManager.current
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(hasFocus) {
        while (!hasFocus) {
            delay(450)
            runCatching { focusManager.moveFocus(FocusDirection.Next) }
        }
    }
    Box(Modifier.fillMaxSize().onFocusChanged { hasFocus = it.hasFocus }) { content() }
}
