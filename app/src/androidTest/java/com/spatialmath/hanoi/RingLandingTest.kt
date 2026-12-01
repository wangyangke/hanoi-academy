package com.spatialmath.hanoi

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Actual input/commit path plus the same render-only interpolator used by the SDK scene. */
@RunWith(AndroidJUnit4::class)
class RingLandingTest {
    private fun session(check: (GameStore) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            SessionRepository.awaitWrites()
            val prefs = context.getSharedPreferences("test-ring-landing", Context.MODE_PRIVATE)
            prefs.edit().clear().commit()
            val store = GameStore(context, "test-ring-landing").apply { exitTutorial(); boardReady = true }
            try { check(store) }
            finally { store.flushPersistenceForTests(); prefs.edit().clear().commit() }
        }
    }
    private fun pose(store: GameStore, disk: Int): RingPose = store.drag?.takeIf { it.disk == disk }?.let {
        RingPose(it.x, it.y, it.z)
    } ?: RingPose(BoardLayout.x(store.game.board.positions[disk - 1]), BoardLayout.y(store.game.board, disk), 0f)

    @Test fun legalDropSettlesWithoutAnInstantFallAndCommitsOnlyOneMove() = session { store ->
        val motion = RingMotion()
        val token = store.beginDrag(1)!!
        store.shift(token, BoardLayout.spacing + .02f, .15f, .025f)
        assertEquals(DropTarget(1, DropFeedback.CanPlace), store.dropTarget)
        val held = motion.sample(1, pose(store, 1), true, true, 0)
        store.drop(token)
        assertNull(store.drag); assertEquals(1, store.game.steps)
        assertEquals(1, store.game.board.positions[0])
        val rest = pose(store, 1)
        assertEquals(held, motion.sample(1, rest, false, true, 1))
        assertTrue(motion.sample(1, rest, false, true, 151).y > rest.y)
        assertEquals(rest, motion.sample(1, rest, false, true, 301))
        store.drop(token); store.shift(token, .5f, -.5f, 0f)
        assertEquals(1, store.game.steps)
    }
    @Test fun missedDropAndGestureCancellationReturnSmoothlyWithoutCountingAMove() = session { store ->
        val original = store.game
        repeat(2) { cancelled ->
            val motion = RingMotion()
            val token = store.beginDrag(1)!!
            store.shift(token, BoardLayout.spacing / 2, .14f, .05f)
            val held = motion.sample(1, pose(store, 1), true, true, 0)
            if (cancelled == 0) { assertNull(store.dropTarget); store.drop(token) } else store.cancel(token)
            val rest = pose(store, 1)
            assertEquals(original, store.game)
            assertEquals(held, motion.sample(1, rest, false, true, 1))
            assertEquals(rest, motion.sample(1, rest, false, true, 301))
        }
    }
    @Test fun newlyGrabbedRingImmediatelyOverridesOldLandingAndSevenRingBoundsStillFit() = session { store ->
        val motion = RingMotion()
        val first = store.beginDrag(1)!!
        store.shift(first, BoardLayout.spacing, .14f, 0f)
        motion.sample(1, pose(store, 1), true, true, 0)
        store.drop(first)
        motion.sample(1, pose(store, 1), false, true, 1)
        val next = store.beginDrag(1)!!
        store.shift(next, .02f, .03f, .01f)
        assertEquals(pose(store, 1), motion.sample(1, pose(store, 1), true, true, 20))
        store.drop(first); assertEquals(next, store.drag!!.token)
        store.cancel(next)
        for (disk in 1..7) {
            assertTrue(BoardLayout.radius(disk) + kotlin.math.abs(BoardLayout.x(2)) < BoardLayout.minimumVolumeWidth / 2)
        }
    }
}
