package com.spatialmath.hanoi

import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Checks the real Compose/audio lifecycle, beyond advancing a controller by hand. */
@RunWith(AndroidJUnit4::class)
class TutorialRuntimeTest {
    @Test fun narrationDrivesSceneAndFinishesWithoutChangingSavedGame() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("hanoi", Context.MODE_PRIVATE)
        val hadSeen = prefs.contains("tutorialSeen")
        val seen = prefs.getBoolean("tutorialSeen", false)
        val savedSession = prefs.getString("session", null)
        val store = (context.applicationContext as MathApplication).game
        val savedGame = store.game
        fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)
        fun awaitState(timeout: Long = 15000, condition: () -> Boolean) {
            val end = android.os.SystemClock.elapsedRealtime() + timeout
            while (android.os.SystemClock.elapsedRealtime() < end) {
                var ready = false
                onMain { ready = condition() }
                if (ready) return
                Thread.sleep(80)
            }
            var status = ""
            onMain { status = "step=${store.tutorialStep}, elapsed=${store.tutorialElapsedMs}, playing=${store.tutorialPlaying}, finished=${store.tutorialFinished}, ready=${store.boardReady}" }
            fail("Tutorial runtime state timed out: $status")
        }
        fun screenshot(name: String) {
            if (InstrumentationRegistry.getArguments().getString("captureToken") == null) return
            var resume = false
            onMain { resume = store.tutorialPlaying; store.pauseTutorial() }
            Thread.sleep(1000)
            captureSpatialFrame(name)
            if (resume) onMain { store.toggleTutorial() }
        }
        try {
            context.startActivity(Intent(context, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            awaitState { store.boardReady }
            onMain { store.startTutorial() }
            if (InstrumentationRegistry.getArguments().getString("quickFinish") == "true") {
                awaitState { store.tutorialElapsedMs > 250 }
                onMain { repeat(5) { store.nextTutorialStep() } }
                awaitState { store.tutorialStep == 5 && store.tutorialElapsedMs > 150 }
                onMain {
                    store.updateTutorial(lessons.last().durationMs - 450, lessons.last().durationMs)
                    store.pauseTutorial()
                }
                Thread.sleep(200)
                onMain { store.toggleTutorial() }
                awaitState { store.tutorialFinished }
                screenshot("tutorial-finished.png")
                onMain { assertTrue(store.tutorialFinished) }
                return
            }
            awaitState { store.tutorialElapsedMs > 250 }
            onMain { store.pauseTutorial() }
            Thread.sleep(200)
            var pausedAt = 0
            onMain { pausedAt = store.tutorialElapsedMs }
            Thread.sleep(350)
            onMain { assertEquals(pausedAt, store.tutorialElapsedMs) }
            onMain { store.startTutorial() }
            awaitState { store.tutorialElapsedMs in 200..2000 }
            awaitState(lessons.take(3).sumOf { it.durationMs }.toLong() + 10000) { store.tutorialStep == 2 && store.tutorialFraction > .3f }
            screenshot("tutorial-running.png")
            awaitState(lessons.sumOf { it.durationMs }.toLong() + 10000) { store.tutorialFinished }
            Thread.sleep(3000) // Allow the emulator compositor to present the completed UI.
            screenshot("tutorial-finished.png")
            onMain {
                assertFalse(store.tutorialPlaying)
                assertTrue(store.displayBoard.won)
                assertEquals(savedGame, store.game)
            }
            assertEquals(savedSession, prefs.getString("session", null))
        } finally {
            onMain { store.exitTutorialWithoutSavingForTests() }
            prefs.edit().apply { if (hadSeen) putBoolean("tutorialSeen", seen) else remove("tutorialSeen") }.commit()
        }
    }
}
