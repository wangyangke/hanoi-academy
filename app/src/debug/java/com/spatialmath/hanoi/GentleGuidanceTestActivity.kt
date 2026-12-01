package com.spatialmath.hanoi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.pico.spatial.ui.design.PicoTheme

/** Isolated debug host exercises real Compose timing/audio without editing the player's round. */
class GentleGuidanceTestActivity : ComponentActivity() {
    var virtualNow = 0L
    lateinit var store: GameStore
        private set
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionRepository.awaitWrites()
        getSharedPreferences("test-gentle-runtime", MODE_PRIVATE).edit().clear().commit()
        store = GameStore(this, "test-gentle-runtime") { virtualNow }
        store.exitTutorial(); store.boardReady = true
        setContentView(ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { PicoTheme {
                GentleGuidancePlayback(store)
                if (intent.getBooleanExtra("doubleHost", false)) GentleGuidancePlayback(store)
            } }
        })
    }
    override fun onStop() { store.suspendBoard(); super.onStop() }
    override fun onDestroy() {
        super.onDestroy()
        store.flushPersistenceForTests()
        getSharedPreferences("test-gentle-runtime", MODE_PRIVATE).edit().clear().commit()
    }
}
