package com.xucenh.harmona.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val HeaderCurveRadius = 32.dp

internal fun headerCurvePath(size: Size, radius: Float): Path {
    val k = radius * 0.5523f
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
