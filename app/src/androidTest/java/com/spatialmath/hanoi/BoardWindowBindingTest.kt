package com.spatialmath.hanoi

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.BoardLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BoardWindowBindingTest {
    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }
    private fun checkWindow(check: (GameStore, Owner, BoardWindowBinding) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            SessionRepository.awaitWrites()
            val preferences = context.getSharedPreferences("test-window-binding", Context.MODE_PRIVATE)
            preferences.edit().clear().commit()
            val store = GameStore(context, "test-window-binding").apply { exitTutorial(); boardReady = true }
            val owner = Owner().apply { registry.currentState = Lifecycle.State.RESUMED }
            val binding = BoardWindowBinding(store, owner.lifecycle)
            binding.attach(); binding.onSighted(true)
            try { check(store, owner, binding) }
            finally { binding.close(); store.flushPersistenceForTests(); preferences.edit().clear().commit() }
        }
    }
    @Test fun changingFocusDoesNotPauseButHidingKeepsTeachingPosition() = checkWindow { store, owner, binding ->
        store.startTutorial(); store.updateTutorial(1400, lessons[0].durationMs)
        owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        assertTrue(store.tutorialPlaying); assertTrue(store.boardActive)
        binding.onSighted(false)
        assertFalse(store.tutorialPlaying); assertFalse(store.boardActive)
        assertEquals(1400, store.tutorialElapsedMs)
        assertEquals(0, store.tutorialStep)
        binding.onSighted(true)
        assertTrue(store.boardActive); assertFalse(store.tutorialPlaying)
        store.toggleTutorial()
        assertTrue(store.tutorialPlaying); assertEquals(1400, store.tutorialElapsedMs)
    }
    @Test fun stoppedBoardPausesReplayWithoutChangingTheRoundOrAutoPlaying() = checkWindow { store, owner, binding ->
        store.chooseColumn(0); store.chooseColumn(1)
        val original = store.game
        store.startReplay(); store.playReplay()
        assertTrue(store.replayPlaying)
        owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        assertFalse(store.replayPlaying); assertFalse(store.boardActive)
        assertEquals(0, store.replayIndex); assertEquals(original, store.game)
        owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        assertTrue(store.boardActive); assertFalse(store.replayPlaying)
        assertEquals(0, store.replayIndex); assertEquals(original, store.game)
        binding.close(); binding.close()
        binding.onSighted(true)
        owner.registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        assertFalse(store.boardActive)
    }
    @Test fun hidingCancelsDraggingAndLateInputCannotMoveTheRing() = checkWindow { store, _, binding ->
        val original = store.game
        val token = store.beginDrag(1)!!
        binding.onSighted(false)
        assertNull(store.drag); assertNull(store.dropTarget)
        store.shift(token, BoardLayout.spacing, 0f, 0f); store.drop(token)
        store.chooseColumn(0); store.selectDisk(1)
        assertEquals(original, store.game); assertNull(store.selectedDisk)
        assertNull(store.beginDrag(1))
        binding.onSighted(true)
        assertTrue(store.canInteractBoard); assertEquals(original, store.game)
        store.selectDisk(1)
        binding.onSighted(false)
        assertNull(store.selectedDisk)
    }
    @Test fun hidingAlsoDiscardsAnInterruptedGrabWithoutResumingItOnReturn() = checkWindow { store, _, binding ->
        val input = RingDragSession(store)
        input.start(1); input.shift(BoardLayout.spacing, .1f, 0f); input.interrupted()
        assertTrue(store.drag!!.interrupted)
        binding.onSighted(false)
        assertNull(store.drag); assertNull(store.selectedDisk)
        input.end(); input.interrupted()
        binding.onSighted(true)
        assertNull(store.drag); assertEquals(0, store.game.steps)
        assertTrue(store.canInteractBoard)
    }
}
