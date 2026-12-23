package com.nuvio.app.features.details.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import com.nuvio.app.core.ui.LocalIsTelevision

/** On a television the header shows whole, its title included, while the remote is on one of its buttons. */
@Composable
internal fun Modifier.showsWholeHeader(): Modifier =
    if (LocalIsTelevision.current) then(WholeHeaderElement) else this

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
