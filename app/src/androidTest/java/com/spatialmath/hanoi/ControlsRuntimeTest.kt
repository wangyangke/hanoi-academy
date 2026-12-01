@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.spatialmath.hanoi

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.Adventure
import com.spatialmath.hanoi.core.Board
import com.spatialmath.hanoi.core.Solver
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the actual Compose semantics action; spatial hit-testing is checked separately. */
@RunWith(AndroidJUnit4::class)
class ControlsRuntimeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private fun click(activity: ControlsTestActivity, label: String) {
        fun roots(view: View): List<ViewRootForTest> =
            (if (view is ViewRootForTest) listOf(view) else emptyList()) +
                if (view is ViewGroup) (0 until view.childCount).flatMap { roots(view.getChildAt(it)) } else emptyList()
        fun nodes(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::nodes)
        val deadline = android.os.SystemClock.elapsedRealtime() + 8000
        while (android.os.SystemClock.elapsedRealtime() < deadline) {
            var clicked = false
            instrumentation.runOnMainSync {
                for (root in roots(activity.window.decorView)) {
                    root.measureAndLayoutForTest()
                    val button = nodes(root.semanticsOwner.rootSemanticsNode).firstOrNull { node ->
                        node.config.contains(SemanticsProperties.Text) &&
                            node.config[SemanticsProperties.Text].any { it.text == label } &&
                            node.config.contains(SemanticsActions.OnClick) && !node.config.contains(SemanticsProperties.Disabled)
                    }
                    if (button != null) { clicked = button.config[SemanticsActions.OnClick].action?.invoke() == true; break }
                }
            }
            if (clicked) return
            Thread.sleep(100)
        }
        fail("Actual Compose button missing or disabled: $label")
    }
    private fun restart(adventure: Boolean) {
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("adventure", adventure)) as ControlsTestActivity
        try {
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertEquals(1, activity.store.game.steps) }
            click(activity, "重新出发")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync {
                assertEquals(0, activity.store.game.steps)
                assertEquals(if (adventure) Adventure.levels[0].start else Board.initial(), activity.store.game.board)
            }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
    @Test fun mapAndQuizButtonsPreserveTheFreeRound() {
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ControlsTestActivity
        try {
            instrumentation.waitForIdleSync()
            val free = activity.store.game
            click(activity, "冒险地图 · 0 / ${Adventure.levels.size} 关")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertTrue(activity.store.mapOpen); assertEquals(free, activity.store.game) }
            click(activity, "找下一步")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertTrue(activity.store.inQuiz) }
            click(activity, "回到自由搬家")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertFalse(activity.store.inQuiz); assertEquals(free, activity.store.game) }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
    @Test fun ruleDetectiveIsReachableAndAnswersAreScopedToThatMode() {
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ControlsTestActivity
        try {
            instrumentation.waitForIdleSync()
            click(activity, "冒险地图 · 0 / ${Adventure.levels.size} 关")
            instrumentation.waitForIdleSync()
            click(activity, "规则侦探")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertTrue(activity.store.inRules); assertEquals(3, activity.store.levelId) }
            click(activity, "最小的圆环：${station(0)} → ${station(1)}")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertTrue(activity.store.completed); assertEquals("rule-correct.wav", activity.store.feedbackAsset) }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
    @Test fun restartFreeGameOnFirstActualClick() { restart(false) }
    @Test fun boardControlsStartTutorialAndMoveUsingRemoteStationButtons() {
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("boardControls", true)) as ControlsTestActivity
        try {
            instrumentation.waitForIdleSync()
            val original = activity.store.game
            instrumentation.runOnMainSync { activity.store.startTutorial() }
            click(activity, "继续游戏")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertFalse(activity.store.inTutorial); assertEquals(original, activity.store.game) }
            click(activity, station(1))
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertEquals(1, activity.store.selectedDisk); assertEquals(original, activity.store.game) }
            click(activity, "取消选择")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync { assertNull(activity.store.selectedDisk); assertEquals(original, activity.store.game) }
            click(activity, station(1)); click(activity, station(2) + " · 可放")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync {
                assertEquals(original.steps + 1, activity.store.game.steps)
                assertEquals(2, activity.store.game.board.positions[0])
                assertNull(activity.store.selectedDisk)
            }
            click(activity, "怎么操作")
            click(activity, "收起操作说明")
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
    @Test fun interruptedDragCanBeCancelledOrPlacedUsingTheActualBoardButtons() {
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("boardControls", true)) as ControlsTestActivity
        try {
            instrumentation.waitForIdleSync()
            val original = activity.store.game
            fun interrupt() = instrumentation.runOnMainSync {
                RingDragSession(activity.store).apply {
                    start(1); shift(.02f, .1f, 0f); interrupted()
                }
                assertNotNull(activity.store.drag)
            }
            interrupt()
            click(activity, "取消选择")
            instrumentation.runOnMainSync {
                assertNull(activity.store.drag); assertNull(activity.store.selectedDisk)
                assertEquals(original, activity.store.game)
            }
            interrupt()
            click(activity, station(2) + " · 可放")
            instrumentation.runOnMainSync {
                assertNull(activity.store.drag); assertNull(activity.store.selectedDisk)
                assertEquals(original.steps + 1, activity.store.game.steps)
                assertEquals(2, activity.store.game.board.positions[0])
            }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
    @Test fun completionCardOpensTheCurrentPlayersRecordedResults() {
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, ControlsTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("boardControls", true)) as ControlsTestActivity
        try {
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync {
                Solver.path(activity.store.game.board).forEach {
                    activity.store.chooseColumn(it.from); activity.store.chooseColumn(it.to)
                }
                assertNotNull(activity.store.lastCompletion)
            }
            click(activity, "查看成绩")
            instrumentation.waitForIdleSync()
            instrumentation.runOnMainSync {
                assertTrue(activity.store.collectionOpen)
                assertEquals(1, activity.store.collectionTab)
                assertEquals(activity.store.currentPlayer.id, activity.store.completionRecords.single().playerId)
            }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }
    @Test fun restartAdventureOnFirstActualClick() { restart(true) }
}
