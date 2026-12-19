package com.monotonechess.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.monotonechess.audio.AndroidMoveSoundPlayer
import com.monotonechess.audio.MoveSoundEffect
import com.monotonechess.audio.MoveSoundPlayer
import com.monotonechess.audio.NoOpMoveSoundPlayer
import com.monotonechess.data.GameSettings
import com.monotonechess.data.GameSettingsStore
import com.monotonechess.data.InMemoryGameSettingsStore
import com.monotonechess.data.OpeningBook
import com.monotonechess.data.SharedPrefsGameSettingsStore
import com.monotonechess.engine.ChessEngine
import com.monotonechess.engine.DifficultyLevel
import com.monotonechess.engine.Evaluator
import kotlin.math.abs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

enum class PlayerColorChoice(val label: String) {
    WHITE("White"),
    BLACK("Black"),
    RANDOM("Random")
}

enum class FirstMoveChoice(val label: String) {
    YOU("You"),
    BOT("Bot"),
    RANDOM("Random")
}

sealed class GameStatus {
    data class InProgress(val inCheck: Boolean = false) : GameStatus()
    data class Checkmate(val winner: Side) : GameStatus()
    data object Stalemate : GameStatus()
    data object DrawRepetition : GameStatus()
    data object DrawInsufficientMaterial : GameStatus()
    data object DrawFiftyMove : GameStatus()

    val isGameOver: Boolean
        get() = this !is InProgress
}

data class PendingPromotion(
    val from: Square,
    val to: Square,
    val side: Side
)

data class BotMoveAnimation(
    val id: Int,
    val from: Square,
    val to: Square,
    val movingPiece: Piece,
    val rookFrom: Square? = null,
    val rookTo: Square? = null,
    val rookPiece: Piece? = null,
    val durationMs: Int = GameViewModel.BOT_MOVE_ANIMATION_DURATION_MS
)

data class GameUiState(
    val pieces: Map<Square, Piece> = emptyMap(),
    val sideToMove: Side = Side.WHITE,
    val playerSide: Side = Side.WHITE,
    val selectedColorChoice: PlayerColorChoice = PlayerColorChoice.WHITE,
    val selectedFirstMoveChoice: FirstMoveChoice = FirstMoveChoice.YOU,
    val difficulty: DifficultyLevel = DifficultyLevel.ELO_550,
    val selectedSquare: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val castleRookTargets: Set<Square> = emptySet(),
    val lastMoveFrom: Square? = null,
    val lastMoveTo: Square? = null,
    val lastMoveWasCastle: Boolean = false,
    val botMoveAnimation: BotMoveAnimation? = null,
    val checkedKingSquare: Square? = null,
    val isBotThinking: Boolean = false,
    val status: GameStatus = GameStatus.InProgress(false),
    val showGameOverDialog: Boolean = false,
    val pendingPromotion: PendingPromotion? = null,
    val capturedByWhite: List<Piece> = emptyList(),
    val capturedByBlack: List<Piece> = emptyList(),
    val canUndo: Boolean = false,
    val plyCount: Int = 0
) {
    val isPlayerTurn: Boolean
        get() = !status.isGameOver && !isBotThinking && botMoveAnimation == null && sideToMove == playerSide

    val statusText: String
        get() = when (val s = status) {
            is GameStatus.Checkmate -> {
                val winner = if (s.winner == Side.WHITE) "White" else "Black"
                "Checkmate — $winner wins"
            }
            GameStatus.Stalemate -> "Stalemate — Draw"
            GameStatus.DrawRepetition -> "Draw — Threefold repetition"
            GameStatus.DrawInsufficientMaterial -> "Draw — Insufficient material"
            GameStatus.DrawFiftyMove -> "Draw — 50-move rule"
            is GameStatus.InProgress -> when {
                isBotThinking || botMoveAnimation != null -> "Thinking..."
                s.inCheck -> "Check"
                sideToMove == playerSide -> ""
                else -> "Thinking..."
            }
        }
}

private data class MoveRecord(
    val move: Move,
    val capturedPiece: Piece,
    val isCastle: Boolean = false
)

