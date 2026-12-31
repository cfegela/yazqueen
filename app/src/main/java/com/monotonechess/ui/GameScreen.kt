package com.monotonechess.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.monotonechess.ui.components.ChessBoard
import com.monotonechess.ui.components.GameOverDialog
import com.monotonechess.ui.components.NewGameDialog
import com.monotonechess.ui.components.PecitaPieceText
import com.monotonechess.ui.components.PromotionDialog
import com.monotonechess.ui.components.toUnicodeGlyph
import com.monotonechess.ui.theme.MonotoneColors
import com.monotonechess.ui.theme.PecitaFontFamily

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showResignConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MonotoneColors.AppBackground)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Minimalist Top Bar: Queen icon + "Yazqueen" title in Pecita + Settings icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                PecitaPieceText(
                    piece = Piece.WHITE_QUEEN,
                    fontSize = 28.sp,
                    color = MonotoneColors.OnDarkPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Yazqueen",
                    color = MonotoneColors.OnDarkPrimary,
                    maxLines = 1,
                    style = TextStyle(
                        fontFamily = PecitaFontFamily,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showSettingsDialog = true }
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Settings",
                    tint = MonotoneColors.OnDarkPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.4f))

        // Board area: Captured strip (top side), Chessboard, Captured strip (bottom side)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.Center
        ) {
            val topSideIsWhite = uiState.playerSide == Side.BLACK
            val topCaptured = if (topSideIsWhite) uiState.capturedByWhite else uiState.capturedByBlack
            val bottomCaptured = if (!topSideIsWhite) uiState.capturedByWhite else uiState.capturedByBlack

            CapturedPiecesStrip(capturedPieces = topCaptured)
            Spacer(modifier = Modifier.height(6.dp))

            ChessBoard(
                pieces = uiState.pieces,
                isInteractive = uiState.isPlayerTurn,
                playerSide = uiState.playerSide,
                selectedSquare = uiState.selectedSquare,
                legalTargets = uiState.legalTargets,
                castleRookTargets = uiState.castleRookTargets,
                lastMoveFrom = uiState.lastMoveFrom,
                lastMoveTo = uiState.lastMoveTo,
                lastMoveWasCastle = uiState.lastMoveWasCastle,
                plyCount = uiState.plyCount,
                botMoveAnimation = uiState.botMoveAnimation,
                checkedKingSquare = uiState.checkedKingSquare,
                onSquareTap = viewModel::onSquareTap,
                onDragStart = viewModel::onDragStart,
                onDragDrop = viewModel::onDragDrop
            )

            Spacer(modifier = Modifier.height(6.dp))
            CapturedPiecesStrip(capturedPieces = bottomCaptured)
        }

        Spacer(modifier = Modifier.weight(1f))

        // Bottom Controls: Resign flag (or New Game refresh once finished), Status text, and Undo icon
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = MonotoneColors.Divider)
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MonotoneIconActionButton(
                    icon = if (uiState.status.isGameOver) Icons.Default.Refresh else WhiteFlagIcon,
                    contentDescription = if (uiState.status.isGameOver) "New Game" else "Resign",
                    enabled = true,
                    onClick = {
                        if (uiState.status.isGameOver) {
                            viewModel.startNewGame()
                        } else {
                            showResignConfirmDialog = true
                        }
                    }
                )

                Text(
                    text = uiState.statusText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MonotoneColors.OnDarkPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )

                MonotoneIconActionButton(
                    icon = UndoIcon,
                    contentDescription = "Undo",
                    enabled = uiState.canUndo,
                    onClick = viewModel::undoLastTurn
                )
            }
        }
    }

    // Resign Confirmation Popup
    if (showResignConfirmDialog) {
        ResignConfirmDialog(
            onConfirm = {
                showResignConfirmDialog = false
                viewModel.startNewGame()
            },
            onDismiss = { showResignConfirmDialog = false }
        )
    }

    // Game Settings Popup (reuses NewGameDialog for Difficulty Elo + Play As Color + Who Goes First)
    if (showSettingsDialog) {
        NewGameDialog(
            currentDifficulty = uiState.difficulty,
            currentColorChoice = uiState.selectedColorChoice,
            currentFirstMoveChoice = uiState.selectedFirstMoveChoice,
            onConfirm = { newDifficulty, colorChoice, firstMoveChoice ->
                showSettingsDialog = false
                viewModel.startNewGame(newDifficulty, colorChoice, firstMoveChoice)
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    // Pawn Promotion Dialog
    val promotion = uiState.pendingPromotion
    if (promotion != null) {
        PromotionDialog(
            side = promotion.side,
            onSelectPiece = viewModel::onPromotionSelected,
            onDismiss = viewModel::onPromotionDismissed
        )
    }

    // Game Over Modal
    if (uiState.showGameOverDialog && uiState.status.isGameOver) {
        GameOverDialog(
            status = uiState.status,
            playerSide = uiState.playerSide,
            onNewGame = viewModel::startNewGame,
            onDismiss = viewModel::dismissGameOverDialog
        )
    }
}

@Composable
private fun CapturedPiecesStrip(
    capturedPieces: List<Piece>
) {
    val glyphString = capturedPieces.joinToString(separator = "") { it.toUnicodeGlyph() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (glyphString.isNotEmpty()) {
            Text(
                text = glyphString,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MonotoneColors.OnDarkPrimary,
                style = TextStyle(
                    fontFamily = PecitaFontFamily,
                    fontSize = 18.sp,
                    lineHeight = 20.sp,
                    letterSpacing = (-1).sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
            )
        }
    }
}

@Composable
private fun ResignConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MonotoneColors.DialogSurface)
                .border(1.5.dp, MonotoneColors.DialogBorder, RoundedCornerShape(8.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Resign Game?",
                style = MaterialTheme.typography.titleLarge,
                color = MonotoneColors.OnDarkPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Are you sure you want to resign and start a new game?",
                style = MaterialTheme.typography.bodyMedium,
                color = MonotoneColors.OnDarkSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .border(1.dp, MonotoneColors.ControlBorder, RoundedCornerShape(6.dp))
                        .background(MonotoneColors.AppBackground)
                        .clickable { onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MonotoneColors.OnDarkPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MonotoneColors.OnDarkPrimary)
                        .clickable { onConfirm() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Resign",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MonotoneColors.AppBackground
                    )
                }
            }
        }
    }
}

