package com.monotonechess.engine

import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluatorTest {

    @Test
    fun `starting position evaluates symmetrically to zero`() {
        val board = Board()
        assertEquals(0, Evaluator.evaluate(board))
    }

    @Test
    fun `material advantage is reflected relative to side to move`() {
        val whiteToMove = Board()
        whiteToMove.loadFromFen("4k3/8/8/8/8/8/8/3QK3 w - - 0 1")
        assertTrue(Evaluator.evaluate(whiteToMove) > 850)

        val blackToMove = Board()
        blackToMove.loadFromFen("4k3/8/8/8/8/8/8/3QK3 b - - 0 1")
        assertTrue(Evaluator.evaluate(blackToMove) < -850)
    }

    @Test
    fun `endgame king centralization is rewarded`() {
        val centralKing = Board()
        centralKing.loadFromFen("8/8/8/8/4K3/8/8/7k w - - 0 1")

        val cornerKing = Board()
        cornerKing.loadFromFen("8/8/8/8/8/8/8/K6k w - - 0 1")

        assertTrue(
            "Expected centralized endgame king to score higher than corner king",
            Evaluator.evaluate(centralKing) > Evaluator.evaluate(cornerKing)
        )
    }
}
