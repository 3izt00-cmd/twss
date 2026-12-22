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
// the double frame, the speech bubble and the two figures.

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
internal val SignCorner = RoundedCornerShape(10.dp)

/** A quiet panel, one shade above the page and without any outline. */
@Composable
internal fun Modifier.signFrame(radius: Dp = 14.dp): Modifier {
    val ground = MaterialTheme.nuvio.colors.surface
    return drawBehind {
        drawRoundRect(color = ground, cornerRadius = CornerRadius(maxOf(radius, 14.dp).toPx()))
    }
}

/** The double line around the door sign; only the logo itself wears it. */
@Composable
private fun Modifier.logoFrame(radius: Dp): Modifier {
    val line = MaterialTheme.nuvio.colors.accent
    val ground = MaterialTheme.nuvio.colors.background
    return drawBehind {
        val outer = 2.dp.toPx()
        val inner = 1.dp.toPx()
        val inset = 5.dp.toPx()
        val corner = radius.toPx()
        drawRoundRect(color = ground, cornerRadius = CornerRadius(corner))
        drawRoundRect(
            color = line,
            topLeft = Offset(outer / 2, outer / 2),
            size = Size(size.width - outer, size.height - outer),
            cornerRadius = CornerRadius(corner),
            style = Stroke(outer),
        )
        if (size.width > inset * 2 && size.height > inset * 2) {
            drawRoundRect(
                color = line.copy(alpha = line.alpha * 0.45f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = CornerRadius((corner - outer).coerceAtLeast(0f)),
                style = Stroke(inner),
            )
        }
    }
}

/** The man with the briefcase and the woman at her desk. */
@Composable
internal fun OfficeFigures(modifier: Modifier = Modifier) {
    val line = MaterialTheme.nuvio.colors.accent
    val ground = MaterialTheme.nuvio.colors.background
    Spacer(modifier.drawBehind { drawOfficeFigures(line, ground) })
}

/** The whole logo: the two figures inside the sign. */
@Composable
internal fun OfficeSignMark(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).logoFrame(radius = size / 9)) {
        OfficeFigures(Modifier.fillMaxSize().padding(size / 6))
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

// Same coordinates as sign.js, which draws the app icon.
private fun DrawScope.drawOfficeFigures(line: Color, ground: Color) {
    val width = 412f
    val height = 380f
    val factor = min(size.width / width, size.height / height)
    fun DrawScope.plate(x: Float, y: Float, w: Float, h: Float, radius: Float, color: Color = line) =
        drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(radius))
    fun shape(vararg points: Float, closed: Boolean) = Path().apply {
        moveTo(points[0], points[1])
        for (index in 2 until points.size step 2) lineTo(points[index], points[index + 1])
        if (closed) close()
    }
    fun DrawScope.limb(stroke: Float, vararg points: Float, color: Color = line) =
        drawPath(shape(*points, closed = false), color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    fun DrawScope.solid(join: Float, vararg points: Float, color: Color = line) {
        val path = shape(*points, closed = true)
        drawPath(path, color)
        drawPath(path, color, style = Stroke(join, join = StrokeJoin.Round))
    }

    withTransform({
        translate((size.width - width * factor) / 2, (size.height - height * factor) / 2)
        scale(factor, factor, Offset.Zero)
        translate(-50f, -70f)
    }) {
        // man
        drawCircle(line, 30f, Offset(156f, 132f))
        plate(96f, 172f, 120f, 64f, 30f)
        plate(96f, 196f, 26f, 112f, 13f)
        plate(190f, 196f, 26f, 112f, 13f)
        plate(128f, 180f, 56f, 136f, 8f)
        plate(128f, 290f, 25f, 152f, 12.5f)
        plate(159f, 290f, 25f, 152f, 12.5f)
        plate(54f, 312f, 90f, 74f, 14f, ground)
        limb(7f, 86f, 318f, 86f, 305f, 112f, 305f, 112f, 318f)
        plate(60f, 318f, 78f, 62f, 8f)
        // desk, chair and woman
        limb(10f, 430f, 268f, 430f, 440f)
        limb(10f, 368f, 384f, 430f, 384f)
        limb(10f, 368f, 384f, 368f, 440f)
        limb(10f, 234f, 330f, 340f, 330f)
        limb(10f, 266f, 330f, 266f, 440f)
        limb(16f, 396f, 192f, 408f, 192f, 417f, 197f, 423f, 206f, 425f, 217f, 424f, 230f)
        drawCircle(line, 28f, Offset(380f, 200f))
        limb(42f, 392f, 262f, 394f, 350f)
        limb(34f, 394f, 354f, 326f, 356f)
        limb(25f, 324f, 358f, 308f, 430f)
        limb(32f, 386f, 264f, 352f, 311f, 302f, 312f, color = ground)
        limb(20f, 386f, 264f, 352f, 311f, 302f, 312f)
        // what she said
        plate(226f, 84f, 112f, 80f, 22f)
        solid(6f, 300f, 156f, 330f, 146f, 346f, 182f)
        solid(8f, 270f, 105f, 270f, 143f, 301f, 124f, color = ground)
    }
}
