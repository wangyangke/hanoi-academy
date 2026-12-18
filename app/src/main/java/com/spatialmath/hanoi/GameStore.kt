package com.spatialmath.hanoi

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.spatialmath.hanoi.core.*
import androidx.compose.runtime.snapshots.Snapshot

data class Drag(val token: Long, val disk: Int, val x: Float, val y: Float, val z: Float,
    val interrupted: Boolean = false)

/** Application-owned session: every space window observes this same instance. */
class GameStore(context: Context, preferencesName: String = "hanoi",
    private val wallNow: () -> Long = { System.currentTimeMillis() },
    private val monotonicNow: () -> Long = { android.os.SystemClock.elapsedRealtime() }) {
    private val repository = SessionRepository(context, preferencesName)
    private val loaded = repository.load()
    private val sessions = GameSessions(loaded)
    private var freeGame: Game
        get() = sessions.state.free
        set(value) { sessions.update { it.copy(free = value) } }
    private var activity: AdventureSession?
        get() = sessions.state.active
        set(value) { sessions.update { it.copy(active = value) } }
    private var savedAdventure: AdventureSession?
        get() = sessions.state.parked
        set(value) { sessions.update { it.copy(parked = value) } }
    var game: Game
        get() = activity?.game ?: freeGame
        private set(value) { activity?.let { activity = it.copy(game = value) } ?: run { freeGame = value } }
    val inAdventure get() = activity?.quiz == false
    val inQuiz get() = activity?.quiz == true
    val inRules get() = activity?.let { it.quiz && NextStep.questions[it.id].kind == QuestionKind.Rules } == true
    internal val freeDiskCount get() = freeGame.board.diskCount
    internal val hasFreeProgress get() = freeGame.history.isNotEmpty()
    internal var pendingFreeDiskCount by mutableStateOf<Int?>(null)
        private set
    val levelId get() = activity?.id
    val completed get() = if (inQuiz) activity?.solved == true else game.board.won
    val targetSteps get() = activity?.let { if (it.quiz) NextStep.questions[it.id].targetSteps else Adventure.levels[it.id].targetSteps } ?: game.board.optimalMoves
    val modeTitle get() = activity?.let { if (it.quiz) { if (inRules) "规则侦探 · ${it.id - 2}" else "找下一步 · ${it.id + 1}" } else "第 ${it.id + 1} 关 · ${Adventure.levels[it.id].title}" } ?: "自由搬家"
    val objective get() = activity?.let { if (it.quiz) { if (inRules) "找出符合搬家规则的一步" else "选出让圆环更接近终点的一步" } else Adventure.levels[it.id].instruction } ?: "把小圆环送到绿色终点站"
    var mapOpen by mutableStateOf(false)
        private set
    var adventureBest by mutableStateOf(loaded.adventureBest)
        private set
    var quizCompleted by mutableStateOf(loaded.quizCompleted)
        private set
    var feedbackId by mutableStateOf(0)
        private set
    var feedbackAsset by mutableStateOf<String?>(null)
        private set
    private fun openMapImpl() { stopReplay(); cancel(); collectionOpen = false; mapOpen = true }
    private fun closeMapImpl() { mapOpen = false }
    fun hasAdventureInProgress(id: Int) = (activity?.takeIf { !it.quiz } ?: savedAdventure)?.let { it.id == id && !it.game.board.won && it.game.steps > 0 } == true
    private fun startAdventureImpl(id: Int, restart: Boolean = false) {
        if (!Adventure.unlocked(id, adventureBest.keys)) return
        val previous = activity?.takeIf { !it.quiz } ?: savedAdventure
        enterActivity(if (!restart && previous?.id == id && !previous.game.board.won) previous
            else AdventureSession(false, id, Game(Adventure.levels[id].start)))
    }
    private fun startQuizImpl(id: Int = 0) {
        if (id !in NextStep.questions.indices) return
        enterActivity(AdventureSession(true, id, Game(NextStep.questions[id].board)))
    }
    private fun enterActivity(value: AdventureSession) {
        guidancePolicy.reset(monotonicNow())
        pendingFreeDiskCount = null
        activity?.takeIf { !it.quiz }?.let { savedAdventure = it }
        stopReplay(); cancel(); exitTutorial()
        activity = value; mapOpen = false; collectionOpen = false
        hint = null; hintLevel = 0; earnedStars = 0; newStickers = emptyList()
        lastCompletion = null
        feedbackAsset = null; feedbackId++
        message = objective
        save()
    }
    private fun resumeFreeImpl() {
        guidancePolicy.reset(monotonicNow())
        pendingFreeDiskCount = null
        activity?.takeIf { !it.quiz }?.let { savedAdventure = it }
        stopReplay(); cancel(); activity = null; mapOpen = false; collectionOpen = false
        hint = null; hintLevel = 0; earnedStars = 0; newStickers = emptyList()
        lastCompletion = null
        feedbackAsset = null; feedbackId++
        message = "回到自由搬家啦，原来的小脚印都还在。"
        save()
    }
    private fun startFreeImpl(disks: Int) { require(disks in 3..7); resumeFree(); reset(disks) }
    internal fun requestFree(disks: Int) = playerTransition {
        require(disks in 3..7)
        when {
            freeDiskCount == disks -> resumeFreeImpl()
            hasFreeProgress -> pendingFreeDiskCount = disks
            else -> startFreeImpl(disks)
        }
    }
    internal fun cancelFreeChange() = playerTransition { pendingFreeDiskCount = null }
    internal fun confirmFreeChange() = playerTransition { pendingFreeDiskCount?.let { startFreeImpl(it) } }
    private fun answerQuizImpl(move: Move) {
        val session = activity?.takeIf { it.quiz && !it.solved } ?: return
        if (inTutorial || move !in NextStep.questions[session.id].options) return
        val correct = NextStep.questions[session.id].correct(move)
        feedbackAsset = if (inRules) { if (correct) "rule-correct.wav" else "rule-again.wav" } else if (correct) "correct.wav" else if (session.game.board.canMove(move.disk, move.to)) "detour.wav" else "try-again.wav"; feedbackId++
        if (!correct) {
            message = if (!session.game.board.canMove(move.disk, move.to)) "再看看：只能拿最上面的一块，下面大，上面小。" else "这一步能搬过去，但会绕远路。再找找更接近终点的一步。"
            return
        }
        activity = session.copy(game = session.game.move(move.disk, move.to)!!, solved = true)
        awardCompletion()
        message = if (inRules) "发现了！这一步符合规则：只拿最上面的一块，下面大，上面小。" else "找到了！这一步让小圆环离家更近啦。"
        save()
    }
    var drag by mutableStateOf<Drag?>(null)
        private set
    internal val dropTarget get() = drag?.let { DropTarget.preview(game.board, it) }
    var selectedDisk by mutableStateOf<Int?>(null)
        private set
    val canInteractBoard get() = boardReady && boardActive && !inTutorial && !inQuiz && (drag == null || drag?.interrupted == true) &&
        !game.board.won && replayIndex == null
    var message by mutableStateOf(if (game.board.won) "欢迎回来！小圆环已经到家啦，你走了 ${game.steps} 步。"
        else if (game.steps > 0) "欢迎回来！还记得这些小脚印吗？我们接着玩吧。"
        else "一起帮小圆环搬家吧！一次拿一块，大圆环要在小圆环下面。")
        private set
    var hint by mutableStateOf<Move?>(null)
        private set
    var hintLevel by mutableStateOf(0)
        private set
    var replayIndex by mutableStateOf<Int?>(null)
        private set
    var replayPlaying by mutableStateOf(false)
        private set
    private var replayBoards: List<Board> = emptyList()
    var collectionOpen by mutableStateOf(false)
        private set
    var collectionTab by mutableStateOf(0)
        private set
    private fun openCollectionImpl(tab: Int = 0) {
        require(tab in 0..1)
        stopReplay(); cancel()
        collectionTab = tab; collectionOpen = true
    }
    private fun closeCollectionImpl() { collectionOpen = false }
    private fun selectCollectionTabImpl(tab: Int) { require(tab in 0..1); collectionTab = tab }
    private val tutorial = TutorialController(!loaded.tutorialSeen && game.history.isEmpty())
    val tutorialRunId get() = tutorial.state.run
    val tutorialStep get() = tutorial.state.step
    val tutorialElapsedMs get() = tutorial.state.elapsed
    val tutorialFraction get() = tutorial.state.fraction
    val tutorialPlaying get() = tutorial.state.playing
    val tutorialFinished get() = tutorial.state.finished
    val inTutorial get() = tutorialStep != null
    val displayBoard: Board get() = tutorialStep?.let { tutorialBoard(it, tutorialFraction) }
        ?: replayIndex?.let { replayBoards.getOrNull(it) } ?: game.board
    val displayDrag get() = tutorialStep?.let { tutorialDrag(it, tutorialFraction) } ?: drag
    var stars by mutableStateOf(loaded.stars)
        private set
    var freeBest by mutableStateOf(loaded.freeBest)
        private set
    var stickers by mutableStateOf(loaded.stickers)
        private set
    var results by mutableStateOf(loaded.results)
        private set
    val currentPlayer = loaded.player
    var completionRecords by mutableStateOf(loaded.completionRecords)
        private set
    fun adventureMastery(id: Int): Int {
        if (id !in Adventure.levels.indices) return 0
        val target = Adventure.levels[id].targetSteps
        return completionRecords.asSequence()
            .filter { it.playerId == currentPlayer.id && it.mode == CompletionMode.Adventure && it.levelId == id }
            .maxOfOrNull { it.mastery(target) } ?: 0
    }
    val adventureMasteryTotal: Int get() = Adventure.levels.indices.sumOf(::adventureMastery)
    fun recommendedAdventureId(): Int {
        val completed = adventureBest.keys
        return Adventure.levels.firstOrNull { Adventure.unlocked(it.id, completed) && it.id !in completed }?.id
            ?: Adventure.levels.firstOrNull { Adventure.unlocked(it.id, completed) && adventureMastery(it.id) < 3 }?.id
            ?: Adventure.levels.lastIndex
    }
    var lastCompletion by mutableStateOf<CompletionRecord?>(
        if (game.board.won && !inQuiz) loaded.completionRecords.firstOrNull { record ->
            record.steps == game.steps && if (inAdventure) record.levelId == levelId
                else record.mode == CompletionMode.Free && record.diskCount == game.board.diskCount
        } else null
    )
        private set
    var earnedStars by mutableStateOf(0)
        private set
    var newStickers by mutableStateOf<List<String>>(emptyList())
        private set
    private var freeUsedHint: Boolean
        get() = sessions.state.hinted
        set(value) { sessions.update { it.copy(hinted = value) } }
    private var freeRewardClaimed: Boolean
        get() = sessions.state.claimed
        set(value) { sessions.update { it.copy(claimed = value) } }
    private var tutorialSeen = loaded.tutorialSeen
    /** Read-only flag for the first-launch auto-tutorial gate; manual replay still calls startTutorial(). */
    internal val hasSeenTutorial get() = tutorialSeen
    private var usedHint: Boolean
        get() = activity?.hinted ?: freeUsedHint
        set(value) { activity?.let { activity = it.copy(hinted = value) } ?: run { freeUsedHint = value } }
    private var rewardClaimed: Boolean
        get() = activity?.claimed ?: freeRewardClaimed
        set(value) { activity?.let { activity = it.copy(claimed = value) } ?: run { freeRewardClaimed = value } }
    fun best(disks: Int) = freeBest[disks] ?: 0
    private fun startTutorialImpl() {
        pendingFreeDiskCount = null
        collectionOpen = false; mapOpen = false
        stopReplay(); cancel()
        hint = null; hintLevel = 0
        tutorial.start()
    }
    private fun updateTutorialImpl(elapsedMs: Int, durationMs: Int) { tutorial.update(elapsedMs, durationMs) }
    private fun nextTutorialStepImpl() { tutorial.next() }
    private fun pauseTutorialImpl() { tutorial.pause() }
    private fun toggleTutorialImpl() { tutorial.toggle() }
    private fun exitTutorialImpl() {
        tutorial.exit()
        if (!tutorialSeen) { tutorialSeen = true; save() }
        message = "轮到你啦！每个站都一样：下面大，上面小。"
    }
    /** Mark the first-launch tutorial as shown immediately, so it never auto-starts again. */
    internal fun markTutorialSeen() = transition {
        if (!tutorialSeen) { tutorialSeen = true; save() }
    }
    var soundEnabled by mutableStateOf(loaded.sound)
        private set
    var stepsReady by mutableStateOf(false)
        internal set
    internal var supportWindowsReady by mutableStateOf<Set<String>>(emptySet())
        private set
    internal fun supportWindowReady(id: String, ready: Boolean) = transition {
        supportWindowsReady = if (ready) supportWindowsReady + id else supportWindowsReady - id
    }
    var boardReady by mutableStateOf(false)
        internal set
    internal var boardActive by mutableStateOf(true)
        private set
    internal fun activateBoard() = transition { boardActive = true }
    internal fun suspendBoard() = transition {
        boardActive = false
        cancel()
        pauseTutorial()
        pauseReplay()
    }
    private var serial = 0L
    private val guidancePolicy = StallGuidancePolicy()
    private var guidanceSerial = 0L
    private var gentleOwner: Long? = null
    internal var gentleRequest by mutableStateOf<GentleVoiceRequest?>(null)
        private set
    internal var gentleSpeaking by mutableStateOf(false)
        private set
    private val canMonitorGuidance get() = boardReady && boardActive && soundEnabled && !inTutorial &&
        !inQuiz && !completed && replayIndex == null && !mapOpen && !collectionOpen && pendingFreeDiskCount == null
    internal val canPlayGentleVoice get() = canMonitorGuidance && drag == null
    internal fun tickGentleGuidance() = transition {
        val now = monotonicNow()
        if (!canMonitorGuidance) {
            guidancePolicy.poll(now, false)
            gentleRequest = null; gentleSpeaking = false
        } else if (drag == null && gentleRequest == null) {
            guidancePolicy.poll(now, true)?.let { prompt ->
                gentleRequest = GentleVoiceRequest(++guidanceSerial, prompt)
                message = gentleRequest!!.text
            }
        }
    }
    internal fun claimGentleVoice(id: Long): Boolean = transition {
        if (gentleRequest?.id != id || gentleOwner != null || !canPlayGentleVoice) false
        else { gentleOwner = id; true }
    }
    internal fun gentleVoiceStarted(id: Long) = transition {
        if (gentleOwner == id && gentleRequest?.id == id && canPlayGentleVoice) gentleSpeaking = true
    }
    internal fun gentleVoiceFinished(id: Long) = transition {
        if (gentleOwner == id) gentleOwner = null
        if (gentleRequest?.id == id) { gentleRequest = null; gentleSpeaking = false }
    }
    private fun guidanceActivity() {
        guidancePolicy.activity(monotonicNow())
        gentleRequest = null; gentleSpeaking = false
    }
    private fun guidanceFailure(kind: MoveFailure) = guidancePolicy.failure(monotonicNow(), kind)
    private fun <T> playerTransition(action: () -> T): T = transition {
        guidanceActivity()
        val result = action()
        if (!canMonitorGuidance) guidancePolicy.reset(monotonicNow())
        result
    }
    private var volumeBounds = DragBounds()
    internal fun setVolumeBounds(bounds: DragBounds) = transition {
        volumeBounds = bounds
        drag?.let { current -> drag = current.copy(x = BoardLayout.dragX(current.disk, current.x, bounds),
            y = BoardLayout.dragY(game.board, current.disk, current.y, bounds), z = BoardLayout.dragZ(current.disk, current.z, bounds)) }
    }

    private fun resetImpl(disks: Int = game.board.diskCount) {
        if (inTutorial) return
        guidancePolicy.reset(monotonicNow())
        pendingFreeDiskCount = null
        activity?.let {
            if (it.quiz) startQuiz(it.id) else startAdventure(it.id, restart = true)
            message = "重新出发啦！这一关回到起点，小脚印从零开始。"
            return
        }
        require(disks in 3..7)
        stopReplay()
        cancel()
        usedHint = false; rewardClaimed = false; earnedStars = 0; newStickers = emptyList()
        lastCompletion = null
        game = Game(Board.initial(disks))
        message = "重新出发啦！小脚印从零开始，星星和最好成绩都还在。"
        hint = null
        hintLevel = 0
        save()
    }
    private fun undoImpl() {
        if (inTutorial || inQuiz) return
        pendingFreeDiskCount = null
        earnedStars = 0; newStickers = emptyList()
        lastCompletion = null
        stopReplay()
        cancel()
        game = game.undo()
        guidancePolicy.progress(monotonicNow())
        hint = null
        hintLevel = 0
        message = "退回来啦！没关系，我们换一条路试试看。"
        save()
    }
    private fun chooseColumnImpl(column: Int) {
        if (column !in 0..2) return
        if (!boardActive) return
        if (inTutorial || inQuiz || drag?.interrupted == false || game.board.won || replayIndex != null) return
        val disk = selectedDisk
        if (disk == null) {
            selectedDisk = game.board.top(column)
            message = selectedDisk?.let { "选好了${describeDisk(it)}！点一下想去的站点吧。" } ?: "这里还没有小圆环，试试另一个站点吧。"
        } else {
            drag = null
            move(disk, column)
            selectedDisk = null
        }
    }
    private fun selectDiskImpl(disk: Int) {
        if (!canInteractBoard || disk !in 1..game.board.diskCount) return
        val column = game.board.positions[disk - 1]
        if (game.board.top(column) != disk) {
            guidanceFailure(MoveFailure.Rule)
            message = "先选最上面的圆环，下面的还不能拿哦。"
            return
        }
        // A paused ring can use the existing station/cancel actions as a fallback.
        drag = null
        selectedDisk = if (selectedDisk == disk) null else disk
        message = if (selectedDisk == null) "放回去啦。再选一个最上面的圆环吧。"
            else "选好了${describeDisk(disk)}！点一个绿色落点，就能送过去。"
    }
    private fun beginDragImpl(disk: Int): Long? {
        if (!boardActive || inTutorial || inQuiz || drag?.interrupted == false || game.board.won || replayIndex != null || disk !in 1..game.board.diskCount) return null
        if (game.board.top(game.board.positions[disk - 1]) != disk) {
            guidanceFailure(MoveFailure.Rule)
            message = "这块还不能出来哦，先拿走它上面的圆环吧。"
            return null
        }
        val token = ++serial
        val paused = drag?.takeIf { it.interrupted && it.disk == disk }
        selectedDisk = null
        hint = null
        hintLevel = 0
        drag = paused?.copy(token = token, interrupted = false)
            ?: Drag(token, disk, BoardLayout.x(game.board.positions[disk - 1]), BoardLayout.dragY(game.board, disk, BoardLayout.y(game.board, disk), volumeBounds), 0f)
        message = "拿起来啦！移到另一根柱子上方，再松开手。"
        return token
    }
    private fun shiftImpl(token: Long?, dx: Float, dy: Float, dz: Float) {
        val current = drag ?: return
        if (current.interrupted || current.token != token || (!dx.isFinite() || !dy.isFinite() || !dz.isFinite())) return
        drag = current.copy(
            x = BoardLayout.dragX(current.disk, current.x + dx, volumeBounds),
            y = BoardLayout.dragY(game.board, current.disk, current.y + dy, volumeBounds),
            z = BoardLayout.dragZ(current.disk, current.z + dz, volumeBounds),
        )
    }
    private fun dropImpl(token: Long?) {
        val current = drag ?: return
        if (current.interrupted || current.token != token) return
        val target = DropTarget.preview(game.board, current)
        val column = target?.column
        drag = null
        if (column == null) {
            guidanceFailure(MoveFailure.Placement)
            message = "小圆环先回家啦。对准柱子上方，再试一次吧。"
        }
        else if (target.feedback == DropFeedback.ReturnToSource) message = "放回原来的站啦，不算一步。再试试另一根柱子吧。"
        else move(current.disk, column)
    }
    private fun cancelImpl(token: Long? = null) {
        if (token != null && drag?.token != token) return
        drag = null
        selectedDisk = null
        serial++
    }
    private fun interruptDragImpl(token: Long) {
        val current = drag ?: return
        if (current.token != token || current.interrupted || !boardActive) return
        // Cancellation is not evidence of a deliberate release. Keep the pose and
        // invalidate this gesture's remaining events; only a fresh player action resumes.
        drag = current.copy(token = ++serial, interrupted = true)
        selectedDisk = current.disk
        message = "圆环帮你停在这里啦。重新捏住它继续搬，也可以点目标站放下；取消选择就会放回原站。"
    }
    private fun showHintImpl() {
        if (inTutorial || inQuiz || drag != null || game.board.won || replayIndex != null) return
        usedHint = true
        save()
        if (hintLevel == 0) {
            hintLevel = 1
            message = "看看发亮的小圆环，它们可以先动。选一个出发站，再找绿色落点；还想要线索，就再点一次。"
            return
        }
        hintLevel = 2
        hint = Solver.path(game.board).firstOrNull()
        message = hint?.let { "试试把${describeDisk(it.disk)}，从 ${station(it.from)} 送到 ${station(it.to)}。" }
            ?: "太棒啦，小圆环都到家了！"
    }
    private fun move(disk: Int, column: Int) {
        if (game.board.won) return
        val next = game.move(disk, column)
        if (next == null) {
            if (game.board.positions[disk - 1] != column) guidanceFailure(MoveFailure.Rule)
            message = "下面的圆环太小啦！每个站都一样：下面大，上面小。试试空站，或者更大的圆环。"
            return
        }
        game = next
        guidancePolicy.progress(monotonicNow())
        if (next.board.won) awardCompletion()
        hint = null
        hintLevel = 0
        message = if (next.board.won) "太棒啦！你用 ${next.steps} 步帮圆环搬好了家。先给大圆环让路，再接小圆环回家，就是一个小妙招！"
            else "${describeDisk(disk)}搬好了！接下来，哪一块可以动呢？"
        save()
    }
    private fun startReplayImpl() {
        if (inTutorial || inQuiz || game.history.isEmpty()) return
        cancel()
        hint = null
        hintLevel = 0
        replayBoards = game.replayFrames()
        replayIndex = 0
        replayPlaying = false
        message = "看看我们的小脚印，找找是谁先给大圆环让出了路。"
    }
    private fun stepReplayImpl(delta: Int) {
        val index = replayIndex ?: return
        replayIndex = (index + delta).coerceIn(0, replayBoards.lastIndex)
        if (replayIndex == replayBoards.lastIndex) replayPlaying = false
    }
    private fun playReplayImpl() {
        if (replayIndex == null) startReplay()
        if (replayIndex == null) return
        if (replayIndex == replayBoards.lastIndex) replayIndex = 0
        replayPlaying = !replayPlaying
    }
    private fun pauseReplayImpl() { replayPlaying = false }
    private fun stopReplayImpl() {
        if (replayIndex != null) message = "又回到游戏啦！小圆环都还在原来的位置。"
        replayIndex = null
        replayPlaying = false
        replayBoards = emptyList()
    }
    private fun toggleSoundImpl() {
        soundEnabled = !soundEnabled
        save()
    }
    fun describeDisk(disk: Int): String = when {
        disk == 1 -> "最小的圆环"
        disk == game.board.diskCount -> "最大的圆环"
        game.board.diskCount == 3 -> "中间大小的圆环"
        disk == 2 -> "第二小的圆环"
        else -> "第 $disk 小的圆环"
    }
    private fun awardCompletion() {
        if (rewardClaimed) return
        rewardClaimed = true
        activity?.let { session ->
            val first = if (session.quiz) session.id !in quizCompleted else session.id !in adventureBest
            if (session.quiz) quizCompleted = quizCompleted + session.id
            else {
                val previousBest = adventureBest[session.id]
                val updatedBest = minOf(previousBest ?: Int.MAX_VALUE, game.steps)
                adventureBest = adventureBest + (session.id to updatedBest)
                recordCompletion(
                    mode = CompletionMode.Adventure,
                    levelId = session.id,
                    levelNumber = session.id + 1,
                    levelName = Adventure.levels[session.id].title,
                    bestSteps = updatedBest,
                    improvedBest = previousBest == null || game.steps < previousBest,
                )
            }
            earnedStars = if (first) 1 else 0
            stars += earnedStars
            newStickers = emptyList()
            return
        }
        results = keepResults(results + PersonalResult(game.board.diskCount, game.steps, usedHint, System.currentTimeMillis()))
        val disks = game.board.diskCount
        val additions = mutableListOf<String>()
        if ("first" !in stickers) additions += "first"
        if ("complete$disks" !in stickers) additions += "complete$disks"
        if (!usedHint && "independent$disks" !in stickers) additions += "independent$disks"
        if (game.steps == game.board.optimalMoves && "shortest$disks" !in stickers) additions += "shortest$disks"
        val oldBest = best(disks)
        earnedStars = (if ("complete$disks" in additions) disks else 0) +
            (if ("independent$disks" in additions) 2 else 0) +
            (if ("shortest$disks" in additions) 2 else 0) +
            (if (oldBest > 0 && game.steps < oldBest) 1 else 0)
        newStickers = additions
        stickers = stickers + additions
        stars += earnedStars
        if (oldBest == 0 || game.steps < oldBest) {
            freeBest = freeBest + (disks to game.steps)
        }
        recordCompletion(
            mode = CompletionMode.Free,
            levelId = null,
            levelNumber = null,
            levelName = "自由搬家 · ${disks}环",
            bestSteps = best(disks),
            improvedBest = oldBest == 0 || game.steps < oldBest,
        )
    }
    private fun recordCompletion(mode: CompletionMode, levelId: Int?, levelNumber: Int?, levelName: String,
        bestSteps: Int, improvedBest: Boolean) {
        val completedAt = wallNow()
        val record = CompletionRecord(
            id = java.util.UUID.randomUUID().toString(),
            playerId = currentPlayer.id,
            playerName = currentPlayer.displayName,
            mode = mode,
            levelId = levelId,
            levelNumber = levelNumber,
            levelName = levelName,
            diskCount = game.board.diskCount,
            steps = game.steps,
            bestSteps = bestSteps,
            improvedBest = improvedBest,
            usedHint = usedHint,
            completedAt = completedAt,
        )
        completionRecords = keepCompletionRecords(completionRecords + record)
        lastCompletion = record
    }
    fun openMap() = playerTransition { openMapImpl() }
    fun closeMap() = playerTransition { closeMapImpl() }
    fun startAdventure(id: Int, restart: Boolean = false) = playerTransition { startAdventureImpl(id, restart) }
    fun startQuiz(id: Int = 0) = playerTransition { startQuizImpl(id) }
    fun resumeFree() = playerTransition { resumeFreeImpl() }
    fun startFree(disks: Int) = playerTransition { startFreeImpl(disks) }
    fun answerQuiz(move: Move) = playerTransition { answerQuizImpl(move) }
    fun openCollection(tab: Int = 0) = playerTransition { openCollectionImpl(tab) }
    fun closeCollection() = playerTransition { closeCollectionImpl() }
    fun selectCollectionTab(tab: Int) = playerTransition { selectCollectionTabImpl(tab) }
    fun startTutorial() = playerTransition { startTutorialImpl() }
    fun updateTutorial(elapsedMs: Int, durationMs: Int) = transition { updateTutorialImpl(elapsedMs, durationMs) }
    fun nextTutorialStep() = transition { nextTutorialStepImpl() }
    fun pauseTutorial() = transition { pauseTutorialImpl() }
    fun toggleTutorial() = playerTransition { toggleTutorialImpl() }
    fun exitTutorial() = playerTransition { exitTutorialImpl() }
    fun reset(disks: Int = game.board.diskCount) = playerTransition { resetImpl(disks) }
    fun undo() = playerTransition { undoImpl() }
    fun chooseColumn(column: Int) = playerTransition { chooseColumnImpl(column) }
    fun selectDisk(disk: Int) = playerTransition { selectDiskImpl(disk) }
    fun beginDrag(disk: Int): Long? = playerTransition { beginDragImpl(disk) }
    fun shift(token: Long?, dx: Float, dy: Float, dz: Float) = transition { shiftImpl(token, dx, dy, dz) }
    internal fun interruptDrag(token: Long) = transition {
        if (drag?.token == token) guidanceActivity()
        interruptDragImpl(token)
    }
    fun drop(token: Long?) = transition {
        if (drag?.token == token && drag != null) guidanceActivity()
        dropImpl(token)
    }
    fun cancel(token: Long? = null) = transition {
        if (token == null || drag?.token == token) guidanceActivity()
        cancelImpl(token)
    }
    fun showHint() = playerTransition { showHintImpl() }
    fun startReplay() = playerTransition { startReplayImpl() }
    fun stepReplay(delta: Int) = playerTransition { stepReplayImpl(delta) }
    fun playReplay() = playerTransition { playReplayImpl() }
    fun pauseReplay() = playerTransition { pauseReplayImpl() }
    fun stopReplay() = playerTransition { stopReplayImpl() }
    fun toggleSound() = playerTransition { toggleSoundImpl() }

    private var transitionDepth = 0
    private var saveRequested = false
    private fun <T> transition(action: () -> T): T {
        check(android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) { "Game actions must run on the UI thread" }
        if (transitionDepth > 0) return action()
        transitionDepth++
        try {
            val result = Snapshot.withMutableSnapshot(action)
            if (saveRequested) persist()
            return result
        } finally { saveRequested = false; transitionDepth-- }
    }
    private fun save() {
        saveRequested = true
        if (transitionDepth == 0) { persist(); saveRequested = false }
    }
    private fun persist() {
        repository.save(SavedSession(freeGame, freeUsedHint, freeRewardClaimed, activity,
            activity?.takeIf { !it.quiz } ?: savedAdventure, stars, freeBest,
            stickers.toSet(), results.toList(), currentPlayer, completionRecords.toList(),
            adventureBest.toMap(), quizCompleted.toSet(), soundEnabled, tutorialSeen))
    }
    internal fun exitTutorialWithoutSavingForTests() = transition { tutorial.exit() }
    internal fun flushPersistenceForTests() { repository.flushForTests() }

}

fun label(column: Int) = ('A'.code + column).toChar().toString()

internal val stickerTitles = linkedMapOf(
    "first" to "第一次搬家", "complete3" to "三环小能手", "complete4" to "四环挑战者",
    "complete5" to "五环小能手", "complete6" to "六环小能手", "complete7" to "七环小能手",
    "independent3" to "三环独立完成", "independent4" to "四环独立完成",
    "independent5" to "五环独立完成", "independent6" to "六环独立完成", "independent7" to "七环独立完成",
    "shortest3" to "三环最短路线", "shortest4" to "四环最短路线",
    "shortest5" to "五环最短路线", "shortest6" to "六环最短路线", "shortest7" to "七环最短路线",
)
