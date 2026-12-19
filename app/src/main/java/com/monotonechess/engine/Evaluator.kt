package com.monotonechess.engine

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side

/**
 * Static board evaluator using standard centipawn material values,
 * classic Piece-Square Tables (PSTs), and tapered endgame king centralization.
 *
 * Returns score in centipawns from the perspective of the side to move (Negamax).
 */
object Evaluator {

    const val PAWN_VALUE = 100
    const val KNIGHT_VALUE = 320
    const val BISHOP_VALUE = 330
    const val ROOK_VALUE = 500
    const val QUEEN_VALUE = 900
    const val KING_VALUE = 20000

    private const val BISHOP_PAIR_BONUS = 25
    private const val MAX_PHASE = 24

    fun pieceValue(type: PieceType?): Int = when (type) {
        PieceType.PAWN -> PAWN_VALUE
        PieceType.KNIGHT -> KNIGHT_VALUE
        PieceType.BISHOP -> BISHOP_VALUE
        PieceType.ROOK -> ROOK_VALUE
        PieceType.QUEEN -> QUEEN_VALUE
        PieceType.KING -> KING_VALUE
        else -> 0
    }

    // All PSTs are oriented from White's perspective:
    // index 0 = A8 ... index 7 = H8, index 56 = A1 ... index 63 = H1.
    private val PAWN_PST = intArrayOf(
        0,  0,  0,  0,  0,  0,  0,  0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
        5,  5, 10, 27, 27, 10,  5,  5,
        0,  0,  0, 24, 24,  0,  0,  0,
        5, -5,-10,  0,  0,-10, -5,  5,
        5, 10, 10,-20,-20, 10, 10,  5,
        0,  0,  0,  0,  0,  0,  0,  0
    )

    private val KNIGHT_PST = intArrayOf(
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,  0,  0,  0,  0,-20,-40,
        -30,  0, 10, 15, 15, 10,  0,-30,
        -30,  5, 15, 20, 20, 15,  5,-30,
        -30,  0, 15, 20, 20, 15,  0,-30,
        -30,  5, 10, 15, 15, 10,  5,-30,
        -40,-20,  0,  5,  5,  0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    )

    private val BISHOP_PST = intArrayOf(
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -10,  0,  5, 10, 10,  5,  0,-10,
        -10,  5,  5, 10, 10,  5,  5,-10,
        -10,  0, 10, 10, 10, 10,  0,-10,
        -10, 10, 10, 10, 10, 10, 10,-10,
        -10,  5,  0,  0,  0,  0,  5,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    )

    private val ROOK_PST = intArrayOf(
        0,  0,  0,  0,  0,  0,  0,  0,
        5, 10, 10, 10, 10, 10, 10,  5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        0,  0,  0,  5,  5,  0,  0,  0
    )

    private val QUEEN_PST = intArrayOf(
        -20,-10,-10, -5, -5,-10,-10,-20,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -10,  0,  5,  5,  5,  5,  0,-10,
        -5,  0,  5,  5,  5,  5,  0, -5,
        0,  0,  5,  5,  5,  5,  0, -5,
        -10,  5,  5,  5,  5,  5,  0,-10,
        -10,  0,  5,  0,  0,  0,  0,-10,
        -20,-10,-10, -5, -5,-10,-10,-20
    )

    private val KING_MG_PST = intArrayOf(
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -20,-30,-30,-40,-40,-30,-30,-20,
        -10,-20,-20,-20,-20,-20,-20,-10,
        20, 20,  0,  0,  0,  0, 20, 20,
        20, 30, 10,  0,  0, 10, 30, 20
    )

    private val KING_EG_PST = intArrayOf(
        -50,-40,-30,-20,-20,-30,-40,-50,
        -30,-20,-10,  0,  0,-10,-20,-30,
        -30,-10, 20, 30, 30, 20,-10,-30,
        -30,-10, 30, 40, 40, 30,-10,-30,
        -30,-10, 30, 40, 40, 30,-10,-30,
        -30,-10, 20, 30, 30, 20,-10,-30,
        -30,-30,  0,  0,  0,  0,-30,-30,
        -50,-30,-30,-30,-30,-30,-30,-50
    )

