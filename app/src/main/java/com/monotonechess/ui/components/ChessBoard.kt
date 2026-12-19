package com.monotonechess.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.monotonechess.ui.BotMoveAnimation
import com.monotonechess.ui.theme.MonotoneColors
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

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
    castleRookTargets: Set<Square> = emptySet(),
    lastMoveFrom: Square?,
    lastMoveTo: Square?,
    lastMoveWasCastle: Boolean = false,
    plyCount: Int = 0,
    botMoveAnimation: BotMoveAnimation? = null,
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

    val botAnimProgress = remember { Animatable(1f) }
    LaunchedEffect(botMoveAnimation?.id) {
        if (botMoveAnimation != null) {
            botAnimProgress.snapTo(0f)
            botAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = botMoveAnimation.durationMs,
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            botAnimProgress.snapTo(1f)
        }
    }

    // Smooth rook slide animation when the player castles
    var playerCastleRookAnim by remember { mutableStateOf<Triple<Square, Square, Piece>?>(null) }
    var lastObservedPly by remember { mutableStateOf(plyCount) }
    val playerRookAnimProgress = remember { Animatable(1f) }
    LaunchedEffect(plyCount) {
        val advanced = plyCount > lastObservedPly
        lastObservedPly = plyCount
        val movedPiece = lastMoveTo?.let { currentPieces[it] }
        val isPlayerCastle = advanced &&
            lastMoveWasCastle &&
            botMoveAnimation == null &&
            movedPiece != null &&
            movedPiece.pieceSide == currentPlayerSide

        val rookMove = if (isPlayerCastle) {
            when (lastMoveTo) {
                Square.G1 -> Triple(Square.H1, Square.F1, Piece.WHITE_ROOK)
                Square.C1 -> Triple(Square.A1, Square.D1, Piece.WHITE_ROOK)
                Square.G8 -> Triple(Square.H8, Square.F8, Piece.BLACK_ROOK)
                Square.C8 -> Triple(Square.A8, Square.D8, Piece.BLACK_ROOK)
                else -> null
            }
        } else {
            null
        }

        if (rookMove != null) {
            playerCastleRookAnim = rookMove
            playerRookAnimProgress.snapTo(0f)
            playerRookAnimProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
            playerCastleRookAnim = null
        } else {
            playerCastleRookAnim = null
            playerRookAnimProgress.snapTo(1f)
        }
    }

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

        fun squareToTopLeftPx(square: Square): Offset {
            val rankIndex = square.rank.ordinal
            val fileIndex = square.file.ordinal
            val col = if (isBlackBottom) 7 - fileIndex else fileIndex
            val row = if (isBlackBottom) rankIndex else 7 - rankIndex
            return Offset(col * squareSizePx, row * squareSizePx)
        }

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
                        val isLastMove = if (botMoveAnimation != null) {
                            square == botMoveAnimation.from
                        } else {
                            square == lastMoveFrom || square == lastMoveTo
                        }
                        val isLegalTarget = square in legalTargets
                        val isCastleRookTarget = square in castleRookTargets
                        val isCheckedKing = square == checkedKingSquare
                        val isBeingDragged = square == draggingFrom
                        val isHiddenForBotAnimation = botMoveAnimation != null &&
                            (square == botMoveAnimation.from || square == botMoveAnimation.rookFrom)
                        val isHiddenForPlayerRookAnimation = playerCastleRookAnim?.second == square

                        val squareColor = when {
                            isSelected -> MonotoneColors.SelectedSquare
                            isCheckedKing -> MonotoneColors.CheckHighlight
                            isLastMove -> if (isLight) MonotoneColors.LastMoveLight else MonotoneColors.LastMoveDark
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

                            // Legal move indicator: dot on empty square, ring around capturable piece or castling rook
                            if (isLegalTarget || isCastleRookTarget) {
                                val showRing = isCastleRookTarget || piece != Piece.NONE
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val indicatorColor = MonotoneColors.InkPrimary.copy(alpha = 0.35f)
                                    if (showRing) {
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
                            if (piece != Piece.NONE && !isHiddenForBotAnimation && !isHiddenForPlayerRookAnimation) {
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

        // Smoothly sliding rook when the player castles
        val activeRookSlide = playerCastleRookAnim
        if (activeRookSlide != null) {
            val (rookFrom, rookTo, rookPiece) = activeRookSlide
            val progress = playerRookAnimProgress.value.coerceIn(0f, 1f)
            val start = squareToTopLeftPx(rookFrom)
            val end = squareToTopLeftPx(rookTo)
            val currentX = start.x + (end.x - start.x) * progress
            val currentY = start.y + (end.y - start.y) * progress

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = currentX.roundToInt(),
                            y = currentY.roundToInt()
                        )
                    }
                    .size(squareSizeDp),
                contentAlignment = Alignment.Center
            ) {
                PecitaPieceText(
                    piece = rookPiece,
                    fontSize = pieceFontSize
                )
            }
        }

        // Smoothly gliding bot piece(s)
        if (botMoveAnimation != null) {
            val progress = botAnimProgress.value.coerceIn(0f, 1f)
            val liftScale = 1f + 0.14f * sin(progress * PI).toFloat()

            val fromOffset = squareToTopLeftPx(botMoveAnimation.from)
            val toOffset = squareToTopLeftPx(botMoveAnimation.to)
            val currentX = fromOffset.x + (toOffset.x - fromOffset.x) * progress
            val currentY = fromOffset.y + (toOffset.y - fromOffset.y) * progress

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = currentX.roundToInt(),
                            y = currentY.roundToInt()
                        )
                    }
                    .size(squareSizeDp)
                    .graphicsLayer {
                        scaleX = liftScale
                        scaleY = liftScale
                    },
                contentAlignment = Alignment.Center
            ) {
                PecitaPieceText(
                    piece = botMoveAnimation.movingPiece,
                    fontSize = pieceFontSize
                )
            }

            // Simultaneous rook glide when castling
            val rookFrom = botMoveAnimation.rookFrom
            val rookTo = botMoveAnimation.rookTo
            val rookPiece = botMoveAnimation.rookPiece
            if (rookFrom != null && rookTo != null && rookPiece != null) {
                val rookStart = squareToTopLeftPx(rookFrom)
                val rookEnd = squareToTopLeftPx(rookTo)
                val rookX = rookStart.x + (rookEnd.x - rookStart.x) * progress
                val rookY = rookStart.y + (rookEnd.y - rookStart.y) * progress
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = rookX.roundToInt(),
                                y = rookY.roundToInt()
                            )
                        }
                        .size(squareSizeDp)
                        .graphicsLayer {
                            scaleX = liftScale
                            scaleY = liftScale
                        },
                    contentAlignment = Alignment.Center
                ) {
                    PecitaPieceText(
                        piece = rookPiece,
                        fontSize = pieceFontSize
                    )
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
