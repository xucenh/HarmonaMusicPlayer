package com.xucenh.harmona.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Interpolatable
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Returns a [Shape] that morphs its corners to [targetShape] with [animationSpec] whenever the
 * target changes. Both shapes must be corner-based shapes from the same family (e.g.
 * [androidx.compose.foundation.shape.RoundedCornerShape] or [androidx.compose.foundation.shape.CircleShape]);
 * otherwise the outline snaps to the target shape.
 */
@Composable
internal fun rememberAnimatedShape(
    targetShape: CornerBasedShape,
    animationSpec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultEffectsSpec(),
): Shape {
    val state = remember(animationSpec) {
        AnimatedShapeState(initialShape = targetShape, spec = animationSpec)
    }
    LaunchedEffect(targetShape, state) { state.animateTo(targetShape) }
    return remember(state) {
        object : Shape {
            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density,
            ): Outline = state.currentShape.createOutline(size, layoutDirection, density)
        }
    }
}

@Stable
private class AnimatedShapeState(
    initialShape: CornerBasedShape,
    private val spec: FiniteAnimationSpec<Float>,
) {
    private var startShape: CornerBasedShape = initialShape
    private var targetShape: CornerBasedShape = initialShape
    private val progress = Animatable(1f)

    private var cachedProgress = -1f
    private var cachedShape: CornerBasedShape? = null

    val currentShape: CornerBasedShape
        get() {
            val currentProgress = progress.value
            val cached = cachedShape
            if (currentProgress == cachedProgress && cached != null) {
                return cached
            }
            val morphed = lerpShapes(startShape, targetShape, currentProgress)
            cachedProgress = currentProgress
            cachedShape = morphed
            return morphed
        }

    suspend fun animateTo(newTarget: CornerBasedShape) {
        if (targetShape == newTarget) return

        if (newTarget == startShape) {
            // Reversed before the animation finished: flip progress and carry velocity.
            startShape = targetShape
            targetShape = newTarget
            cachedShape = null
            val currentProgress = progress.value
            val currentVelocity = progress.velocity
            progress.snapTo(1f - currentProgress)
            progress.animateTo(1f, spec, initialVelocity = -currentVelocity)
        } else {
            // Freeze the currently visible shape so the new morph starts from it.
            val currentProgress = progress.value
            val previousStart = startShape
            val previousTarget = targetShape
            startShape = when (currentProgress) {
                1f -> previousTarget
                0f -> previousStart
                else -> lerpShapes(previousStart, previousTarget, currentProgress)
            }
            targetShape = newTarget
            cachedShape = null
            progress.snapTo(0f)
            progress.animateTo(1f, spec)
        }
    }
}

private fun lerpShapes(
    start: CornerBasedShape,
    target: CornerBasedShape,
    fraction: Float,
): CornerBasedShape =
    Interpolatable.lerp(start, target, fraction) as? CornerBasedShape
        ?: if (fraction < 0.5f) start else target
