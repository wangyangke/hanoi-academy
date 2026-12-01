package com.spatialmath.hanoi

import com.spatialmath.hanoi.core.*
import org.json.JSONArray
import org.json.JSONObject

internal data class AdventureSession(val quiz: Boolean, val id: Int, val game: Game,
    val hinted: Boolean = false, val claimed: Boolean = false, val solved: Boolean = false) {
    val start get() = if (quiz) NextStep.questions[id].board else Adventure.levels[id].start
    fun encode(): String = JSONObject().put("quiz", quiz).put("id", id).put("hinted", hinted)
        .put("claimed", claimed).put("solved", solved).put("moves", JSONArray().apply {
            game.history.forEach { put(JSONArray(listOf(it.disk, it.from, it.to))) }
        }).toString()
    companion object {
        fun decode(raw: String?): AdventureSession? = runCatching {
            val data = JSONObject(raw ?: return null)
            val quiz = data.getBoolean("quiz")
            val id = data.getInt("id")
            val start = if (quiz) NextStep.questions[id].board else Adventure.levels[id].start
            val moves = data.getJSONArray("moves")
            require(moves.length() <= 10000)
            val history = List(moves.length()) { i -> moves.getJSONArray(i).let { Move(it.getInt(0), it.getInt(1), it.getInt(2)) } }
            val game = Game.restore(start, history) ?: return null
            if (quiz) require(history.size <= 1 && (history.isEmpty() || NextStep.questions[id].correct(history.single())))
            AdventureSession(quiz, id, game, data.optBoolean("hinted"), data.optBoolean("claimed"), quiz && history.size == 1)
        }.getOrNull()
    }
}
