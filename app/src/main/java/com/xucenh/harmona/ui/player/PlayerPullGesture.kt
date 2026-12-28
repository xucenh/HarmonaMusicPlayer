package com.xucenh.harmona.ui.player

internal enum class PlayerPullTarget { Morph, Queue }

internal const val PLAYER_MORPH_DRAG_SPEED = 1.2f

internal fun playerMorphTravel(topTravel: Float): Float =
    topTravel.coerceAtLeast(1f) / PLAYER_MORPH_DRAG_SPEED

/**
 * Locks one full-player pull gesture to a single target.
 *
 * Only an upward pull that starts on a settled player opens the queue. A pull that opens the
 * player (from the mini player or while the player is still animating open), and any continuation
 * of that gesture after the morph reaches full progress, stays on [PlayerPullTarget.Morph].
 */
internal class PlayerPullGesture {
    private var queueEligible = false
    private var target: PlayerPullTarget? = null

    fun begin(queueEligible: Boolean) {
        this.queueEligible = queueEligible
        target = null
    }

    fun targetFor(delta: Float): PlayerPullTarget? {
        target?.let { return it }
        if (delta == 0f) return null
        val resolved = if (queueEligible && delta < 0f) {
            PlayerPullTarget.Queue
        } else {
            PlayerPullTarget.Morph
        }
        target = resolved
        return resolved
    }

    fun end() {
        queueEligible = false
        target = null
    }
}

internal fun morphProgressAfterDrag(progress: Float, delta: Float, travel: Float): Float =
    (progress - delta / travel.coerceAtLeast(1f)).coerceIn(0f, 1f)
