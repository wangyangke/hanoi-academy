package com.spatialmath.hanoi.core

import org.junit.Assert.*
import org.junit.Test

class HanoiTest {
    @Test fun `measured volume keeps default bounds and tightens depth and ceiling safely`() {
        assertEquals(DragBounds(), DragBounds.fromVolume(1.2f, 1.4f, 1.1f))
        val measured = DragBounds.fromVolume(.864f, .992f, .768f)!!
        for (disk in 1..4) assertTrue(kotlin.math.abs(BoardLayout.dragX(disk, 100f, measured)) + BoardLayout.radius(disk) < .432f)
        val tight = DragBounds.fromVolume(.96f, .64f, .36f)!!
        for (disk in 1..4) {
            assertTrue(kotlin.math.abs(BoardLayout.dragZ(disk, 100f, tight)) + BoardLayout.radius(disk) <= .18f)
            val y = BoardLayout.dragY(Board.initial(4), disk, 100f, tight)
            assertTrue(y + BoardLayout.diskHeight / 2 < .32f)
        }
        assertNull(DragBounds.fromVolume(Float.NaN, 1f, 1f))
        assertNull(DragBounds.fromVolume(.5f, .4f, .2f))
    }
    @Test fun `drag bounds account for every ring size and every stack`() {
        for (disks in 2..4) {
            val count = (1..disks).fold(1) { total, _ -> total * 3 }
            for (state in 0 until count) {
                var encoded = state
                val board = Board(List(disks) { (encoded % 3).also { encoded /= 3 } })
                for (column in 0..2) {
                    val disk = board.top(column) ?: continue
                    val floor = BoardLayout.dragY(board, disk, -100f)
                    for (other in 1..disks) if (other != disk) {
                        assertTrue(floor - BoardLayout.y(board, other) >= .0503f)
                    }
                    assertTrue(floor <= BoardLayout.dragCeiling)
                    for (value in listOf(-100f, -.5f, 0f, .5f, 100f)) {
                        assertTrue(kotlin.math.abs(BoardLayout.dragX(disk, value)) + BoardLayout.radius(disk) <= BoardLayout.dragHalfWidth + .00001f)
                        assertTrue(kotlin.math.abs(BoardLayout.dragZ(disk, value)) + BoardLayout.radius(disk) <= BoardLayout.dragHalfDepth + .00001f)
                        assertTrue(BoardLayout.dragY(board, disk, value) in floor..BoardLayout.dragCeiling)
                    }
                }
            }
        }
    }
    @Test fun `only top can move and large cannot cover small`() {
        val start = Board.initial()
        assertNull(start.move(3, 2))
        val board = start.move(1, 2)!!
        assertNull(board.move(2, 2))
        assertNull(board.move(2, 0))
        assertNull(board.move(2, 3))
        assertNotNull(board.move(2, 1))
        assertEquals(listOf(0, 0, 0), start.positions)
    }
    @Test fun `undo branches correctly and restores score`() {
        val start = Game()
        val first = start.move(1, 2)!!
        val second = first.move(2, 1)!!
        assertEquals(first, second.undo())
        assertEquals(start, first.undo())
        assertEquals(start, start.undo())
        val branch = second.undo().move(1, 1)!!
        assertEquals(2, branch.steps)
        assertEquals(listOf(1, 0, 0), branch.board.positions)
        assertEquals(branch, Game.restore(3, branch.history))
        assertNull(Game.restore(3, listOf(Move(3, 0, 2))))
        assertNull(Game.restore(3, listOf(Move(1, 1, 2))))
    }
    @Test fun `known optimal games solve in seven and fifteen moves`() {
        for ((disks, moves) in listOf(3 to 7, 4 to 15, 5 to 31, 6 to 63, 7 to 127)) {
            var game = Game(Board.initial(disks))
            val path = Solver.path(game.board)
            assertEquals(moves, path.size)
            path.forEach { game = game.move(it.disk, it.to)!! }
            assertTrue(game.board.won)
            assertEquals(moves, game.steps)
            assertTrue(Solver.path(game.board).isEmpty())
            assertFalse(game.undo().board.won)
        }
    }
    @Test fun `hints solve every possible two three and four disk state`() {
        for (disks in 2..4) {
            val count = (1..disks).fold(1) { count, _ -> count * 3 }
            for (code in 0 until count) {
                var value = code
                var board = Board(List(disks) { (value % 3).also { value /= 3 } })
                val path = Solver.path(board)
                for (move in path) {
                    assertEquals(move.from, board.positions[move.disk - 1])
                    board = board.move(move.disk, move.to) ?: error("Illegal hint")
                }
                assertTrue(board.won)
            }
        }
    }
    @Test fun `dropping between columns or outside board cancels`() {
        assertEquals(0, BoardLayout.dropColumn(BoardLayout.x(0), 0f))
        assertEquals(1, BoardLayout.dropColumn(0f, 0.1f))
        assertEquals(2, BoardLayout.dropColumn(BoardLayout.x(2), 0f))
        assertNull(BoardLayout.dropColumn(BoardLayout.spacing / 2f, 0f))
        assertNull(BoardLayout.dropColumn(0f, 0.3f))
        assertNull(BoardLayout.dropColumn(Float.NaN, 0f))
    }
    @Test fun `replay follows actual history and discards undone future`() {
        val start = Game()
        val first = start.move(1, 1)!!
        val second = first.move(2, 2)!!
        val branch = second.undo().move(1, 2)!!
        val frames = branch.replayFrames()
        assertEquals(listOf(start.board, first.board, branch.board), frames)
        assertEquals(2, branch.steps)
        assertEquals(branch, Game.restore(3, branch.history))
    }
}
