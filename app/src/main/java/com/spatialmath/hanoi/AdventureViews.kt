package com.spatialmath.hanoi

import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import com.spatialmath.hanoi.core.*

@Composable
internal fun AdventureMap(store: GameStore) {
    Text("小岛冒险地图", color = KidsColors.violet, fontSize = 32.sp, fontWeight = FontWeight.Bold)
    Text("${Adventure.levels.size} 阶成长路线，从一步到家逐级增加到七环", color = KidsColors.muted, fontSize = 22.sp)
    IslandProgress(store.adventureBest.keys)
    Text("关卡大师星 ${store.adventureMasteryTotal} / ${Adventure.levels.size * 3} · 通关、独立、最优各点亮一颗",
        color = KidsColors.violet, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("下一关会比上一关多想几步", color = KidsColors.violet, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("慢慢探索，不用赶时间", color = KidsColors.muted, fontSize = 20.sp)
    }
    val next = Adventure.levels[store.recommendedAdventureId()]
    val nextMastery = store.adventureMastery(next.id)
    val nextAction = when {
        store.hasAdventureInProgress(next.id) -> "继续探索"
        next.id !in store.adventureBest -> "出发"
        nextMastery < 3 -> "挑战更高评价"
        else -> "再玩一次"
    }
    Action("$nextAction · ${next.title}", primary = true, modifier = Modifier.fillMaxWidth()) { store.startAdventure(next.id) }
    Row(Modifier.fillMaxWidth().height(108.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PlayModeCard("找下一步", "三个路线小问题", KidsColors.sky, Modifier.weight(1f).fillMaxHeight()) { store.startQuiz() }
        PlayModeCard("规则侦探", "找到能搬的一步", KidsColors.peach, Modifier.weight(1f).fillMaxHeight()) { store.startQuiz(3) }
    }
    Adventure.levels.forEachIndexed { index, level ->
        if (index == 0 || Adventure.levels[index - 1].start.diskCount != level.start.diskCount) {
            Text("${level.start.diskCount} 环篇章", color = KidsColors.violet, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        }
        val unlocked = Adventure.unlocked(level.id, store.adventureBest.keys)
        val best = store.adventureBest[level.id]
        val mastery = store.adventureMastery(level.id)
        Column(Modifier.fillMaxWidth()
            // design-style: design-surface level-1
            .background(Brush.verticalGradient(listOf(Color.White, if (best != null) KidsColors.mint else KidsColors.cream)), RoundedCornerShape(28.dp))
            .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("小岛 ${level.id + 1}", color = KidsColors.violet, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(if (best != null) "${masteryStars(mastery)} ${masteryLabel(mastery)}" else if (unlocked) "准备出发" else "待开启",
                    color = if (mastery == 3) KidsColors.violet else KidsColors.muted, fontSize = 20.sp)
            }
            BoardThumbnail(level.start, Modifier.fillMaxWidth().height(112.dp))
            Text(level.title, color = KidsColors.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(level.instruction, color = KidsColors.muted, fontSize = 21.sp)
            Text(best?.let { "最好 $it 步 · 目标 ${level.targetSteps} 步 · ${masteryLabel(mastery)}" } ?: "小挑战：${level.targetSteps} 步到家",
                color = KidsColors.violet, fontSize = 21.sp)
            Action(if (!unlocked) "完成上一关后开启" else if (store.hasAdventureInProgress(level.id)) "继续探索" else if (mastery in 1..2) "冲刺下一颗星" else if (best != null) "再探索一次" else "出发", unlocked, primary = unlocked,
                modifier = Modifier.fillMaxWidth()) { store.startAdventure(level.id) }
        }
    }
    Action("继续刚才的游戏", modifier = Modifier.fillMaxWidth()) { store.closeMap() }
    Action("回到自由搬家", modifier = Modifier.fillMaxWidth()) { store.resumeFree() }
}

@Composable
internal fun NextStepControls(store: GameStore) {
    val question = NextStep.questions[store.levelId ?: 0]
    val group = NextStep.section(question.kind)
    val number = group.indexOf(question) + 1
    val title = if (store.inRules) "规则侦探" else "找下一步"
    Text("$title · $number / ${group.size}", color = KidsColors.violet, fontSize = 30.sp, fontWeight = FontWeight.Bold)
    Text(question.title, color = KidsColors.ink, fontSize = 27.sp)
    Text(if (store.inRules) "看看操作台，哪一步符合搬家规则？" else "看看操作台，哪一步让圆环更接近终点？", color = KidsColors.muted, fontSize = 23.sp)
    Text(store.message, color = KidsColors.ink, fontSize = 24.sp)
    BoardThumbnail(store.game.board, Modifier.fillMaxWidth().height(120.dp))
    question.options.forEach { move ->
        Action("${store.describeDisk(move.disk)}：${station(move.from)} → ${station(move.to)}",
            store.boardReady && !store.completed, selected = store.completed && question.correct(move), modifier = Modifier.fillMaxWidth(), fill = KidsColors.sky) { store.answerQuiz(move) }
    }
    if (store.completed) {
        Text(if (store.earnedStars > 0) "发现一步小妙招！收获 1 颗星星" else "小妙招记住啦！", color = KidsColors.violet, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        if (number < group.size) Action("下一个小问题", primary = true, modifier = Modifier.fillMaxWidth()) { store.startQuiz(group[number].id) }
        else Text(if (store.inRules) "规则侦探完成啦！去操作台试试你的新本领。" else "三个小问题完成啦！去冒险里试试吧。", color = KidsColors.ink, fontSize = 23.sp)
        Action("再试一次", modifier = Modifier.fillMaxWidth()) { store.startQuiz(question.id) }
    }
    Action(if (store.soundEnabled) "语音：开" else "语音：关", modifier = Modifier.fillMaxWidth()) { store.toggleSound() }
    Action("冒险地图", primary = store.completed, modifier = Modifier.fillMaxWidth()) { store.openMap() }
    Action("回到自由搬家", modifier = Modifier.fillMaxWidth()) { store.resumeFree() }
}

/** Own prerecorded clips are released when switching questions, muting, or leaving the scene. */
@Composable
internal fun AnswerFeedback(store: GameStore) {
    val context = LocalContext.current
    val asset = store.feedbackAsset
    LaunchedEffect(store.feedbackId, asset, store.soundEnabled) {
        if (asset == null || !store.soundEnabled || store.inTutorial) return@LaunchedEffect
        val clip = OfflineAudioClip(context, "feedback/$asset")
        try {
            if (!clip.prepare()) return@LaunchedEffect
            clip.play()
            do { kotlinx.coroutines.delay(32) } while (clip.position().playing)
        } finally { clip.close() }
    }
}
