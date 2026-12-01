package com.spatialmath.hanoi.ui.board

/** Confirms that the shared board session is attached and records routed UI events. */
internal data class BoardUiState(val sessionReady: Boolean = true, val handledEvents: Int = 0)

internal sealed interface BoardEvent {
    data object StartTutorial : BoardEvent
    data object SkipTutorial : BoardEvent
}
