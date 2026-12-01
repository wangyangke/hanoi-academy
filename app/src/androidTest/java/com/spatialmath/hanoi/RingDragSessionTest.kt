package com.spatialmath.hanoi

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.BoardLayout
import com.spatialmath.hanoi.core.RingMotion
import com.spatialmath.hanoi.core.RingPose
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RingDragSessionTest {
    private fun session(check: (GameStore) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            SessionRepository.awaitWrites()
            val prefs = context.getSharedPreferences("test-ring-drag-interruption", Context.MODE_PRIVATE)
            prefs.edit().clear().commit()
            val store = GameStore(context, "test-ring-drag-interruption").apply { exitTutorial(); boardReady = true }
            try { check(store) }
            finally { store.flushPersistenceForTests(); prefs.edit().clear().commit() }
        }
    }

    @Test fun sdkCancellationKeepsTheRingAtItsLastHeldPoseWithoutCommitting() = session { store ->
        val input = RingDragSession(store)
        input.start(1)
        input.shift(BoardLayout.spacing, .15f, .02f)
        val held = store.drag!!
        input.interrupted()
        assertNotNull("A cancelled SDK stream must not make the held ring fall home", store.drag)
        assertEquals(held.x, store.drag!!.x, 0f)
        assertEquals(held.y, store.drag!!.y, 0f)
        assertEquals(held.z, store.drag!!.z, 0f)
        assertTrue(store.drag!!.interrupted)
        assertEquals(1, store.selectedDisk)
        assertTrue(store.canInteractBoard)
        val motion = RingMotion()
        val heldPose = RingPose(held.x, held.y, held.z)
        assertEquals(heldPose, motion.sample(1, heldPose, true, true, 0))
        assertEquals(heldPose, motion.sample(1, heldPose, true, true, 1000))
        assertEquals(0, store.game.steps)
        input.end()
        assertEquals(0, store.game.steps)
    }

    @Test fun regrabbingContinuesAtTheHeldPoseAndRejectsOldCallbacks() = session { store ->
        val input = RingDragSession(store)
        repeat(30) {
            input.start(1)
            val token = store.drag!!.token
            input.shift(if (it == 0) BoardLayout.spacing else 0f, .001f, 0f)
            val held = store.drag!!
            input.interrupted()
            input.start(1)
            val resumed = store.drag!!
            assertEquals(held.x, resumed.x, 0f)
            assertEquals(held.y, resumed.y, 0f)
            assertEquals(held.z, resumed.z, 0f)
            assertFalse(resumed.interrupted)
            store.shift(token, .5f, -.5f, .5f); store.drop(token); store.cancel(token); store.interruptDrag(token)
            assertEquals(resumed, store.drag)
            input.interrupted()
        }
        input.start(1); input.end(); input.end()
        assertNull(store.drag)
        assertEquals(1, store.game.steps)
        assertEquals(1, store.game.board.positions[0])
    }

    @Test fun pausedRingCanUseExistingStationAndCancelActionsWithoutBreakingRules() = session { store ->
        val input = RingDragSession(store)
        input.start(1); input.shift(BoardLayout.spacing, .1f, 0f); input.interrupted()
        store.chooseColumn(2)
        assertNull(store.drag); assertNull(store.selectedDisk)
        assertEquals(1, store.game.steps)
        input.end(); input.interrupted()
        assertEquals(1, store.game.steps)
        input.start(2); input.shift(BoardLayout.spacing * 2, .1f, 0f); input.interrupted()
        store.chooseColumn(2) // A bigger ring still cannot land on the smaller one.
        assertNull(store.drag)
        assertEquals(1, store.game.steps)
        input.start(2); input.shift(BoardLayout.spacing, .1f, 0f); input.interrupted()
        store.selectDisk(2) // Existing "取消选择" button.
        assertNull(store.drag); assertNull(store.selectedDisk)
        assertEquals(1, store.game.steps)
    }

    @Test fun hiddenResetAndReplayBoardsDiscardPausedGrabsAndIgnoreLateEvents() = session { store ->
        val input = RingDragSession(store)
        input.start(1); input.shift(BoardLayout.spacing, .1f, 0f); input.interrupted()
        store.suspendBoard()
        assertNull(store.drag); assertNull(store.selectedDisk)
        input.start(1); input.end(); input.interrupted()
        assertEquals(0, store.game.steps)
        store.activateBoard()
        input.start(1); input.interrupted(); store.reset()
        assertNull(store.drag); input.end(); assertEquals(0, store.game.steps)
        store.chooseColumn(0); store.chooseColumn(1)
        input.start(2); input.interrupted(); store.startReplay()
        assertNull(store.drag); input.end(); assertEquals(1, store.game.steps)
    }
}
