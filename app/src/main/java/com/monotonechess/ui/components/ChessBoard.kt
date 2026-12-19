package com.monotonechess.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.monotonechess.ui.theme.MonotoneColors
import kotlin.math.hypot
import kotlin.math.roundToInt

private val FILES = charArrayOf('a', 'b', 'c', 'd', 'e', 'f', 'g', 'h')

private fun squareAt(rankIndex: Int, fileIndex: Int): Square {
    // chesslib Square ordinals: 0 = A1 .. 7 = H1, 8 = A2 .. 63 = H8
    return Square.squareAt(rankIndex * 8 + fileIndex)
}

@Composable
fun ChessBoard(
    pieces: Map<Square, Piece>,
    isInteractive: Boolean,
    playerSide: Side,
    selectedSquare: Square?,
    legalTargets: Set<Square>,
    lastMoveFrom: Square?,
    lastMoveTo: Square?,
    checkedKingSquare: Square?,
    onSquareTap: (Square) -> Unit,
    onDragStart: (Square) -> Unit,
    onDragDrop: (from: Square, to: Square) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentPieces by rememberUpdatedState(pieces)
    val currentInteractive by rememberUpdatedState(isInteractive)
    val currentPlayerSide by rememberUpdatedState(playerSide)
    val currentOnTap by rememberUpdatedState(onSquareTap)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDrop by rememberUpdatedState(onDragDrop)

    val isBlackBottom = playerSide == Side.BLACK

    var draggingFrom by remember { mutableStateOf<Square?>(null) }
    var draggingPiece by remember { mutableStateOf<Piece?>(null) }
    var dragPointerOffset by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .border(1.5.dp, MonotoneColors.BoardBorder)
            .background(MonotoneColors.LightSquare)
    ) {
        val boardSizeDp = maxWidth
        val squareSizeDp = boardSizeDp / 8f
        val density = LocalDensity.current
        val boardSizePx = with(density) { boardSizeDp.toPx() }
        val squareSizePx = boardSizePx / 8f
        // Dynamically scale Pecita glyph to ~75% of square width independent of system fontScale
        val pieceFontSize = with(density) { (squareSizeDp * 0.75f).toSp() }
        val draggedPieceFontSize = with(density) { (squareSizeDp * 0.88f).toSp() }

        fun offsetToSquare(offset: Offset): Square? {
            if (squareSizePx <= 0f) return null
            val col = (offset.x / squareSizePx).toInt()
            val row = (offset.y / squareSizePx).toInt()
            if (col !in 0..7 || row !in 0..7) return null
            val blackAtBottom = currentPlayerSide == Side.BLACK
            val fileIndex = if (blackAtBottom) 7 - col else col
            val rankIndex = if (blackAtBottom) row else 7 - row
            return squareAt(rankIndex, fileIndex)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(boardSizePx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (!currentInteractive) return@awaitEachGesture

                        val startSquare = offsetToSquare(down.position) ?: return@awaitEachGesture
                        val startPiece = currentPieces[startSquare]
                        val canDragPiece = startPiece != null &&
                            startPiece != Piece.NONE &&
                            startPiece.pieceSide == currentPlayerSide

                        var isDragging = false
                        var lastPos = down.position

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed) {
                                change.consume()
                                if (isDragging) {
                                    val dropSquare = offsetToSquare(lastPos)
                                    val fromSq = draggingFrom
                                    draggingFrom = null
                                    draggingPiece = null
                                    if (fromSq != null && dropSquare != null && dropSquare != fromSq) {
                                        currentOnDragDrop(fromSq, dropSquare)
                                    }
                                } else {
                                    currentOnTap(startSquare)
                                }
                                break
                            }

                            lastPos = change.position
                            if (!isDragging && canDragPiece) {
                                val dist = hypot(
                                    (change.position.x - down.position.x).toDouble(),
                                    (change.position.y - down.position.y).toDouble()
                                ).toFloat()
                                if (dist > touchSlop) {
                                    isDragging = true
                                    draggingFrom = startSquare
                                    draggingPiece = startPiece
                                    dragPointerOffset = change.position
                                    currentOnDragStart(startSquare)
                                    change.consume()
                                }
                            } else if (isDragging) {
                                dragPointerOffset = change.position
                                change.consume()
                            }
                        }

                        // Cleanup if gesture cancelled unexpectedly
                        if (isDragging && draggingFrom != null) {
                            draggingFrom = null
                            draggingPiece = null
                        }
                    }
                }
        ) {
            for (row in 0 until 8) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    for (col in 0 until 8) {
                        val rankIndex = if (isBlackBottom) row else 7 - row
                        val fileIndex = if (isBlackBottom) 7 - col else col
                        val square = squareAt(rankIndex, fileIndex)
                        val piece = pieces[square] ?: Piece.NONE

                        val isLight = (rankIndex + fileIndex) % 2 != 0
                        val isSelected = square == selectedSquare
                        val isLastMove = square == lastMoveFrom || square == lastMoveTo
                        val isLegalTarget = square in legalTargets
                        val isCheckedKing = square == checkedKingSquare
                        val isBeingDragged = square == draggingFrom

                        val squareColor = when {
                            isSelected -> MonotoneColors.SelectedSquare
                            isCheckedKing -> MonotoneColors.CheckHighlight
                            isLastMove -> MonotoneColors.LastMoveHighlight
                            isLight -> MonotoneColors.LightSquare
                            else -> MonotoneColors.DarkSquare
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(squareColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.dp, MonotoneColors.InkPrimary)
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // Subtle edge coordinates (rank on left edge, file on bottom edge)
                            if (col == 0) {
                                Text(
                                    text = (rankIndex + 1).toString(),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    color = MonotoneColors.InkPrimary.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 2.dp, top = 1.dp)
                                )
                            }
                            if (row == 7) {
                                Text(
                                    text = FILES[fileIndex].toString(),
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Medium,
                                    color = MonotoneColors.InkPrimary.copy(alpha = 0.45f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 2.dp, bottom = 1.dp)
                                )
                            }

                            // Monotone check indicator ring around checked king
                            if (isCheckedKing) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokePx = 2.dp.toPx()
                                    drawCircle(
                                        color = MonotoneColors.InkPrimary.copy(alpha = 0.55f),
                                        radius = (size.minDimension / 2f) - strokePx * 1.5f,
                                        style = Stroke(width = strokePx)
                                    )
                                }
                            }

                            // Legal move indicator: dot on empty square, ring around capturable piece
                            if (isLegalTarget) {
                                val isCaptureSquare = piece != Piece.NONE
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val indicatorColor = MonotoneColors.InkPrimary.copy(alpha = 0.35f)
                                    if (isCaptureSquare) {
                                        val strokeWidth = (size.minDimension * 0.08f).coerceAtLeast(2.dp.toPx())
                                        drawCircle(
                                            color = indicatorColor,
                                            radius = (size.minDimension / 2f) - strokeWidth,
                                            style = Stroke(width = strokeWidth)
                                        )
                                    } else {
                                        drawCircle(
                                            color = indicatorColor,
                                            radius = size.minDimension * 0.14f
                                        )
                                    }
                                }
                            }

                            // Piece glyph in Pecita font
                            if (piece != Piece.NONE) {
                                PecitaPieceText(
                                    piece = piece,
                                    fontSize = pieceFontSize,
                                    modifier = Modifier.alpha(if (isBeingDragged) 0.25f else 1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating dragged piece following pointer
        val activeDragPiece = draggingPiece
        if (activeDragPiece != null && activeDragPiece != Piece.NONE) {
            val halfSquarePx = squareSizePx / 2f
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (dragPointerOffset.x - halfSquarePx).roundToInt(),
                            y = (dragPointerOffset.y - halfSquarePx * 1.25f).roundToInt()
                        )
                    }
                    .size(squareSizeDp),
                contentAlignment = Alignment.Center
            ) {
                PecitaPieceText(
                    piece = activeDragPiece,
                    fontSize = draggedPieceFontSize
                )
            }
        }
    }
}
