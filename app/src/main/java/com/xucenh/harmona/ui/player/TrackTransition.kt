package com.xucenh.harmona.ui.player

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.unit.IntOffset
import com.xucenh.harmona.ui.TrackChangeDirection

internal fun trackSlideTransition(
    direction: TrackChangeDirection,
    motionScheme: MotionScheme,
): ContentTransform {
    val spatialSpec = motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = motionScheme.defaultEffectsSpec<Float>()
    val entering = if (direction == TrackChangeDirection.Previous) -1 else 1
    val enter = slideInHorizontally(animationSpec = spatialSpec) { fullWidth ->
        entering * fullWidth
    } + fadeIn(animationSpec = effectsSpec)
    val exit = slideOutHorizontally(animationSpec = spatialSpec) { fullWidth ->
        -entering * fullWidth
    } + fadeOut(animationSpec = effectsSpec)
    return enter togetherWith exit
}
