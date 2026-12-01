package com.spatialmath.hanoi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import com.pico.spatial.ui.design.PicoTheme
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

/** Debug-only fixture renders the actual controls against a separate save slot. */
class ControlsTestActivity : ComponentActivity() {
    lateinit var store: GameStore
        private set
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionRepository.awaitWrites()
        getSharedPreferences("test-controls", MODE_PRIVATE).edit().clear().commit()
        store = GameStore(this, "test-controls")
        store.exitTutorial()
        if (intent.getBooleanExtra("adventure", false)) {
            store.startAdventure(0); store.chooseColumn(1); store.chooseColumn(0)
        } else { store.chooseColumn(0); store.chooseColumn(1) }
        if (intent.getBooleanExtra("complete", false)) {
            com.spatialmath.hanoi.core.Solver.path(store.game.board).forEach {
                store.chooseColumn(it.from); store.chooseColumn(it.to)
            }
        }
        store.boardReady = true
        if (intent.getBooleanExtra("mapPreview", false)) store.openMap()
        setContentView(ComposeView(this).apply { contentDescription = "controls-test-fixture"; setContent { PicoTheme {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val panel = intent.getStringExtra("workspacePanel")
                val panelModifier = Modifier.fillMaxHeight()
                if (panel == "linked") {
                    Row(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                        Column(Modifier.width(1080.dp)) {
                            ReplayPlayback(store)
                            BoardThumbnail(store.displayBoard, Modifier.fillMaxWidth().height(180.dp))
                            BoardInteractionControls(store, Modifier.fillMaxWidth())
                        }
                        TasksWindowPage(store, panelModifier.width(580.dp))
                        CompanionWindowPage(store, panelModifier.width(580.dp))
                        GuideWindowPage(store, panelModifier.width(660.dp))
                        ReplayWindowPage(store, panelModifier.width(660.dp))
                    }
                } else if (panel != null) {
                    when (panel) {
                        "tasks" -> TasksWindowPage(store, Modifier.size(580.dp, 880.dp))
                        "companion" -> CompanionWindowPage(store, Modifier.size(580.dp, 880.dp))
                        "guide" -> GuideWindowPage(store, Modifier.size(660.dp, 590.dp))
                        "replay" -> ReplayWindowPage(store, Modifier.size(660.dp, 660.dp))
                    }
                } else if (intent.getBooleanExtra("boardControls", false)) {
                    BoardInteractionControls(store, Modifier.width(900.dp))
                } else StepsPage(store, Modifier.width(580.dp).fillMaxHeight())
            }
        } } })
    }
    override fun onDestroy() {
        super.onDestroy()
        store.flushPersistenceForTests()
        getSharedPreferences("test-controls", MODE_PRIVATE).edit().clear().commit()
    }
}
