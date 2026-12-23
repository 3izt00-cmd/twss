package com.nuvio.app.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SwitchColors
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

// The parts of the "That's What She Said" door sign that the interface is built from:
// the quiet panels, the speech bubble and the smiling play mark.

internal enum class BubbleTail { End, Bottom, BottomCenter }

/** A speech bubble that keeps its tail inside the given size. */
internal class SpeechBubbleShape(
    private val side: BubbleTail,
    private val tail: Dp = 8.dp,
    private val radius: Dp = 6.dp,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val tailPx = with(density) { tail.toPx() }
        val radiusPx = with(density) { radius.toPx() }
        val rtl = layoutDirection == LayoutDirection.Rtl
        val body = when (side) {
            BubbleTail.Bottom, BubbleTail.BottomCenter -> Rect(0f, 0f, size.width, size.height - tailPx)
            BubbleTail.End -> if (rtl) Rect(tailPx, 0f, size.width, size.height) else Rect(0f, 0f, size.width - tailPx, size.height)
        }
        val tailPath = Path().apply {
            if (side == BubbleTail.Bottom) {
                val near = if (rtl) size.width - tailPx * 2 else tailPx * 2
                val far = if (rtl) near - tailPx * 1.8f else near + tailPx * 1.8f
                moveTo(near, body.bottom - 1f)
                lineTo(near, size.height)
                lineTo(far, body.bottom - 1f)
            } else if (side == BubbleTail.BottomCenter) {
                val center = size.width / 2
                moveTo(center - tailPx, body.bottom - 1f)
                lineTo(center, size.height)
                lineTo(center + tailPx, body.bottom - 1f)
            } else {
                val middle = size.height / 2
                val base = if (rtl) body.left + 1f else body.right - 1f
                moveTo(base, middle - tailPx)
                lineTo(if (rtl) 0f else size.width, middle)
                lineTo(base, middle + tailPx)
            }
            close()
        }
        val bodyPath = Path().apply { addRoundRect(RoundRect(body, CornerRadius(radiusPx))) }
        return Outline.Generic(Path.combine(PathOperation.Union, bodyPath, tailPath))
    }
}

/** Squared corners for photos, badges and round-by-default buttons. */
internal val SignCorner = RoundedCornerShape(16.dp)

/** A quiet panel, one shade above the page and without any outline. */
@Composable
internal fun Modifier.signFrame(radius: Dp = 14.dp): Modifier {
    val ground = MaterialTheme.nuvio.colors.surface
    return drawBehind {
        drawRoundRect(color = ground, cornerRadius = CornerRadius(maxOf(radius, 14.dp).toPx()))
    }
}

/** The logo: the smiling play mark from the app icon. */
@Composable
internal fun SmileMark(modifier: Modifier = Modifier) {
    val line = MaterialTheme.nuvio.colors.accent
    val ground = MaterialTheme.nuvio.colors.background
    Spacer(modifier.drawBehind { drawSmileMark(line, ground) })
}

/** The logo on a plate, as the icon looks. */
@Composable
internal fun SmileSign(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).signFrame(radius = size / 4)) {
        SmileMark(Modifier.fillMaxSize().padding(size / 4))
    }
}

/** An on/off door slider: the plate moves across and shows the play mark when it is on. */
@Composable
internal fun OfficeSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") colors: SwitchColors? = null,
) {
    val tokens = MaterialTheme.nuvio
    val line = tokens.colors.accent
    val ground = tokens.colors.background
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "office_switch")
    Spacer(
        modifier
            .size(width = 54.dp, height = 30.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .then(
                if (onCheckedChange != null) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onCheckedChange,
                    )
                } else {
                    Modifier
                },
            )
            .drawBehind {
                val stroke = 1.dp.toPx()
                val corner = CornerRadius(10.dp.toPx())
                val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - position else position
                drawRoundRect(if (checked) line else ground, cornerRadius = corner)
                drawRoundRect(
                    color = line.copy(alpha = if (checked) 1f else 0.25f),
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = corner,
                    style = Stroke(stroke),
                )
                val gap = 5.dp.toPx()
                val plate = size.height - gap * 2
                val left = gap + (size.width - gap * 2 - plate) * fraction
                drawRoundRect(
                    color = if (checked) ground else line.copy(alpha = 0.6f),
                    topLeft = Offset(left, gap),
                    size = Size(plate, plate),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
                if (checked) {
                    val mark = Path().apply {
                        moveTo(left + plate * 0.34f, gap + plate * 0.24f)
                        lineTo(left + plate * 0.34f, gap + plate * 0.76f)
                        lineTo(left + plate * 0.78f, gap + plate * 0.5f)
                        close()
                    }
                    drawPath(mark, line)
                }
            },
    )
}

@Composable
internal fun OfficePlayIcon(color: Color, size: Dp = 16.dp) {
    Spacer(
        Modifier.size(size).drawBehind {
            val edge = this.size.width
            val triangle = Path().apply {
                moveTo(edge * 0.14f, edge * 0.08f)
                lineTo(edge * 0.14f, edge * 0.92f)
                lineTo(edge * 0.92f, edge * 0.5f)
                close()
            }
            drawPath(triangle, color)
        },
    )
}

// The app icon's mark, in the icon's own coordinates.
private const val MARK_LEFT = 318f
private const val MARK_TOP = 270f
private const val MARK_WIDTH = 420f
private const val MARK_HEIGHT = 484f

/** A play mark that smiles; [ground] shows through the smile. */
private fun DrawScope.drawSmileMark(line: Color, ground: Color) {
    val factor = min(size.width / MARK_WIDTH, size.height / MARK_HEIGHT)
    val triangle = Path().apply {
        moveTo(360f, 312.5f)
        lineTo(696f, 512f)
        lineTo(360f, 711.5f)
        close()
    }
    val smile = Path().apply {
        moveTo(392f, 534f)
        quadraticTo(466f, 622f, 556f, 534f)
    }
    withTransform({
        translate((size.width - MARK_WIDTH * factor) / 2, (size.height - MARK_HEIGHT * factor) / 2)
        scale(factor, factor, Offset.Zero)
        translate(-MARK_LEFT, -MARK_TOP)
    }) {
        drawPath(triangle, line)
        drawPath(triangle, line, style = Stroke(84f, join = StrokeJoin.Round))
        drawPath(smile, ground, style = Stroke(34f, cap = StrokeCap.Round))
    }
}
