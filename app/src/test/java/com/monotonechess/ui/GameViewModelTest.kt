package com.monotonechess.ui

import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.monotonechess.audio.MoveSoundEffect
import com.monotonechess.audio.MoveSoundPlayer
import com.monotonechess.data.InMemoryGameSettingsStore
import com.monotonechess.engine.ChessEngine
import com.monotonechess.engine.DifficultyLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `tap to move executes player move, triggers bot reply, and undo reverts both`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )
        vm.setDifficulty(DifficultyLevel.ELO_500)

        assertEquals(0, vm.uiState.value.plyCount)
        assertFalse(vm.uiState.value.canUndo)

        // Tap E2 to select White pawn
        vm.onSquareTap(Square.E2)
        assertEquals(Square.E2, vm.uiState.value.selectedSquare)
        assertTrue(Square.E4 in vm.uiState.value.legalTargets)

        // Tap E4 to play 1. e4
        vm.onSquareTap(Square.E4)
        advanceUntilIdle()

        // Bot should have replied -> 2 plies total, back to White's turn
        assertEquals(2, vm.uiState.value.plyCount)
        assertEquals(Side.WHITE, vm.uiState.value.sideToMove)
        assertEquals(Piece.WHITE_PAWN, vm.uiState.value.pieces[Square.E4])
        assertTrue(vm.uiState.value.canUndo)

        // Undo should revert both bot and player moves
        vm.undoLastTurn()
        assertEquals(0, vm.uiState.value.plyCount)
        assertEquals(Piece.WHITE_PAWN, vm.uiState.value.pieces[Square.E2])
        assertEquals(Side.WHITE, vm.uiState.value.sideToMove)
        assertFalse(vm.uiState.value.canUndo)
    }

    @Test
    fun `selecting Black starts game as Black and bot plays opening move`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )
        vm.setDifficulty(DifficultyLevel.ELO_500)

        vm.selectPlayerColor(PlayerColorChoice.BLACK)
        advanceUntilIdle()

        assertEquals(Side.BLACK, vm.uiState.value.playerSide)
        assertEquals(1, vm.uiState.value.plyCount)
        assertEquals(Side.BLACK, vm.uiState.value.sideToMove)
        assertFalse(vm.uiState.value.canUndo)
    }

    @Test
    fun `pawn promotion opens promotion dialog and promotes chosen piece`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(1)
        )
        vm.loadPositionForTesting("4k3/P7/8/8/8/8/8/4K3 w - - 0 1", Side.WHITE)

        vm.onSquareTap(Square.A7)
        vm.onSquareTap(Square.A8)

        val pending = vm.uiState.value.pendingPromotion
        assertTrue(pending != null && pending.from == Square.A7 && pending.to == Square.A8)

        vm.onPromotionSelected(Piece.WHITE_QUEEN)
        advanceUntilIdle()

        assertEquals(null, vm.uiState.value.pendingPromotion)
        assertEquals(Piece.WHITE_QUEEN, vm.uiState.value.pieces[Square.A8])
        assertEquals(2, vm.uiState.value.plyCount)
    }

    @Test
    fun `delivering checkmate sets game over status and shows modal`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false
        )
        vm.loadPositionForTesting("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1", Side.WHITE)

        vm.onSquareTap(Square.E1)
        vm.onSquareTap(Square.E8)

        assertEquals(GameStatus.Checkmate(Side.WHITE), vm.uiState.value.status)
        assertTrue(vm.uiState.value.showGameOverDialog)
        assertEquals("Checkmate — White wins", vm.uiState.value.statusText)

        vm.dismissGameOverDialog()
        assertFalse(vm.uiState.value.showGameOverDialog)
    }

    @Test
    fun `playing White with Bot going first lets Bot move first and handles undo`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )

        vm.startNewGame(
            newDifficulty = DifficultyLevel.ELO_500,
            colorChoice = PlayerColorChoice.WHITE,
            firstMoveChoice = FirstMoveChoice.BOT
        )
        advanceUntilIdle()

        assertEquals(Side.WHITE, vm.uiState.value.playerSide)
        assertEquals(1, vm.uiState.value.plyCount)
        assertEquals(Side.WHITE, vm.uiState.value.sideToMove)
        assertFalse(vm.uiState.value.canUndo)

        // Player moves E2 -> E4, Bot replies -> 3 plies
        vm.onSquareTap(Square.E2)
        vm.onSquareTap(Square.E4)
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.plyCount)
        assertTrue(vm.uiState.value.canUndo)

        // Undo reverts both Bot's reply and Player's move, keeping Bot's opening move
        vm.undoLastTurn()
        assertEquals(1, vm.uiState.value.plyCount)
        assertEquals(Side.WHITE, vm.uiState.value.sideToMove)
        assertFalse(vm.uiState.value.canUndo)
    }

    @Test
    fun `playing Black with You going first lets player move first`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )

        vm.startNewGame(
            newDifficulty = DifficultyLevel.ELO_500,
            colorChoice = PlayerColorChoice.BLACK,
            firstMoveChoice = FirstMoveChoice.YOU
        )
        advanceUntilIdle()

        assertEquals(Side.BLACK, vm.uiState.value.playerSide)
        assertEquals(0, vm.uiState.value.plyCount)
        assertEquals(Side.BLACK, vm.uiState.value.sideToMove)

        // Player (Black) plays E7 -> E5, Bot (White) replies -> 2 plies
        vm.onSquareTap(Square.E7)
        vm.onSquareTap(Square.E5)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.plyCount)
        assertEquals(Side.BLACK, vm.uiState.value.sideToMove)
        assertTrue(vm.uiState.value.canUndo)

        // Undo reverts back to ply 0 (player's first move)
        vm.undoLastTurn()
        assertEquals(0, vm.uiState.value.plyCount)
        assertEquals(Side.BLACK, vm.uiState.value.sideToMove)
        assertFalse(vm.uiState.value.canUndo)
    }

    private class RecordingMoveSoundPlayer : MoveSoundPlayer {
        val played = mutableListOf<MoveSoundEffect>()
        override fun play(effect: MoveSoundEffect) {
            played.add(effect)
        }
    }

    @Test
    fun `piece moves play move sound for player and bot, while undo plays no sound`() = runTest(testDispatcher) {
        val recorder = RecordingMoveSoundPlayer()
        val vm = GameViewModel(
            engine = ChessEngine(),
            soundPlayer = recorder,
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )
        vm.setDifficulty(DifficultyLevel.ELO_500)

        vm.onSquareTap(Square.E2)
        vm.onSquareTap(Square.E4)
        assertEquals(listOf(MoveSoundEffect.MOVE), recorder.played)

        advanceUntilIdle()
        assertEquals(2, recorder.played.size)
        assertEquals(MoveSoundEffect.MOVE, recorder.played[1])

        vm.undoLastTurn()
        assertEquals(2, recorder.played.size)
    }

    @Test
    fun `captures, castling, promotion, and check play distinct move sound effects`() = runTest(testDispatcher) {
        val recorder = RecordingMoveSoundPlayer()
        val vm = GameViewModel(
            engine = ChessEngine(),
            soundPlayer = recorder,
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(7)
        )

        // Capture
        vm.loadPositionForTesting("4k3/8/8/3p4/4P3/8/8/4K3 w - - 0 1", Side.WHITE)
        vm.onSquareTap(Square.E4)
        vm.onSquareTap(Square.D5)
        assertEquals(MoveSoundEffect.CAPTURE, recorder.played.last())

        // En passant capture
        recorder.played.clear()
        vm.loadPositionForTesting("4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", Side.WHITE)
        vm.onSquareTap(Square.E5)
        vm.onSquareTap(Square.D6)
        assertEquals(MoveSoundEffect.CAPTURE, recorder.played.last())

        // Castling
        recorder.played.clear()
        vm.loadPositionForTesting("4k3/8/8/8/8/8/8/4K2R w K - 0 1", Side.WHITE)
        vm.onSquareTap(Square.E1)
        vm.onSquareTap(Square.G1)
        assertEquals(MoveSoundEffect.CASTLE, recorder.played.last())

        // Non-checking promotion
        recorder.played.clear()
        vm.loadPositionForTesting("7k/P7/8/8/8/8/8/4K3 w - - 0 1", Side.WHITE)
        vm.onSquareTap(Square.A7)
        vm.onSquareTap(Square.A8)
        vm.onPromotionSelected(Piece.WHITE_KNIGHT)
        assertEquals(MoveSoundEffect.PROMOTION, recorder.played.last())

        // Check / Checkmate
        recorder.played.clear()
        vm.loadPositionForTesting("6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1", Side.WHITE)
        vm.onSquareTap(Square.E1)
        vm.onSquareTap(Square.E8)
        assertEquals(MoveSoundEffect.CHECK, recorder.played.last())
    }

    @Test
    fun `bot move waits before animating, animates glide, then commits move with sound and notation`() = runTest(testDispatcher) {
        val recorder = RecordingMoveSoundPlayer()
        val vm = GameViewModel(
            engine = ChessEngine(),
            soundPlayer = recorder,
            engineDispatcher = testDispatcher,
            enableHumanPacing = true,
            random = Random(42)
        )
        vm.setDifficulty(DifficultyLevel.ELO_500)

        vm.onSquareTap(Square.E2)
        vm.onSquareTap(Square.E4)

        // Immediately after player move: 1 ply committed, bot thinking, animation not started yet
        assertEquals(1, vm.uiState.value.plyCount)
        assertTrue(vm.uiState.value.isBotThinking)
        assertNull(vm.uiState.value.botMoveAnimation)
        assertEquals(1, recorder.played.size)

        // Advance past bot think delay into the animation glide window
        advanceTimeBy(GameViewModel.BOT_MAX_THINK_DELAY_MS + 50L)
        assertEquals(1, vm.uiState.value.plyCount)
        val anim = vm.uiState.value.botMoveAnimation
        assertNotNull(anim)
        assertEquals(Side.BLACK, anim!!.movingPiece.pieceSide)
        assertEquals(1, recorder.played.size)

        // Advance until animation lands and commits
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.plyCount)
        assertFalse(vm.uiState.value.isBotThinking)
        assertNull(vm.uiState.value.botMoveAnimation)
        assertEquals(anim.from, vm.uiState.value.lastMoveFrom)
        assertEquals(anim.to, vm.uiState.value.lastMoveTo)
        assertEquals("", vm.uiState.value.statusText)
        assertEquals(2, recorder.played.size)
    }

    @Test
    fun `undo during bot animation cancels animation and reverts player move`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = true,
            random = Random(42)
        )
        vm.setDifficulty(DifficultyLevel.ELO_500)

        vm.onSquareTap(Square.E2)
        vm.onSquareTap(Square.E4)
        advanceTimeBy(GameViewModel.BOT_MAX_THINK_DELAY_MS + 50L)
        assertNotNull(vm.uiState.value.botMoveAnimation)

        vm.undoLastTurn()
        advanceUntilIdle()

        assertEquals(0, vm.uiState.value.plyCount)
        assertNull(vm.uiState.value.botMoveAnimation)
        assertFalse(vm.uiState.value.isBotThinking)
        assertEquals(Piece.WHITE_PAWN, vm.uiState.value.pieces[Square.E2])
    }

    @Test
    fun `castling works via king-onto-rook tap, drag, rook-onto-king drag, and supports undo`() = runTest(testDispatcher) {
        val recorder = RecordingMoveSoundPlayer()
        val vm = GameViewModel(
            engine = ChessEngine(),
            soundPlayer = recorder,
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )

        // 1. Selecting White king highlights both eligible castling rooks; tapping H1 castles kingside
        vm.loadPositionForTesting("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1", Side.WHITE)
        vm.onSquareTap(Square.E1)
        assertEquals(setOf(Square.A1, Square.H1), vm.uiState.value.castleRookTargets)
        assertTrue(Square.G1 in vm.uiState.value.legalTargets)
        assertTrue(Square.C1 in vm.uiState.value.legalTargets)

        vm.onSquareTap(Square.H1)
        assertEquals(Piece.WHITE_KING, vm.uiState.value.pieces[Square.G1])
        assertEquals(Piece.WHITE_ROOK, vm.uiState.value.pieces[Square.F1])
        assertNull(vm.uiState.value.pieces[Square.E1])
        assertNull(vm.uiState.value.pieces[Square.H1])
        assertEquals(MoveSoundEffect.CASTLE, recorder.played.first())

        advanceUntilIdle()
        // Undo reverts bot reply + player castle and restores king, rook, and castling rights
        vm.undoLastTurn()
        assertEquals(Piece.WHITE_KING, vm.uiState.value.pieces[Square.E1])
        assertEquals(Piece.WHITE_ROOK, vm.uiState.value.pieces[Square.H1])
        vm.onSquareTap(Square.E1)
        assertEquals(setOf(Square.A1, Square.H1), vm.uiState.value.castleRookTargets)

        // 2. Drag King onto A1 rook castles queenside
        recorder.played.clear()
        vm.loadPositionForTesting("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1", Side.WHITE)
        vm.onDragDrop(Square.E1, Square.A1)
        assertEquals(Piece.WHITE_KING, vm.uiState.value.pieces[Square.C1])
        assertEquals(Piece.WHITE_ROOK, vm.uiState.value.pieces[Square.D1])
        assertEquals(MoveSoundEffect.CASTLE, recorder.played.first())

        // 3. Drag Rook onto King castles kingside
        recorder.played.clear()
        vm.loadPositionForTesting("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1", Side.WHITE)
        vm.onDragDrop(Square.H1, Square.E1)
        assertEquals(Piece.WHITE_KING, vm.uiState.value.pieces[Square.G1])
        assertEquals(Piece.WHITE_ROOK, vm.uiState.value.pieces[Square.F1])
        assertEquals(MoveSoundEffect.CASTLE, recorder.played.first())

        // 4. Tapping Rook then tapping King switches selection to King (does not accidentally castle)
        vm.loadPositionForTesting("4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1", Side.WHITE)
        vm.onSquareTap(Square.H1)
        assertEquals(Square.H1, vm.uiState.value.selectedSquare)
        vm.onSquareTap(Square.E1)
        assertEquals(Square.E1, vm.uiState.value.selectedSquare)
        assertEquals(Piece.WHITE_KING, vm.uiState.value.pieces[Square.E1])
        assertEquals(Piece.WHITE_ROOK, vm.uiState.value.pieces[Square.H1])

        // 5. Black queenside castling via tap King -> Rook
        recorder.played.clear()
        vm.loadPositionForTesting("r3k2r/8/8/8/8/8/8/4K3 b kq - 0 1", Side.BLACK)
        vm.onSquareTap(Square.E8)
        assertEquals(setOf(Square.A8, Square.H8), vm.uiState.value.castleRookTargets)
        vm.onSquareTap(Square.A8)
        assertEquals(Piece.BLACK_KING, vm.uiState.value.pieces[Square.C8])
        assertEquals(Piece.BLACK_ROOK, vm.uiState.value.pieces[Square.D8])
        assertEquals(MoveSoundEffect.CASTLE, recorder.played.first())
    }

    @Test
    fun `castling is blocked when in check, passing through attack, or castling rights are absent`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false
        )

        // King in check from Black rook on e8 -> cannot castle
        vm.loadPositionForTesting("4r1k1/8/8/8/8/8/8/R3K2R w KQ - 0 1", Side.WHITE)
        vm.onSquareTap(Square.E1)
        assertTrue(vm.uiState.value.castleRookTargets.isEmpty())
        assertFalse(Square.G1 in vm.uiState.value.legalTargets)
        assertFalse(Square.C1 in vm.uiState.value.legalTargets)

        // F1 attacked by Black rook on f8 -> kingside blocked, queenside allowed
        vm.loadPositionForTesting("5rk1/8/8/8/8/8/8/R3K2R w KQ - 0 1", Side.WHITE)
        vm.onSquareTap(Square.E1)
        assertEquals(setOf(Square.A1), vm.uiState.value.castleRookTargets)
        assertFalse(Square.G1 in vm.uiState.value.legalTargets)
        assertTrue(Square.C1 in vm.uiState.value.legalTargets)

        // No castling rights -> dragging king onto rook does nothing
        vm.loadPositionForTesting("4k3/8/8/8/8/8/8/R3K2R w - - 0 1", Side.WHITE)
        vm.onDragDrop(Square.E1, Square.H1)
        assertEquals(Piece.WHITE_KING, vm.uiState.value.pieces[Square.E1])
        assertEquals(Piece.WHITE_ROOK, vm.uiState.value.pieces[Square.H1])
    }

    @Test
    fun `updating settings preserves current game and applies on next startNewGame`() = runTest(testDispatcher) {
        val vm = GameViewModel(
            engine = ChessEngine(),
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )
        assertEquals(DifficultyLevel.ELO_550, vm.uiState.value.difficulty)
        vm.setDifficulty(DifficultyLevel.ELO_500)

        vm.onSquareTap(Square.E2)
        vm.onSquareTap(Square.E4)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.plyCount)
        assertEquals(Side.WHITE, vm.uiState.value.playerSide)

        // Update settings for future new games without resetting the active board
        vm.updateGameSettings(
            newDifficulty = DifficultyLevel.ELO_700,
            colorChoice = PlayerColorChoice.BLACK,
            firstMoveChoice = FirstMoveChoice.BOT
        )
        assertEquals(2, vm.uiState.value.plyCount)
        assertEquals(Side.WHITE, vm.uiState.value.playerSide)
        assertEquals(DifficultyLevel.ELO_700, vm.uiState.value.difficulty)
        assertEquals(PlayerColorChoice.BLACK, vm.uiState.value.selectedColorChoice)
        assertEquals(FirstMoveChoice.BOT, vm.uiState.value.selectedFirstMoveChoice)

        // New Game immediately starts a fresh game using the saved settings
        vm.startNewGame()
        advanceUntilIdle()
        assertEquals(Side.BLACK, vm.uiState.value.playerSide)
        assertEquals(1, vm.uiState.value.plyCount)
        assertEquals(Side.BLACK, vm.uiState.value.sideToMove)
    }

    @Test
    fun `saved settings persist and initialize the next GameViewModel instance`() = runTest(testDispatcher) {
        val store = InMemoryGameSettingsStore()

        val firstVm = GameViewModel(
            engine = ChessEngine(),
            settingsStore = store,
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )
        firstVm.updateGameSettings(
            newDifficulty = DifficultyLevel.ELO_650,
            colorChoice = PlayerColorChoice.BLACK,
            firstMoveChoice = FirstMoveChoice.BOT
        )

        // Simulate an app restart with a fresh ViewModel reading from the same store
        val restartedVm = GameViewModel(
            engine = ChessEngine(),
            settingsStore = store,
            engineDispatcher = testDispatcher,
            enableHumanPacing = false,
            random = Random(42)
        )
        advanceUntilIdle()

        assertEquals(DifficultyLevel.ELO_650, restartedVm.uiState.value.difficulty)
        assertEquals(PlayerColorChoice.BLACK, restartedVm.uiState.value.selectedColorChoice)
        assertEquals(FirstMoveChoice.BOT, restartedVm.uiState.value.selectedFirstMoveChoice)
        assertEquals(Side.BLACK, restartedVm.uiState.value.playerSide)
        assertEquals(1, restartedVm.uiState.value.plyCount)
        assertEquals(Side.BLACK, restartedVm.uiState.value.sideToMove)
    }
}
