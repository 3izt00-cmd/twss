package com.nuvio.app

import com.nuvio.app.core.ui.LocalIsTelevision
import com.nuvio.app.core.ui.SmileMark
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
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
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.flow.first
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.app_brand_name
import org.jetbrains.compose.resources.stringResource

internal val LocalLaunchAnimationLoading = staticCompositionLocalOf<((Boolean) -> Unit)?> { null }

internal val LocalLaunchIcon = staticCompositionLocalOf { AppIconOption.ORIGINAL }

private const val INTRO_MS = 2_400
private const val ROLL_MS = 980f
private const val LETTERS_AT_MS = 860f
private const val LETTER_IN_MS = 360f
private const val LETTER_EVERY_MS = 70f
private const val LEAVE_AT_MS = 1_980f

/** The logo rolls in, rocks to a stop, and the name comes up letter by letter under it. */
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
    val markSize = if (isTelevision) 190.dp else 124.dp
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // From just outside the edge, whatever the screen.
            val distance = maxWidth / 2 + markSize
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
                verticalArrangement = Arrangement.spacedBy(if (isTelevision) 34.dp else 22.dp),
            ) {
                SmileMark(
                    Modifier.size(markSize).graphicsLayer {
                        val left = rollLeft(clock.value / ROLL_MS)
                        translationX = -left * distance.toPx()
                        rotationZ = -left * 360f + rock(clock.value - ROLL_MS)
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(if (isTelevision) 14.dp else 8.dp)) {
                    name.forEachIndexed { index, letter ->
                        Text(
                            text = letter.toString(),
                            modifier = Modifier.graphicsLayer {
                                val shown = eased((clock.value - LETTERS_AT_MS - index * LETTER_EVERY_MS) / LETTER_IN_MS)
                                alpha = shown
                                translationY = (1f - shown) * 16.dp.toPx()
                            },
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = if (isTelevision) 76.sp else 42.sp,
                                lineHeight = if (isTelevision) 88.sp else 50.sp,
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

/** How much of the way is still ahead: all of it at 0, none from 1 on, slowing down as a thing that rolls does. */
internal fun rollLeft(fraction: Float): Float {
    val left = 1f - fraction.coerceIn(0f, 1f)
    return left * left * left
}

/** A few degrees to and fro once it stands, dying away. */
internal fun rock(sinceMs: Float): Float =
    if (sinceMs <= 0f) 0f else 9f * sin(sinceMs / 95f) * exp(-sinceMs / 210f)

private fun eased(fraction: Float): Float = FastOutSlowInEasing.transform(fraction.coerceIn(0f, 1f))
