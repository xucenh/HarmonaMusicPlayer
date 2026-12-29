package com.xucenh.harmona.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal val HeaderCurveRadius = 32.dp

private const val CurveControlFactor = 0.5523f

internal fun headerCurvePath(size: Size, radius: Float): Path {
    val k = radius * CurveControlFactor
    val flatY = size.height
    return Path().apply {
        moveTo(0f, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width, flatY + radius)
        cubicTo(
            size.width,
            flatY + radius - k,
            size.width - radius + k,
            flatY,
            size.width - radius,
            flatY,
        )
        lineTo(radius, flatY)
        cubicTo(
            radius - k,
            flatY,
            0f,
            flatY + radius - k,
            0f,
            flatY + radius,
        )
        close()
    }
}

internal fun Modifier.headerCurveBackground(
    color: Color,
    radius: Dp = HeaderCurveRadius,
    alpha: () -> Float = { 1f },
): Modifier = drawBehind {
    drawPath(
        path = headerCurvePath(size, radius.toPx()),
        color = color.copy(alpha = alpha().coerceIn(0f, 1f)),
    )
}

/**
 * Clip shape for content that scrolls directly under a [headerCurveBackground] header.
 * With [inset] zero, the curved shoulders match the header curve at the screen edges over
 * the same horizontal distance, so scrolled content is cut out along the header curve
 * instead of a straight line.
 *
 * When the clipped container is inset horizontally by [inset], the shoulders start partway
 * down the same header curve and stay tangent to the container sides, so the gap between
 * header and content stays even across the width without a sharp corner.
 */
internal fun headerCurveContentShape(
    radius: Dp = HeaderCurveRadius,
    inset: Dp = 0.dp,
): Shape = HeaderCurveContentShape(radius, inset)

private class HeaderCurveContentShape(
    private val radius: Dp,
    private val inset: Dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val edge = with(density) { radius.toPx() }
        val insetPx = with(density) { inset.toPx() }.coerceIn(0f, edge)
        val k = edge * CurveControlFactor
        // Header corner cubic from the flat top (edge, 0) to the screen edge (0, edge).
        // Find where the inset container edge starts and how far the header has dropped there.
        var lo = 0f
        var hi = 1f
        repeat(20) {
            val t = (lo + hi) / 2f
            val oneMinus = 1f - t
            val x = edge * oneMinus * oneMinus * oneMinus +
                3f * (edge - k) * oneMinus * oneMinus * t
            if (x > insetPx) lo = t else hi = t
        }
        val t = (lo + hi) / 2f
        val drop = (t * t * (3f * (1f - t) * (edge - k) + t * edge))
            .coerceAtMost(size.height)
        val span = (edge - insetPx).coerceAtMost(size.width / 2f)
        val kx = span * CurveControlFactor
        val ky = drop * CurveControlFactor
        val path = Path().apply {
            moveTo(0f, drop)
            cubicTo(0f, drop - ky, span - kx, 0f, span, 0f)
            lineTo(size.width - span, 0f)
            cubicTo(
                size.width - span + kx,
                0f,
                size.width,
                drop - ky,
                size.width,
                drop,
            )
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is HeaderCurveContentShape && other.radius == radius && other.inset == inset

    override fun hashCode(): Int = 31 * radius.hashCode() + inset.hashCode()
}
