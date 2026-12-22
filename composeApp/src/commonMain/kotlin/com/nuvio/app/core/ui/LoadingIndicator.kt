package com.nuvio.app.core.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp

private val LoadingEasing = CubicBezierEasing(0.333f, 0f, 0.667f, 1f)

@Composable
fun NuvioLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    size: Dp = NuvioTokens.Space.s40,
    active: Boolean = LocalScreenActive.current,
) {
    val brush = if (color == Color.Unspecified) MaterialTheme.themePalette.accentBrush() else SolidColor(color)
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        val frame = rememberLoadingIndicatorFrame(active)

        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    // drawn in an 86 x 80 box; dots and play button are holes in the bubble
                    val scale = this.size.minDimension / 86f
                    val top = (this.size.height - 80f * scale) / 2f
                    val left = (this.size.width - 86f * scale) / 2f
                    fun x(value: Float) = left + value * scale
                    fun y(value: Float) = top + value * scale
                    val body = Path().apply { addRoundRect(RoundRect(x(2f), y(4f), x(84f), y(60f), CornerRadius(10f * scale))) }
                    val tail = Path().apply {
                        moveTo(x(20f), y(56f))
                        lineTo(x(18f), y(76f))
                        lineTo(x(38f), y(56f))
                        close()
                    }
                    val bubble = Path.combine(PathOperation.Union, body, tail)
                    val shape = Path()
                    onDrawBehind {
                        val currentFrame = frame.value.coerceIn(0f, 60f)
                        shape.reset()
                        shape.addPath(bubble)
                        if (currentFrame < 42f) {
                            repeat(3) { index ->
                                val bounce = sin(currentFrame / 21f * 2f * PI.toFloat() - index * 0.9f).coerceAtLeast(0f)
                                shape.addOval(Rect(Offset(x(25f + index * 18f), y(33f - 7f * bounce)), 6f * scale))
                            }
                        } else {
                            val grow = LoadingEasing.transform(((currentFrame - 42f) / 5f).coerceIn(0f, 1f))
                            shape.moveTo(x(45f - 11f * grow), y(32f - 16f * grow))
                            shape.lineTo(x(45f - 11f * grow), y(32f + 16f * grow))
                            shape.lineTo(x(45f + 16f * grow), y(32f))
                            shape.close()
                        }
                        shape.fillType = PathFillType.EvenOdd
                        drawPath(shape, brush)
                    }
                },
        )
    }
}

@Composable
internal fun rememberLoadingIndicatorFrame(active: Boolean): State<Float> =
    if (active) {
        rememberInfiniteTransition(label = "loading_indicator").animateFloat(
            initialValue = 0f,
            targetValue = 60f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 2000, easing = LinearEasing)),
            label = "loading_frame",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