    /**
     * Converts a chesslib square index (0 = A1 .. 63 = H8) to a White-perspective PST index
     * (0 = A8 .. 63 = H1).
     */
    private fun whitePstIndex(sq: Int): Int {
        val rank = sq ushr 3
        val file = sq and 7
        return ((7 - rank) shl 3) or file
    }

    /**
     * Converts a chesslib square index (0 = A1 .. 63 = H8) to a Black-perspective PST index
     * (vertically mirrored so rank 8 is Black's home rank).
     */
    private fun blackPstIndex(sq: Int): Int {
        val rank = sq ushr 3
        val file = sq and 7
        return (rank shl 3) or file
    }

    /**
     * Evaluates the position in centipawns from the side-to-move's perspective.
     */
    fun evaluate(board: Board): Int {
        var score = 0
        var phase = 0

        // White Pawns
        var bb = board.getBitboard(Piece.WHITE_PAWN)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score += PAWN_VALUE + PAWN_PST[whitePstIndex(sq)]
            bb = bb and (bb - 1L)
        }

        // Black Pawns
        bb = board.getBitboard(Piece.BLACK_PAWN)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score -= PAWN_VALUE + PAWN_PST[blackPstIndex(sq)]
            bb = bb and (bb - 1L)
        }

        // White Knights
        bb = board.getBitboard(Piece.WHITE_KNIGHT)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score += KNIGHT_VALUE + KNIGHT_PST[whitePstIndex(sq)]
            phase += 1
            bb = bb and (bb - 1L)
        }

        // Black Knights
        bb = board.getBitboard(Piece.BLACK_KNIGHT)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score -= KNIGHT_VALUE + KNIGHT_PST[blackPstIndex(sq)]
            phase += 1
            bb = bb and (bb - 1L)
        }

        // White Bishops
        var whiteBishops = 0
        bb = board.getBitboard(Piece.WHITE_BISHOP)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score += BISHOP_VALUE + BISHOP_PST[whitePstIndex(sq)]
            phase += 1
            whiteBishops++
            bb = bb and (bb - 1L)
        }
        if (whiteBishops >= 2) score += BISHOP_PAIR_BONUS

        // Black Bishops
        var blackBishops = 0
        bb = board.getBitboard(Piece.BLACK_BISHOP)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score -= BISHOP_VALUE + BISHOP_PST[blackPstIndex(sq)]
            phase += 1
            blackBishops++
            bb = bb and (bb - 1L)
        }
        if (blackBishops >= 2) score -= BISHOP_PAIR_BONUS

        // White Rooks
        bb = board.getBitboard(Piece.WHITE_ROOK)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score += ROOK_VALUE + ROOK_PST[whitePstIndex(sq)]
            phase += 2
            bb = bb and (bb - 1L)
        }

        // Black Rooks
        bb = board.getBitboard(Piece.BLACK_ROOK)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score -= ROOK_VALUE + ROOK_PST[blackPstIndex(sq)]
            phase += 2
            bb = bb and (bb - 1L)
        }

        // White Queens
        bb = board.getBitboard(Piece.WHITE_QUEEN)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score += QUEEN_VALUE + QUEEN_PST[whitePstIndex(sq)]
            phase += 4
            bb = bb and (bb - 1L)
        }

        // Black Queens
        bb = board.getBitboard(Piece.BLACK_QUEEN)
        while (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            score -= QUEEN_VALUE + QUEEN_PST[blackPstIndex(sq)]
            phase += 4
            bb = bb and (bb - 1L)
        }

        val clampedPhase = phase.coerceIn(0, MAX_PHASE)
        val egPhase = MAX_PHASE - clampedPhase

        // White King (tapered middlegame -> endgame centralization)
        bb = board.getBitboard(Piece.WHITE_KING)
        if (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            val idx = whitePstIndex(sq)
            val kingScore = (KING_MG_PST[idx] * clampedPhase + KING_EG_PST[idx] * egPhase) / MAX_PHASE
            score += kingScore
        }

        // Black King (tapered middlegame -> endgame centralization)
        bb = board.getBitboard(Piece.BLACK_KING)
        if (bb != 0L) {
            val sq = java.lang.Long.numberOfTrailingZeros(bb)
            val idx = blackPstIndex(sq)
            val kingScore = (KING_MG_PST[idx] * clampedPhase + KING_EG_PST[idx] * egPhase) / MAX_PHASE
            score -= kingScore
        }

        return if (board.sideToMove == Side.WHITE) score else -score
    }
}
