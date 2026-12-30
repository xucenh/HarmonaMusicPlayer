package com.xucenh.harmona.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand
import com.xucenh.harmona.rooms.RoomEvent

internal const val SET_SHUFFLE_ORDER_ACTION = "com.xucenh.harmona.action.SET_SHUFFLE_ORDER"
internal const val SHUFFLE_ORDER_KEY = "shuffle_order"
internal const val SHUFFLE_FINGERPRINT_KEY = "shuffle_queue_fingerprint"

internal const val ROOM_JOIN_ACTION = "com.xucenh.harmona.action.ROOM_JOIN"
internal const val ROOM_LEAVE_ACTION = "com.xucenh.harmona.action.ROOM_LEAVE"
internal const val ROOM_EVENT_ACTION = "com.xucenh.harmona.action.ROOM_EVENT"
internal const val ROOM_ID_KEY = "room_id"
internal const val ROOM_NAME_KEY = "room_name"
internal const val ROOM_EVENT_TYPE_KEY = "event_type"
internal const val ROOM_POSITION_MS_KEY = "position_ms"
internal const val ROOM_INDEX_KEY = "index"
internal const val ROOM_FROM_INDEX_KEY = "from_index"
internal const val ROOM_TO_INDEX_KEY = "to_index"
internal const val ROOM_TRACK_ID_KEY = "track_id"

internal fun setShuffleOrderCommand(): SessionCommand =
    SessionCommand(SET_SHUFFLE_ORDER_ACTION, Bundle.EMPTY)

internal fun roomJoinCommand(): SessionCommand =
    SessionCommand(ROOM_JOIN_ACTION, Bundle.EMPTY)

internal fun roomLeaveCommand(): SessionCommand =
    SessionCommand(ROOM_LEAVE_ACTION, Bundle.EMPTY)

internal fun roomEventCommand(): SessionCommand =
    SessionCommand(ROOM_EVENT_ACTION, Bundle.EMPTY)

internal fun roomJoinArgs(roomId: String, roomName: String): Bundle = Bundle().apply {
    putString(ROOM_ID_KEY, roomId)
    putString(ROOM_NAME_KEY, roomName)
}

internal fun roomEventArgs(event: RoomEvent): Bundle = Bundle().apply {
    when (event) {
        RoomEvent.Play -> putString(ROOM_EVENT_TYPE_KEY, "play")
        RoomEvent.Pause -> putString(ROOM_EVENT_TYPE_KEY, "pause")
        is RoomEvent.Seek -> {
            putString(ROOM_EVENT_TYPE_KEY, "seek")
            putLong(ROOM_POSITION_MS_KEY, event.positionMs.coerceAtLeast(0L))
        }
        RoomEvent.Next -> putString(ROOM_EVENT_TYPE_KEY, "next")
        RoomEvent.Prev -> putString(ROOM_EVENT_TYPE_KEY, "prev")
        is RoomEvent.QueueJump -> {
            putString(ROOM_EVENT_TYPE_KEY, "queue_jump")
            putInt(ROOM_INDEX_KEY, event.index)
        }
        is RoomEvent.QueueRemove -> {
            putString(ROOM_EVENT_TYPE_KEY, "queue_remove")
            putInt(ROOM_INDEX_KEY, event.index)
        }
        is RoomEvent.QueueMove -> {
            putString(ROOM_EVENT_TYPE_KEY, "queue_move")
            putInt(ROOM_FROM_INDEX_KEY, event.from)
            putInt(ROOM_TO_INDEX_KEY, event.to)
        }
        is RoomEvent.QueueAdd -> {
            putString(ROOM_EVENT_TYPE_KEY, "queue_add")
            putLong(ROOM_TRACK_ID_KEY, event.trackId)
        }
        RoomEvent.Leave -> putString(ROOM_EVENT_TYPE_KEY, "leave")
    }
}

internal fun roomEventFromArgs(args: Bundle): RoomEvent? =
    when (args.getString(ROOM_EVENT_TYPE_KEY)) {
        "play" -> RoomEvent.Play
        "pause" -> RoomEvent.Pause
        "seek" -> RoomEvent.Seek(args.getLong(ROOM_POSITION_MS_KEY, 0L))
        "next" -> RoomEvent.Next
        "prev" -> RoomEvent.Prev
        "queue_jump" -> RoomEvent.QueueJump(args.getInt(ROOM_INDEX_KEY))
        "queue_remove" -> RoomEvent.QueueRemove(args.getInt(ROOM_INDEX_KEY))
        "queue_move" -> RoomEvent.QueueMove(
            args.getInt(ROOM_FROM_INDEX_KEY),
            args.getInt(ROOM_TO_INDEX_KEY),
        )
        "queue_add" -> RoomEvent.QueueAdd(args.getLong(ROOM_TRACK_ID_KEY))
        "leave" -> RoomEvent.Leave
        else -> null
    }
