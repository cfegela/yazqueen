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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.monotonechess.ui.theme.MonotoneColors

@Composable
fun PromotionDialog(
    side: Side,
    onSelectPiece: (Piece) -> Unit,
    onDismiss: () -> Unit
) {
    val options = if (side == Side.WHITE) {
        listOf(
            Piece.WHITE_QUEEN to "Queen",
            Piece.WHITE_ROOK to "Rook",
            Piece.WHITE_BISHOP to "Bishop",
            Piece.WHITE_KNIGHT to "Knight"
        )
    } else {
        listOf(
            Piece.BLACK_QUEEN to "Queen",
            Piece.BLACK_ROOK to "Rook",
            Piece.BLACK_BISHOP to "Bishop",
            Piece.BLACK_KNIGHT to "Knight"
        )
    }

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
                text = "Promote Pawn",
                style = MaterialTheme.typography.titleMedium,
                color = MonotoneColors.OnDarkPrimary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                for ((piece, label) in options) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, MonotoneColors.ControlBorder, RoundedCornerShape(6.dp))
                            .background(MonotoneColors.LightSquare)
                            .clickable { onSelectPiece(piece) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PecitaPieceText(
                                piece = piece,
                                fontSize = 36.sp,
                                color = MonotoneColors.InkPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MonotoneColors.InkPrimary
                        )
                    }
                }
            }
        }
    }
}
