package com.spatialmath.hanoi

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.dsl.*
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import com.spatialmath.hanoi.ui.board.BoardScreen
import com.spatialmath.hanoi.core.Adventure
import com.pico.spatial.ui.platform.resize.CaptionBarType
import com.pico.spatial.ui.platform.containers.LocalWindowContainerParamsUpdater
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

internal object KidsColors {
    val ink = Color(0xFF403553) // design-style: fixed-figma-color child-friendly ink
    val muted = Color(0xFF716782) // design-style: fixed-figma-color secondary copy
    val cream = Color(0xFFFFFBF4) // design-style: fixed-figma-color warm glass card
    val violet = Color(0xFF6955B8) // design-style: fixed-figma-color primary action
    val lilac = Color(0xFFF0EBFA) // design-style: fixed-figma-color secondary action
    val peach = Color(0xFFFFE5D8) // design-style: fixed-figma-color reset action
    val mint = Color(0xFFDDF1E6) // design-style: fixed-figma-color success surface
    val sky = Color(0xFFDFEDF9) // design-style: fixed-figma-color replay surface
    val gold = Color(0xFFFFEDBA) // design-style: fixed-figma-color reward surface
    val outline = Color(0xFFE9DFEE) // design-style: fixed-figma-color subtle separator
    val diskCoral = Color(0xFFF26B5B) // design-style: fixed-figma-color diskCoral
    val diskGold = Color(0xFFF2C14E) // design-style: fixed-figma-color diskGold
    val diskMint = Color(0xFF4FC7A4) // design-style: fixed-figma-color diskMint
    val goalGreen = Color(0xFF75E6A4) // design-style: fixed-figma-color goalGreen
    val pegWood = Color(0xFF8B6247) // design-style: fixed-figma-color pegWood
    val trailViolet = Color(0xFF8367C7) // design-style: fixed-figma-color trailViolet
    val lavenderGlass = Color(0xFFF7F2FF) // design-style: fixed-figma-color glass tint
    val selectedNumber = Color(0xFFE3D8FF) // design-style: fixed-figma-color selected card number
    val selectedCaption = Color(0xFFF2ECFF) // design-style: fixed-figma-color selected card caption
    val disabledFill = Color(0xFFE8E3EC) // design-style: fixed-figma-color disabled control
    val primarySheen = Color(0xFF8672CD) // design-style: fixed-figma-color action sheen
    val disabledText = Color(0xFF8B8197) // design-style: fixed-figma-color disabled label
    val starHalo = Color(0xFFFFE9BF) // design-style: fixed-figma-color mascot halo
    val starFill = Color(0xFFF3C761) // design-style: fixed-figma-color mascot star
    val starEdge = Color(0xFFE7AE40) // design-style: fixed-figma-color mascot edge
    val blush = Color(0xFFF1A090) // design-style: fixed-figma-color mascot cheeks
    val inactiveSurface = Color(0xFFF0EDF2) // design-style: fixed-figma-color locked reward
    val inactiveAccent = Color(0xFFAAA2B1) // design-style: fixed-figma-color locked icon
    val inactiveMedal = Color(0xFFD7D1DD) // design-style: fixed-figma-color locked medal
}
const val STEPS_WINDOW = "steps"

fun mathApp(scope: SpatialAppScope, store: GameStore) = with(scope) {
    DefaultWindowContainer {
        PicoTheme {
            BoardScreen(store, Modifier.windowConstraints(width = 1080.dp, height = 1240.dp, depth = 960.dp))
        }
    }
    WindowContainer(
        id = STEPS_WINDOW, form = Form.Planar,
        defaultSize = WindowContainerSize(width = 580.dp, height = 880.dp),
        resizeType = ContainerResizeType.ContentSize,
        worldScale = WorldScale.Fixed,
        defaultCaptionBarType = CaptionBarType.Default,
        placement = {
            containers.firstOrNull { it.id == "Default" }?.let { Placement.right(it, 24.dp) } ?: Placement.none()
        },
    ) {
        PicoTheme {
            val modifier = Modifier.windowConstraints(width = 580.dp, height = 880.dp)
            StepsPage(store, modifier, workspace = true)
        }
    }
    workspaceWindows(scope, store)
}

