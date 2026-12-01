package com.spatialmath.hanoi

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.GentlePrompt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GentleGuidanceRuntimeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)
    private fun await(timeoutMs: Long = 10_000, condition: () -> Boolean) {
        val end = android.os.SystemClock.elapsedRealtime() + timeoutMs
        while (android.os.SystemClock.elapsedRealtime() < end) {
            var ready = false
            onMain { ready = condition() }
            if (ready) return
            Thread.sleep(50)
        }
        fail("Gentle guidance runtime did not reach the expected state")
    }
    private fun host(check: (GentleGuidanceTestActivity, Int) -> Unit) {
        runBlocking { OfflineAudioClip.awaitReleaseForTests() }
        val baseline = OfflineAudioClip.livePlayers.get()
        val intent = Intent(instrumentation.targetContext, GentleGuidanceTestActivity::class.java)
            .putExtra("doubleHost", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = instrumentation.startActivitySync(intent) as GentleGuidanceTestActivity
        try {
            Thread.sleep(600) // Let the real Compose monitor establish its baseline.
            check(activity, baseline)
        } finally {
            onMain { activity.finish() }
            instrumentation.waitForIdleSync()
            runBlocking { OfflineAudioClip.awaitReleaseForTests() }
            await { OfflineAudioClip.livePlayers.get() == baseline }
        }
    }
    @Test fun realVoiceCompletesAndTwoHostsNeverCreateTwoPlayers() = host { activity, baseline ->
        val original = activity.store.game
        onMain { activity.virtualNow = 45_000 }
        await { activity.store.gentleSpeaking }
        onMain {
            assertEquals(GentlePrompt.Encouragement, activity.store.gentleRequest!!.prompt)
            assertEquals(baseline + 1, OfflineAudioClip.livePlayers.get())
        }
        await(12_000) { activity.store.gentleRequest == null }
        runBlocking { OfflineAudioClip.awaitReleaseForTests() }
        assertEquals(baseline, OfflineAudioClip.livePlayers.get())
        onMain { assertEquals(original, activity.store.game) }
    }
    @Test fun selectionMutingAndTeachingStopRealSpeechAndDiscardOldRequests() = host { activity, baseline ->
        val actions = listOf<(GameStore) -> Unit>({ it.selectDisk(1) }, { it.toggleSound() }, { it.startTutorial() })
        actions.forEachIndexed { index, stop ->
            onMain {
                activity.virtualNow = index * 150_000L
                if (!activity.store.soundEnabled) activity.store.toggleSound()
                if (activity.store.inTutorial) activity.store.exitTutorial()
                activity.store.cancel()
                activity.store.tickGentleGuidance()
                activity.virtualNow += 45_000
            }
            await { activity.store.gentleSpeaking }
            onMain { stop(activity.store); assertNull(activity.store.gentleRequest) }
            await { !activity.store.gentleSpeaking && OfflineAudioClip.livePlayers.get() == baseline }
        }
    }
    @Test fun allBundledPromptsPreparePlayAndRelease() = runBlocking {
        val context = instrumentation.targetContext
        for (prompt in GentlePrompt.entries) {
            val request = GentleVoiceRequest(1, prompt)
            val clip = OfflineAudioClip(context, request.asset)
            try {
                assertTrue("Missing or invalid ${request.asset}", clip.prepare())
                assertTrue(clip.durationMs in 3000..10000)
                clip.play(audible = false, gain = .72f)
                kotlinx.coroutines.delay(120)
                assertTrue(clip.position().playing)
                assertTrue(clip.position().elapsedMs > 0)
            } finally { clip.close(); OfflineAudioClip.awaitReleaseForTests() }
        }
    }
}
