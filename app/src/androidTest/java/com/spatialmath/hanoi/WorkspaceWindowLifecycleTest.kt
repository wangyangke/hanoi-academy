package com.spatialmath.hanoi

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pico.spatial.ui.platform.containers.closeWindowContainer
import com.pico.spatial.ui.platform.containers.openWindowContainer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real SDK windows; only open/close support windows, without editing the player's game. */
@RunWith(AndroidJUnit4::class)
class WorkspaceWindowLifecycleTest {
    @Test fun everySupportWindowCanCloseAndReopenWithoutLosingTheRound() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val store = (context.applicationContext as MathApplication).game
        val original = store.game
        val expected = gameSupportWindows.toSet()
        fun awaitWindows(windows: Set<String>) {
            val deadline = android.os.SystemClock.elapsedRealtime() + 30000
            var ready = false
            while (!ready && android.os.SystemClock.elapsedRealtime() < deadline) {
                instrumentation.runOnMainSync { ready = store.supportWindowsReady == windows && store.boardReady }
                if (!ready) Thread.sleep(100)
            }
            assertTrue("Expected SDK windows: $windows, actual: ${store.supportWindowsReady}, boardReady=${store.boardReady}", ready)
        }
        context.startActivity(Intent(context, LaunchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        // 开局不再自动展开支持窗口：未手动打开前就绪集合应为空。
        awaitWindows(emptySet())
        // 手动「全部展开」：逐窗口打开后全部就绪。
        for (id in gameSupportWindows) {
            instrumentation.runOnMainSync { context.openWindowContainer(id, GAME_WINDOW_TAG) }
        }
        awaitWindows(expected)
        for (id in gameSupportWindows) {
            instrumentation.runOnMainSync { context.closeWindowContainer(id, GAME_WINDOW_TAG) }
            awaitWindows(expected - id)
            instrumentation.runOnMainSync { assertEquals(original, store.game) }
            instrumentation.runOnMainSync { context.openWindowContainer(id, GAME_WINDOW_TAG) }
            awaitWindows(expected)
            instrumentation.runOnMainSync { assertEquals(original, store.game) }
        }
    }
}
