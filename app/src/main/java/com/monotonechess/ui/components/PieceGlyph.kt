package com.monotonechess.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.github.bhlangonijr.chesslib.Piece
import com.monotonechess.ui.theme.MonotoneColors
import com.monotonechess.ui.theme.PecitaFontFamily

/**
 * Maps chesslib [Piece] values to standard Unicode chess glyphs rendered in the Pecita font.
 * White uses outline glyphs (♔♕♖♗♘♙) and Black uses filled glyphs (♚♛♜♝♞♟).
 */
fun Piece.toUnicodeGlyph(): String = when (this) {
    Piece.WHITE_KING -> "\u2654"   // ♔
    Piece.WHITE_QUEEN -> "\u2655"  // ♕
    Piece.WHITE_ROOK -> "\u2656"   // ♖
    Piece.WHITE_BISHOP -> "\u2657" // ♗
    Piece.WHITE_KNIGHT -> "\u2658" // ♘
    Piece.WHITE_PAWN -> "\u2659"   // ♙
    Piece.BLACK_KING -> "\u265A"   // ♚
    Piece.BLACK_QUEEN -> "\u265B"  // ♛
    Piece.BLACK_ROOK -> "\u265C"   // ♜
    Piece.BLACK_BISHOP -> "\u265D" // ♝
    Piece.BLACK_KNIGHT -> "\u265E" // ♞
    Piece.BLACK_PAWN -> "\u265F"   // ♟
    Piece.NONE -> ""
}

@Composable
fun PecitaPieceText(
    piece: Piece,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = MonotoneColors.InkPrimary
) {
    val glyph = piece.toUnicodeGlyph()
    if (glyph.isEmpty()) return

    Text(
        text = glyph,
        modifier = modifier,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible,
        style = TextStyle(
            fontFamily = PecitaFontFamily,
            fontSize = fontSize,
            lineHeight = fontSize,
            textAlign = TextAlign.Center,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both
            )
        )
    )
}
