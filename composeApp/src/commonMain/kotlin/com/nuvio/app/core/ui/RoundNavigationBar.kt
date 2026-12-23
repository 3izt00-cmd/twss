package com.nuvio.app.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource

/**
 * The pages as round buttons, side by side in a capsule at the bottom. While the page is
 * scrolled down only the open page's button stays; a tap on it brings the others back.
 */
@Composable
internal fun RoundNavigationBar(
    items: List<FloatingNavigationItem>,
    scrollState: NuvioNavBarScrollState,
    modifier: Modifier = Modifier,
) {
    val open = scrollState.labelVisibility > 0.5f || items.none { it.selected }
    val colors = MaterialTheme.nuvio.colors
    val shape = RoundedCornerShape(29.dp)
    Row(
        modifier = modifier
            .padding(floatingNavigationBarPadding())
                        .shadow(10.dp, shape)
            .clip(shape)
            .background(colors.surfacePopover.copy(alpha = 0.97f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), shape)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            AnimatedVisibility(
                visible = open || item.selected,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                RoundButton(item, onClick = if (open) item.onClick else scrollState::expand)
            }
        }
    }
}

@Composable
private fun RoundButton(item: FloatingNavigationItem, onClick: () -> Unit) {
    val content = item.content
    val label = item.label
    Box(
        modifier = Modifier
            .padding(horizontal = 5.dp)
            .size(46.dp)
            .clip(CircleShape)
            .background(if (item.selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .semantics { contentDescription = label }
            // The profile brings a button of its own; two in one place would hold the remote twice.
            .then(
                if (content != null && LocalIsTelevision.current) {
                    Modifier
                } else {
                    Modifier.selectable(selected = item.selected, role = Role.Tab, onClick = onClick)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (content != null) {
            content(onClick)
        } else if (item.drawable != null) {
            Icon(
                painter = painterResource(item.drawable),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (item.selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.nuvio.colors.textMuted,
            )
        }
    }
}
