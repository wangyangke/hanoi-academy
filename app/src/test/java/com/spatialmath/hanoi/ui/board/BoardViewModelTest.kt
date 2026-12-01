package com.spatialmath.hanoi.ui.board

import org.junit.Assert.assertEquals
import org.junit.Test

class BoardViewModelTest {
    @Test
    fun routesTutorialEventsAndAdvancesState() {
        val routed = mutableListOf<String>()
        val model = BoardViewModel(
            startTutorial = { routed += "start" },
            skipTutorial = { routed += "skip" },
        )

        model.onEvent(BoardEvent.StartTutorial)
        model.onEvent(BoardEvent.SkipTutorial)

        assertEquals(listOf("start", "skip"), routed)
        assertEquals(2, model.uiState.value.handledEvents)
    }
}
