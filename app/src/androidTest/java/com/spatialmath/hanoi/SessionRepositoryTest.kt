package com.spatialmath.hanoi

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
class SessionRepositoryTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private fun isolated(test: (SessionRepository) -> Unit) {
        SessionRepository.awaitWrites()
        val prefs = context.getSharedPreferences("test-repository", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try { test(SessionRepository(context, "test-repository")) }
        finally { SessionRepository.awaitWrites(); prefs.edit().clear().commit() }
    }
    @Test fun migratesOldKeysAndRecoversLastValidBackup() = isolated { repository ->
        val prefs = context.getSharedPreferences("test-repository", Context.MODE_PRIVATE)
        val free = Game.restore(3, Solver.path(Board.initial()))!!
        val legacy = JSONObject().put("disks", 3).put("usedHint", true).put("rewardClaimed", true)
            .put("moves", JSONArray().apply { free.history.forEach { put(JSONArray(listOf(it.disk, it.from, it.to))) } }).toString()
        prefs.edit().putString("session", legacy).putInt("stars", 7).putInt("best3", 7)
            .putBoolean("sound", false).putStringSet("stickers", setOf("complete3")).commit()
        val migrated = repository.load()
        assertEquals(free, migrated.free); assertTrue(migrated.hinted); assertTrue(migrated.claimed)
        assertEquals(7, migrated.stars); assertFalse(migrated.sound)
        assertEquals(setOf("complete3"), migrated.stickers)
        assertEquals(7, migrated.freeBest[3])
        repository.save(migrated.copy(stars = 8)); repository.flushForTests()
        assertTrue(prefs.contains(SessionRepository.CURRENT))
        assertEquals(8, repository.load().stars)
        repository.save(migrated.copy(stars = 9)); repository.flushForTests()
        prefs.edit().putString(SessionRepository.CURRENT, "corrupt").commit()
        val recovered = SessionRepository(context, "test-repository").load()
        assertEquals(8, recovered.stars); assertEquals(free, recovered.free)
        assertTrue(recovered.hinted); assertFalse(recovered.sound)
    }
    @Test fun malformedSessionRecoversBoardWithoutDiscardingValidGrowth() = isolated { repository ->
        val prefs = context.getSharedPreferences("test-repository", Context.MODE_PRIVATE)
        val first = SavedSession(free = Game().move(1, 1)!!, stars = 12, tutorialSeen = true)
        repository.save(first); repository.flushForTests()
        repository.save(first.copy(stars = 13)); repository.flushForTests()
        val envelope = JSONObject(prefs.getString(SessionRepository.CURRENT, null)!!)
        val payload = JSONObject(envelope.getString("payload")).put("session", "broken").toString()
        val checksum = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray()).joinToString("") { "%02x".format(it) }
        prefs.edit().putString(SessionRepository.CURRENT, envelope.put("payload", payload).put("sha256", checksum).toString()).commit()
        val recovered = repository.load()
        assertEquals(first.free, recovered.free)
        assertEquals(13, recovered.stars)
        assertTrue(recovered.tutorialSeen)
    }
    @Test fun burstWritesAcrossOwnersKeepTheLatestWholeSnapshot() = isolated { repository ->
        val peer = SessionRepository(context, "test-repository")
        repeat(300) { i ->
            (if (i % 2 == 0) repository else peer).save(SavedSession(stars = i, freeBest = mapOf(3 to i),
                activity = AdventureSession(false, 0, Game(Adventure.levels[0].start)), tutorialSeen = true))
        }
        peer.flushForTests()
        val saved = repository.load()
        assertEquals(299, saved.stars); assertEquals(299, saved.freeBest[3])
        assertEquals(Adventure.levels[0].start, saved.activity!!.game.board)
        assertTrue(saved.tutorialSeen)
        assertEquals(299, context.getSharedPreferences("test-repository", Context.MODE_PRIVATE).getInt("stars", 0))
    }
    @Test fun localPlayerAndCompletionHistoryRoundTripWhileOldSavesUseSafeDefaults() = isolated { repository ->
        val player = LocalPlayer("local-child-7", "小塔主")
        val completion = CompletionRecord(
            id = "round-7", playerId = player.id, playerName = player.displayName,
            mode = CompletionMode.Adventure, levelId = 0, levelNumber = 1,
            levelName = Adventure.levels[0].title, diskCount = Adventure.levels[0].start.diskCount,
            steps = Adventure.levels[0].targetSteps, bestSteps = Adventure.levels[0].targetSteps,
            improvedBest = true, usedHint = false, completedAt = 123456L,
        )
        repository.save(SavedSession(player = player, completionRecords = listOf(completion)))
        repository.flushForTests()
        val restored = repository.load()
        assertEquals(player, restored.player)
        assertEquals(listOf(completion), restored.completionRecords)

        val prefs = context.getSharedPreferences("test-repository", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("session", JSONObject().put("disks", 3)
            .put("moves", JSONArray()).toString()).putInt("best3", 7).commit()
        val legacy = SessionRepository(context, "test-repository").load()
        assertEquals(LocalPlayer(), legacy.player)
        assertTrue(legacy.completionRecords.isEmpty())
        assertEquals(7, legacy.freeBest[3])
    }
}
