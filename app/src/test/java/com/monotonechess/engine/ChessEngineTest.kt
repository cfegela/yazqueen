package com.monotonechess.engine

import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChessEngineTest {

    private val engine = ChessEngine()

    @Test
    fun `finds mate in 1 at 800, 1000, and 1200 Elo`() {
        val mateInOneFens = listOf(
            // White back-rank mate: Re8#
            "6k1/5ppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
            // White Queen mate: Qxf7#
            "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4",
            // Black back-rank mate: Ra1#
            "r5k1/5ppp/8/8/8/8/5PPP/6K1 b - - 0 1",
            // White smothered knight mate: Nf7#
            "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1"
        )

        val levels = listOf(
            DifficultyLevel.ELO_800,
            DifficultyLevel.ELO_1000,
            DifficultyLevel.ELO_1200
        )

        for (fen in mateInOneFens) {
            for (level in levels) {
                val board = Board()
                board.loadFromFen(fen)
                val move = engine.chooseMove(
                    board = board,
                    difficulty = level,
                    plyCount = 20,
                    random = Random(42)
                )
                assertNotNull("Expected move for $level on $fen", move)
                assertTrue("Move $move must be legal", board.legalMoves().contains(move))

                board.doMove(move)
                assertTrue(
                    "Expected mate-in-1 at ${level.elo} Elo for FEN $fen, got $move",
                    board.isMated
                )
            }
        }
    }

    @Test
    fun `returns legal moves within 1500ms from starting and midgame FENs`() {
        val fens = listOf(
            // Starting position
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            // Sharp Sicilian middlegame
            "r1bq1rk1/pp2bppp/2n1pn2/3p4/3P4/2NBPN2/PP3PPP/R1BQ1RK1 w - - 2 9",
            // Complex tactical Italian middlegame
            "r1bq1rk1/ppp2ppp/2np1n2/2b1p3/2B1P3/2PP1N2/PP3PPP/RNBQ1RK1 b - - 0 6",
            // Endgame
            "8/5pk1/6p1/3P4/8/2K5/8/8 w - - 0 40"
        )

        for (fen in fens) {
            for (level in DifficultyLevel.entries) {
                val board = Board()
                board.loadFromFen(fen)
                val fenBefore = board.fen

                val startMs = System.currentTimeMillis()
                val move = engine.chooseMove(
                    board = board,
                    difficulty = level,
                    plyCount = 20,
                    random = Random(123)
                )
                val elapsedMs = System.currentTimeMillis() - startMs

                assertNotNull("Engine returned null move for ${level.elo} on $fen", move)
                assertEquals("Engine must not mutate input board", fenBefore, board.fen)
                assertTrue(
                    "Move $move must be legal on $fen",
                    board.legalMoves().contains(move)
                )
                assertTrue(
                    "Engine at ${level.elo} Elo took ${elapsedMs}ms (> 1500ms cap) on $fen",
                    elapsedMs <= 1650L // 1500ms hard cap + minor JVM scheduling margin
                )
            }
        }
    }

    @Test
    fun `400 Elo produces varied moves across repeated runs from same position`() {
        val board = Board()
        board.loadFromFen("r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3")

        val chosenMoves = mutableSetOf<String>()
        for (seed in 1..25) {
            val move = engine.chooseMove(
                board = board,
                difficulty = DifficultyLevel.ELO_400,
                plyCount = 20, // Force search + root noise rather than opening book
                random = Random(seed)
            )
            assertNotNull(move)
            assertTrue(board.legalMoves().contains(move))
            chosenMoves.add(move.toString())
        }

        assertTrue(
            "Expected varied moves at 400 Elo across 25 runs, but only saw: $chosenMoves",
            chosenMoves.size >= 3
        )
    }

    @Test
    fun `quiescence avoids hanging queen on defended pawn capture`() {
        // White Queen on d4 can capture defended Black pawn on d6 (defended by c7/e7 pawns).
        // Quiescence should reject Qxd6 because cxd6 or exd6 wins the Queen.
        val board = Board()
        board.loadFromFen("4k3/2p1p3/3p4/8/3Q4/8/8/4K3 w - - 0 1")

        val move = engine.chooseMove(
            board = board,
            difficulty = DifficultyLevel.ELO_1200,
            plyCount = 20,
            random = Random(7)
        )
        assertNotNull(move)
        assertTrue(
            "1200 Elo with quiescence should not blunder queen with Qxd6",
            move.toString() != "d4d6"
        )
    }
}
