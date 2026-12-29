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
 * The top edge stays flat across the middle and bends down to [radius] at the container
 * edges over the same horizontal distance, matching the header curve's corner shape and
 * staying tangent to the sides so scrolled content has a smooth rounded container edge.
 */
internal fun headerCurveContentShape(radius: Dp = HeaderCurveRadius): Shape =
    HeaderCurveContentShape(radius)

private class HeaderCurveContentShape(private val radius: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val edge = with(density) { radius.toPx() }
        val vertical = edge.coerceAtMost(size.height)
        val horizontal = edge.coerceAtMost(size.width / 2f)
        val kx = horizontal * CurveControlFactor
        val ky = vertical * CurveControlFactor
        val path = Path().apply {
            moveTo(0f, vertical)
            cubicTo(0f, vertical - ky, horizontal - kx, 0f, horizontal, 0f)
            lineTo(size.width - horizontal, 0f)
            cubicTo(
                size.width - horizontal + kx,
                0f,
                size.width,
                vertical - ky,
                size.width,
                vertical,
            )
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is HeaderCurveContentShape && other.radius == radius

    override fun hashCode(): Int = radius.hashCode()
}
