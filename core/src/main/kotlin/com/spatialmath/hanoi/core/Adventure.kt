package com.spatialmath.hanoi.core

data class AdventureLevel(val id: Int, val title: String, val instruction: String, val start: Board) {
    val targetSteps by lazy { Solver.path(start).size }
}

object Adventure {
    private val legacyLevels = listOf(
        AdventureLevel(0, "一步到家", "只差最小的圆环，把它送到终点站。", Board(listOf(1, 2, 2))),
        AdventureLevel(1, "借用帮忙站", "小圆环在帮忙站等着，先送中环回家。", Board(listOf(1, 0, 2))),
        AdventureLevel(2, "三步接力", "先让小环借用帮忙站，再接力送中环和小环回家。", Board(listOf(0, 0, 2))),
        AdventureLevel(3, "三环搬家", "先给大圆环让路，再接小圆环回家。", Board.initial(3)),
        AdventureLevel(4, "四环收尾", "最大的圆环已到家，把剩下三个送过去。", Board(listOf(0, 0, 0, 2))),
        AdventureLevel(5, "四环完整挑战", "用学到的小妙招，完成四个圆环的搬家。", Board.initial(4)),
    )
    private val stages = listOf(
        5 to listOf(19, 23, 27, 31),
        6 to listOf(39, 47, 55, 63),
        7 to listOf(79, 95, 111, 127),
    )
    private val fullRoutes = stages.associate { (disks, _) -> disks to Solver.path(Board.initial(disks)) }

    val levels: List<AdventureLevel> = legacyLevels + stages.flatMap { (disks, targets) ->
        val route = fullRoutes.getValue(disks)
        targets.map { remaining ->
            val start = route.take(route.size - remaining).fold(Board.initial(disks)) { board, move ->
                board.move(move.disk, move.to)!!
            }
            start to remaining
        }
    }.mapIndexed { index, (start, remaining) ->
        val disks = start.diskCount
        val full = remaining == start.optimalMoves
        AdventureLevel(
            id = legacyLevels.size + index,
            title = "${chineseNumber(disks)}环 · $remaining 步进阶",
            instruction = if (full) {
                "从完整的${chineseNumber(disks)}环塔出发，把整座塔送到绿色终点。"
            } else {
                "接着这个局面往前想，还需要至少 $remaining 步到达终点。"
            },
            start = start,
        )
    }

    private fun chineseNumber(value: Int) = listOf("零", "一", "二", "三", "四", "五", "六", "七")[value]
    fun unlocked(id: Int, completed: Set<Int>) = id in levels.indices && (id == 0 || id - 1 in completed)
}


enum class QuestionKind { Route, Rules }

data class NextStepQuestion(val id: Int, val title: String, val board: Board, val options: List<Move>, val kind: QuestionKind = QuestionKind.Route) {
    val targetSteps by lazy { Solver.path(board).size }
    private val answers by lazy {
        val distance = targetSteps
        options.filter { move -> board.positions.getOrNull(move.disk - 1) == move.from &&
            board.move(move.disk, move.to)?.let { kind == QuestionKind.Rules || Solver.path(it).size == distance - 1 } == true }.toSet()
    }
    fun correct(move: Move): Boolean {
        return move in answers
    }
}
object NextStep {
    fun section(kind: QuestionKind) = questions.filter { it.kind == kind }
    val questions = listOf(
        NextStepQuestion(0, "谁能先回家？", Board(listOf(1, 2, 2)), listOf(Move(1, 1, 2), Move(2, 2, 1), Move(1, 1, 0))),
        NextStepQuestion(1, "先给谁让路？", Board(listOf(0, 0, 2)), listOf(Move(2, 0, 2), Move(1, 0, 1), Move(1, 0, 2))),
        NextStepQuestion(2, "中环准备好了吗？", Board(listOf(1, 0, 2)), listOf(Move(2, 0, 1), Move(1, 1, 2), Move(2, 0, 2))),
        NextStepQuestion(3, "谁能从圆环队伍里出来？", Board.initial(3), listOf(Move(2, 0, 1), Move(1, 0, 1), Move(3, 0, 2)), QuestionKind.Rules),
        NextStepQuestion(4, "哪里能接住中圆环？", Board(listOf(1, 0, 2)), listOf(Move(2, 0, 1), Move(3, 2, 1), Move(2, 0, 2)), QuestionKind.Rules),
        NextStepQuestion(5, "三个圆环分开了，谁能搬？", Board(listOf(1, 2, 0)), listOf(Move(3, 0, 2), Move(2, 2, 1), Move(1, 1, 0)), QuestionKind.Rules),
    )
}
