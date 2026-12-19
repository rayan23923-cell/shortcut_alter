package com.shortcutalter.app.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One audio file in the player's queue (a content:// uri the user picked). */
data class Track(val uri: String, val title: String)

/**
 * The audio player's state, shared by [PlayerService] (the only writer), the player
 * screen and the media widget. In-process only: nothing is persisted, the queue lives
 * as long as the service does.
 */
object PlayerState {
    data class State(
        val queue: List<Track> = emptyList(),
        val index: Int = 0,
        val playing: Boolean = false,
        /** The service is running (something is loaded, playing or paused). */
        val active: Boolean = false,
        val positionMs: Int = 0,
        val durationMs: Int = 0,
    ) {
        val current: Track? get() = queue.getOrNull(index)
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    internal fun update(transform: (State) -> State) {
        _state.value = transform(_state.value)
    }
}
