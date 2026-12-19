package com.monotonechess.engine

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.PieceType
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import com.monotonechess.data.OpeningBook
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure Kotlin chess engine using Negamax + Alpha-Beta pruning + MVV-LVA / check move ordering
 * + optional Quiescence search + human-like opening book & root evaluation noise.
 */
class ChessEngine(
    private val openingBook: OpeningBook = OpeningBook.EMPTY
) {

    companion object {
        private const val INFINITY = 1_000_000
        private const val MATE_SCORE = 30_000
        private const val MATE_THRESHOLD = 29_000
        private const val MAX_QUIESCENCE_DEPTH = 6
        private const val TIME_CHECK_MASK = 255
    }

    private var nodesVisited: Int = 0
    private var deadlineNanos: Long = Long.MAX_VALUE
    private var timeUp: Boolean = false

    /**
     * Selects the best move for the current side to move on [board].
     * Does not mutate [board].
     */
    fun chooseMove(
        board: Board,
        difficulty: DifficultyLevel,
        plyCount: Int,
        random: Random = Random.Default
    ): Move? {
        val legalMoves = board.legalMoves()
        if (legalMoves.isEmpty()) return null
        if (legalMoves.size == 1) return legalMoves[0]

        // 1. Opening book lookup within configured book depth
        if (plyCount < difficulty.bookDepthPlies) {
            val bookMove = openingBook.pickMove(board, random)
            if (bookMove != null) {
                return bookMove
            }
        }

        // Work on an isolated clone so aborting mid-search never corrupts UI state
        val searchBoard = board.clone()
        val startNanos = System.nanoTime()
        deadlineNanos = startNanos + difficulty.maxTimeMs * 1_000_000L
        nodesVisited = 0
        timeUp = false

        var bestMoveSoFar: Move = legalMoves[0]
        var lastCompletedScores: List<Pair<Move, Int>> = emptyList()

        // Iterative deepening from depth 1 up to difficulty.searchDepth
        for (depth in 1..difficulty.searchDepth) {
            if (depth > 1 && isTimeExpired()) break

            val orderedRoot = orderMoves(searchBoard, legalMoves, pvMove = bestMoveSoFar)
            val rootScores = ArrayList<Pair<Move, Int>>(orderedRoot.size)
            var bestScoreAtDepth = -INFINITY
            var bestMoveAtDepth = orderedRoot[0]
            var completedDepth = true

            // Keep an expanded alpha window at root when root noise is active so all
            // moves within 2 * rootNoiseCp of the best receive exact scores.
            val noiseMargin = difficulty.rootNoiseCp * 2

            for (move in orderedRoot) {
                if (depth > 1 && isTimeExpired()) {
                    completedDepth = false
                    break
                }

                searchBoard.doMove(move)
                val alphaFloor = if (bestScoreAtDepth > -INFINITY + noiseMargin + 100) {
                    (bestScoreAtDepth - noiseMargin - 1).coerceAtLeast(-INFINITY)
                } else {
                    -INFINITY
                }
                val score = -negamax(
                    board = searchBoard,
                    depth = depth - 1,
                    alpha = -INFINITY,
                    beta = -alphaFloor,
                    ply = 1,
                    useQuiescence = difficulty.useQuiescence
                )
                searchBoard.undoMove()

                if (timeUp && depth > 1) {
                    completedDepth = false
                    break
                }

                rootScores.add(move to score)
                if (score > bestScoreAtDepth) {
                    bestScoreAtDepth = score
                    bestMoveAtDepth = move
                }
            }

            if (completedDepth && rootScores.isNotEmpty()) {
                bestMoveSoFar = bestMoveAtDepth
                lastCompletedScores = rootScores

                // Stop early if we already found a forced checkmate
                if (bestScoreAtDepth >= MATE_THRESHOLD) {
                    return bestMoveAtDepth
                }
            } else {
                break
            }
        }

        if (lastCompletedScores.isEmpty()) {
            return bestMoveSoFar
        }

        return selectWithNoise(lastCompletedScores, difficulty.rootNoiseCp, random)
    }

    private fun selectWithNoise(
        scoredMoves: List<Pair<Move, Int>>,
        noiseCp: Int,
        random: Random
    ): Move {
        // Never blur a forced mate
        val topMove = scoredMoves.maxBy { it.second }
        if (noiseCp <= 0 || topMove.second >= MATE_THRESHOLD) {
            return topMove.first
        }

        var chosen = topMove.first
        var bestNoisyScore = Int.MIN_VALUE
        for ((move, rawScore) in scoredMoves) {
            // Avoid blundering into a forced mate if we have a non-mated alternative
            if (rawScore <= -MATE_THRESHOLD && topMove.second > -MATE_THRESHOLD) {
                continue
            }
            val jitter = random.nextInt(-noiseCp, noiseCp + 1)
            val noisyScore = rawScore + jitter
            if (noisyScore > bestNoisyScore) {
                bestNoisyScore = noisyScore
                chosen = move
            }
        }
        return chosen
    }

    private fun negamax(
        board: Board,
        depth: Int,
        alpha: Int,
        beta: Int,
        ply: Int,
        useQuiescence: Boolean
    ): Int {
        if ((++nodesVisited and TIME_CHECK_MASK) == 0 && System.nanoTime() >= deadlineNanos) {
            timeUp = true
            return 0
        }

        // Draw detection (repetition, 50-move, insufficient material)
        if (ply > 0 && (board.isRepetition || board.isInsufficientMaterial || board.halfMoveCounter >= 100)) {
            return 0
        }

        if (depth <= 0) {
            // Always recognize checkmate at leaf nodes (so mate-in-1 is found even at depth 1)
            if (board.isKingAttacked && board.legalMoves().isEmpty()) {
                return -(MATE_SCORE - ply)
            }
            return if (useQuiescence) {
                quiescence(board, alpha, beta, ply, 0)
            } else {
                Evaluator.evaluate(board)
            }
        }

        val legalMoves = board.legalMoves()
        if (legalMoves.isEmpty()) {
            return if (board.isKingAttacked) {
                -(MATE_SCORE - ply)
            } else {
                0 // Stalemate
            }
        }

        val ordered = orderMoves(board, legalMoves, pvMove = null)
        var currentAlpha = alpha
        var bestScore = -INFINITY

        for (move in ordered) {
            board.doMove(move)
            val score = -negamax(
                board = board,
                depth = depth - 1,
                alpha = -beta,
                beta = -currentAlpha,
                ply = ply + 1,
                useQuiescence = useQuiescence
            )
            board.undoMove()

            if (timeUp) return 0

            if (score > bestScore) {
                bestScore = score
            }
            if (score > currentAlpha) {
                currentAlpha = score
            }
            if (currentAlpha >= beta) {
                break
            }
        }

        return bestScore
    }

    private fun quiescence(
        board: Board,
        alpha: Int,
        beta: Int,
        ply: Int,
        qDepth: Int
    ): Int {
        if ((++nodesVisited and TIME_CHECK_MASK) == 0 && System.nanoTime() >= deadlineNanos) {
            timeUp = true
            return 0
        }

        val standPat = Evaluator.evaluate(board)
        if (standPat >= beta) {
            return beta
        }
        var currentAlpha = if (standPat > alpha) standPat else alpha

        if (qDepth >= MAX_QUIESCENCE_DEPTH) {
            return currentAlpha
        }

        val captures = board.pseudoLegalCaptures()
        if (captures.isEmpty()) {
            return currentAlpha
        }

        val orderedCaptures = orderMoves(board, captures, pvMove = null)
        for (move in orderedCaptures) {
            if (!board.isMoveLegal(move, false)) continue
            board.doMove(move)
            val score = -quiescence(board, -beta, -currentAlpha, ply + 1, qDepth + 1)
            board.undoMove()

            if (timeUp) return 0

            if (score >= beta) {
                return beta
            }
            if (score > currentAlpha) {
                currentAlpha = score
            }
        }

        return currentAlpha
    }

    /**
     * Orders moves for fast alpha-beta pruning:
     * 1. PV move from previous iteration
     * 2. Captures by MVV-LVA
     * 3. Promotions
     * 4. Direct checking candidates (fast geometric estimate)
     */
    private fun orderMoves(board: Board, moves: List<Move>, pvMove: Move?): List<Move> {
        if (moves.size <= 1) return moves

        val opponentSide = board.sideToMove.flip()
        val enemyKingSq = board.getKingSquare(opponentSide)
        val kingFile = if (enemyKingSq != Square.NONE) enemyKingSq.ordinal and 7 else -1
        val kingRank = if (enemyKingSq != Square.NONE) enemyKingSq.ordinal ushr 3 else -1

        return moves.sortedByDescending { move ->
            scoreMoveForOrdering(board, move, pvMove, kingFile, kingRank)
        }
    }

    private fun scoreMoveForOrdering(
        board: Board,
        move: Move,
        pvMove: Move?,
        enemyKingFile: Int,
        enemyKingRank: Int
    ): Int {
        if (pvMove != null && move == pvMove) {
            return 1_000_000
        }

        var score = 0
        val movingPiece = board.getPiece(move.from)
        val capturedPiece = board.getPiece(move.to)

        // MVV-LVA for captures (including en passant)
        if (capturedPiece != Piece.NONE) {
            val victim = Evaluator.pieceValue(capturedPiece.pieceType)
            val attacker = Evaluator.pieceValue(movingPiece.pieceType)
            score += 100_000 + victim * 10 - attacker
        } else if (movingPiece.pieceType == PieceType.PAWN && move.to == board.enPassant) {
            score += 100_000 + Evaluator.PAWN_VALUE * 10 - Evaluator.PAWN_VALUE
        }

        // Promotion bonus
        if (move.promotion != Piece.NONE) {
            score += 80_000 + Evaluator.pieceValue(move.promotion.pieceType)
        }

        // Lightweight O(1) direct check heuristic toward enemy king
        if (enemyKingFile >= 0) {
            val toOrd = move.to.ordinal
            val toFile = toOrd and 7
            val toRank = toOrd ushr 3
            val df = abs(toFile - enemyKingFile)
            val dr = abs(toRank - enemyKingRank)
            val effectiveType = if (move.promotion != Piece.NONE) {
                move.promotion.pieceType
            } else {
                movingPiece.pieceType
            }
            val givesDirectCheckCandidate = when (effectiveType) {
                PieceType.KNIGHT -> (df == 1 && dr == 2) || (df == 2 && dr == 1)
                PieceType.BISHOP -> df == dr && df > 0
                PieceType.ROOK -> (df == 0 || dr == 0) && (df + dr > 0)
                PieceType.QUEEN -> df == dr || df == 0 || dr == 0
                PieceType.PAWN -> {
                    val forward = if (board.sideToMove == Side.WHITE) 1 else -1
                    df == 1 && (enemyKingRank - toRank) == forward
                }
                else -> false
            }
            if (givesDirectCheckCandidate) {
                score += 20_000
            }
        }

        return score
    }

    private fun isTimeExpired(): Boolean {
        if (!timeUp && System.nanoTime() >= deadlineNanos) {
            timeUp = true
        }
        return timeUp
    }
}
