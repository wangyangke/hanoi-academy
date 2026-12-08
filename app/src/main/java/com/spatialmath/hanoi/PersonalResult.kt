package com.spatialmath.hanoi

import org.json.JSONArray
import org.json.JSONObject

/** Local, completed rounds only; separate hint-assisted and independent routes. */
data class PersonalResult(val disks: Int, val steps: Int, val usedHint: Boolean, val completedAt: Long)

internal fun rankedResults(results: List<PersonalResult>, disks: Int, usedHint: Boolean): List<PersonalResult> =
    results.filter { it.disks == disks && it.usedHint == usedHint }
        .sortedWith(compareBy<PersonalResult> { it.steps }.thenByDescending { it.completedAt }).take(5)

internal fun keepResults(results: List<PersonalResult>): List<PersonalResult> = results
    .filter { it.disks in 3..7 && it.steps >= (1 shl it.disks) - 1 && it.steps <= 10000 && it.completedAt >= 0 }
    .sortedByDescending { it.completedAt }
    .distinctBy { Triple(it.disks, it.steps, it.usedHint) }
    .groupBy { it.disks to it.usedHint }
    .values.flatMap { group -> rankedResults(group, group.first().disks, group.first().usedHint) }

internal fun decodeResults(raw: String?): List<PersonalResult> = decodeResultsChecked(raw) ?: emptyList()

internal fun decodeResultsChecked(raw: String?): List<PersonalResult>? = runCatching {
    val array = JSONArray(raw ?: "[]")
    require(array.length() <= 100)
    keepResults(List(array.length()) { index ->
        val item = array.getJSONObject(index)
        PersonalResult(item.getInt("disks"), item.getInt("steps"), item.getBoolean("hint"), item.getLong("at"))
    })
}.getOrNull()

internal fun encodeResults(results: List<PersonalResult>): String = JSONArray().apply {
    results.forEach { put(JSONObject().put("disks", it.disks).put("steps", it.steps).put("hint", it.usedHint).put("at", it.completedAt)) }
}.toString()
