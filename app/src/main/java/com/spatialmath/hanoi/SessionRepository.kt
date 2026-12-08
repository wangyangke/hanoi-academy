package com.spatialmath.hanoi

import android.content.Context
import android.util.Log
import com.spatialmath.hanoi.core.*
import com.spatialmath.hanoi.data.repository.HanoiRepository
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Immutable save input: the worker never reads live Compose state. */
internal data class SavedSession(
    val free: Game = Game(), val hinted: Boolean = false, val claimed: Boolean = false,
    val activity: AdventureSession? = null, val adventure: AdventureSession? = null,
    val stars: Int = 0, val freeBest: Map<Int, Int> = emptyMap(),
    val stickers: Set<String> = emptySet(), val results: List<PersonalResult> = emptyList(),
    val player: LocalPlayer = LocalPlayer(), val completionRecords: List<CompletionRecord> = emptyList(),
    val adventureBest: Map<Int, Int> = emptyMap(), val quizCompleted: Set<Int> = emptySet(),
    val sound: Boolean = true, val tutorialSeen: Boolean = false,
)

/** Versioning, legacy migration, backup recovery and ordered disk writes live behind load/save. */
internal class SessionRepository(context: Context, name: String) : HanoiRepository {
    private val prefs = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    private class SaveQueue {
        val lock = Any()
        var pending: SavedSession? = null
        var running = false
        @Volatile var failure: Throwable? = null
    }
    private val queue = queues.computeIfAbsent(context.applicationContext.packageName + ":" + name) { SaveQueue() }
    override fun load(): SavedSession {
        val legacy by lazy { decodePayload(JSONObject(prefs.all.filterValues { it != null })) { SavedSession() } }
        val backup by lazy { envelope(string(BACKUP))?.let { decodePayload(it) { legacy } } ?: legacy }
        val current = envelope(string(CURRENT))
        return current?.let { decodePayload(it) { backup } } ?: backup
    }
    private fun string(key: String): String? = runCatching { prefs.getString(key, null) }.getOrNull()
    override fun save(value: SavedSession) {
        synchronized(queue.lock) {
            queue.pending = value
            if (queue.running) return
            queue.running = true
        }
        writer.execute {
            while (true) {
                val next = synchronized(queue.lock) {
                    queue.pending?.also { queue.pending = null } ?: run { queue.running = false; null }
                } ?: break
                runCatching { write(next) }.onSuccess { queue.failure = null }.onFailure {
                    queue.failure = it
                    Log.e("SpatialMath", "Session persistence failed", it)
                }
            }
        }
    }
    private fun write(value: SavedSession) {
        val payload = encodePayload(value)
        val raw = payload.toString()
        val encoded = JSONObject().put("version", 1).put("payload", raw).put("sha256", checksum(raw)).toString()
        val previous = string(CURRENT)?.takeIf { envelope(it)?.let(::freeSession) != null }
        val editor = prefs.edit().putString(CURRENT, encoded)
        if (previous != null) editor.putString(BACKUP, previous)
        // Keep old keys readable by prior releases and device diagnostics.
        for (key in payload.keys()) when (val item = payload.get(key)) {
            JSONObject.NULL -> editor.remove(key)
            is Int -> editor.putInt(key, item)
            is Boolean -> editor.putBoolean(key, item)
            is JSONArray -> editor.putStringSet(key, (0 until item.length()).map { item.getString(it) }.toSet())
            else -> editor.putString(key, item.toString())
        }
        check(editor.commit()) { "SharedPreferences commit failed" }
    }
    override fun flushForTests() { awaitWrites(); queue.failure?.let { throw IllegalStateException("Save failed", it) } }
    companion object {
        internal const val CURRENT = "snapshot_v1"
        internal const val BACKUP = "snapshot_backup_v1"
        private val queues = java.util.concurrent.ConcurrentHashMap<String, SaveQueue>()
        private val writer = Executors.newSingleThreadExecutor { task -> Thread(task, "hanoi-save").apply { isDaemon = true } }
        internal fun awaitWrites() { writer.submit {}.get(10, TimeUnit.SECONDS) }
        private fun checksum(raw: String) = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        /** Merges legacy best3/best4 into the stored freeBest map; keeps the shorter route, drops out-of-range disks. */
        internal fun migrateFreeBest(best3: Int, best4: Int, stored: Map<Int, Int>): Map<Int, Int> {
            val merged = stored.filterKeys { it in 3..7 }.toMutableMap()
            if (best3 > 0) merged[3] = minOf(merged[3] ?: Int.MAX_VALUE, best3)
            if (best4 > 0) merged[4] = minOf(merged[4] ?: Int.MAX_VALUE, best4)
            return merged
        }
        private fun envelope(raw: String?): JSONObject? = runCatching {
            val data = JSONObject(raw ?: return null)
            require(data.getInt("version") == 1)
            val payload = data.getString("payload")
            require(data.getString("sha256") == checksum(payload))
            JSONObject(payload)
        }.getOrNull()
        private fun freeSession(data: JSONObject): Pair<Game, JSONObject>? = runCatching {
            val item = JSONObject(data.getString("session"))
            val moves = item.getJSONArray("moves")
            require(moves.length() <= 10000)
            val game = Game.restore(item.getInt("disks"), List(moves.length()) { i ->
                moves.getJSONArray(i).let { Move(it.getInt(0), it.getInt(1), it.getInt(2)) }
            }) ?: return null
            game to item
        }.getOrNull()
        private fun decodePayload(data: JSONObject, fallback: () -> SavedSession): SavedSession {
            val recovery by lazy(fallback)
            val decodedFree = freeSession(data)
            val free = decodedFree?.first
            val freeData = decodedFree?.second
            fun number(key: String, default: () -> Int) = runCatching { data.getInt(key).also { require(it >= 0) } }.getOrElse { default() }
            fun strings(key: String, default: () -> Set<String>): Set<String> = runCatching {
                val value = data.get(key)
                if (value is Collection<*>) value.map { it as String }.toSet()
                else (value as JSONArray).let { items -> (0 until items.length()).map { items.getString(it) }.toSet() }
            }.getOrElse { default() }
            fun session(key: String, default: () -> AdventureSession?): AdventureSession? {
                if (data.has(key) && data.isNull(key)) return null
                return AdventureSession.decode(data.optString(key, "")) ?: default()
            }
            val best = runCatching {
                val values = JSONObject(data.getString("adventureBest"))
                Adventure.levels.indices.mapNotNull { id -> values.optInt(id.toString()).takeIf { it in 1..10000 }?.let { id to it } }.toMap()
            }.getOrElse { recovery.adventureBest }
            val storedFreeBest = runCatching {
                val values = JSONObject(data.getString("freeBest"))
                (3..7).mapNotNull { disks -> values.optInt(disks.toString()).takeIf { it in 1..10000 }?.let { disks to it } }.toMap()
            }.getOrElse { emptyMap() }
            val freeBest = migrateFreeBest(
                number("best3") { recovery.freeBest[3] ?: 0 },
                number("best4") { recovery.freeBest[4] ?: 0 },
                storedFreeBest,
            )
            val player = runCatching {
                val value = JSONObject(data.getString("player"))
                LocalPlayer(value.getString("id"), value.getString("displayName")).also {
                    require(it.id.isNotBlank() && it.id.length <= 80)
                    require(it.displayName.isNotBlank() && it.displayName.length <= 40)
                }
            }.getOrElse { recovery.player }
            return SavedSession(free ?: recovery.free,
                if (free != null) freeData!!.optBoolean("usedHint") else recovery.hinted,
                if (free != null) freeData!!.optBoolean("rewardClaimed", free.board.won) else recovery.claimed,
                session("activity") { recovery.activity }, session("adventureSession", { recovery.adventure })?.takeIf { !it.quiz },
                number("stars") { recovery.stars }, freeBest,
                strings("stickers") { recovery.stickers },
                if (data.has("results")) runCatching { decodeResultsChecked(data.getString("results")) }.getOrNull() ?: recovery.results else recovery.results,
                player,
                if (data.has("completionRecords")) runCatching { decodeCompletionRecordsChecked(data.getString("completionRecords")) }.getOrNull()
                    ?: recovery.completionRecords else recovery.completionRecords,
                best, strings("quizCompleted", { recovery.quizCompleted.map { it.toString() }.toSet() }).mapNotNull { it.toIntOrNull() }.filter { it in NextStep.questions.indices }.toSet(),
                runCatching { data.getBoolean("sound") }.getOrElse { recovery.sound },
                runCatching { data.getBoolean("tutorialSeen") }.getOrElse { recovery.tutorialSeen })
        }
        private fun encodePayload(value: SavedSession): JSONObject = JSONObject()
            .put("session", JSONObject().put("usedHint", value.hinted).put("rewardClaimed", value.claimed)
                .put("disks", value.free.board.diskCount).put("moves", JSONArray().apply {
                    value.free.history.forEach { put(JSONArray(listOf(it.disk, it.from, it.to))) }
                }).toString())
            .put("activity", value.activity?.encode() ?: JSONObject.NULL)
            .put("adventureSession", value.adventure?.encode() ?: JSONObject.NULL)
            .put("stars", value.stars).put("freeBest", JSONObject().apply {
                value.freeBest.forEach { (disks, steps) -> put(disks.toString(), steps) }
            }.toString())
            .put("stickers", JSONArray(value.stickers.toList())).put("results", encodeResults(value.results))
            .put("player", JSONObject().put("id", value.player.id).put("displayName", value.player.displayName).toString())
            .put("completionRecords", encodeCompletionRecords(value.completionRecords))
            .put("adventureBest", JSONObject().apply { value.adventureBest.forEach { (id, steps) -> put(id.toString(), steps) } }.toString())
            .put("quizCompleted", JSONArray(value.quizCompleted.map { it.toString() }))
            .put("sound", value.sound).put("tutorialSeen", value.tutorialSeen)
    }
}
