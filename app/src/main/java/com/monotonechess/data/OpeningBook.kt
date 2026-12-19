package com.monotonechess.data

import android.content.res.AssetManager
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.move.Move
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

@Serializable
data class BookMove(
    val m: String,
    val w: Int
)

/**
 * Lightweight offline opening book keyed by simplified FEN (piece placement + side to move).
 * Selects a legal book move using weighted random sampling.
 */
class OpeningBook(
    private val entries: Map<String, List<BookMove>>
) {
    val positionCount: Int get() = entries.size

    fun getRawMoves(simplifiedFen: String): List<BookMove> =
        entries[simplifiedFen].orEmpty()

    fun allEntries(): Map<String, List<BookMove>> = entries

    fun pickMove(board: Board, random: Random = Random.Default): Move? {
        val key = simplifyFen(board.fen)
        val candidates = entries[key] ?: return null
        if (candidates.isEmpty()) return null

        val legalMoves = board.legalMoves()
        val legalByUci = HashMap<String, Move>(legalMoves.size)
        for (move in legalMoves) {
            legalByUci[move.toString().lowercase()] = move
        }

        val validCandidates = ArrayList<Pair<Move, Int>>(candidates.size)
        var totalWeight = 0
        for (candidate in candidates) {
            val move = legalByUci[candidate.m.lowercase()] ?: continue
            val weight = candidate.w.coerceAtLeast(1)
            validCandidates.add(move to weight)
            totalWeight += weight
        }

        if (validCandidates.isEmpty() || totalWeight <= 0) return null

        var roll = random.nextInt(totalWeight)
        for ((move, weight) in validCandidates) {
            roll -= weight
            if (roll < 0) return move
        }
        return validCandidates.last().first
    }

    companion object {
        val EMPTY = OpeningBook(emptyMap())

        private val json = Json { ignoreUnknownKeys = true }

        fun simplifyFen(fen: String): String {
            val firstSpace = fen.indexOf(' ')
            if (firstSpace < 0) return fen
            val secondSpace = fen.indexOf(' ', firstSpace + 1)
            return if (secondSpace < 0) fen else fen.substring(0, secondSpace)
        }

        fun fromJson(rawJson: String): OpeningBook {
            val parsed = json.decodeFromString<Map<String, List<BookMove>>>(rawJson)
            return OpeningBook(parsed)
        }

        fun fromAssets(assets: AssetManager, fileName: String = "openings.json"): OpeningBook {
            return runCatching {
                assets.open(fileName).bufferedReader().use { reader ->
                    fromJson(reader.readText())
                }
            }.getOrDefault(EMPTY)
        }
    }
}
