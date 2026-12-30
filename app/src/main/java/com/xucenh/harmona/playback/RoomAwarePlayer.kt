package com.xucenh.harmona.playback

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.xucenh.harmona.rooms.RoomEvent

@androidx.annotation.OptIn(UnstableApi::class)
internal class RoomAwarePlayer(
    player: Player,
    private val controller: RoomPlaybackController,
) : ForwardingPlayer(player) {
    override fun getAvailableCommands(): Player.Commands {
        val base = super.getAvailableCommands()
        if (!controller.isRoomModeActive()) return base
        return base.buildUpon()
            .add(Player.COMMAND_PLAY_PAUSE)
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
            .build()
    }

    override fun isCommandAvailable(command: Int): Boolean {
        if (controller.isRoomModeActive() && command in ROOM_COMMANDS) return true
        return super.isCommandAvailable(command)
    }

    override fun play() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Play)
        } else {
            super.play()
        }
    }

    override fun pause() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Pause)
        } else {
            super.pause()
        }
    }

    override fun setPlayWhenReady(playWhenReady: Boolean) {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(if (playWhenReady) RoomEvent.Play else RoomEvent.Pause)
        } else {
            super.setPlayWhenReady(playWhenReady)
        }
    }

    override fun seekTo(positionMs: Long) {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Seek(positionMs.coerceAtLeast(0L)))
        } else {
            super.seekTo(positionMs)
        }
    }

    override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
        if (!controller.isRoomModeActive()) {
            super.seekTo(mediaItemIndex, positionMs)
            return
        }
        if (mediaItemIndex <= 0) {
            controller.sendEvent(RoomEvent.Seek(positionMs.coerceAtLeast(0L)))
        } else {
            controller.sendEvent(RoomEvent.QueueJump(mediaItemIndex))
        }
    }

    override fun seekToDefaultPosition() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Seek(0L))
        } else {
            super.seekToDefaultPosition()
        }
    }

    override fun seekToDefaultPosition(mediaItemIndex: Int) {
        if (!controller.isRoomModeActive()) {
            super.seekToDefaultPosition(mediaItemIndex)
            return
        }
        if (mediaItemIndex <= 0) {
            controller.sendEvent(RoomEvent.Seek(0L))
        } else {
            controller.sendEvent(RoomEvent.QueueJump(mediaItemIndex))
        }
    }

    override fun seekToNext() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Next)
        } else {
            super.seekToNext()
        }
    }

    override fun seekToNextMediaItem() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Next)
        } else {
            super.seekToNextMediaItem()
        }
    }

    override fun seekToPrevious() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Prev)
        } else {
            super.seekToPrevious()
        }
    }

    override fun seekToPreviousMediaItem() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(RoomEvent.Prev)
        } else {
            super.seekToPreviousMediaItem()
        }
    }

    override fun seekBack() {
        if (controller.isRoomModeActive()) {
            controller.sendEvent(
                RoomEvent.Seek(
                    (currentPosition - seekBackIncrement).coerceAtLeast(0L),
                ),
            )
        } else {
            super.seekBack()
        }
    }

    override fun seekForward() {
        if (controller.isRoomModeActive()) {
            val max = duration.takeIf { it != androidx.media3.common.C.TIME_UNSET && it > 0L }
                ?: Long.MAX_VALUE
            controller.sendEvent(
                RoomEvent.Seek((currentPosition + seekForwardIncrement).coerceAtMost(max)),
            )
        } else {
            super.seekForward()
        }
    }

    override fun setRepeatMode(repeatMode: Int) {
        if (!controller.isRoomModeActive()) super.setRepeatMode(repeatMode)
    }

    override fun setShuffleModeEnabled(enabled: Boolean) {
        if (!controller.isRoomModeActive()) super.setShuffleModeEnabled(enabled)
    }

    private companion object {
        val ROOM_COMMANDS = setOf(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_TO_MEDIA_ITEM,
        )
    }
}
