package com.xucenh.harmona.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerPullGestureTest {
    @Test
    fun continuedPullDuringPlayerOpeningStaysMorph() {
        val gesture = PlayerPullGesture()
        gesture.begin(queueEligible = false)

        assertEquals(PlayerPullTarget.Morph, gesture.targetFor(-20f))
        assertEquals(PlayerPullTarget.Morph, gesture.targetFor(-1_500f))
    }

    @Test
    fun freshPullOnSettledPlayerOpensQueue() {
        val gesture = PlayerPullGesture()
        gesture.begin(queueEligible = true)

        assertEquals(PlayerPullTarget.Queue, gesture.targetFor(-20f))
        assertEquals(PlayerPullTarget.Queue, gesture.targetFor(20f))
    }

    @Test
    fun downwardPullOnSettledPlayerStaysMorphWhenReversed() {
        val gesture = PlayerPullGesture()
        gesture.begin(queueEligible = true)

        assertEquals(PlayerPullTarget.Morph, gesture.targetFor(20f))
        assertEquals(PlayerPullTarget.Morph, gesture.targetFor(-20f))
    }

    @Test
    fun zeroDeltaDoesNotCommitGesture() {
        val gesture = PlayerPullGesture()
        gesture.begin(queueEligible = true)

        assertNull(gesture.targetFor(0f))
        assertEquals(PlayerPullTarget.Queue, gesture.targetFor(-1f))
    }

    @Test
    fun newGestureAfterEndCanOpenQueue() {
        val gesture = PlayerPullGesture()
        gesture.begin(queueEligible = false)
        assertEquals(PlayerPullTarget.Morph, gesture.targetFor(-20f))
        gesture.end()
        gesture.begin(queueEligible = true)
        assertEquals(PlayerPullTarget.Queue, gesture.targetFor(-20f))
    }

    @Test
    fun morphTracksFingerTravel20PercentFasterInBothDirections() {
        val travel = playerMorphTravel(2_100f)
        assertEquals(1_750f, travel, 0.001f)
        assertEquals(
            0.12f,
            morphProgressAfterDrag(progress = 0f, delta = -210f, travel = travel),
            0.0001f,
        )
        assertEquals(
            0.88f,
            morphProgressAfterDrag(progress = 1f, delta = 210f, travel = travel),
            0.0001f,
        )
    }

    @Test
    fun morphProgressClampsToRange() {
        assertEquals(1f, morphProgressAfterDrag(progress = 0.9f, delta = -1_000f, travel = 100f), 0f)
        assertEquals(0f, morphProgressAfterDrag(progress = 0.1f, delta = 1_000f, travel = 100f), 0f)
    }
}
