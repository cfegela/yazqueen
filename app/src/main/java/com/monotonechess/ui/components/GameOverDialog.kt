package com.monotonechess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.github.bhlangonijr.chesslib.Side
import com.monotonechess.ui.GameStatus
import com.monotonechess.ui.theme.MonotoneColors

@Composable
fun GameOverDialog(
    status: GameStatus,
    playerSide: Side,
    onNewGame: () -> Unit,
    onDismiss: () -> Unit
) {
    val (headline, subtitle) = when (status) {
        is GameStatus.Checkmate -> {
            val winnerName = if (status.winner == Side.WHITE) "White" else "Black"
            val detail = if (status.winner == playerSide) {
                "You won by checkmate."
            } else {
                "$winnerName wins by checkmate."
            }
            "Checkmate" to detail
        }
        is GameStatus.Resigned -> {
            val winnerName = if (status.winner == Side.WHITE) "White" else "Black"
            "Resigned" to "You resigned. $winnerName wins."
        }
        GameStatus.Stalemate -> "Draw" to "Game ended in stalemate."
        GameStatus.DrawRepetition -> "Draw" to "Threefold repetition."
        GameStatus.DrawInsufficientMaterial -> "Draw" to "Insufficient material."
        GameStatus.DrawFiftyMove -> "Draw" to "Fifty-move rule."
        is GameStatus.InProgress -> return
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MonotoneColors.DialogSurface)
                .border(1.5.dp, MonotoneColors.DialogBorder, RoundedCornerShape(8.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = headline,
                style = MaterialTheme.typography.titleLarge,
                color = MonotoneColors.OnDarkPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MonotoneColors.OnDarkSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                        text = "View Board",
                        style = MaterialTheme.typography.labelMedium,
                        color = MonotoneColors.OnDarkPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MonotoneColors.OnDarkPrimary)
                        .clickable { onNewGame() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "New Game",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MonotoneColors.AppBackground
                    )
                }
            }
        }
    }
}