@Composable
fun BoardPage(store: GameStore, modifier: Modifier = Modifier) {
    BoardWindowLifecycle(store)
    GentleGuidancePlayback(store)
    val navigator = LocalSpatialNavigator.current
    val windowParams = LocalWindowContainerParamsUpdater.current
    Box(modifier) {
        LaunchedEffect(windowParams) {
            val result = windowParams.setCaptionBarType(CaptionBarType.Default)
            if (result is com.pico.spatial.ui.platform.containers.WindowContainerParamsUpdater.UpdateResult.Failure) {
                android.util.Log.w("SpatialMath", "Window movement bar unavailable: ${result.code}")
            }
        }
        // 开局不再自动展开支持窗口；需要时由「全部展开」或单个入口手动打开。
        LaunchedEffect(store.boardReady) {
            if (store.boardReady && !store.hasSeenTutorial && !store.inTutorial) {
                store.startTutorial()
                store.markTutorialSeen()
            }
        }
        ReplayPlayback(store)
        BoardVolume(store, Modifier.fillMaxSize())
        if (store.inTutorial && store.boardReady) TutorialPlayback(store)
        if (store.inQuiz && !store.inTutorial) AnswerFeedback(store)
        if (!store.inTutorial && store.completed && store.replayIndex == null) {
            CelebrationSparkles(Modifier.align(Alignment.Center).size(480.dp))
        }
        Column(Modifier.align(Alignment.TopCenter).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier
                // design-style: design-surface mode-badge
                .background(KidsColors.cream, RoundedCornerShape(36.dp))
                .padding(horizontal = 28.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                StarFriend(Modifier.size(76.dp), celebrating = store.completed)
                Column {
                    Text("汉诺塔学院", color = KidsColors.ink, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                    Text("观察 · 推理 · 用更少的步骤到达终点", color = KidsColors.violet, fontSize = 24.sp)
                }
                Badge(if (store.inTutorial) "教学中" else store.modeTitle, KidsColors.gold)
                Action(if (store.inTutorial) "跳过教学" else "玩法说明", modifier = Modifier.width(154.dp)) {
                    if (store.inTutorial) store.exitTutorial() else store.startTutorial()
                }
            }
            WorkspaceLauncher(navigator)
        }
        BoardInteractionControls(store, Modifier.align(Alignment.BottomCenter).padding(20.dp),
            onOpenCompanion = { navigator.openWindowContainer(STEPS_WINDOW, "session") },
            onOpenTasks = { navigator.openWindowContainer(TASKS_WINDOW, GAME_WINDOW_TAG) })
    }
}

@Composable
fun StepsPage(store: GameStore, modifier: Modifier = Modifier, workspace: Boolean = false) {
    if (workspace) {
        val navigator = LocalSpatialNavigator.current
        SupportWindowLifecycle(store, STEPS_WINDOW)
        DisposableEffect(store) {
            store.stepsReady = true
            onDispose { store.stepsReady = false }
        }
        CompanionWindowPage(store, modifier,
            onOpenWindow = { navigator.openWindowContainer(it, GAME_WINDOW_TAG) },
            onClose = { navigator.closeWindowContainer() })
        return
    }
    Column(modifier) {
        StepsContent(store, Modifier.weight(1f).fillMaxWidth())
        if (!store.inTutorial && !store.mapOpen && !store.collectionOpen && !store.inQuiz) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)
                // design-style: design-surface undo-button
                .background(Color.White, RoundedCornerShape(24.dp)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Action("退回一步", store.game.history.isNotEmpty() && store.replayIndex == null, modifier = Modifier.weight(1f)) { store.undo() }
                Action("重新出发", modifier = Modifier.weight(1f), fill = KidsColors.peach) { store.reset() }
            }
        }
    }
}

