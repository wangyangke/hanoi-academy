package com.spatialmath.hanoi

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineAudioClipTest {
    @Test fun preparePauseResumeAndRepeatedReleaseDoNotLeakPlayers() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        OfflineAudioClip.awaitReleaseForTests()
        val baseline = OfflineAudioClip.livePlayers.get()
        val clip = OfflineAudioClip(context, "tutorial/step0.wav")
        try {
            assertTrue(clip.prepare()); assertTrue(clip.prepare())
            assertEquals(baseline + 1, OfflineAudioClip.livePlayers.get())
            assertTrue(clip.durationMs > 0)
            clip.play(audible = false)
            kotlinx.coroutines.delay(150)
            assertTrue(clip.position().playing)
            clip.pause()
            val paused = clip.position().elapsedMs
            kotlinx.coroutines.delay(150)
            assertEquals(paused, clip.position().elapsedMs)
            assertFalse(clip.position().playing)
            clip.play(paused)
            kotlinx.coroutines.delay(100)
            assertTrue(clip.position().playing)
        } finally { clip.close(); clip.close(); OfflineAudioClip.awaitReleaseForTests() }
        assertEquals(baseline, OfflineAudioClip.livePlayers.get())
        assertFalse(clip.prepare())
    }
    @Test fun failedPreparationAndEarlyCloseReleaseAllResources() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        OfflineAudioClip.awaitReleaseForTests()
        val baseline = OfflineAudioClip.livePlayers.get()
        val missing = OfflineAudioClip(context, "missing-audio.wav")
        assertFalse(missing.prepare())
        missing.close()
        val closed = OfflineAudioClip(context, "feedback/correct.wav")
        closed.close()
        assertFalse(closed.prepare())
        OfflineAudioClip.awaitReleaseForTests()
        assertEquals(baseline, OfflineAudioClip.livePlayers.get())
    }
}
