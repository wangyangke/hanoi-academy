package com.spatialmath.hanoi.core

import org.junit.Assert.*
import org.junit.Test

class AdventureTest {
    @Test fun `legacy six stay stable and twelve adventures continue through seven rings`() {
        val targets = listOf(1, 2, 3, 7, 7, 15, 19, 23, 27, 31, 39, 47, 55, 63, 79, 95, 111, 127)
        assertEquals(targets, Adventure.levels.map { it.targetSteps })
        assertEquals((3..7).toList(), Adventure.levels.map { it.start.diskCount }.distinct())
        assertEquals((0..5).toList(), Adventure.levels.take(6).map { it.id })
        assertEquals(
            listOf(Board(listOf(1, 2, 2)), Board(listOf(1, 0, 2)), Board(listOf(0, 0, 2)),
                Board.initial(3), Board(listOf(0, 0, 0, 2)), Board.initial(4)),
            Adventure.levels.take(6).map { it.start },
        )
        for (level in Adventure.levels) {
            val moves = Solver.path(level.start)
            val game = Game.restore(level.start, moves)!!
            assertTrue(game.board.won)
            assertEquals(level.start, game.replayFrames().first())
            assertEquals(level.start, moves.indices.fold(game) { current, _ -> current.undo() }.board)
            assertFalse(Adventure.unlocked(level.id, emptySet()) && level.id != 0)
        }
        assertTrue(Adventure.unlocked(Adventure.levels.lastIndex, (0 until Adventure.levels.lastIndex).toSet()))
        assertFalse(Adventure.unlocked(Adventure.levels.size, Adventure.levels.indices.toSet()))
    }
    @Test fun `questions distinguish illegal moves and legal detours from a shorter path`() {
        for (question in NextStep.section(QuestionKind.Route)) {
            assertEquals(3, question.options.distinct().size)
            assertEquals(1, question.options.count(question::correct))
            assertTrue(question.options.any { !question.board.canMove(it.disk, it.to) })
            assertTrue(question.options.any { question.board.canMove(it.disk, it.to) && !question.correct(it) })
            question.options.filter(question::correct).forEach {
                assertEquals(Solver.path(question.board).size - 1, Solver.path(question.board.move(it.disk, it.to)!!).size)
            }
        }
    }
    @Test fun `rule detective has one legal choice and does not require a shortest route`() {
        val questions = NextStep.section(QuestionKind.Rules)
        assertEquals(3, questions.size)
        for (question in questions) {
            assertEquals(1, question.options.count(question::correct))
            question.options.forEach { assertEquals(question.board.canMove(it.disk, it.to), question.correct(it)) }
        }
        val first = questions.first()
        val legal = first.options.single(first::correct)
        assertTrue(Solver.path(first.board.move(legal.disk, legal.to)!!).size > first.targetSteps - 1)
    }

}
