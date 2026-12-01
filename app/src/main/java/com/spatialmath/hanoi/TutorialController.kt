package com.spatialmath.hanoi

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal data class TutorialState(val step: Int? = null, val run: Int = 0, val elapsed: Int = 0,
    val fraction: Float = 0f, val playing: Boolean = false, val finished: Boolean = false)

/** One observable value keeps teaching time, pose and controls consistent across windows. */
internal class TutorialController(autoStart: Boolean) {
    var state by mutableStateOf(if (autoStart) TutorialState(step = 0, playing = true) else TutorialState())
        private set
    fun start() { state = TutorialState(step = 0, run = state.run + 1, playing = true) }
    fun update(elapsed: Int, duration: Int) {
        if (state.step == null || !state.playing || state.finished) return
        state = state.copy(elapsed = elapsed.coerceAtLeast(0), fraction = (elapsed.toFloat() / duration.coerceAtLeast(1)).coerceIn(0f, 1f))
    }
    fun next() {
        val step = state.step ?: return
        state = if (step == lessons.lastIndex) state.copy(finished = true, playing = false, fraction = 1f)
            else state.copy(step = step + 1, elapsed = 0, fraction = 0f)
    }
    fun pause() { state = state.copy(playing = false) }
    fun toggle() { if (state.step != null && !state.finished) state = state.copy(playing = !state.playing) }
    fun exit() { state = state.copy(step = null, playing = false, finished = false) }
}
