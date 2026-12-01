package com.spatialmath.hanoi

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.spatialmath.hanoi.core.Game

internal data class SessionState(val free: Game, val active: AdventureSession?, val parked: AdventureSession?,
    val hinted: Boolean, val claimed: Boolean)

/** Free and adventure sessions share one observable snapshot, including reward eligibility. */
internal class GameSessions(saved: SavedSession) {
    var state by mutableStateOf(SessionState(saved.free, saved.activity, saved.activity?.takeIf { !it.quiz } ?: saved.adventure, saved.hinted, saved.claimed))
        private set
    fun update(change: (SessionState) -> SessionState) { state = change(state) }
}
