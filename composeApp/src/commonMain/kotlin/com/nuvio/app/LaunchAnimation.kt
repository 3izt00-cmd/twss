package com.nuvio.app

import com.nuvio.app.core.ui.LocalIsTelevision
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.nuvio.app.features.settings.AppIconOption
import kotlinx.coroutines.flow.first
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.app_brand_name
import org.jetbrains.compose.resources.stringResource

internal val LocalLaunchAnimationLoading = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }

internal val LocalLaunchIcon = staticCompositionLocalOf { AppIconOption.ORIGINAL }

private val PhraseLines = listOf(listOf("That's", "What"), listOf("She", "Said"))
private const val INTRO_MS = 2_400
private const val WORD_IN_MS = 420f
private const val WORD_EVERY_MS = 190f
private const val LEAVE_AT_MS = 1_950f

/** The phrase is said word by word, stays a moment and goes. */
@Composable
internal fun LaunchAnimation(onFinished: () -> Unit) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val clock = remember { Animatable(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.currentStateFlow.first { it == Lifecycle.State.RESUMED }
        withFrameNanos { }
        clock.animateTo(INTRO_MS.toFloat(), tween(INTRO_MS, easing = LinearEasing))
        currentOnFinished()
    }

    val isTelevision = LocalIsTelevision.current
    val name = stringResource(Res.string.app_brand_name)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier
                .clearAndSetSemantics { contentDescription = name }
                .graphicsLayer {
                    val leaving = eased((clock.value - LEAVE_AT_MS) / (INTRO_MS - LEAVE_AT_MS))
                    alpha = 1f - leaving
                    scaleX = 1f + leaving * 0.06f
                    scaleY = scaleX
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PhraseLines.forEachIndexed { row, words ->
                Row(horizontalArrangement = Arrangement.spacedBy(if (isTelevision) 24.dp else 12.dp)) {
                    words.forEachIndexed { column, word ->
                        val startsAt = (row * words.size + column) * WORD_EVERY_MS
                        Text(
                            text = word,
                            modifier = Modifier.graphicsLayer {
                                val shown = eased((clock.value - startsAt) / WORD_IN_MS)
                                alpha = shown
                                translationY = (1f - shown) * 18.dp.toPx()
                            },
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = if (isTelevision) 92.sp else 46.sp,
                                lineHeight = if (isTelevision) 106.sp else 54.sp,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun eased(fraction: Float): Float = FastOutSlowInEasing.transform(fraction.coerceIn(0f, 1f))
