package com.spatialmath.hanoi.ui.board

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.spatialmath.hanoi.GameStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class BoardViewModel(
    private val startTutorial: () -> Unit,
    private val skipTutorial: () -> Unit,
) : ViewModel() {
    constructor(store: GameStore) : this(store::startTutorial, store::exitTutorial)

    private val mutableUiState = MutableStateFlow(BoardUiState())
    val uiState = mutableUiState.asStateFlow()

    fun onEvent(event: BoardEvent) {
        when (event) {
            BoardEvent.StartTutorial -> startTutorial()
            BoardEvent.SkipTutorial -> skipTutorial()
        }
        mutableUiState.value = mutableUiState.value.copy(handledEvents = mutableUiState.value.handledEvents + 1)
    }

    companion object {
        fun factory(store: GameStore) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = BoardViewModel(store) as T
        }
    }
}
