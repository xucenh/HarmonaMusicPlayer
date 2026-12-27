package com.xucenh.harmona.ui.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Interpolatable
import androidx.compose.ui.graphics.Shape

/**
 * Returns a [Shape] that morphs its corners from [fromShape] to [toShape] whenever [targetSelected]
 * changes. Both shapes must be corner-based shapes from the same family (e.g.
 * [androidx.compose.foundation.shape.RoundedCornerShape] or
 * [androidx.compose.foundation.shape.CircleShape]); otherwise the outline snaps to the target.
 *
 * Shape changes are spatial, so the default spec is the theme's spatial motion spec, and the
 * animated progress is read during composition so every frame of the morph is rendered.
 */
@Composable
internal fun rememberAnimatedShape(
    fromShape: CornerBasedShape,
    toShape: CornerBasedShape,
    targetSelected: Boolean,
    animationSpec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultSpatialSpec(),
): Shape {
    val progress by animateFloatAsState(
        targetValue = if (targetSelected) 1f else 0f,
        animationSpec = animationSpec,
        label = "animatedShape",
    )
    return remember(progress, fromShape, toShape) {
        lerpShapes(fromShape, toShape, progress)
    }
}

private fun lerpShapes(
    start: CornerBasedShape,
    target: CornerBasedShape,
    fraction: Float,
): CornerBasedShape =
    Interpolatable.lerp(start, target, fraction) as? CornerBasedShape
        ?: if (fraction < 0.5f) start else target