@Composable
private fun MonotoneIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.35f)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, MonotoneColors.ControlBorder, RoundedCornerShape(6.dp))
            .background(MonotoneColors.DialogSurface)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MonotoneColors.OnDarkPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

private val WhiteFlagIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "WhiteFlag",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(14.4f, 6f)
            lineTo(14f, 4f)
            horizontalLineTo(5f)
            verticalLineTo(21f)
            horizontalLineTo(7f)
            verticalLineTo(14f)
            horizontalLineTo(12.6f)
            lineTo(13f, 16f)
            horizontalLineTo(20f)
            verticalLineTo(6f)
            horizontalLineTo(14.4f)
            close()
        }
    }.build()
}

private val UndoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Undo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(fill = SolidColor(Color.White)) {
            moveTo(12.5f, 8f)
            curveTo(9.85f, 8f, 7.45f, 8.99f, 5.6f, 10.6f)
            lineTo(2f, 7f)
            verticalLineTo(16f)
            horizontalLineTo(11f)
            lineTo(7.38f, 12.38f)
            curveTo(8.77f, 11.22f, 10.54f, 10.5f, 12.5f, 10.5f)
            curveTo(16.04f, 10.5f, 19.05f, 12.81f, 20.1f, 16f)
            lineTo(22.47f, 15.22f)
            curveTo(21.08f, 11.03f, 17.15f, 8f, 12.5f, 8f)
            close()
        }
    }.build()
}
