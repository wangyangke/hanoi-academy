package com.spatialmath.hanoi.core

/** Disk 1 is smallest. Each entry is its column (A=0, B=1, C=2). */
data class Board(val positions: List<Int>) {
    init {
        require(positions.size in 2..7)
        require(positions.all { it in 0..2 })
    }
    val diskCount get() = positions.size
    val won get() = positions.all { it == 2 }
    val optimalMoves get() = (1 shl diskCount) - 1
    fun rod(column: Int): List<Int> = positions.indices.filter { positions[it] == column }.map { it + 1 }.reversed()
    fun top(column: Int): Int? = rod(column).lastOrNull()
    fun canMove(disk: Int, to: Int): Boolean =
        disk in 1..diskCount && to in 0..2 && positions[disk - 1] != to &&
            top(positions[disk - 1]) == disk && (top(to)?.let { disk < it } ?: true)
    fun move(disk: Int, to: Int): Board? {
        if (!canMove(disk, to)) return null
        return Board(positions.toMutableList().apply { this[disk - 1] = to }.toList())
    }
    fun legalMoves(): List<Move> = (0..2).flatMap { from ->
        top(from)?.let { disk -> (0..2).filter { canMove(disk, it) }.map { Move(disk, from, it) } } ?: emptyList()
    }
    companion object { fun initial(disks: Int = 3) = Board(List(disks) { 0 }) }
}

data class Move(val disk: Int, val from: Int, val to: Int)
data class Game(val board: Board = Board.initial(), val history: List<Move> = emptyList()) {
    val steps get() = history.size
    fun replayFrames(): List<Board> {
        val backwards = mutableListOf(board)
        var current = board
        for (move in history.asReversed()) {
            current = Board(current.positions.toMutableList().apply { this[move.disk - 1] = move.from })
            backwards += current
        }
        return backwards.asReversed().toList()
    }
    fun move(disk: Int, to: Int): Game? {
        val next = board.move(disk, to) ?: return null
        return Game(next, history + Move(disk, board.positions[disk - 1], to))
    }
    fun undo(): Game {
        val last = history.lastOrNull() ?: return this
        return Game(Board(board.positions.toMutableList().apply { this[last.disk - 1] = last.from }), history.dropLast(1))
    }
    companion object {
        fun restore(disks: Int, moves: List<Move>): Game? {
            if (disks !in 3..7) return null
            return restore(Board.initial(disks), moves)
        }
        fun restore(start: Board, moves: List<Move>): Game? {
            val disks = start.diskCount
            var board = start
            for (move in moves) {
                if (move.disk !in 1..disks || board.positions[move.disk - 1] != move.from) return null
                board = board.move(move.disk, move.to) ?: return null
            }
            return Game(board, moves.toList())
        }
    }
}

/** Searches from the actual current board, including detours and undone moves. */
object Solver {
    fun path(board: Board): List<Move> {
        if (board.won) return emptyList()
        val queue = ArrayDeque<Board>()
        val parents = mutableMapOf<Board, Pair<Board, Move>?>()
        parents[board] = null
        queue.add(board)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (move in current.legalMoves()) {
                val next = current.move(move.disk, move.to)!!
                if (next in parents) continue
                parents[next] = current to move
                if (next.won) {
                    val reversed = mutableListOf<Move>()
                    var cursor = next
                    while (cursor != board) {
                        val (previous, step) = parents.getValue(cursor)!!
                        reversed += step
                        cursor = previous
                    }
                    return reversed.reversed()
                }
                queue.add(next)
            }
        }
        error("All valid Hanoi boards must be solvable")
    }
}

/** Safe model-center movement limits inside the measured spatial volume. */
data class DragBounds(val halfWidth: Float = BoardLayout.dragHalfWidth, val halfDepth: Float = BoardLayout.dragHalfDepth, val ceiling: Float = BoardLayout.dragCeiling) {
    companion object {
        fun fromVolume(width: Float, height: Float, depth: Float): DragBounds? {
            if (listOf(width, height, depth).any { !it.isFinite() }) return null
            // Static board, poles and every ring must fit before tightening the movement bounds.
            if (width < BoardLayout.minimumVolumeWidth || height < BoardLayout.minimumVolumeHeight || depth < BoardLayout.minimumVolumeDepth) return null
            return DragBounds(minOf(BoardLayout.dragHalfWidth, width / 2 - .01f), minOf(BoardLayout.dragHalfDepth, depth / 2 - .01f),
                minOf(BoardLayout.dragCeiling, height / 2 - BoardLayout.diskHeight / 2 - .01f))
        }
    }
}

/** Coordinates in metres relative to the volume's board centre. */
object BoardLayout {
    const val visualScale = 1.12f
    const val spacing = 0.24f * visualScale
    const val heightStep = 0.035f * visualScale
    const val diskHeight = .027f * visualScale * 1.08f
    const val diskHoleRadius = .012f * visualScale
    const val diskCollisionHeight = .03f * visualScale * 1.08f
    const val restHeight = .025f * visualScale
    const val minimumVolumeWidth = .76f * visualScale
    const val minimumVolumeHeight = .56f * visualScale
    const val minimumVolumeDepth = .31f * visualScale
    fun x(column: Int) = (column - 1) * spacing
    fun y(board: Board, disk: Int) = restHeight + board.rod(board.positions[disk - 1]).indexOf(disk) * heightStep
    // Give the common rings a 16% larger grab target; retain clearance in 5–7-ring challenges.
    fun radius(disk: Int) = ((0.046f + minOf(disk, 4) * 0.011f) * 1.16f +
        maxOf(disk - 4, 0) * 0.005f) * visualScale
    // Keep the whole mesh within the board volume, including its outer radius.
    const val dragHalfWidth = .42f * visualScale
    const val dragHalfDepth = .26f * visualScale
    const val dragCeiling = .30f * visualScale
    val defaultDragBounds = DragBounds()
    fun dragFloor(board: Board, disk: Int): Float =
        (1..board.diskCount).filter { it != disk }.maxOfOrNull { y(board, it) }
            ?.plus(heightStep + .01f * visualScale) ?: restHeight
    fun dragX(disk: Int, value: Float, bounds: DragBounds = defaultDragBounds) = value.coerceIn(-bounds.halfWidth + radius(disk), bounds.halfWidth - radius(disk))
    fun dragZ(disk: Int, value: Float, bounds: DragBounds = defaultDragBounds) = value.coerceIn(-bounds.halfDepth + radius(disk), bounds.halfDepth - radius(disk))
    fun dragY(board: Board, disk: Int, value: Float, bounds: DragBounds = defaultDragBounds) = value.coerceIn(dragFloor(board, disk), bounds.ceiling)
    fun dropColumn(x: Float, z: Float): Int? {
        if (!x.isFinite() || !z.isFinite() || kotlin.math.abs(z) > 0.17f * visualScale) return null
        return (0..2).minByOrNull { kotlin.math.abs(x - x(it)) }
            ?.takeIf { kotlin.math.abs(x - x(it)) <= 0.105f * visualScale }
    }
}
