package com.nuvio.app.features.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.nuvio.app.core.ui.NuvioAsyncImage
import com.nuvio.app.core.ui.NuvioDesktopImageScaling
import kotlinx.coroutines.delay

private const val TRIES = 6

/** How long to wait before the picture is asked for once more, after it failed [tries] times. */
internal fun waitBeforeTry(tries: Int): Long = (1_500L shl tries.coerceIn(0, 5)).coerceAtMost(30_000L)

/** A picture that is asked for again when it fails: a weak connection would leave its tile empty until the app is opened anew. */
@Composable
internal fun PatientImage(model: Any?, contentDescription: String?, modifier: Modifier, contentScale: ContentScale) {
    var tries by remember(model) { mutableIntStateOf(0) }
    var hasFailed by remember(model) { mutableStateOf(false) }
    if (hasFailed && tries < TRIES) {
        LaunchedEffect(model, tries) {
            delay(waitBeforeTry(tries))
            hasFailed = false
            tries += 1
        }
    }
    key(tries) {
        NuvioAsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            desktopImageScaling = NuvioDesktopImageScaling.Card,
            onError = { hasFailed = true },
        )
    }
}
