package com.xucenh.harmona.playback

import androidx.media3.common.Player

enum class RepeatMode {
    Off,
    List,
    Track;

    fun next(): RepeatMode = when (this) {
        Off -> List
        List -> Track
        Track -> Off
    }

    fun toPlayerMode(): Int = when (this) {
        Off -> Player.REPEAT_MODE_OFF
        List -> Player.REPEAT_MODE_ALL
        Track -> Player.REPEAT_MODE_ONE
    }

    companion object {
        fun fromPlayerMode(mode: Int): RepeatMode = when (mode) {
            Player.REPEAT_MODE_ALL -> List
            Player.REPEAT_MODE_ONE -> Track
            else -> Off
        }
    }
}
