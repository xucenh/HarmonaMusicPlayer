package com.xucenh.harmona.playback

import com.xucenh.harmona.rooms.RoomPlaybackUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RoomPlaybackStore {
    private val _state = MutableStateFlow(RoomPlaybackUiState())
    val state: StateFlow<RoomPlaybackUiState> = _state.asStateFlow()

    val current: RoomPlaybackUiState
        get() = _state.value

    fun set(state: RoomPlaybackUiState) {
        _state.value = state
    }
}
