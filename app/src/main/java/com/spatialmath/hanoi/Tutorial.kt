package com.spatialmath.hanoi

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.spatialmath.hanoi.core.Board
import com.spatialmath.hanoi.core.BoardLayout
import kotlinx.coroutines.delay
import kotlin.math.sin

internal data class Lesson(val text: String, val durationMs: Int)
internal val lessons = listOf(
    Lesson("把两个圆环送到绿色终点站", 5545),
    Lesson("一次拿一个，先拿最上面的圆环", 5263),
    Lesson("每个站都一样：下面大，上面小", 7214),
    Lesson("给大圆环让出路，送它到终点", 5541),
    Lesson("小圆环站到大圆环上，都到家啦", 6030),
    Lesson("现在轮到你啦！", 7123),
)

/** Demonstration boards never become the saved game. */
internal fun tutorialBoard(step: Int, fraction: Float): Board = when {
    step == 0 || (step == 1 && fraction < .9f) -> Board(listOf(0, 0))
    step <= 2 || (step == 3 && fraction < .9f) -> Board(listOf(1, 0))
    step == 3 || (step == 4 && fraction < .9f) -> Board(listOf(1, 2))
    else -> Board(listOf(2, 2))
}
internal fun tutorialDrag(step: Int, fraction: Float): Drag? {
    if (step !in 1..4 || fraction >= .9f) return null
    val disk = if (step == 1 || step == 4) 1 else 2
    val from = if (step == 4) 1 else 0
    val to = when (step) { 1, 2 -> 1; else -> 2 }
    val t = ((fraction - .12f) / .72f).coerceIn(0f, 1f)
    // The invalid attempt returns to its source; the valid moves settle on their destination.
    val travel = if (step == 2) sin(t * Math.PI).toFloat() else t
    val board = tutorialBoard(step, 0f)
    val startY = BoardLayout.y(board, disk)
    val endY = if (step == 4) .06f else .025f
    val height = if (step == 2) .12f * travel else .14f * sin(t * Math.PI).toFloat()
    return Drag(-1, disk, BoardLayout.x(from) + (BoardLayout.x(to) - BoardLayout.x(from)) * travel,
        startY + (endY - startY) * travel + height, 0f)
}

/** The audio clock drives animation. Silent playback uses the same clip duration. */
@Composable
internal fun TutorialPlayback(store: GameStore) {
    val context = LocalContext.current
    val step = store.tutorialStep ?: return
    if (store.tutorialFinished) return
    val clip = remember(step, store.tutorialRunId) { OfflineAudioClip(context, "tutorial/step$step.wav") }
    var prepared by remember(clip) { mutableStateOf<Boolean?>(null) }
    DisposableEffect(clip) { onDispose { clip.close() } }
    LaunchedEffect(clip) { prepared = clip.prepare() }
    LaunchedEffect(step, store.tutorialRunId, store.tutorialPlaying, store.soundEnabled, store.boardActive, prepared) {
        if (prepared == null) return@LaunchedEffect
        val hasAudio = prepared == true
        val duration = if (hasAudio) clip.durationMs else lessons[step].durationMs
        if (!store.tutorialPlaying || !store.boardActive) { clip.pause(); return@LaunchedEffect }
        if (hasAudio) clip.play(store.tutorialElapsedMs, store.soundEnabled)
        var elapsed = store.tutorialElapsedMs
        var tick = android.os.SystemClock.elapsedRealtime()
        try {
            while (store.boardActive && store.tutorialPlaying && store.tutorialStep == step) {
                delay(32)
                if (!store.boardActive || !store.tutorialPlaying) break
                val now = android.os.SystemClock.elapsedRealtime()
                val audio = if (hasAudio) clip.position() else null
                elapsed = audio?.elapsedMs ?: (elapsed + (now - tick).toInt())
                tick = now
                store.updateTutorial(elapsed, duration)
                if (elapsed >= duration || (audio != null && !audio.playing)) {
                    store.nextTutorialStep()
                    break
                }
            }
        } finally {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { clip.pause() }
        }
    }
}
