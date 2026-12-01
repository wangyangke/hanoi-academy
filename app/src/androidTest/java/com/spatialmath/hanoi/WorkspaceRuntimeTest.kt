@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.spatialmath.hanoi

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.Adventure
import com.spatialmath.hanoi.core.Board
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Actual independent panel compositions sharing an isolated session, not copied click handlers. */
@RunWith(AndroidJUnit4::class)
class WorkspaceRuntimeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun roots(view: View): List<ViewRootForTest> =
        (if (view is ViewRootForTest) listOf(view) else emptyList()) +
            if (view is ViewGroup) (0 until view.childCount).flatMap { roots(view.getChildAt(it)) } else emptyList()
    private fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)
    private fun matching(activity: ControlsTestActivity, label: String): List<SemanticsNode> =
        roots(activity.window.decorView).flatMap { root ->
            root.measureAndLayoutForTest()
            nodes(root.semanticsOwner.rootSemanticsNode)
        }.filter { it.config.contains(SemanticsProperties.Text) && it.config[SemanticsProperties.Text].any { text -> text.text == label } }
    private fun click(activity: ControlsTestActivity, label: String) {
        val deadline = android.os.SystemClock.elapsedRealtime() + 8000
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            var clicked = false
            instrumentation.runOnMainSync {
                clicked = matching(activity, label).firstOrNull {
                    it.config.contains(SemanticsActions.OnClick) && !it.config.contains(SemanticsProperties.Disabled)
                }?.config?.get(SemanticsActions.OnClick)?.action?.invoke() == true
            }
            if (clicked) { instrumentation.waitForIdleSync(); return }
            Thread.sleep(80)
        }
        fail("Panel button missing or disabled: $label")
    }
    private fun assertShown(activity: ControlsTestActivity, label: String) {
        val deadline = android.os.SystemClock.elapsedRealtime() + 8000
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            var shown = false
            instrumentation.runOnMainSync { shown = matching(activity, label).isNotEmpty() }
            if (shown) return
            Thread.sleep(80)
        }
        fail("Panel text not refreshed: $label")
    }
    private fun withPanels(action: (ControlsTestActivity) -> Unit) {
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("workspacePanel", "linked")) as ControlsTestActivity
        try { instrumentation.waitForIdleSync(); action(activity) }
        finally { instrumentation.runOnMainSync { activity.finish() } }
    }
    @Test fun choosingTasksUpdatesTheOtherPanelsAndResumingKeepsTheFreeRound() = withPanels { activity ->
        val store = activity.store
        val original = store.game
        click(activity, "出发 · 一步到家")
        instrumentation.runOnMainSync {
            assertTrue(store.inAdventure)
            assertEquals(Adventure.levels[0].start, store.game.board)
        }
        assertShown(activity, "当前任务：${store.modeTitle}")
        assertShown(activity, "已留下 0 步小脚印")
        click(activity, "自由搬家 · 3环")
        instrumentation.runOnMainSync { assertFalse(store.inAdventure); assertEquals(original, store.game) }
        assertShown(activity, "已留下 1 步小脚印")
        // A parked free round must still request confirmation before changing its disk count.
        click(activity, "出发 · 一步到家")
        click(activity, "自由搬家 · 4环")
        instrumentation.runOnMainSync { assertEquals(4, store.pendingFreeDiskCount) }
        assertShown(activity, "开始新的 4 环搬家？当前自由关卡的小脚印会重新开始。")
        click(activity, "保留当前关卡")
        click(activity, "自由搬家 · 3环")
        instrumentation.runOnMainSync { assertEquals(original, store.game) }
    }
    @Test fun hintsMovesAndReplayStayLinkedWithoutChangingTheRecordedRound() = withPanels { activity ->
        val store = activity.store
        click(activity, "点亮可移动的圆环")
        instrumentation.runOnMainSync { assertEquals(1, store.hintLevel) }
        assertShown(activity, "线索已点亮：看看中间操作台上发亮的圆环。")
        click(activity, station(1))
        click(activity, station(2) + " · 可放")
        val recorded = store.game
        instrumentation.runOnMainSync { assertEquals(2, recorded.steps); assertEquals(0, store.hintLevel) }
        assertShown(activity, "已留下 2 步小脚印")
        click(activity, "开始回看")
        instrumentation.runOnMainSync { assertEquals(Board.initial(), store.displayBoard); assertEquals(recorded, store.game) }
        assertShown(activity, "正在看小脚印")
        click(activity, "后一步")
        instrumentation.runOnMainSync { assertEquals(recorded.replayFrames()[1], store.displayBoard); assertEquals(recorded, store.game) }
        click(activity, "播放回放")
        assertShown(activity, "正在回看第 2 / 2 步")
        instrumentation.runOnMainSync { assertFalse(store.replayPlaying); assertEquals(recorded, store.game) }
        click(activity, "继续搬家")
        instrumentation.runOnMainSync { assertEquals(recorded.board, store.displayBoard); assertEquals(recorded, store.game) }
        click(activity, "退回一步")
        assertShown(activity, "已留下 1 步小脚印")
    }
    @Test fun changingTasksDuringReplayClearsTheOldPreviewInEveryPanel() = withPanels { activity ->
        val store = activity.store
        click(activity, "开始回看")
        click(activity, "出发 · 一步到家")
        instrumentation.runOnMainSync {
            assertNull(store.replayIndex); assertFalse(store.replayPlaying)
            assertEquals(Adventure.levels[0].start, store.displayBoard)
        }
        assertShown(activity, "已留下 0 步小脚印")
        click(activity, "找下一步")
        assertShown(activity, "当前任务：找下一步 · 1")
        assertShown(activity, "请在任务窗口选答案，看看哪一步符合这道题的要求。")
    }
}