class GameViewModel(
    private val engine: ChessEngine,
    private val soundPlayer: MoveSoundPlayer = NoOpMoveSoundPlayer,
    private val settingsStore: GameSettingsStore = InMemoryGameSettingsStore(),
    private val engineDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val enableHumanPacing: Boolean = true,
    private val random: Random = Random.Default
) : ViewModel() {

    private val initialSettings = settingsStore.load()

    private var board = Board()
    private val history = ArrayList<MoveRecord>()
    private var botJob: Job? = null

    private var playerSide: Side = Side.WHITE
    private var firstMover: Side = Side.WHITE
    private var selectedColorChoice: PlayerColorChoice = initialSettings.colorChoice
    private var selectedFirstMoveChoice: FirstMoveChoice = initialSettings.firstMoveChoice
    private var difficulty: DifficultyLevel = initialSettings.difficulty
    private var selectedSquare: Square? = null
    private var legalTargets: Set<Square> = emptySet()
    private var castleRookTargets: Set<Square> = emptySet()
    private var isBotThinking: Boolean = false
    private var botMoveAnimation: BotMoveAnimation? = null
    private var nextAnimationId: Int = 0
    private var showGameOverDialog: Boolean = false
    private var pendingPromotion: PendingPromotion? = null

    private val _uiState = MutableStateFlow(buildUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        startNewGame()
    }

    fun setDifficulty(level: DifficultyLevel) {
        if (difficulty == level) return
        difficulty = level
        persistSettings()
        publishState()
    }

    fun selectPlayerColor(choice: PlayerColorChoice) {
        selectedColorChoice = choice
        selectedFirstMoveChoice = when (choice) {
            PlayerColorChoice.WHITE -> FirstMoveChoice.YOU
            PlayerColorChoice.BLACK -> FirstMoveChoice.BOT
            PlayerColorChoice.RANDOM -> FirstMoveChoice.RANDOM
        }
        persistSettings()
        startNewGame()
    }

    fun updateGameSettings(
        newDifficulty: DifficultyLevel,
        colorChoice: PlayerColorChoice,
        firstMoveChoice: FirstMoveChoice
    ) {
        difficulty = newDifficulty
        selectedColorChoice = colorChoice
        selectedFirstMoveChoice = firstMoveChoice
        persistSettings()
        publishState()
    }

    fun startNewGame(
        newDifficulty: DifficultyLevel,
        colorChoice: PlayerColorChoice,
        firstMoveChoice: FirstMoveChoice = when (colorChoice) {
            PlayerColorChoice.WHITE -> FirstMoveChoice.YOU
            PlayerColorChoice.BLACK -> FirstMoveChoice.BOT
            PlayerColorChoice.RANDOM -> FirstMoveChoice.RANDOM
        }
    ) {
        difficulty = newDifficulty
        selectedColorChoice = colorChoice
        selectedFirstMoveChoice = firstMoveChoice
        persistSettings()
        startNewGame()
    }

    private fun persistSettings() {
        settingsStore.save(
            GameSettings(
                difficulty = difficulty,
                colorChoice = selectedColorChoice,
                firstMoveChoice = selectedFirstMoveChoice
            )
        )
    }

    fun startNewGame() {
        botJob?.cancel()
        botJob = null

        history.clear()
        selectedSquare = null
        legalTargets = emptySet()
        castleRookTargets = emptySet()
        isBotThinking = false
        botMoveAnimation = null
        showGameOverDialog = false
        pendingPromotion = null

        playerSide = when (selectedColorChoice) {
            PlayerColorChoice.WHITE -> Side.WHITE
            PlayerColorChoice.BLACK -> Side.BLACK
            PlayerColorChoice.RANDOM -> if (random.nextBoolean()) Side.WHITE else Side.BLACK
        }
        firstMover = when (selectedFirstMoveChoice) {
            FirstMoveChoice.YOU -> playerSide
            FirstMoveChoice.BOT -> playerSide.flip()
            FirstMoveChoice.RANDOM -> if (random.nextBoolean()) playerSide else playerSide.flip()
        }

        board = Board()
        if (firstMover == Side.BLACK) {
            board.loadFromFen(BLACK_FIRST_STARTING_FEN)
        }

        publishState()

        if (board.sideToMove != playerSide) {
            triggerBotMove()
        }
    }

    fun dismissGameOverDialog() {
        showGameOverDialog = false
        publishState()
    }

    internal fun loadPositionForTesting(fen: String, side: Side = Side.WHITE) {
        botJob?.cancel()
        botJob = null
        board = Board()
        board.loadFromFen(fen)
        history.clear()
        playerSide = side
        firstMover = board.sideToMove
        selectedSquare = null
        legalTargets = emptySet()
        castleRookTargets = emptySet()
        isBotThinking = false
        botMoveAnimation = null
        showGameOverDialog = false
        pendingPromotion = null
        publishState()
    }

    fun onSquareTap(square: Square) {
        val currentStatus = evaluateGameStatus()
        if (currentStatus.isGameOver || isBotThinking || board.sideToMove != playerSide) {
            return
        }
        if (pendingPromotion != null) return

        val currentlySelected = selectedSquare
        if (currentlySelected != null) {
            if (square == currentlySelected) {
                clearSelection()
                return
            }
            if (square in legalTargets || square in castleRookTargets) {
                attemptPlayerMove(currentlySelected, square, allowRookOntoKing = false)
                return
            }
        }

        // Otherwise try selecting a friendly piece on the tapped square
        selectSquareIfFriendly(square)
    }

    fun onDragStart(square: Square) {
        val currentStatus = evaluateGameStatus()
        if (currentStatus.isGameOver || isBotThinking || board.sideToMove != playerSide) {
            return
        }
        if (pendingPromotion != null) return
        selectSquareIfFriendly(square)
    }

    fun onDragDrop(from: Square, to: Square) {
        val currentStatus = evaluateGameStatus()
        if (currentStatus.isGameOver || isBotThinking || board.sideToMove != playerSide) {
            return
        }
        if (pendingPromotion != null) return

        val castleMove = resolveCastleMove(from, to, allowRookOntoKing = true)
        if (castleMove != null) {
            attemptPlayerMove(from, to, allowRookOntoKing = true)
            return
        }

        val matchingMoves = board.legalMoves().filter { it.from == from && it.to == to }
        if (matchingMoves.isEmpty()) {
            // Keep selection if user dropped on an invalid square
            return
        }
        attemptPlayerMove(from, to, allowRookOntoKing = false)
    }

    fun onPromotionSelected(promotionPiece: Piece) {
        val pending = pendingPromotion ?: return
        pendingPromotion = null

        val matchingMove = board.legalMoves().firstOrNull {
            it.from == pending.from && it.to == pending.to && it.promotion == promotionPiece
        }
        if (matchingMove != null) {
            commitMove(matchingMove)
            val statusAfter = evaluateGameStatus()
            if (statusAfter.isGameOver) {
                showGameOverDialog = true
                publishState()
            } else {
                publishState()
                triggerBotMove()
            }
        } else {
            publishState()
        }
    }

    fun onPromotionDismissed() {
        pendingPromotion = null
        clearSelection()
    }

    fun undoLastTurn() {
        if (pendingPromotion != null) {
            pendingPromotion = null
        }

        if (isBotThinking || botMoveAnimation != null) {
            botJob?.cancel()
            botJob = null
            isBotThinking = false
            botMoveAnimation = null
            if (history.isNotEmpty()) {
                undoOnePly()
            }
            clearSelection()
            return
        }

        val currentStatus = evaluateGameStatus()
        val botMovedFirst = firstMover != playerSide
        val pliesToUndo = when {
            board.sideToMove != playerSide && history.isNotEmpty() -> 1
            !botMovedFirst && history.size >= 2 -> 2
            botMovedFirst && history.size >= 3 -> 2
            else -> 0
        }

        if (pliesToUndo == 0) return

        repeat(pliesToUndo) {
            undoOnePly()
        }
        if (currentStatus.isGameOver) {
            showGameOverDialog = false
        }
        selectedSquare = null
        legalTargets = emptySet()
        castleRookTargets = emptySet()
        publishState()
    }

    private fun selectSquareIfFriendly(square: Square) {
        val piece = board.getPiece(square)
        if (piece != Piece.NONE && piece.pieceSide == playerSide) {
            val movesFromSquare = board.legalMoves().filter { it.from == square }
            val targets = movesFromSquare.map { it.to }.toSet()
            val rookTargets = if (piece.pieceType == PieceType.KING) {
                movesFromSquare
                    .asSequence()
                    .filter { isKingCastleMove(piece, it) }
                    .mapNotNull { castleRookSourceSquare(it.to) }
                    .toSet()
            } else {
                emptySet()
            }
            selectedSquare = square
            legalTargets = targets
            castleRookTargets = rookTargets
        } else {
            selectedSquare = null
            legalTargets = emptySet()
            castleRookTargets = emptySet()
        }
        publishState()
    }

    private fun clearSelection() {
        selectedSquare = null
        legalTargets = emptySet()
        castleRookTargets = emptySet()
        publishState()
    }

    private fun attemptPlayerMove(
        from: Square,
        to: Square,
        allowRookOntoKing: Boolean = false
    ) {
        val castleMove = resolveCastleMove(from, to, allowRookOntoKing = allowRookOntoKing)
        if (castleMove != null) {
            commitMove(castleMove)
            val statusAfter = evaluateGameStatus()
            if (statusAfter.isGameOver) {
                showGameOverDialog = true
                publishState()
            } else {
                publishState()
                triggerBotMove()
            }
            return
        }

        val matchingMoves = board.legalMoves().filter { it.from == from && it.to == to }
        if (matchingMoves.isEmpty()) {
            clearSelection()
            return
        }

        if (matchingMoves.any { it.promotion != Piece.NONE }) {
            pendingPromotion = PendingPromotion(from = from, to = to, side = playerSide)
            selectedSquare = null
            legalTargets = emptySet()
            castleRookTargets = emptySet()
            publishState()
            return
        }

        commitMove(matchingMoves.first())
        val statusAfter = evaluateGameStatus()
        if (statusAfter.isGameOver) {
            showGameOverDialog = true
            publishState()
        } else {
            publishState()
            triggerBotMove()
        }
    }

    private fun isKingCastleMove(movingPiece: Piece, move: Move): Boolean {
        return movingPiece.pieceType == PieceType.KING &&
            abs(move.from.file.ordinal - move.to.file.ordinal) == 2
    }

    private fun castleRookSourceSquare(kingDestination: Square): Square? = when (kingDestination) {
        Square.G1 -> Square.H1
        Square.C1 -> Square.A1
        Square.G8 -> Square.H8
        Square.C8 -> Square.A8
        else -> null
    }

    /**
     * Resolves any legal player castling gesture:
     * - King -> 2 squares (e1->g1, e1->c1, e8->g8, e8->c8)
     * - King -> own castling Rook (e1->h1, e1->a1, e8->h8, e8->a8)
     * - Own castling Rook -> King (when [allowRookOntoKing] is true, e.g. drag-and-drop)
     */
    private fun resolveCastleMove(
        from: Square,
        to: Square,
        allowRookOntoKing: Boolean
    ): Move? {
        val fromPiece = board.getPiece(from)
        val toPiece = board.getPiece(to)
        if (fromPiece == Piece.NONE || fromPiece.pieceSide != playerSide) return null

        val targetKingDest: Pair<Square, Square>? = when {
            // Standard 2-square king move
            fromPiece.pieceType == PieceType.KING &&
                abs(from.file.ordinal - to.file.ordinal) == 2 -> from to to

            // King onto friendly castling rook
            fromPiece.pieceType == PieceType.KING &&
                toPiece.pieceType == PieceType.ROOK &&
                toPiece.pieceSide == playerSide -> when (from to to) {
                Square.E1 to Square.H1 -> Square.E1 to Square.G1
                Square.E1 to Square.A1 -> Square.E1 to Square.C1
                Square.E8 to Square.H8 -> Square.E8 to Square.G8
                Square.E8 to Square.A8 -> Square.E8 to Square.C8
                else -> null
            }

            // Friendly castling rook dragged onto king
            allowRookOntoKing &&
                fromPiece.pieceType == PieceType.ROOK &&
                toPiece.pieceType == PieceType.KING &&
                toPiece.pieceSide == playerSide -> when (from to to) {
                Square.H1 to Square.E1 -> Square.E1 to Square.G1
                Square.A1 to Square.E1 -> Square.E1 to Square.C1
                Square.H8 to Square.E8 -> Square.E8 to Square.G8
                Square.A8 to Square.E8 -> Square.E8 to Square.C8
                else -> null
            }

            else -> null
        }

        val (kingFrom, kingTo) = targetKingDest ?: return null
        return board.legalMoves().firstOrNull { it.from == kingFrom && it.to == kingTo }
    }

    private fun triggerBotMove() {
        botJob?.cancel()
        botMoveAnimation = null
        isBotThinking = true
        publishState()

        val boardSnapshot = board.clone()
        val activeDifficulty = difficulty
        val currentPly = history.size

        botJob = viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            val chosenMove = withContext(engineDispatcher) {
                engine.chooseMove(
                    board = boardSnapshot,
                    difficulty = activeDifficulty,
                    plyCount = currentPly,
                    random = random
                )
            }

            if (enableHumanPacing) {
                val targetDelayMs = random.nextLong(BOT_MIN_THINK_DELAY_MS, BOT_MAX_THINK_DELAY_MS + 1L)
                val elapsedMs = System.currentTimeMillis() - startMs
                val remainingMs = targetDelayMs - elapsedMs
                if (remainingMs > 0L) {
                    delay(remainingMs)
                }
            }

            if (chosenMove != null && board.legalMoves().contains(chosenMove)) {
                if (enableHumanPacing) {
                    botMoveAnimation = buildBotMoveAnimation(chosenMove)
                    publishState()
                    delay(BOT_MOVE_ANIMATION_DURATION_MS.toLong() + BOT_MOVE_ANIMATION_SETTLE_MS)
                }

                botMoveAnimation = null
                isBotThinking = false
                commitMove(chosenMove)
                val isOver = evaluateGameStatus().isGameOver
                if (isOver && enableHumanPacing) {
                    publishState()
                    delay(GAME_OVER_DIALOG_DELAY_MS)
                    showGameOverDialog = true
                } else if (isOver) {
                    showGameOverDialog = true
                }
            } else {
                botMoveAnimation = null
                isBotThinking = false
            }
            publishState()
        }
    }

    private fun buildBotMoveAnimation(move: Move): BotMoveAnimation {
        val movingPiece = board.getPiece(move.from)
        val isCastle = movingPiece.pieceType == PieceType.KING &&
            abs(move.from.file.ordinal - move.to.file.ordinal) == 2
        var rookFrom: Square? = null
        var rookTo: Square? = null
        var rookPiece: Piece? = null

        if (isCastle) {
            when (move.to) {
                Square.G1 -> {
                    rookFrom = Square.H1
                    rookTo = Square.F1
                    rookPiece = Piece.WHITE_ROOK
                }
                Square.C1 -> {
                    rookFrom = Square.A1
                    rookTo = Square.D1
                    rookPiece = Piece.WHITE_ROOK
                }
                Square.G8 -> {
                    rookFrom = Square.H8
                    rookTo = Square.F8
                    rookPiece = Piece.BLACK_ROOK
                }
                Square.C8 -> {
                    rookFrom = Square.A8
                    rookTo = Square.D8
                    rookPiece = Piece.BLACK_ROOK
                }
                else -> Unit
            }
        }

        return BotMoveAnimation(
            id = ++nextAnimationId,
            from = move.from,
            to = move.to,
            movingPiece = movingPiece,
            rookFrom = rookFrom,
            rookTo = rookTo,
            rookPiece = rookPiece,
            durationMs = BOT_MOVE_ANIMATION_DURATION_MS
        )
    }

    private fun commitMove(move: Move) {
        val movingPiece = board.getPiece(move.from)
        val directCapture = board.getPiece(move.to)
        val capturedPiece = when {
            directCapture != Piece.NONE -> directCapture
            movingPiece.pieceType == PieceType.PAWN && move.to == board.enPassant -> {
                if (movingPiece.pieceSide == Side.WHITE) Piece.BLACK_PAWN else Piece.WHITE_PAWN
            }
            else -> Piece.NONE
        }
        val isCastle = isKingCastleMove(movingPiece, move)
        val isPromotion = move.promotion != Piece.NONE

        board.doMove(move)
        history.add(MoveRecord(move = move, capturedPiece = capturedPiece, isCastle = isCastle))
        selectedSquare = null
        legalTargets = emptySet()
        castleRookTargets = emptySet()

        val soundEffect = when {
            board.isKingAttacked -> MoveSoundEffect.CHECK
            isPromotion -> MoveSoundEffect.PROMOTION
            isCastle -> MoveSoundEffect.CASTLE
            capturedPiece != Piece.NONE -> MoveSoundEffect.CAPTURE
            else -> MoveSoundEffect.MOVE
        }
        soundPlayer.play(soundEffect)
    }

    override fun onCleared() {
        super.onCleared()
        soundPlayer.release()
    }

    private fun undoOnePly() {
        if (history.isEmpty()) return
        history.removeAt(history.lastIndex)
        board.undoMove()
    }

    private fun evaluateGameStatus(): GameStatus {
        return when {
            board.isMated -> GameStatus.Checkmate(winner = board.sideToMove.flip())
            board.isStaleMate -> GameStatus.Stalemate
            board.isRepetition -> GameStatus.DrawRepetition
            board.isInsufficientMaterial -> GameStatus.DrawInsufficientMaterial
            board.halfMoveCounter >= 100 -> GameStatus.DrawFiftyMove
            else -> GameStatus.InProgress(inCheck = board.isKingAttacked)
        }
    }

    private fun computeCanUndo(): Boolean {
        val botMovedFirst = firstMover != playerSide
        return when {
            isBotThinking -> history.isNotEmpty()
            board.sideToMove != playerSide -> history.isNotEmpty()
            !botMovedFirst -> history.size >= 2
            else -> history.size >= 3
        }
    }

    private fun buildUiState(): GameUiState {
        val piecesMap = HashMap<Square, Piece>(32)
        for (idx in 0 until 64) {
            val sq = Square.squareAt(idx)
            val piece = board.getPiece(sq)
            if (piece != Piece.NONE) {
                piecesMap[sq] = piece
            }
        }

        val status = evaluateGameStatus()
        val lastRecord = history.lastOrNull()
        val checkedKing = if (board.isKingAttacked) {
            board.getKingSquare(board.sideToMove).takeIf { it != Square.NONE }
        } else {
            null
        }

        val capturedByWhite = history
            .asSequence()
            .map { it.capturedPiece }
            .filter { it != Piece.NONE && it.pieceSide == Side.BLACK }
            .sortedByDescending { Evaluator.pieceValue(it.pieceType) }
            .toList()

        val capturedByBlack = history
            .asSequence()
            .map { it.capturedPiece }
            .filter { it != Piece.NONE && it.pieceSide == Side.WHITE }
            .sortedByDescending { Evaluator.pieceValue(it.pieceType) }
            .toList()

        return GameUiState(
            pieces = piecesMap,
            sideToMove = board.sideToMove,
            playerSide = playerSide,
            selectedColorChoice = selectedColorChoice,
            selectedFirstMoveChoice = selectedFirstMoveChoice,
            difficulty = difficulty,
            selectedSquare = selectedSquare,
            legalTargets = legalTargets,
            castleRookTargets = castleRookTargets,
            lastMoveFrom = lastRecord?.move?.from,
            lastMoveTo = lastRecord?.move?.to,
            lastMoveWasCastle = lastRecord?.isCastle == true,
            botMoveAnimation = botMoveAnimation,
            checkedKingSquare = checkedKing,
            isBotThinking = isBotThinking,
            status = status,
            showGameOverDialog = showGameOverDialog,
            pendingPromotion = pendingPromotion,
            capturedByWhite = capturedByWhite,
            capturedByBlack = capturedByBlack,
            canUndo = computeCanUndo(),
            plyCount = history.size
        )
    }

    private fun publishState() {
        _uiState.value = buildUiState()
    }

    companion object {
        private const val BLACK_FIRST_STARTING_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR b KQkq - 0 1"
        internal const val BOT_MIN_THINK_DELAY_MS = 700L
        internal const val BOT_MAX_THINK_DELAY_MS = 1050L
        internal const val BOT_MOVE_ANIMATION_DURATION_MS = 360
        internal const val BOT_MOVE_ANIMATION_SETTLE_MS = 25L
        internal const val GAME_OVER_DIALOG_DELAY_MS = 450L

        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val book = OpeningBook.fromAssets(appContext.assets)
                    val engine = ChessEngine(openingBook = book)
                    val soundPlayer = AndroidMoveSoundPlayer(appContext)
                    val settingsStore = SharedPrefsGameSettingsStore(appContext)
                    return GameViewModel(
                        engine = engine,
                        soundPlayer = soundPlayer,
                        settingsStore = settingsStore
                    ) as T
                }
            }
    }
}
