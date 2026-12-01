package com.spatialmath.hanoi

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Host checks this isolated marker after Gradle's runner has finished its cleanup phase. */
@RunWith(AndroidJUnit4::class)
class RunnerRetentionTest {
    @Test fun writesAnIsolatedMarkerForPostRunnerRetentionCheck() {
        val preferences = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("test-runner-retention", Context.MODE_PRIVATE)
        assertTrue(preferences.edit().putBoolean("retained", true).commit())
    }
}
