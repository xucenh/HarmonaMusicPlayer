package com.xucenh.harmona.ui.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Interpolatable
import androidx.compose.ui.graphics.Shape

/**
 * Selection animation for a corner-based shape: [shape] is the morphed outline and [progress] is
 * the shared 0..1 animation fraction, so colors and other shapes on the same element can fade and
 * morph in lockstep with it.
 */
@Immutable
internal data class AnimatedShape(
    val shape: Shape,
    val progress: Float,
)

/**
 * Returns an [AnimatedShape] that morphs its corners from [fromShape] to [toShape] whenever
 * [targetSelected] changes. Both shapes must be corner-based shapes from the same family (e.g.
 * [androidx.compose.foundation.shape.RoundedCornerShape] or
 * [androidx.compose.foundation.shape.CircleShape]); otherwise the outline snaps to the target.
 *
 * Shape changes are spatial, so the default spec is the theme's spatial motion spec.
 */
@Composable
internal fun rememberAnimatedShape(
    fromShape: CornerBasedShape,
    toShape: CornerBasedShape,
    targetSelected: Boolean,
    animationSpec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultSpatialSpec(),
): AnimatedShape {
    val progress by animateFloatAsState(
        targetValue = if (targetSelected) 1f else 0f,
        animationSpec = animationSpec,
        label = "animatedShape",
    )
    val shape = remember(progress, fromShape, toShape) {
        lerpCornerShape(fromShape, toShape, progress)
    }
    return remember(shape, progress) { AnimatedShape(shape, progress) }
}

internal fun lerpCornerShape(
    fromShape: CornerBasedShape,
    toShape: CornerBasedShape,
    fraction: Float,
): Shape =
    Interpolatable.lerp(fromShape, toShape, fraction) as? CornerBasedShape
        ?: if (fraction < 0.5f) fromShape else toShape
