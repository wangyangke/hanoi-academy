package com.spatialmath.hanoi

import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdventureRuntimeTest {
    @Test fun mapOpensWithoutChangingThePlayersSession() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("hanoi", Context.MODE_PRIVATE)
        val seen = prefs.getBoolean("tutorialSeen", false)
        val hadSeen = prefs.contains("tutorialSeen")
        val saved = prefs.getString("session", null)
        val activity = prefs.getString("activity", null)
        val store = (context.applicationContext as MathApplication).game
        val game = store.game
        fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)
        try {
            context.startActivity(Intent(context, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            val end = android.os.SystemClock.elapsedRealtime() + 20000
            var ready = false
            while (!ready && android.os.SystemClock.elapsedRealtime() < end) {
                onMain { ready = store.stepsReady }
                Thread.sleep(80)
            }
            assertTrue(ready)
            onMain { store.exitTutorialWithoutSavingForTests(); store.openMap() }
            Thread.sleep(700)
            captureSpatialFrame("adventure-map.png")
            onMain { assertTrue(store.mapOpen); assertEquals(game, store.game) }
            assertEquals(saved, prefs.getString("session", null))
            assertEquals(activity, prefs.getString("activity", null))
        } finally {
            onMain { store.closeMap() }
            prefs.edit().apply { if (hadSeen) putBoolean("tutorialSeen", seen) else remove("tutorialSeen") }.commit()
        }
    }
}
