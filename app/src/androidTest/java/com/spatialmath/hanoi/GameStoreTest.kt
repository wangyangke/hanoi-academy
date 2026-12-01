package com.spatialmath.hanoi

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.spatialmath.hanoi.core.Adventure
import com.spatialmath.hanoi.core.NextStep
import com.spatialmath.hanoi.core.Board
import com.spatialmath.hanoi.core.BoardLayout
import com.spatialmath.hanoi.core.Solver
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameStoreTest {
    @Test fun glowingLandingTargetMatchesActualDropAndClearsAfterRelease() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(2)
        val original = store.game
        val token = store.beginDrag(2)!!
        assertEquals(DropTarget(0, DropFeedback.ReturnToSource), store.dropTarget)
        store.shift(token, BoardLayout.spacing * 2f, 0f, 0f)
        assertEquals(DropTarget(2, DropFeedback.Blocked), store.dropTarget)
        store.drop(token)
        assertEquals(original, store.game)
        assertNull(store.dropTarget)
        val legal = store.beginDrag(2)!!
        store.shift(legal, BoardLayout.spacing, 0f, 0f)
        assertEquals(DropTarget(1, DropFeedback.CanPlace), store.dropTarget)
        store.drop(legal)
        assertEquals(1, store.game.board.positions[1])
        assertEquals(original.steps + 1, store.game.steps)
        assertNull(store.dropTarget)
        val gap = store.beginDrag(2)!!
        store.shift(gap, BoardLayout.spacing / 2f, 0f, 0f)
        assertNull(store.dropTarget)
        val beforeGap = store.game
        store.drop(gap)
        assertEquals(beforeGap, store.game)
        val depth = store.beginDrag(2)!!
        store.shift(depth, 0f, 0f, .18f * BoardLayout.visualScale + .01f)
        assertNull(store.dropTarget)
        store.reset()
        assertNull(store.dropTarget)
    }
    @Test fun selectingTopDiskIsReadOnlyAndHonorsInteractionLocks() = checkSession { store ->
        store.selectDisk(1)
        assertNull(store.selectedDisk)
        store.boardReady = true
        val original = store.game
        store.selectDisk(2)
        assertNull(store.selectedDisk)
        store.selectDisk(0); store.selectDisk(5)
        assertNull(store.selectedDisk)
        store.selectDisk(1)
        assertEquals(1, store.selectedDisk)
        assertEquals(original, store.game)
        store.selectDisk(1)
        assertNull(store.selectedDisk)
        store.selectDisk(1); store.chooseColumn(1)
        assertEquals(1, store.game.steps)
        val moving = store.beginDrag(2)!!
        store.selectDisk(1)
        assertNull(store.selectedDisk)
        store.cancel(moving)
        store.startTutorial(); store.selectDisk(1)
        assertNull(store.selectedDisk)
        store.exitTutorial(); store.startQuiz(); store.selectDisk(1)
        assertNull(store.selectedDisk)
    }
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private fun restore(store: GameStore): GameStore {
        store.flushPersistenceForTests()
        return GameStore(context, "test-session")
    }
    private fun checkSession(check: (GameStore) -> Unit) {
        instrumentation.runOnMainSync {
            SessionRepository.awaitWrites()
            context.getSharedPreferences("test-session", Context.MODE_PRIVATE).edit().clear().commit()
            try { check(GameStore(context, "test-session").apply { exitTutorial() }) }
            finally { SessionRepository.awaitWrites(); context.getSharedPreferences("test-session", Context.MODE_PRIVATE).edit().clear().commit() }
        }
    }
    @Test fun adventuresPersistUnlockWithoutOverwritingFreeSessionOrRanking() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(1)
        store.showHint()
        val free = store.game
        val stale = store.beginDrag(2)!!
        store.startAdventure(5)
        assertFalse(store.inAdventure)
        store.startAdventure(0)
        store.shift(stale, .48f, .1f, 0f); store.drop(stale)
        assertEquals(0, store.game.steps)
        for (level in Adventure.levels) {
            store.startAdventure(level.id)
            assertEquals(level.start, store.game.board)
            val route = Solver.path(store.game.board)
            route.forEach { move -> store.chooseColumn(move.from); store.chooseColumn(move.to) }
            assertTrue(store.completed)
            assertEquals(level.targetSteps, store.adventureBest[level.id])
            assertEquals(level.id + 1, store.stars)
            assertTrue(store.results.isEmpty())
            assertEquals(0, store.bestThree); assertEquals(0, store.bestFour)
            val restored = restore(store).apply { exitTutorial() }
            assertTrue(restored.inAdventure)
            assertEquals(store.game, restored.game)
            assertEquals(store.adventureBest, restored.adventureBest)
            restored.resumeFree()
            assertEquals(free, restored.game)
            store.undo()
            val last = route.last(); store.chooseColumn(last.from); store.chooseColumn(last.to)
            assertEquals(level.id + 1, store.stars)
        }
        store.startAdventure(0)
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(Adventure.levels.size, store.stars)
        store.resumeFree()
        assertEquals(free, store.game)
        assertEquals(free, restore(store).game)
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertTrue(store.results.single().usedHint)
        assertFalse("independent3" in store.stickers)
    }
    @Test fun unfinishedAdventureResumesAcrossQuizAndFreeModeButResetRestarts() = checkSession { store ->
        store.startAdventure(0)
        store.chooseColumn(1); store.chooseColumn(0)
        val progress = store.game
        store.startQuiz()
        store.resumeFree()
        val restored = restore(store).apply { exitTutorial() }
        assertTrue(restored.hasAdventureInProgress(0))
        restored.startAdventure(0)
        assertEquals(progress, restored.game)
        restored.startReplay()
        assertEquals(Adventure.levels[0].start, restored.displayBoard)
        restored.stopReplay(); restored.reset()
        assertEquals(Adventure.levels[0].start, restored.game.board)
        assertEquals(0, restored.game.steps)
    }
    @Test fun resetPublishesOneCompleteStateForBothWindows() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(1)
        store.chooseColumn(0)
        store.showHint(); store.showHint()
        data class ViewState(val steps: Int, val selected: Int?, val hintLevel: Int, val replay: Int?)
        fun view() = ViewState(store.game.steps, store.selectedDisk, store.hintLevel, store.replayIndex)
        var previous = view()
        val publications = mutableListOf<ViewState>()
        val observer = androidx.compose.runtime.snapshots.Snapshot.registerApplyObserver { _, _ ->
            val current = view()
            if (current != previous) { publications += current; previous = current }
        }
        try {
            store.reset()
            assertEquals(listOf(ViewState(0, null, 0, null)), publications)
        } finally { observer.dispose() }
    }
    @Test fun restartingEveryAdventureRestoresItsPresetAndKeepsEarnedProgress() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(1)
        val free = store.game
        for (level in Adventure.levels) {
            store.startAdventure(level.id)
            Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
            val stars = store.stars
            val best = store.adventureBest
            store.reset()
            val step = Solver.path(store.game.board).first()
            store.chooseColumn(step.from); store.chooseColumn(step.to)
            store.showHint(); store.startReplay()
            store.reset()
            assertEquals(level.start, store.game.board)
            assertEquals(0, store.game.steps)
            assertNull(store.drag); assertNull(store.selectedDisk)
            assertNull(store.hint); assertNull(store.replayIndex)
            assertEquals(0, store.hintLevel)
            assertEquals(stars, store.stars)
            assertEquals(best, store.adventureBest)
            assertEquals(0, store.earnedStars)
            assertTrue(store.message.contains("重新出发"))
            assertEquals(store.game, restore(store).game)
        }
        store.resumeFree(); assertEquals(free, store.game)
        store.reset()
        assertEquals(Board.initial(3), store.game.board)
        assertEquals(0, store.game.steps)
        assertEquals(Adventure.levels.size, store.stars)
    }
    @Test fun quizWrongAnswersNeverMoveAndCorrectAnswersRewardOnlyOnce() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(2)
        val free = store.game
        for (question in NextStep.questions) {
            store.startQuiz(question.id)
            val before = store.game
            assertNull(store.beginDrag(1))
            store.chooseColumn(0); store.showHint(); store.startReplay()
            assertEquals(before, store.game)
            question.options.filterNot(question::correct).forEach {
                store.answerQuiz(it)
                assertEquals(before, store.game)
                assertFalse(store.completed)
                assertEquals(question.id, store.stars)
            }
            val answer = question.options.single(question::correct)
            store.answerQuiz(answer)
            assertTrue(store.completed)
            assertEquals(1, store.game.steps)
            assertEquals(question.id + 1, store.stars)
            store.answerQuiz(answer); store.undo()
            assertEquals(1, store.game.steps)
            assertEquals(question.id + 1, store.stars)
            val restored = restore(store).apply { exitTutorial() }
            assertTrue(restored.inQuiz); assertTrue(restored.completed)
            assertEquals(store.game, restored.game)
            store.startQuiz(question.id); store.answerQuiz(answer)
            assertEquals(question.id + 1, store.stars)
        }
        assertTrue(store.results.isEmpty()); assertTrue(store.stickers.isEmpty())
        store.resumeFree(); assertEquals(free, store.game)
    }
    @Test fun adventureSessionRejectsMalformedRoutesAndFeedbackAudioLoads() = checkSession { _ ->
        assertNull(AdventureSession.decode("{}"))
        assertNull(AdventureSession.decode("{\"quiz\":false,\"id\":99,\"moves\":[]}"))
        assertNull(AdventureSession.decode("{\"quiz\":true,\"id\":0,\"moves\":[[1,1,0]]}"))
        for (asset in listOf("correct.wav", "try-again.wav", "detour.wav", "rule-correct.wav", "rule-again.wav")) {
            val player = android.media.MediaPlayer()
            try {
                context.assets.openFd("feedback/$asset").use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                player.prepare()
                assertTrue(player.duration > 0)
            } finally { player.release() }
        }
    }
    @Test fun draggedRingCannotCrossStacksOrLeaveBoardVolume() = checkSession { store ->
        val token = store.beginDrag(1)!!
        store.shift(token, BoardLayout.spacing, -10f, 0f)
        assertTrue("dragged ring must stay above remaining stack", store.drag!!.y >= .10f)
        store.shift(token, 10f, 10f, 10f)
        val pose = store.drag!!
        assertTrue("entire ring stays inside horizontal volume", kotlin.math.abs(pose.x) + BoardLayout.radius(1) <= BoardLayout.dragHalfWidth)
        assertTrue("entire ring stays inside depth volume", kotlin.math.abs(pose.z) + BoardLayout.radius(1) <= BoardLayout.dragHalfDepth)
        assertTrue("ring stays below ceiling", pose.y <= BoardLayout.dragCeiling)
        store.drop(token)
        assertEquals("edge release returns ring without counting a move", 0, store.game.steps)
        assertEquals(Board.initial(3), store.game.board)
        val next = store.beginDrag(1)!!
        store.shift(next, BoardLayout.spacing, -10f, 0f)
        store.drop(next)
        assertEquals(1, store.game.steps)
        assertEquals(1, store.game.board.positions[0])
    }
    @Test fun staleDragCannotChangeResetOrUndoneGame() = checkSession { store ->
        val token = store.beginDrag(1)!!
        store.reset(4)
        store.shift(token, BoardLayout.spacing, .1f, 0f)
        store.drop(token)
        assertEquals(Board.initial(4), store.game.board)
        assertEquals(0, store.game.steps)
        val next = store.beginDrag(1)!!
        store.shift(next, BoardLayout.spacing, .1f, 0f)
        store.drop(next)
        assertEquals(1, store.game.steps)
        val active = store.beginDrag(2)!!
        store.undo()
        store.shift(active, BoardLayout.spacing * 2f, .1f, 0f)
        store.drop(active)
        assertEquals(Board.initial(4), store.game.board)
        assertEquals(0, store.game.steps)
    }
    @Test fun invalidDropDoesNotCountAndSessionRestores() = checkSession { store ->
        assertNull(store.beginDrag(3))
        val invalid = store.beginDrag(1)!!
        store.shift(invalid, .12f, .1f, 0f)
        store.drop(invalid)
        assertEquals(0, store.game.steps)
        store.chooseColumn(0); store.chooseColumn(2)
        store.chooseColumn(0); store.chooseColumn(2)
        assertEquals(1, store.game.steps)
        assertEquals(store.game, restore(store).game)
        store.undo()
        assertEquals(0, restore(store).game.steps)
    }
    @Test fun twoStageHintIsLegalAfterDetourAndDoesNotMakeMove() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(1)
        store.showHint()
        assertEquals(1, store.hintLevel)
        assertNull(store.hint)
        store.showHint()
        assertEquals(2, store.hintLevel)
        assertTrue(store.game.board.canMove(store.hint!!.disk, store.hint!!.to))
        assertEquals(1, store.game.steps)
        store.undo()
        assertNull(store.hint)
        assertEquals(0, store.hintLevel)
    }
    @Test fun replayIsReadOnlyAndSoundPreferencePersists() = checkSession { store ->
        Solver.path(store.game.board).forEach { move -> store.chooseColumn(move.from); store.chooseColumn(move.to) }
        assertTrue(store.game.board.won)
        val completed = store.game
        store.startReplay()
        assertEquals(Board.initial(), store.displayBoard)
        store.chooseColumn(0); store.chooseColumn(2)
        assertNull(store.beginDrag(1))
        assertEquals(completed, store.game)
        repeat(7) { store.stepReplay(1) }
        assertTrue(store.displayBoard.won)
        store.playReplay()
        assertEquals(0, store.replayIndex)
        assertTrue(store.replayPlaying)
        store.stopReplay()
        assertEquals(completed, store.game)
        assertFalse(store.replayPlaying)
        store.toggleSound()
        assertFalse(restore(store).soundEnabled)
    }
    @Test fun tutorialIsIndependentAndBlocksGameChanges() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(1)
        val saved = store.game
        store.startTutorial()
        assertEquals(2, store.displayBoard.diskCount)
        store.nextTutorialStep()
        store.updateTutorial(500, 1000)
        assertNotNull(store.displayDrag)
        store.chooseColumn(0); store.chooseColumn(2)
        store.reset(4); store.undo(); store.showHint(); store.startReplay()
        assertNull(store.beginDrag(1))
        assertEquals(saved, store.game)
        assertEquals(saved, restore(store).game)
        store.pauseTutorial()
        val fraction = store.tutorialFraction
        store.updateTutorial(900, 1000)
        assertEquals(fraction, store.tutorialFraction)
        repeat(5) { store.nextTutorialStep() }
        assertTrue(store.tutorialFinished)
        assertTrue(store.displayBoard.won)
        store.startTutorial()
        assertFalse(store.tutorialFinished)
        assertEquals(0, store.tutorialStep)
        store.exitTutorial()
        assertEquals(saved.board, store.displayBoard)
    }
    @Test fun rewardsPersistAndCannotBeFarmedByUndoOrReplay() = checkSession { store ->
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(7, store.bestThree)
        assertEquals(7, store.stars)
        assertTrue("independent3" in store.stickers)
        val restored = restore(store)
        assertEquals(store.stickers, restored.stickers)
        assertEquals(7, restored.stars)
        restored.undo()
        Solver.path(restored.game.board).forEach { restored.chooseColumn(it.from); restored.chooseColumn(it.to) }
        assertEquals(7, restored.stars)
        store.startReplay(); repeat(7) { store.stepReplay(1) }; store.stopReplay()
        assertEquals(7, store.stars)
        store.reset()
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(7, store.stars)
    }
    @Test fun hintsStillEarnCompletionAndIndependentStickerCanBeEarnedLater() = checkSession { store ->
        store.showHint()
        val restored = restore(store)
        Solver.path(restored.game.board).forEach { restored.chooseColumn(it.from); restored.chooseColumn(it.to) }
        assertTrue("complete3" in restored.stickers)
        assertFalse("independent3" in restored.stickers)
        assertEquals(5, restored.stars)
        restored.reset()
        Solver.path(restored.game.board).forEach { restored.chooseColumn(it.from); restored.chooseColumn(it.to) }
        assertTrue("independent3" in restored.stickers)
        assertEquals(7, restored.stars)
    }
    @Test fun everyNarrationAssetDecodesOnDevice() {
        for (step in lessons.indices) {
            val player = android.media.MediaPlayer()
            try {
                context.assets.openFd("tutorial/step$step.wav").use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                player.prepare()
                assertTrue(player.duration > 1000)
                player.start()
                assertTrue(player.isPlaying)
                player.pause()
            } finally { player.release() }
        }
    }

    @Test fun beatingPersonalBestAwardsOnlyStrictImprovement() = checkSession { store ->
        store.chooseColumn(0); store.chooseColumn(1)
        store.chooseColumn(1); store.chooseColumn(0)
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(9, store.bestThree)
        assertEquals(5, store.stars)
        store.reset()
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(7, store.bestThree)
        assertEquals(8, store.stars)
        assertEquals(3, store.earnedStars)
        store.undo()
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(0, store.earnedStars)
        assertEquals(8, restore(store).stars)
    }

    @Test fun personalResultsSeparateHintsPersistAndDoNotDuplicateUndo() = checkSession { store ->
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(1, store.results.size)
        assertFalse(store.results.single().usedHint)
        store.reset(); store.showHint()
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(2, store.results.size)
        store.undo()
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals(2, store.results.size)
        val restored = restore(store)
        assertEquals(store.results, restored.results)
        assertEquals(7, rankedResults(restored.results, 3, false).single().steps)
        assertEquals(7, rankedResults(restored.results, 3, true).single().steps)
        assertTrue(rankedResults(restored.results, 4, false).isEmpty())
        restored.reset()
        Solver.path(restored.game.board).forEach { restored.chooseColumn(it.from); restored.chooseColumn(it.to) }
        assertEquals(2, restored.results.size)
    }
    @Test fun completionRecordsPersistPlayerRoundAndBestWithoutDuplicatingUndo() = checkSession { store ->
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }

        val free = store.completionRecords.single()
        assertEquals(store.currentPlayer.id, free.playerId)
        assertEquals(store.currentPlayer.displayName, free.playerName)
        assertEquals(CompletionMode.Free, free.mode)
        assertNull(free.levelId); assertNull(free.levelNumber)
        assertEquals("自由搬家 · 3环", free.levelName)
        assertEquals(7, free.steps); assertEquals(7, free.bestSteps)
        assertTrue(free.improvedBest); assertFalse(free.usedHint)
        assertEquals(free, store.lastCompletion)

        store.undo()
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        assertEquals("undoing a rewarded round must not create another result", 1, store.completionRecords.size)

        val restored = restore(store).apply { exitTutorial() }
        assertEquals(store.currentPlayer, restored.currentPlayer)
        assertEquals(store.completionRecords, restored.completionRecords)
        assertEquals(free, restored.lastCompletion)
    }
    @Test fun adventureMasteryCreatesAReplayGoalAfterEveryLevelIsComplete() = checkSession { store ->
        for (level in Adventure.levels) {
            store.startAdventure(level.id)
            if (level.id == 0) store.showHint()
            Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }
        }
        assertEquals(1, store.adventureMastery(0))
        assertTrue(Adventure.levels.indices.drop(1).all { store.adventureMastery(it) == 3 })
        assertEquals(Adventure.levels.size * 3 - 2, store.adventureMasteryTotal)
        assertEquals(0, store.recommendedAdventureId())
        assertEquals("★☆☆", masteryStars(store.adventureMastery(0)))
        assertEquals("成功通关", masteryLabel(store.adventureMastery(0)))
    }
    @Test fun adventureCompletionRecordsLevelAndUpdatedPersonalBest() = checkSession { store ->
        store.startAdventure(0)
        Solver.path(store.game.board).forEach { store.chooseColumn(it.from); store.chooseColumn(it.to) }

        val record = store.completionRecords.single()
        assertEquals(CompletionMode.Adventure, record.mode)
        assertEquals(0, record.levelId); assertEquals(1, record.levelNumber)
        assertEquals(Adventure.levels[0].title, record.levelName)
        assertEquals(store.game.steps, record.steps)
        assertEquals(store.adventureBest[0], record.bestSteps)
        assertTrue(record.improvedBest)

        store.startReplay()
        repeat(store.game.steps) { store.stepReplay(1) }
        store.stopReplay()
        assertEquals("replay must never create a completion record", 1, store.completionRecords.size)
        assertEquals(record, restore(store).completionRecords.single())
    }
    @Test fun resultCodecBoundsRanksAndKeepsLatestDistinctRoute() {
        val fixtures = (3..4).flatMap { disks -> listOf(false, true).flatMap { hint ->
            (0..8).map { extra -> PersonalResult(disks, (1 shl disks) - 1 + extra, hint, extra.toLong()) }
        } } + PersonalResult(3, 7, false, 9999) + PersonalResult(3, 1, false, 10)
        val results = decodeResults(encodeResults(fixtures))
        assertEquals(20, results.size)
        assertEquals(listOf(7, 8, 9, 10, 11), rankedResults(results, 3, false).map { it.steps })
        assertEquals(9999L, rankedResults(results, 3, false).first().completedAt)
        assertEquals(listOf(15, 16, 17, 18, 19), rankedResults(results, 4, true).map { it.steps })
        assertTrue(decodeResults("broken").isEmpty())
        assertTrue(decodeResults(null).isEmpty())
    }

}
