package com.spatialmath.hanoi.core

enum class GentlePrompt { Encouragement, HelpInvitation, RuleReminder, PlacementReminder }
enum class MoveFailure { Rule, Placement }

/** Uses active-play time and actual input, never shortest-path distance or step count. */
class StallGuidancePolicy {
    private var eligible = false
    private var lastActivity = 0L
    private var idleStage = 0
    private var lastSpoken: Long? = null
    private val failures = ArrayDeque<Pair<Long, MoveFailure>>()
    private var pendingFailure: MoveFailure? = null

    fun reset(now: Long) {
        eligible = false
        activity(now)
        failures.clear()
        // Keep the global cooldown when switching rounds or briefly hiding the board.
    }

    fun activity(now: Long) {
        lastActivity = now
        idleStage = 0
        pendingFailure = null
    }

    fun progress(now: Long) {
        activity(now)
        failures.clear()
    }

    fun failure(now: Long, kind: MoveFailure) {
        activity(now)
        pruneFailures(now)
        failures.addLast(now to kind)
        if (failures.count { it.second == kind } >= FAILURE_COUNT) pendingFailure = kind
    }

    /** Returns at most one prompt; an ineligible interval discards all pending reminders. */
    fun poll(now: Long, canSpeak: Boolean): GentlePrompt? {
        if (!canSpeak) {
            reset(now)
            return null
        }
        if (!eligible) {
            eligible = true
            activity(now)
            return null
        }
        pruneFailures(now)
        val silence = (now - lastActivity).coerceAtLeast(0)
        if (lastSpoken?.let { now - it < COOLDOWN_MS } == true) return null
        val failure = pendingFailure
        val prompt = when {
            failure != null && failures.count { it.second == failure } >= FAILURE_COUNT && silence >= FAILURE_SETTLE_MS ->
                if (failure == MoveFailure.Rule) GentlePrompt.RuleReminder else GentlePrompt.PlacementReminder
            idleStage == 0 && silence >= ENCOURAGE_MS -> GentlePrompt.Encouragement
            idleStage == 1 && silence >= INVITE_MS -> GentlePrompt.HelpInvitation
            else -> return null
        }
        lastSpoken = now
        if (prompt == GentlePrompt.RuleReminder || prompt == GentlePrompt.PlacementReminder) {
            failures.clear()
            pendingFailure = null
        } else idleStage++
        return prompt
    }

    private fun pruneFailures(now: Long) {
        while (failures.firstOrNull()?.let { now - it.first > FAILURE_WINDOW_MS } == true) failures.removeFirst()
    }

    companion object {
        const val ENCOURAGE_MS = 45_000L
        const val INVITE_MS = 75_000L
        const val COOLDOWN_MS = 60_000L
        const val FAILURE_WINDOW_MS = 20_000L
        const val FAILURE_SETTLE_MS = 1_500L
        const val FAILURE_COUNT = 3
    }
}
