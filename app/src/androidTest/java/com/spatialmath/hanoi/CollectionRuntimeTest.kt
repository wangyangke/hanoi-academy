package com.spatialmath.hanoi

import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CollectionRuntimeTest {
    @Test fun collectionTabsKeepTheActualGameAndSavedRewards() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("hanoi", Context.MODE_PRIVATE)
        val hadSeen = prefs.contains("tutorialSeen")
        val seen = prefs.getBoolean("tutorialSeen", false)
        val session = prefs.getString("session", null)
        val savedStars = prefs.getInt("stars", 0)
        val store = (context.applicationContext as MathApplication).game
        val game = store.game
        fun onMain(action: () -> Unit) = instrumentation.runOnMainSync(action)
        try {
            context.startActivity(Intent(context, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            val end = android.os.SystemClock.elapsedRealtime() + 15000
            var ready = false
            while (!ready && android.os.SystemClock.elapsedRealtime() < end) {
                onMain { ready = store.stepsReady }
                Thread.sleep(80)
            }
            assertTrue(ready)
            onMain { store.exitTutorialWithoutSavingForTests(); store.openCollection() }
            Thread.sleep(500)
            captureSpatialFrame("collection-medals.png")
            onMain { store.selectCollectionTab(1) }
            Thread.sleep(500)
            captureSpatialFrame("collection-records.png")
            onMain { assertEquals(game, store.game); assertEquals(1, store.collectionTab) }
            assertEquals(session, prefs.getString("session", null))
            assertEquals(savedStars, prefs.getInt("stars", 0))
        } finally {
            onMain { store.closeCollection() }
            prefs.edit().apply { if (hadSeen) putBoolean("tutorialSeen", seen) else remove("tutorialSeen") }.commit()
        }
    }
}
