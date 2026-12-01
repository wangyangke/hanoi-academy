package com.spatialmath.hanoi

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.GentlePrompt
import com.spatialmath.hanoi.core.Solver
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GentleGuidanceStoreTest {
    private class Clock(var now: Long = 0)
    private fun session(check: (GameStore, Clock) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            SessionRepository.awaitWrites()
            val prefs = context.getSharedPreferences("test-gentle-store", Context.MODE_PRIVATE)
            prefs.edit().clear().commit()
            val clock = Clock()
            val store = GameStore(context, "test-gentle-store") { clock.now }
            store.exitTutorial(); store.boardReady = true; store.tickGentleGuidance()
            try { check(store, clock) }
            finally {
                store.flushPersistenceForTests(); prefs.edit().clear().commit()
            }
        }
    }
    @Test fun encouragementAndInvitationLeaveSavesRewardsAndIndependentCompletionIntact() = session { store, clock ->
        val original = store.game
        val stars = store.stars
        clock.now = 45_000; store.tickGentleGuidance()
        val first = store.gentleRequest!!
        assertEquals(GentlePrompt.Encouragement, first.prompt)
        assertTrue(store.claimGentleVoice(first.id)); assertFalse(store.claimGentleVoice(first.id))
        store.gentleVoiceFinished(first.id)
        clock.now = 75_000; store.tickGentleGuidance(); assertNull(store.gentleRequest)
        clock.now = 105_000; store.tickGentleGuidance()
        assertEquals(GentlePrompt.HelpInvitation, store.gentleRequest!!.prompt)
        store.gentleVoiceFinished(store.gentleRequest!!.id)
        clock.now = 600_000; store.tickGentleGuidance(); assertNull(store.gentleRequest)
        assertEquals(original, store.game); assertEquals(stars, store.stars); assertEquals(0, store.hintLevel)
        store.flushPersistenceForTests()
        val restored = GameStore(InstrumentationRegistry.getInstrumentation().targetContext, "test-gentle-store")
        assertEquals(original, restored.game)
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertFalse(store.results.single().usedHint); assertTrue("independent3" in store.stickers)
        clock.now += 500_000; store.tickGentleGuidance(); assertNull(store.gentleRequest)
    }
    @Test fun selectionAndSuccessfulDetoursResetThinkingTimeAndCancelOldSpeech() = session { store, clock ->
        clock.now = 45_000; store.tickGentleGuidance()
        val old = store.gentleRequest!!
        assertTrue(store.claimGentleVoice(old.id))
        store.selectDisk(1)
        assertNull(store.gentleRequest); assertFalse(store.gentleSpeaking)
        store.gentleVoiceFinished(old.id)
        for (time in 60_000L..300_000L step 30_000L) {
            clock.now = time
            store.selectDisk(1); store.chooseColumn(if (store.game.board.positions[0] == 0) 1 else 0)
            store.tickGentleGuidance(); assertNull(store.gentleRequest)
        }
        store.cancel()
        clock.now += 45_000; store.tickGentleGuidance()
        val fresh = store.gentleRequest!!
        assertTrue(fresh.id > old.id)
        store.gentleVoiceFinished(old.id)
        assertEquals(fresh, store.gentleRequest)
    }
    @Test fun eachBusyModeSuppressesPromptsAndRestartsTheWaitAfterReturning() = session { store, clock ->
        val switches = listOf<Pair<() -> Unit, () -> Unit>>(
            ({ store.openMap() }) to ({ store.closeMap() }),
            ({ store.openCollection() }) to ({ store.closeCollection() }),
            ({ store.startTutorial() }) to ({ store.exitTutorial() }),
            ({ store.startQuiz() }) to ({ store.resumeFree() }),
            ({ store.toggleSound() }) to ({ store.toggleSound() }),
            ({ store.suspendBoard() }) to ({ store.activateBoard() }),
            ({ store.chooseColumn(0); store.chooseColumn(1); store.startReplay() }) to ({ store.stopReplay() }),
        )
        switches.forEach { (enter, leave) ->
            enter(); clock.now += 200_000; store.tickGentleGuidance(); assertNull(store.gentleRequest)
            leave(); store.tickGentleGuidance()
            clock.now += 44_999; store.tickGentleGuidance(); assertNull(store.gentleRequest)
            clock.now++; store.tickGentleGuidance(); assertNotNull(store.gentleRequest)
            store.gentleVoiceFinished(store.gentleRequest!!.id)
        }
    }
    @Test fun repeatedRuleFailuresAndMissedDropsChooseDifferentSpeechAndDoNotMoveTheBoard() = session { store, clock ->
        val original = store.game
        repeat(3) { clock.now += 3_000; store.selectDisk(3) }
        clock.now += 1_500; store.tickGentleGuidance()
        assertEquals(GentlePrompt.RuleReminder, store.gentleRequest!!.prompt)
        store.gentleVoiceFinished(store.gentleRequest!!.id)
        clock.now += 60_000
        repeat(3) {
            clock.now += 3_000
            val token = store.beginDrag(1)!!
            store.tickGentleGuidance(); assertNull(store.gentleRequest)
            store.shift(token, 0f, 0f, .2f); store.drop(token)
        }
        clock.now += 1_500; store.tickGentleGuidance()
        assertEquals(GentlePrompt.PlacementReminder, store.gentleRequest!!.prompt)
        assertEquals(original, store.game)
        store.reset(); assertNull(store.gentleRequest)
        store.tickGentleGuidance(); assertNull(store.gentleRequest)
    }
    @Test fun longHeldRingNeverPromptsAndReleasingStartsANewWait() = session { store, clock ->
        val token = store.beginDrag(1)!!
        clock.now = 500_000; store.tickGentleGuidance(); assertNull(store.gentleRequest)
        store.drop(token); store.tickGentleGuidance(); assertNull(store.gentleRequest)
        clock.now += 44_999; store.tickGentleGuidance(); assertNull(store.gentleRequest)
        clock.now++; store.tickGentleGuidance(); assertNotNull(store.gentleRequest)
    }
}
