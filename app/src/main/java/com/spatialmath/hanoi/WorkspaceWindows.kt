package com.spatialmath.hanoi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.dsl.*
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import com.pico.spatial.ui.platform.resize.CaptionBarType
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import com.spatialmath.hanoi.core.Adventure
import kotlinx.coroutines.delay

internal const val TASKS_WINDOW = "tasks"
internal const val GUIDE_WINDOW = "guide"
internal const val REPLAY_WINDOW = "replay"
internal const val GAME_WINDOW_TAG = "session"
internal val gameSupportWindows = listOf(STEPS_WINDOW, TASKS_WINDOW, GUIDE_WINDOW, REPLAY_WINDOW)

/** A stable tag reuses each existing window instead of opening another copy. */
internal fun SpatialNavigator.openGameWorkspace() {
    gameSupportWindows.forEach { openWindowContainer(it, GAME_WINDOW_TAG) }
}

internal fun workspaceWindows(scope: SpatialAppScope, store: GameStore) = with(scope) {
    WindowContainer(
        id = TASKS_WINDOW, form = Form.Planar,
        defaultSize = WindowContainerSize(width = 580.dp, height = 880.dp),
        resizeType = ContainerResizeType.ContentSize, worldScale = WorldScale.Fixed,
        defaultCaptionBarType = CaptionBarType.Default,
        placement = {
            containers.firstOrNull { it.id == "Default" }?.let { Placement.left(it, 24.dp) } ?: Placement.none()
        },
    ) {
        val navigator = LocalSpatialNavigator.current
        SupportWindowLifecycle(store, TASKS_WINDOW)
        PicoTheme {
            val modifier = Modifier.windowConstraints(width = 580.dp, height = 880.dp)
            TasksWindowPage(store, modifier) { navigator.closeWindowContainer() }
        }
    }
    WindowContainer(
        id = GUIDE_WINDOW, form = Form.Planar,
        defaultSize = WindowContainerSize(width = 660.dp, height = 590.dp),
        resizeType = ContainerResizeType.ContentSize, worldScale = WorldScale.Fixed,
        defaultCaptionBarType = CaptionBarType.Default,
        placement = { containers.firstOrNull { it.id == "Default" }?.let { Placement.top(it, 24.dp) } ?: Placement.none() },
    ) {
        val navigator = LocalSpatialNavigator.current
        SupportWindowLifecycle(store, GUIDE_WINDOW)
        PicoTheme {
            val modifier = Modifier.windowConstraints(width = 660.dp, height = 590.dp)
            GuideWindowPage(store, modifier) { navigator.closeWindowContainer() }
        }
    }
    WindowContainer(
        id = REPLAY_WINDOW, form = Form.Planar,
        defaultSize = WindowContainerSize(width = 660.dp, height = 660.dp),
        resizeType = ContainerResizeType.ContentSize, worldScale = WorldScale.Fixed,
        defaultCaptionBarType = CaptionBarType.Default,
        placement = { containers.firstOrNull { it.id == "Default" }?.let { Placement.bottom(it, 24.dp) } ?: Placement.none() },
    ) {
        val navigator = LocalSpatialNavigator.current
        SupportWindowLifecycle(store, REPLAY_WINDOW)
        PicoTheme {
            val modifier = Modifier.windowConstraints(width = 660.dp, height = 660.dp)
            ReplayWindowPage(store, modifier) { navigator.closeWindowContainer() }
        }
    }
}

@Composable
internal fun SupportWindowLifecycle(store: GameStore, id: String) {
    DisposableEffect(store, id) {
        store.supportWindowReady(id, true)
        android.util.Log.i("SpatialMath", "Workspace window ready: $id")
        onDispose {
            store.supportWindowReady(id, false)
            android.util.Log.i("SpatialMath", "Workspace window closed: $id")
        }
    }
}

/** Only the board owns the playback clock; closing the companion cannot stop or double it. */
@Composable
internal fun ReplayPlayback(store: GameStore) {
    LaunchedEffect(store, store.replayPlaying, store.boardActive) {
        while (store.boardActive && store.replayPlaying) {
            delay(750)
            if (store.boardActive && store.replayPlaying) store.stepReplay(1)
        }
    }
    DisposableEffect(store) { onDispose { store.pauseReplay() } }
}

