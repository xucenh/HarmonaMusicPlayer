package com.xucenh.harmona.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatModeTest {
    @Test
    fun next_cyclesOffListTrackOff() {
        assertEquals(RepeatMode.List, RepeatMode.Off.next())
        assertEquals(RepeatMode.Track, RepeatMode.List.next())
        assertEquals(RepeatMode.Off, RepeatMode.Track.next())
    }

    @Test
    fun playerModeMapping_roundTripsAllModes() {
        assertEquals(Player.REPEAT_MODE_OFF, RepeatMode.Off.toPlayerMode())
        assertEquals(Player.REPEAT_MODE_ALL, RepeatMode.List.toPlayerMode())
        assertEquals(Player.REPEAT_MODE_ONE, RepeatMode.Track.toPlayerMode())
        assertEquals(RepeatMode.Off, RepeatMode.fromPlayerMode(Player.REPEAT_MODE_OFF))
        assertEquals(RepeatMode.List, RepeatMode.fromPlayerMode(Player.REPEAT_MODE_ALL))
        assertEquals(RepeatMode.Track, RepeatMode.fromPlayerMode(Player.REPEAT_MODE_ONE))
    }

    @Test
    fun unknownPlayerMode_mapsToOff() {
        assertEquals(RepeatMode.Off, RepeatMode.fromPlayerMode(Int.MAX_VALUE))
    }
}
