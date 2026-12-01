package com.spatialmath.hanoi

import com.spatialmath.hanoi.core.Adventure
import org.json.JSONArray
import org.json.JSONObject

data class LocalPlayer(
    val id: String = "local-player-v1",
    val displayName: String = "本机小玩家",
)

enum class CompletionMode(val storageValue: String) {
    Free("free"), Adventure("adventure");

    companion object {
        fun fromStorage(value: String) = entries.firstOrNull { it.storageValue == value }
    }
}

/** Immutable snapshot written once when a playable Hanoi round is completed. */
data class CompletionRecord(
    val id: String,
    val playerId: String,
    val playerName: String,
    val mode: CompletionMode,
    val levelId: Int?,
    val levelNumber: Int?,
    val levelName: String,
    val diskCount: Int,
    val steps: Int,
    val bestSteps: Int,
    val improvedBest: Boolean,
    val usedHint: Boolean,
    val completedAt: Long,
) {
    val levelLabel: String
        get() = levelNumber?.let { "第 $it 关 · $levelName" } ?: levelName

    /** Replayable mastery: finish, finish independently, then find an optimal route. */
    fun mastery(targetSteps: Int): Int = when {
        usedHint -> 1
        steps <= targetSteps -> 3
        else -> 2
    }
}

internal fun masteryStars(value: Int): String = buildString {
    repeat(3) { append(if (it < value.coerceIn(0, 3)) '★' else '☆') }
}

internal fun masteryLabel(value: Int): String = when (value.coerceIn(0, 3)) {
    3 -> "最优路线"
    2 -> "独立完成"
    1 -> "成功通关"
    else -> "等待挑战"
}

internal fun keepCompletionRecords(records: List<CompletionRecord>): List<CompletionRecord> = records
    .filter { record ->
        record.id.isNotBlank() && record.id.length <= 120 &&
            record.playerId.isNotBlank() && record.playerId.length <= 80 &&
            record.playerName.isNotBlank() && record.playerName.length <= 40 &&
            record.levelName.isNotBlank() && record.levelName.length <= 80 &&
            record.diskCount in 3..7 && record.steps in 1..10000 &&
            record.bestSteps in 1..record.steps && record.completedAt >= 0 &&
            when (record.mode) {
                CompletionMode.Free -> record.levelId == null && record.levelNumber == null
                CompletionMode.Adventure -> record.levelId in Adventure.levels.indices &&
                    record.levelNumber == record.levelId!! + 1
            }
    }
    .sortedByDescending { it.completedAt }
    .distinctBy { it.id }
    .take(100)

internal fun decodeCompletionRecords(raw: String?): List<CompletionRecord> =
    decodeCompletionRecordsChecked(raw) ?: emptyList()

internal fun decodeCompletionRecordsChecked(raw: String?): List<CompletionRecord>? = runCatching {
    val array = JSONArray(raw ?: "[]")
    require(array.length() <= 200)
    keepCompletionRecords(List(array.length()) { index ->
        val item = array.getJSONObject(index)
        val mode = CompletionMode.fromStorage(item.getString("mode")) ?: error("Unknown mode")
        CompletionRecord(
            id = item.getString("id"),
            playerId = item.getString("playerId"),
            playerName = item.getString("playerName"),
            mode = mode,
            levelId = item.optInt("levelId").takeIf { item.has("levelId") && !item.isNull("levelId") },
            levelNumber = item.optInt("levelNumber").takeIf { item.has("levelNumber") && !item.isNull("levelNumber") },
            levelName = item.getString("levelName"),
            diskCount = item.getInt("disks"),
            steps = item.getInt("steps"),
            bestSteps = item.getInt("bestSteps"),
            improvedBest = item.optBoolean("improvedBest", false),
            usedHint = item.optBoolean("usedHint", false),
            completedAt = item.getLong("completedAt"),
        )
    })
}.getOrNull()

internal fun encodeCompletionRecords(records: List<CompletionRecord>): String = JSONArray().apply {
    records.forEach { record ->
        put(JSONObject()
            .put("id", record.id)
            .put("playerId", record.playerId)
            .put("playerName", record.playerName)
            .put("mode", record.mode.storageValue)
            .put("levelId", record.levelId ?: JSONObject.NULL)
            .put("levelNumber", record.levelNumber ?: JSONObject.NULL)
            .put("levelName", record.levelName)
            .put("disks", record.diskCount)
            .put("steps", record.steps)
            .put("bestSteps", record.bestSteps)
            .put("improvedBest", record.improvedBest)
            .put("usedHint", record.usedHint)
            .put("completedAt", record.completedAt))
    }
}.toString()