@Composable
internal fun WorkspaceLauncher(navigator: SpatialNavigator) {
    Row(Modifier.width(900.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for ((id, title) in listOf(TASKS_WINDOW to "挑战航线", GUIDE_WINDOW to "小星星教练", REPLAY_WINDOW to "小脚印复盘")) {
            Action(title, modifier = Modifier.weight(1f), fill = KidsColors.cream) {
                navigator.openWindowContainer(id, GAME_WINDOW_TAG)
            }
        }
        Action("全部展开", modifier = Modifier.weight(1f), fill = KidsColors.gold) { navigator.openGameWorkspace() }
    }
}

@Composable
private fun SupportWindow(title: String, subtitle: String, modifier: Modifier, onClose: () -> Unit,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(24.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, color = KidsColors.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = KidsColors.muted, fontSize = 20.sp)
            }
            Action("收起", onClick = onClose)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
            .padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
        if (footer != null) Box(Modifier.fillMaxWidth()
            // design-style: design-surface free-4
            .background(Color.White).padding(24.dp)) { footer() }
    }
}

@Composable
internal fun CompanionWindowPage(store: GameStore, modifier: Modifier = Modifier,
    onOpenWindow: (String) -> Unit = {}, onClose: () -> Unit = {}) {
    SupportWindow("成长塔台", "当前任务、成绩和收藏围绕同一座塔成长", modifier, onClose, footer = {
        if (!store.inTutorial && !store.collectionOpen) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Action("退回一步", !store.inQuiz && store.game.history.isNotEmpty() && store.drag == null,
                    modifier = Modifier.weight(1f)) { store.undo() }
                Action("重新出发", modifier = Modifier.weight(1f), fill = KidsColors.peach) { store.reset() }
            }
        }
    }) {
        PodiumVolume(bestCount = store.adventureBest.size, stars = store.stars)
        IslandHero("一步一步成为汉诺塔高手", "中间搬圆环，四周选挑战、看线索、做复盘", store.adventureBest.size, store.stars)
        Text("当前玩家 · ${store.currentPlayer.displayName}", color = KidsColors.violet, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (store.inTutorial) {
            TutorialControls(store)
            Action(if (store.game.steps > 0) "继续游戏" else "开始游戏", primary = true,
                modifier = Modifier.fillMaxWidth()) { store.exitTutorial() }
        } else if (store.collectionOpen) {
            Action("回到当前任务", modifier = Modifier.fillMaxWidth()) { store.closeCollection() }
            Collection(store)
        } else {
            Text("当前任务：${store.modeTitle}", color = KidsColors.violet, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text(store.objective, color = KidsColors.muted, fontSize = 23.sp)
            Text("${store.game.steps} 步 · ${if (store.completed) "任务完成" else "慢慢想，没关系"}",
                color = KidsColors.ink, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text(store.message, color = KidsColors.ink, fontSize = 24.sp)
            if (store.replayIndex != null) Text(
                if (store.replayIndex == 0) "正在回看开局局面，当前游戏保留在第 ${store.game.steps} 步。"
                else "正在回看第 ${store.replayIndex} 步，当前游戏保留在第 ${store.game.steps} 步。",
                color = KidsColors.violet, fontSize = 22.sp)
            Action("到任务窗口选关", primary = true, modifier = Modifier.fillMaxWidth()) {
                store.openMap(); onOpenWindow(TASKS_WINDOW)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Action("打开线索窗口", modifier = Modifier.weight(1f), fill = KidsColors.mint) { onOpenWindow(GUIDE_WINDOW) }
                Action("打开回放窗口", modifier = Modifier.weight(1f), fill = KidsColors.sky) { onOpenWindow(REPLAY_WINDOW) }
            }
            if (store.completed && store.inAdventure) {
                Action(if (store.levelId == Adventure.levels.lastIndex) "查看冒险地图" else "出发去下一关", primary = true,
                    modifier = Modifier.fillMaxWidth()) {
                    if (store.levelId == Adventure.levels.lastIndex) { store.openMap(); onOpenWindow(TASKS_WINDOW) }
                    else store.startAdventure(store.levelId!! + 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Action(if (store.soundEnabled) "声音：开" else "声音：关", modifier = Modifier.weight(1f)) { store.toggleSound() }
                Action("星星收藏册", modifier = Modifier.weight(1f), fill = KidsColors.gold) { store.openCollection() }
            }
        }
    }
}

@Composable
internal fun TasksWindowPage(store: GameStore, modifier: Modifier = Modifier, onClose: () -> Unit = {}) {
    SupportWindow("挑战航线", "自由练习、${Adventure.levels.size} 阶进阶和规则侦探都在这里", modifier, onClose) {
        if (store.inQuiz && !store.mapOpen && !store.inTutorial) {
            NextStepControls(store)
        } else {
            Text("正在探索：${store.modeTitle}", color = KidsColors.violet, fontSize = 24.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (disks in listOf(3, 4, 5)) Action("自由搬家 · ${disks}环", !store.inTutorial, modifier = Modifier.weight(1f)) {
                    store.requestFree(disks)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (disks in listOf(6, 7)) Action("自由搬家 · ${disks}环", !store.inTutorial, modifier = Modifier.weight(1f)) {
                    store.requestFree(disks)
                }
            }
            store.pendingFreeDiskCount?.let { disks ->
                Text("开始新的 ${disks} 环搬家？当前自由关卡的小脚印会重新开始。", color = KidsColors.ink, fontSize = 23.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Action("保留当前关卡", modifier = Modifier.weight(1f)) { store.cancelFreeChange() }
                    Action("开始新关卡", primary = true, modifier = Modifier.weight(1f)) { store.confirmFreeChange() }
                }
            }
            AdventureMap(store)
        }
    }
}

@Composable
internal fun GuideWindowPage(store: GameStore, modifier: Modifier = Modifier, onClose: () -> Unit = {}) {
    SupportWindow("小星星教练", "点一次找可移动圆环，再点一次找路线", modifier, onClose) {
        Text("当前任务：${store.modeTitle}", color = KidsColors.violet, fontSize = 24.sp)
        BoardThumbnail(store.displayBoard, Modifier.fillMaxWidth().height(120.dp))
        Text(store.message, color = KidsColors.ink, fontSize = 24.sp)
        Action(if (store.hintLevel == 0) "点亮可移动的圆环" else "告诉我下一步怎么走",
            store.canInteractBoard, primary = true, modifier = Modifier.fillMaxWidth()) { store.showHint() }
        Text(when {
            store.inTutorial -> "先跟小星星看演示，也可以在伙伴窗口开始游戏。"
            store.inQuiz -> "请在任务窗口选答案，看看哪一步符合这道题的要求。"
            store.replayIndex != null -> "回看时先观察路线，点击回放窗口的“继续搬家”再试线索。"
            store.completed -> "圆环到家啦！可以在任务窗口尝试下一关。"
            store.hintLevel == 1 -> "线索已点亮：看看中间操作台上发亮的圆环。"
            store.hintLevel == 2 -> "路线已点亮：中间操作台会标出圆环和目标站点。"
            else -> "在操作台试着搬一块，再来看看小星星的建议。"
        }, color = KidsColors.violet, fontSize = 22.sp)
        Text("搬家小规则", color = KidsColors.ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("① 一次只拿最上面的一块\n② 每个站都一样：下面大，上面小\n③ 把圆环送到绿色终点站", color = KidsColors.muted, fontSize = 23.sp)
        Action("跟小星星看演示", !store.inTutorial, modifier = Modifier.fillMaxWidth()) { store.startTutorial() }
    }
}

@Composable
internal fun ReplayWindowPage(store: GameStore, modifier: Modifier = Modifier, onClose: () -> Unit = {}) {
    DisposableEffect(store) { onDispose { store.stopReplay() } }
    SupportWindow("小脚印复盘", "回看每一步为什么这样搬，中间塔台同步演示", modifier, onClose) {
        Text("当前任务：${store.modeTitle}", color = KidsColors.violet, fontSize = 24.sp)
        val index = store.replayIndex
        Text(when {
            index == null -> "已留下 ${store.game.steps} 步小脚印"
            index == 0 -> "正在回看开局局面 · 共 ${store.game.steps} 步"
            else -> "正在回看第 $index / ${store.game.steps} 步"
        }, color = KidsColors.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        BoardThumbnail(store.displayBoard, Modifier.fillMaxWidth().height(120.dp))
        if (index == null) {
            Action("开始回看", !store.inTutorial && !store.inQuiz && store.game.history.isNotEmpty() && store.drag == null,
                primary = true, modifier = Modifier.fillMaxWidth()) { store.startReplay() }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Action("前一步", index > 0, modifier = Modifier.weight(1f)) { store.pauseReplay(); store.stepReplay(-1) }
                Action(if (store.replayPlaying) "暂停回放" else "播放回放", primary = true,
                    modifier = Modifier.weight(1f)) { store.playReplay() }
                Action("后一步", index < store.game.steps, modifier = Modifier.weight(1f)) { store.pauseReplay(); store.stepReplay(1) }
            }
            Action("继续搬家", modifier = Modifier.fillMaxWidth(), fill = KidsColors.mint) { store.stopReplay() }
        }
        Text("回看不增加步数；结束后回到刚才的局面。", color = KidsColors.muted, fontSize = 22.sp)
        store.game.history.takeLast(4).reversed().forEachIndexed { offset, move ->
            val step = store.game.steps - offset
            Text("$step. ${store.describeDisk(move.disk)}：${station(move.from)} → ${station(move.to)}",
                color = if (index == step) KidsColors.violet else KidsColors.ink, fontSize = 23.sp,
                fontWeight = if (index == step) FontWeight.Bold else FontWeight.Normal)
        }
    }
}
