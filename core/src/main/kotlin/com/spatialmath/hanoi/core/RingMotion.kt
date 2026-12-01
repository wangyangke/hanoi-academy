package com.spatialmath.hanoi.core

data class RingPose(val x: Float, val y: Float, val z: Float)

/** Render-only movement: it never commits a move or changes the saved round. */
class RingMotion {
    private data class State(val pose: RingPose, val held: Boolean, val flight: Flight? = null)
    private data class Flight(val from: RingPose, val to: RingPose, val started: Long)
    private val states = mutableMapOf<Int, State>()
    private var previousBoard: Board? = null
    private var previousHistory: List<Move>? = null
    val moving get() = states.values.any { it.flight != null }
    val movingOrHeld get() = states.values.any { it.held || it.flight != null }

    fun observeBoard(board: Board, history: List<Move>) {
        val previous = previousHistory
        val appendedMove = previous != null && history.size == previous.size + 1 && history.dropLast(1) == previous
        if (previousBoard != null && (previousBoard != board || previous != history) && !appendedMove) states.clear()
        previousBoard = board
        previousHistory = history
    }

    fun sample(disk: Int, target: RingPose, held: Boolean, animate: Boolean, nowMs: Long): RingPose {
        val previous = states[disk]
        if (held || !animate || previous == null) {
            states[disk] = State(target, held && animate)
            return target
        }
        val flight = when {
            previous.held -> Flight(previous.pose, target, nowMs)
            previous.flight?.to == target -> previous.flight
            else -> null // A new round, undo, or another move supersedes an older landing.
        }
        val fraction = flight?.let { ((nowMs - it.started).toFloat() / DURATION_MS).coerceIn(0f, 1f) } ?: 1f
        val pose = if (flight == null || fraction >= 1f) target else {
            // Center above the rod first; descend only after horizontal alignment.
            val align = smooth((fraction / .4f).coerceIn(0f, 1f))
            val descend = smooth(((fraction - .4f) / .6f).coerceIn(0f, 1f))
            RingPose(lerp(flight.from.x, target.x, align), lerp(flight.from.y, target.y, descend),
                lerp(flight.from.z, target.z, align))
        }
        states[disk] = State(pose, false, flight.takeIf { fraction < 1f })
        return pose
    }

    fun forget(disk: Int) { states.remove(disk) }
    fun clear() { states.clear(); previousBoard = null; previousHistory = null }
    private fun smooth(value: Float) = value * value * (3f - 2f * value)
    private fun lerp(from: Float, to: Float, value: Float) = from + (to - from) * value
    companion object { const val DURATION_MS = 300L }
}
