package com.monotonechess.data

import com.github.bhlangonijr.chesslib.Board
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class OpeningBookTest {

    private fun loadBundledBook(): OpeningBook {
        val candidates = listOf(
            File("src/main/assets/openings.json"),
            File("app/src/main/assets/openings.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not find openings.json in ${candidates.map { it.absolutePath }}")
        return OpeningBook.fromJson(file.readText())
    }

    @Test
    fun `bundled opening book contains rich coverage and every entry is strictly legal`() {
        val book = loadBundledBook()
        assertTrue(
            "Expected at least 100 opening positions, found ${book.positionCount}",
            book.positionCount >= 100
        )

        for ((simplifiedFen, bookMoves) in book.allEntries()) {
            val board = Board()
            // Reconstruct a valid full FEN with castling enabled so opening castling moves validate
            board.loadFromFen("$simplifiedFen KQkq - 0 1")
            val legalUcis = board.legalMoves().map { it.toString().lowercase() }.toSet()

            assertTrue("Position $simplifiedFen has no moves", bookMoves.isNotEmpty())
            for (bm in bookMoves) {
                assertTrue(
                    "Illegal book move '${bm.m}' in position '$simplifiedFen'. Legal: $legalUcis",
                    bm.m.lowercase() in legalUcis
                )
                assertTrue("Weight must be positive for ${bm.m}", bm.w > 0)
            }
        }
    }

    @Test
    fun `opening book covers major human openings and varies selection`() {
        val book = loadBundledBook()
        val startBoard = Board()

        // Verify variation on move 1 across seeds
        val firstMoves = (1..30).mapNotNull { seed ->
            book.pickMove(startBoard, Random(seed))?.toString()
        }.toSet()
        assertTrue("Expected varied first moves from opening book, got $firstMoves", firstMoves.size >= 2)

        // Check replies exist for Sicilian (1.e4 c5), French (1.e4 e6), Caro-Kann (1.e4 c6),
        // Scandinavian (1.e4 d5), Queen's Gambit (1.d4 d5 2.c4), Italian (1.e4 e5 2.Nf3 Nc6 3.Bc4)
        val lines = listOf(
            listOf("e2e4", "c7c5"),
            listOf("e2e4", "e7e6"),
            listOf("e2e4", "c7c6"),
            listOf("e2e4", "d7d5"),
            listOf("d2d4", "d7d5", "c2c4"),
            listOf("d2d4", "g8f6", "c2c4", "g7g6"),
            listOf("d2d4", "d7d5", "c1f4"),
            listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4")
        )
        for (line in lines) {
            val board = Board()
            for (uci in line) {
                val mv = board.legalMoves().first { it.toString().equals(uci, ignoreCase = true) }
                board.doMove(mv)
            }
            val reply = book.pickMove(board, Random(1))
            assertNotNull("Expected book reply after $line", reply)
        }
    }
}