@Composable
private fun StepsContent(store: GameStore, modifier: Modifier = Modifier) {
    val game = store.game
    var showRules by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var pendingLevel by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(store.modeTitle, game.steps) { if (game.steps == 0) pendingLevel = null }
    fun requestLevel(disks: Int) {
        if (game.history.isEmpty()) store.startFree(disks) else pendingLevel = disks
    }
    LaunchedEffect(store.replayPlaying) {
        while (store.replayPlaying) {
            delay(750)
            if (store.replayPlaying) store.stepReplay(1)
        }
    }
    DisposableEffect(store) {
        store.stepsReady = true
        onDispose { store.stepsReady = false; store.pauseReplay() }
    }
    Column(modifier.verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (store.inTutorial) {
            Action(if (store.game.steps > 0) "继续游戏" else "开始游戏", primary = true,
                modifier = Modifier.fillMaxWidth()) { store.exitTutorial() }
            Text("看向按钮，捏合后松开。手不用碰到屏幕。", color = KidsColors.violet, fontSize = 23.sp)
        }
        IslandHero("一起动动小脑袋", "小星星陪你，每次发现一个小妙招", store.adventureBest.size, store.stars)
        if (store.inTutorial) {
            TutorialControls(store)
            return@Column
        }
        if (store.collectionOpen) {
            Action("回到游戏", primary = true, modifier = Modifier.fillMaxWidth()) { store.closeCollection() }
            Collection(store)
            return@Column
        }
        if (store.mapOpen) {
            AdventureMap(store)
            return@Column
        }
        if (store.inQuiz) {
            NextStepControls(store)
            return@Column
        }
        Action("冒险地图 · ${store.adventureBest.size} / ${Adventure.levels.size} 关", primary = true, modifier = Modifier.fillMaxWidth()) { store.openMap() }
        if (store.inAdventure) {
            Text(store.modeTitle, color = KidsColors.violet, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(store.objective, color = KidsColors.muted, fontSize = 22.sp)
            Action("回到自由搬家", modifier = Modifier.fillMaxWidth()) { store.resumeFree() }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LevelCard("01", "轻松出发", "3 个小圆环", 3, game.board.diskCount == 3, Modifier.weight(1f)) { if (game.board.diskCount != 3) requestLevel(3) }
                LevelCard("02", "勇敢挑战", "4 个小圆环", 4, game.board.diskCount == 4, Modifier.weight(1f)) { if (game.board.diskCount != 4) requestLevel(4) }
                LevelCard("03", "五环练习", "5 个小圆环", 5, game.board.diskCount == 5, Modifier.weight(1f)) { if (game.board.diskCount != 5) requestLevel(5) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LevelCard("04", "六环挑战", "6 个小圆环", 6, game.board.diskCount == 6, Modifier.weight(1f)) { if (game.board.diskCount != 6) requestLevel(6) }
                LevelCard("05", "七环大师", "7 个小圆环", 7, game.board.diskCount == 7, Modifier.weight(1f)) { if (game.board.diskCount != 7) requestLevel(7) }
            }
        }
        Row(Modifier.fillMaxWidth()
            // design-style: design-surface main-status
            .background(Color.White, RoundedCornerShape(28.dp)).padding(22.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(if (game.board.won) "搬家完成！" else "你的小脚印", color = KidsColors.muted, fontSize = 22.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${game.steps}", color = KidsColors.violet, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                    Text(" 步", color = KidsColors.ink, fontSize = 26.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Badge(if (game.board.won) "发现小妙招" else "慢慢想，没关系", if (game.board.won) KidsColors.gold else KidsColors.mint)
                Spacer(Modifier.height(10.dp))
                Text(if (game.board.won) "小挑战：${store.targetSteps} 步到家" else if (store.inAdventure) "这关可以 ${store.targetSteps} 步到家" else store.best(game.board.diskCount).takeIf { it > 0 }?.let { "我的最好：$it 步" } ?: "每次尝试都有新发现", color = KidsColors.muted, fontSize = 20.sp)
            }
        }
        FriendNote(store.message, game.board.won)
        if (game.board.won) {
            Celebration(store)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Action("再玩一次", modifier = Modifier.weight(1f)) { store.reset() }
                Action(if (store.inAdventure) { if (store.levelId == Adventure.levels.lastIndex) "冒险地图" else "下一关" } else when (game.board.diskCount) {
                    3 -> "挑战四环"; 4 -> "回到三环"; else -> "选择环数"
                }, primary = true, modifier = Modifier.weight(1f)) {
                    if (store.inAdventure) { if (store.levelId == Adventure.levels.lastIndex) store.openMap() else store.startAdventure(store.levelId!! + 1) }
                    else when (game.board.diskCount) { 3 -> store.reset(4); 4 -> store.reset(3); else -> store.openMap() }
                }
            }
        } else {
            Action(if (store.hintLevel == 0) "小星星，给我一点线索" else "再给我一点线索",
                store.boardReady && store.drag == null && store.replayIndex == null, primary = true, modifier = Modifier.fillMaxWidth()) { store.showHint() }
        }
        pendingLevel?.let { disks ->
            Column(Modifier.fillMaxWidth()
                // design-style: design-surface level-2
                .background(KidsColors.gold, RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("要从头再试试吗？", color = KidsColors.ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("这一关会重新开始，小脚印也会从零开始。", color = KidsColors.muted, fontSize = 23.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Action("继续这一关", modifier = Modifier.weight(1f)) { pendingLevel = null }
                    Action("重新出发", primary = true, modifier = Modifier.weight(1f)) { pendingLevel = null; store.startFree(disks) }
                }
            }
        }
        if (store.replayIndex == null) {
            Action("看看我的小脚印", game.history.isNotEmpty() && store.drag == null,
                modifier = Modifier.fillMaxWidth(), fill = KidsColors.sky) { store.startReplay() }
        } else {
            Column(Modifier.fillMaxWidth()
                // design-style: design-surface replay-play
                .background(KidsColors.sky, RoundedCornerShape(26.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (store.replayIndex == 0) "正在回看开局局面 · 共 ${game.steps} 步" else "正在回看第 ${store.replayIndex} / ${game.steps} 步",
                    color = KidsColors.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Action("前一步", store.replayIndex != 0) { store.pauseReplay(); store.stepReplay(-1) }
                    Action(if (store.replayPlaying) "停一下" else "播放", primary = true) { store.playReplay() }
                    Action("后一步", store.replayIndex != game.steps) { store.pauseReplay(); store.stepReplay(1) }
                }
                Action("继续玩", modifier = Modifier.fillMaxWidth()) { store.stopReplay() }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Action(if (showRules) "收起玩法" else "怎么玩？", modifier = Modifier.weight(1f)) { showRules = !showRules }
            Action(if (store.soundEnabled) "声音：开" else "声音：关", modifier = Modifier.weight(1f)) { store.toggleSound() }
        }
        Action("跟小星星看演示", modifier = Modifier.fillMaxWidth(), fill = KidsColors.sky) { store.startTutorial() }
        Action("星星收藏册 · ${store.stars} 颗星", modifier = Modifier.fillMaxWidth(), fill = KidsColors.gold) { store.openCollection() }
        if (showRules) {
            Column(Modifier
                // design-style: design-surface guide-rules
                .background(Color.White, RoundedCornerShape(26.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Rule("1", "把圆环送到绿色终点站", KidsColors.mint)
                Rule("2", "一次只拿最上面的一块", KidsColors.sky)
                Rule("3", "每个站都一样：下面大，上面小", KidsColors.peach)
            }
        }
        Action(if (showHistory) "收起小脚印" else "展开我的小脚印", modifier = Modifier.fillMaxWidth()) { showHistory = !showHistory }
        if (showHistory) {
            if (game.history.isEmpty()) Text("还没有脚印，试着移动一块小圆环吧。", color = KidsColors.muted, fontSize = 22.sp)
            game.history.takeLast(6).reversed().forEachIndexed { index, move ->
                Text("${game.steps - index}.  ${store.describeDisk(move.disk)}  ${label(move.from)} → ${label(move.to)}", color = KidsColors.ink, fontSize = 23.sp)
            }
        }
        Text("每次尝试，都有新发现。", color = KidsColors.muted, fontSize = 21.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun LevelCard(number: String, title: String, subtitle: String, disks: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(26.dp))
        // design-style: design-surface level-3
        .background(if (selected) KidsColors.violet else Color.White)
        .spatialHoverEffect()
        .clickable(role = Role.Button, onClick = onClick).padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BoardThumbnail(com.spatialmath.hanoi.core.Board.initial(disks), Modifier.fillMaxWidth().height(82.dp))
        Text(number, color = if (selected) KidsColors.selectedNumber else KidsColors.violet, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(title, color = if (selected) Color.White else KidsColors.ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = if (selected) KidsColors.selectedCaption else KidsColors.muted, fontSize = 21.sp)
    }
}

@Composable
private fun FriendNote(message: String, celebrating: Boolean) {
    Column(Modifier.fillMaxWidth()
        // design-style: design-surface companion-message
        .background(Brush.linearGradient(listOf(Color.White, if (celebrating) KidsColors.gold else KidsColors.lilac)), RoundedCornerShape(28.dp))
        .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (celebrating) "你发现新本领啦！" else "小星星的悄悄话", color = KidsColors.violet, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(message, color = KidsColors.ink, fontSize = 25.sp)
    }
}

@Composable
private fun Rule(number: String, text: String, fill: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Badge(number, fill)
        Text(text, color = KidsColors.ink, fontSize = 24.sp)
    }
}

@Composable
private fun Badge(text: String, fill: Color) {
    Box(Modifier
        // design-style: design-surface level-4
        .background(fill, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(text, color = KidsColors.ink, fontSize = 19.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Action(text: String, enabled: Boolean = true, primary: Boolean = false, selected: Boolean = false,
    modifier: Modifier = Modifier, fill: Color = KidsColors.lilac, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background = if (!enabled && selected) KidsColors.mint else if (!enabled) KidsColors.disabledFill else if (primary) KidsColors.violet else fill
    val shape = RoundedCornerShape(22.dp)
    val sheen = if (primary && enabled) KidsColors.primarySheen else if (enabled || selected) Color.White.copy(alpha = .42f) else background
    Box(modifier.heightIn(min = 80.dp).shadow(if (enabled && primary) 5.dp else 0.dp, shape)
        .graphicsLayer { scaleX = if (pressed) .98f else 1f; scaleY = if (pressed) .98f else 1f }
        .clip(shape)
        // design-style: design-surface hint-button
        .background(Brush.verticalGradient(listOf(sheen, background)))
        .spatialHoverEffect(enabled = enabled)
        .semantics { this.selected = selected }
        .clickable(enabled = enabled, role = Role.Button, interactionSource = interaction,
            indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 18.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (!enabled && !selected) KidsColors.disabledText else if (primary && enabled) Color.White else KidsColors.ink,
            fontSize = 25.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun StarFriend(modifier: Modifier, celebrating: Boolean = false) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawCircle(KidsColors.starHalo, w * .47f, Offset(w * .5f, h * .5f))
        val star = Path()
        for (i in 0 until 10) {
            val angle = -Math.PI / 2 + i * Math.PI / 5
            val r = w * if (i % 2 == 0) .39f else .235f
            val x = w * .5f + cos(angle).toFloat() * r
            val y = h * .49f + sin(angle).toFloat() * r
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        drawPath(star, KidsColors.starFill)
        drawPath(star, KidsColors.starEdge, style = Stroke(w * .012f))
        val eyeY = h * .47f
        if (celebrating) {
            drawArc(KidsColors.ink, 200f, 140f, false, Offset(w * .35f, eyeY), Size(w * .10f, h * .07f), style = Stroke(w * .025f))
            drawArc(KidsColors.ink, 200f, 140f, false, Offset(w * .55f, eyeY), Size(w * .10f, h * .07f), style = Stroke(w * .025f))
        } else {
            drawOval(KidsColors.ink, Offset(w * .37f, eyeY), Size(w * .055f, h * .078f))
            drawOval(KidsColors.ink, Offset(w * .57f, eyeY), Size(w * .055f, h * .078f))
        }
        drawOval(KidsColors.blush, Offset(w * .29f, h * .56f), Size(w * .115f, h * .06f))
        drawOval(KidsColors.blush, Offset(w * .60f, h * .56f), Size(w * .115f, h * .06f))
        drawArc(KidsColors.ink, 0f, 180f, false, Offset(w * .45f, h * .55f), Size(w * .10f, h * .08f), style = Stroke(w * .023f))
        drawCircle(Color.White, w * .025f, Offset(w * .25f, h * .22f))
        drawCircle(Color.White, w * .019f, Offset(w * .79f, h * .27f))
    }
}

fun station(column: Int) = listOf("A 出发站", "B 帮忙站", "C 终点站")[column]


@Composable
internal fun TutorialControls(store: GameStore) {
    FriendNote(lessons[store.tutorialStep ?: 0].text, store.tutorialFinished)
    Text(if (store.tutorialFinished) "看完啦，轮到你试试！" else "第 ${(store.tutorialStep ?: 0) + 1} / 6 小节 · 语音和圆环一起动",
        color = KidsColors.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    // Keep the two next actions in stable slots throughout the lesson.
    Action("再看一次", modifier = Modifier.fillMaxWidth()) { store.startTutorial() }
    Action(if (store.tutorialFinished) "演示完成" else if (store.tutorialPlaying) "暂停演示" else "继续演示",
        enabled = !store.tutorialFinished, modifier = Modifier.fillMaxWidth()) { store.toggleTutorial() }
    Action(if (store.soundEnabled) "语音：开" else "语音：关", modifier = Modifier.fillMaxWidth()) { store.toggleSound() }
    Text("准备好了，可以直接开始。小圆环会留在你原来的游戏位置。", color = KidsColors.muted, fontSize = 22.sp)
}

@Composable
private fun Celebration(store: GameStore) {
    Column(Modifier.fillMaxWidth()
        // design-style: design-surface complete-title
        .background(KidsColors.gold, RoundedCornerShape(28.dp)).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StarFriend(Modifier.size(110.dp), celebrating = true)
        Text(if (store.earnedStars > 0) "收获 ${store.earnedStars} 颗星星！" else "又一次成功搬家！", color = KidsColors.violet, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        CompletionSummary(store)
        store.newStickers.forEach { AchievementSticker(it, true) }
        Text(if (store.inAdventure) "首次完成每关收集 1 颗星星，再玩可以挑战更少步数。" else "用了线索也能获得通关贴纸。", color = KidsColors.muted, fontSize = 20.sp)
    }
}

@Composable
internal fun CompletionSummary(store: GameStore, compact: Boolean = false) {
    val record = store.lastCompletion
    val player = record?.playerName ?: store.currentPlayer.displayName
    val level = record?.levelLabel ?: store.modeTitle
    val steps = record?.steps ?: store.game.steps
    val best = record?.bestSteps ?: if (store.inAdventure) store.adventureBest[store.levelId] ?: steps
        else store.best(store.game.board.diskCount).takeIf { it > 0 } ?: steps
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
        Text("当前玩家 · $player", color = KidsColors.muted, fontSize = if (compact) 19.sp else 21.sp)
        Text(level, color = KidsColors.ink, fontSize = if (compact) 22.sp else 25.sp, fontWeight = FontWeight.Bold)
        record?.takeIf { it.mode == CompletionMode.Adventure }?.levelId?.let { id ->
            val mastery = record.mastery(Adventure.levels[id].targetSteps)
            Text("本局评价 ${masteryStars(mastery)} · ${masteryLabel(mastery)}",
                color = KidsColors.violet, fontSize = if (compact) 19.sp else 22.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ResultMetric("本局", "$steps 步", KidsColors.sky, Modifier.weight(1f), compact)
            ResultMetric(if (record?.improvedBest == true) "新纪录" else "个人最佳", "$best 步",
                if (record?.improvedBest == true) KidsColors.gold else KidsColors.mint, Modifier.weight(1f), compact)
        }
        Text("成绩已加入成长塔台 · ${if (record?.usedHint == true) "和小星星一起完成" else "独立完成"}",
            color = KidsColors.violet, fontSize = if (compact) 18.sp else 20.sp)
    }
}

@Composable
private fun ResultMetric(label: String, value: String, fill: Color, modifier: Modifier, compact: Boolean) {
    Column(modifier
        // design-style: design-surface complete-best
        .background(fill, RoundedCornerShape(20.dp)).padding(if (compact) 12.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = KidsColors.muted, fontSize = if (compact) 17.sp else 19.sp)
        Text(value, color = KidsColors.violet, fontSize = if (compact) 27.sp else 32.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun Collection(store: GameStore) {
    var disks by remember { mutableStateOf(store.game.board.diskCount.takeIf { it in 3..7 } ?: 3) }
    var withHints by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()
        // design-style: design-surface collection-button
        .background(Color.White, RoundedCornerShape(28.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("我的星星收藏册", color = KidsColors.violet, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("累计 ${store.stars} 颗星星 · ${store.stickers.size} 张贴纸", color = KidsColors.ink, fontSize = 24.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Action("成就贴纸", selected = store.collectionTab == 0, modifier = Modifier.weight(1f)) { store.selectCollectionTab(0) }
            Action("个人成绩", selected = store.collectionTab == 1, modifier = Modifier.weight(1f)) { store.selectCollectionTab(1) }
        }
        if (store.collectionTab == 0) {
            stickerTitles.forEach { (id, _) -> AchievementSticker(id, id in store.stickers) }
            return@Column
        }
        Text("我的成绩榜", color = KidsColors.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("和以前的自己比一比，慢慢进步。", color = KidsColors.muted, fontSize = 22.sp)
        Text("当前玩家 · ${store.currentPlayer.displayName}", color = KidsColors.violet, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("最近通关", color = KidsColors.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        val recent = store.completionRecords.filter { it.playerId == store.currentPlayer.id }.take(10)
        if (recent.isEmpty()) {
            Text("下一次完成后，会在这里记下关卡、本局步数和个人最佳。", color = KidsColors.muted, fontSize = 21.sp)
        }
        recent.forEach { result -> CompletionHistoryRow(result) }
        Text("自由搬家成绩", color = KidsColors.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (count in listOf(3, 4, 5)) Action("$count 个圆环", selected = disks == count, modifier = Modifier.weight(1f)) { disks = count }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (count in listOf(6, 7)) Action("$count 个圆环", selected = disks == count, modifier = Modifier.weight(1f)) { disks = count }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Action("自己完成", selected = !withHints, modifier = Modifier.weight(1f), fill = KidsColors.mint) { withHints = false }
            Action("用过线索", selected = withHints, modifier = Modifier.weight(1f), fill = KidsColors.sky) { withHints = true }
        }
        val ranking = rankedResults(store.results, disks, withHints)
        if (ranking.isEmpty()) {
            Text("这页还没有小脚印。完成一关，就会留下你的路线！", color = KidsColors.muted, fontSize = 23.sp)
        }
        ranking.forEachIndexed { index, result ->
            Row(Modifier.fillMaxWidth()
                // design-style: design-surface level-5
                .background(if (index == 0) KidsColors.gold else KidsColors.lilac, RoundedCornerShape(20.dp)).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Badge("${index + 1}", Color.White)
                Text("${result.steps} 步", color = KidsColors.violet, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(java.text.SimpleDateFormat("MM月dd日", java.util.Locale.CHINA).format(java.util.Date(result.completedAt)), color = KidsColors.muted, fontSize = 20.sp)
            }
        }
        Text("相同步数只留一条路线；各环数分别记录。", color = KidsColors.muted, fontSize = 20.sp)
        for (count in 3..7) Text("$count 环历史最好：" + (store.best(count).takeIf { it > 0 }?.let { "$it 步" } ?: "等待第一次完成"), color = KidsColors.muted, fontSize = 22.sp)
    }
}

@Composable
private fun CompletionHistoryRow(result: CompletionRecord) {
    Column(Modifier.fillMaxWidth()
        // design-style: design-surface record-one
        .background(KidsColors.lilac, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Text(result.levelLabel, color = KidsColors.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            Text(java.text.SimpleDateFormat("MM月dd日 HH:mm", java.util.Locale.CHINA).format(java.util.Date(result.completedAt)),
                color = KidsColors.muted, fontSize = 17.sp)
        }
        Text("本局 ${result.steps} 步 · 个人最佳 ${result.bestSteps} 步${if (result.improvedBest) " · 新纪录" else ""}",
            color = KidsColors.violet, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        val mastery = result.takeIf { it.mode == CompletionMode.Adventure }?.levelId?.let {
            result.mastery(Adventure.levels[it].targetSteps)
        }
        Text(if (mastery != null) "${masteryStars(mastery)} ${masteryLabel(mastery)} · ${if (result.usedHint) "和小星星一起完成" else "独立完成"}"
            else if (result.usedHint) "和小星星一起完成" else "独立完成", color = KidsColors.muted, fontSize = 18.sp)
    }
}

@Composable
private fun AchievementSticker(id: String, earned: Boolean) {
    val index = stickerTitles.keys.indexOf(id).coerceAtLeast(0)
    val fill = listOf(KidsColors.gold, KidsColors.sky, KidsColors.mint, KidsColors.lilac, KidsColors.peach)[index % 5]
    val requirement = when {
        id == "first" -> "完成任意一关"
        id.startsWith("complete") -> "把所有圆环送到家"
        id.startsWith("independent") -> "不用线索，完成这一关"
        else -> "找到最少步数的路线"
    }
    Row(Modifier.fillMaxWidth()
        // design-style: design-surface level-6
        .background(if (earned) fill else KidsColors.inactiveSurface, RoundedCornerShape(24.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Medal(id, earned, Modifier.size(76.dp, 88.dp).semantics { contentDescription = "${stickerTitles[id]}，${if (earned) "已收集" else "待发现"}" })
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stickerTitles[id] ?: "小星星贴纸", color = KidsColors.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(if (earned) "已收集！" else requirement, color = KidsColors.muted, fontSize = 20.sp)
        }
    }
}

@Composable
private fun Medal(id: String, earned: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val accent = if (earned) KidsColors.violet else KidsColors.inactiveAccent
        val ribbon = Path().apply {
            moveTo(w * .27f, h * .48f); lineTo(w * .18f, h * .92f)
            lineTo(w * .37f, h * .83f); lineTo(w * .5f, h * .96f)
            lineTo(w * .61f, h * .82f); lineTo(w * .82f, h * .92f)
            lineTo(w * .73f, h * .48f); close()
        }
        drawPath(ribbon, accent)
        drawCircle(if (earned) KidsColors.starFill else KidsColors.inactiveMedal, w * .46f, Offset(w * .5f, h * .40f))
        drawCircle(Color.White.copy(alpha = .65f), w * .37f, Offset(w * .5f, h * .40f), style = Stroke(w * .025f))
        if (id.startsWith("complete")) {
            val count = id.removePrefix("complete").toIntOrNull() ?: 3
            for (row in 0 until count) {
                val width = w * (.63f - row * .10f)
                drawOval(accent, Offset((w - width) / 2, h * (.51f - row * .09f)), Size(width, h * .065f))
            }
        } else if (id.startsWith("shortest")) {
            val a = Offset(w * .27f, h * .53f)
            val b = Offset(w * .46f, h * .42f)
            val c = Offset(w * .70f, h * .23f)
            drawLine(accent, a, b, w * .06f); drawLine(accent, b, c, w * .06f)
            for (point in listOf(a, b, c)) drawCircle(accent, w * .06f, point)
        } else {
            val star = Path()
            for (i in 0 until 10) {
                val angle = -Math.PI / 2 + i * Math.PI / 5
                val radius = w * if (i % 2 == 0) .26f else .13f
                val x = w / 2 + cos(angle).toFloat() * radius
                val y = h * .4f + sin(angle).toFloat() * radius
                if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
            }
            star.close(); drawPath(star, accent)
        }
    }
}

@Composable
private fun CelebrationSparkles(modifier: Modifier) {
    var progress by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val started = android.os.SystemClock.elapsedRealtime()
        while (progress < 1f) {
            progress = ((android.os.SystemClock.elapsedRealtime() - started) / 2400f).coerceAtMost(1f)
            delay(32)
        }
    }
    Canvas(modifier) {
        for (i in 0 until 16) {
            val angle = i * Math.PI * 2 / 16
            val radius = size.width * .43f * progress
            val center = Offset(size.width / 2 + cos(angle).toFloat() * radius,
                size.height / 2 + sin(angle).toFloat() * radius + progress * progress * size.height * .15f)
            drawCircle(listOf(KidsColors.gold, KidsColors.peach, KidsColors.mint, KidsColors.lilac)[i % 4].copy(alpha = 1f - progress),
                size.width * .012f, center)
        }
    }
}
