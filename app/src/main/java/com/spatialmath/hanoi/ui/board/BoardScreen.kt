package com.spatialmath.hanoi.ui.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.spatialmath.hanoi.BoardPage
import com.spatialmath.hanoi.GameStore

@Composable
internal fun BoardScreen(store: GameStore, modifier: Modifier = Modifier) {
    val model: BoardViewModel = viewModel(factory = BoardViewModel.factory(store))
    val uiState by model.uiState.collectAsStateWithLifecycle()
    if (uiState.sessionReady) BoardPage(store, modifier)
}
