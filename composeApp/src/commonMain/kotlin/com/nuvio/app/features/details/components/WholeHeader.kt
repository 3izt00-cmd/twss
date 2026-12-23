package com.nuvio.app.features.details.components

import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import com.nuvio.app.core.ui.LocalIsTelevision

private const val SCREEN_STEP = 0.6f
private const val MOST_STEPS = 5

/**
 * On a television the header shows whole, its title included, while the remote is on one of its
 * buttons. It then fills the screen, so a step down first brings up the page until there is
 * something to stand on.
 */
@Composable
internal fun Modifier.showsWholeHeader(listState: LazyListState): Modifier {
    if (!LocalIsTelevision.current) return this
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    return this
        .onKeyEvent { event ->
            if (event.key != Key.DirectionDown || event.type != KeyEventType.KeyDown) return@onKeyEvent false
            if (!focusManager.moveFocus(FocusDirection.Down)) {
                scope.launch {
                    for (step in 0 until MOST_STEPS) {
                        val moved = listState.scrollBy(listState.layoutInfo.viewportSize.height * SCREEN_STEP)
                        withFrameNanos { }
                        if (focusManager.moveFocus(FocusDirection.Down) || moved < 1f) break
                    }
                }
            }
            true
        }
        .then(WholeHeaderElement)
}

private data object WholeHeaderElement : ModifierNodeElement<WholeHeaderNode>() {
    override fun create() = WholeHeaderNode()
    override fun update(node: WholeHeaderNode) = Unit
}

/** A button asking to be seen asks for all of the header instead. */
private class WholeHeaderNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        if (isAttached) bringIntoView()
    }
}
