package com.spatialmath.hanoi

import com.spatialmath.hanoi.core.Board
import com.spatialmath.hanoi.core.BoardLayout

internal enum class DropFeedback { CanPlace, Blocked, ReturnToSource }

/** Uses the same landing region as drop; never highlights a nearest rod across a gap. */
internal data class DropTarget(val column: Int, val feedback: DropFeedback) {
    companion object {
        fun preview(board: Board, drag: Drag): DropTarget? {
            val column = BoardLayout.dropColumn(drag.x, drag.z) ?: return null
            return DropTarget(column, when {
                board.positions[drag.disk - 1] == column -> DropFeedback.ReturnToSource
                board.canMove(drag.disk, column) -> DropFeedback.CanPlace
                else -> DropFeedback.Blocked
            })
        }
    }
}
