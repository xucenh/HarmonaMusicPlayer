package com.xucenh.harmona.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand

internal const val SET_SHUFFLE_ORDER_ACTION = "com.xucenh.harmona.action.SET_SHUFFLE_ORDER"
internal const val SHUFFLE_ORDER_KEY = "shuffle_order"
internal const val SHUFFLE_FINGERPRINT_KEY = "shuffle_queue_fingerprint"

internal fun setShuffleOrderCommand(): SessionCommand =
    SessionCommand(SET_SHUFFLE_ORDER_ACTION, Bundle.EMPTY)
