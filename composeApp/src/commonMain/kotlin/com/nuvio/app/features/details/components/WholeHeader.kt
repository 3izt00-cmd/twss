package com.nuvio.app.features.details.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import com.nuvio.app.core.ui.LocalIsTelevision

/** On a television the header shows whole, its title included, while the remote is on one of its buttons. */
internal fun Modifier.showsWholeHeader(listState: LazyListState, headerHeightPx: () -> Int): Modifier = composed {
    if (!LocalIsTelevision.current) return@composed Modifier
    var isFocused by remember { mutableStateOf(false) }
    val height = headerHeightPx()
    LaunchedEffect(isFocused, height) {
        if (isFocused && height <= listState.layoutInfo.viewportSize.height) listState.animateScrollToItem(0)
    }
    Modifier.onFocusChanged { isFocused = it.hasFocus }
}
