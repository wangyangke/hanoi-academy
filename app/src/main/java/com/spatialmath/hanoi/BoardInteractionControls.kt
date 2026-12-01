package com.spatialmath.hanoi

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.spatialmath.hanoi.core.Adventure

/** The same station action is available beside the 3D rods and in the large control panel. */
@Composable
internal fun StationAction(store: GameStore, column: Int, modifier: Modifier = Modifier) {
    val selected = store.selectedDisk
    val source = selected?.let { store.game.board.positions[it - 1] == column } == true
    val destination = selected?.let { store.game.board.canMove(it, column) } == true
    val label = station(column) + if (destination) " · 可放" else if (source) " · 已选" else ""
    Action(label, enabled = store.canInteractBoard, selected = source,
        modifier = modifier.heightIn(min = 88.dp),
        fill = if (selected != null) {
            if (destination) KidsColors.mint else if (source) KidsColors.gold else KidsColors.lilac
        } else listOf(KidsColors.sky, KidsColors.lilac, KidsColors.mint)[column]) {
        store.chooseColumn(column)
    }
}

@Composable
internal fun BoardInteractionControls(store: GameStore, modifier: Modifier = Modifier,
    onOpenCompanion: () -> Unit = {}, onOpenTasks: () -> Unit = {}) {
    var showHelp by remember { mutableStateOf(false) }
    val selectedDisk = store.selectedDisk
    Column(modifier.fillMaxWidth()
        // design-style: design-surface rules-button
        .background(KidsColors.cream, RoundedCornerShape(32.dp))
        .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val title = when {
            store.inTutorial -> "看完演示，就轮到你啦"
            store.inQuiz -> "到任务窗口选答案"
            store.replayIndex != null -> "正在看小脚印"
            store.completed -> "太棒啦！完成了小挑战"
            store.drag?.interrupted == true -> "圆环停稳啦 · 重新捏住，或点目标站"
            store.drag != null -> store.dropTarget?.let { target -> when (target.feedback) {
                DropFeedback.CanPlace -> "${station(target.column)}亮起来啦 · 松手放这里"
                DropFeedback.Blocked -> "这里不能放 · 换一根柱子试试"
                DropFeedback.ReturnToSource -> "还在原来的站 · 往另一根柱子移动"
            } } ?: "拿起来啦 · 移到柱子上方再松手"
            selectedDisk != null -> "已选${store.describeDisk(selectedDisk)} · 再点目标站"
            else -> "① 选圆环或出发站　② 点目标站"
        }
        Text(title, color = KidsColors.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            if (store.inTutorial) {
                Action(if (store.game.steps > 0) "继续游戏" else "开始游戏", primary = true,
                    modifier = Modifier.weight(1f).heightIn(min = 96.dp)) { store.exitTutorial() }
                Action("再看一次", modifier = Modifier.weight(1f)) { store.startTutorial() }
            } else if (store.completed && !store.inQuiz) {
                CompletionSummary(store, compact = true)
            } else if (!store.inQuiz) {
                for (column in 0..2) StationAction(store, column, Modifier.weight(1f))
            }
        }
        if (!store.inTutorial) {
            Text(store.message, color = KidsColors.violet, fontSize = 22.sp,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        } else {
            Text("看向“开始游戏”，拇指和食指捏一下，再松开。", color = KidsColors.violet, fontSize = 22.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            if (store.completed && !store.inQuiz) {
                Action("查看成绩", modifier = Modifier.weight(1f), fill = KidsColors.gold) {
                    store.openCollection(1)
                    onOpenCompanion()
                }
                val nextLabel = if (store.inAdventure) {
                    if (store.levelId == Adventure.levels.lastIndex) "冒险地图" else "下一关"
                } else "再玩一次"
                Action(nextLabel, primary = true, modifier = Modifier.weight(1f)) {
                    if (store.inAdventure) {
                        if (store.levelId == Adventure.levels.lastIndex) {
                            store.openMap(); onOpenTasks()
                        } else store.startAdventure(store.levelId!! + 1)
                    } else store.reset()
                }
            } else {
                Action(if (showHelp) "收起操作说明" else "怎么操作", modifier = Modifier.weight(1f), fill = KidsColors.sky) { showHelp = !showHelp }
                if (selectedDisk != null && (store.drag == null || store.drag?.interrupted == true)) {
                    Action("取消选择", modifier = Modifier.weight(1f)) { store.selectDisk(selectedDisk) }
                } else {
                    Action("找小星星", modifier = Modifier.weight(1f), fill = KidsColors.gold, onClick = onOpenCompanion)
                }
            }
        }
        if (store.completed && !store.inQuiz) {
            Text("可以查看完整成绩，也可以直接开始下一次挑战。", color = KidsColors.muted, fontSize = 21.sp)
        } else if (showHelp) {
            Column(Modifier.fillMaxWidth()
                // design-style: design-surface guide-hint
                .background(KidsColors.sky, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("远一点也能玩，手不用碰到画面", color = KidsColors.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("点选：看向按钮或顶部圆环，捏一下再松开。", color = KidsColors.ink, fontSize = 21.sp)
                Text("拖拽：对准顶部圆环，捏住移动，松手放下。", color = KidsColors.ink, fontSize = 21.sp)
                Text("有指向线时，把线的末端对准目标再捏合。", color = KidsColors.ink, fontSize = 21.sp)
                Text("想直接伸手拿？先用系统窗口移动栏调整距离。", color = KidsColors.muted, fontSize = 20.sp)
            }
        } else {
            Text("看向目标，捏一下再松开 · 手不用碰到屏幕", color = KidsColors.muted, fontSize = 21.sp)
        }
    }
}
