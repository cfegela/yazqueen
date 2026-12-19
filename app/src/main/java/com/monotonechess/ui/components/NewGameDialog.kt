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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.monotonechess.engine.DifficultyLevel
import com.monotonechess.ui.FirstMoveChoice
import com.monotonechess.ui.PlayerColorChoice
import com.monotonechess.ui.theme.MonotoneColors

@Composable
fun NewGameDialog(
    currentDifficulty: DifficultyLevel,
    currentColorChoice: PlayerColorChoice,
    currentFirstMoveChoice: FirstMoveChoice,
    onConfirm: (DifficultyLevel, PlayerColorChoice, FirstMoveChoice) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Settings",
    confirmText: String = "Save"
) {
    var selectedDifficulty by remember(currentDifficulty) { mutableStateOf(currentDifficulty) }
    var selectedColor by remember(currentColorChoice) { mutableStateOf(currentColorChoice) }
    var selectedFirstMove by remember(currentFirstMoveChoice) { mutableStateOf(currentFirstMoveChoice) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MonotoneColors.DialogSurface)
                .border(1.5.dp, MonotoneColors.DialogBorder, RoundedCornerShape(8.dp))
                .padding(20.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MonotoneColors.OnDarkPrimary
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Difficulty (Elo)",
                style = MaterialTheme.typography.labelSmall,
                color = MonotoneColors.OnDarkSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, MonotoneColors.ControlBorder, RoundedCornerShape(6.dp))
            ) {
                DifficultyLevel.entries.forEach { level ->
                    val isSelected = level == selectedDifficulty
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (isSelected) MonotoneColors.OnDarkPrimary else MonotoneColors.AppBackground
                            )
                            .clickable { selectedDifficulty = level }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) MonotoneColors.AppBackground else MonotoneColors.OnDarkPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Play As",
                style = MaterialTheme.typography.labelSmall,
                color = MonotoneColors.OnDarkSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, MonotoneColors.ControlBorder, RoundedCornerShape(6.dp))
            ) {
                PlayerColorChoice.entries.forEach { choice ->
                    val isSelected = choice == selectedColor
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (isSelected) MonotoneColors.OnDarkPrimary else MonotoneColors.AppBackground
                            )
                            .clickable {
                                selectedColor = choice
                                selectedFirstMove = when (choice) {
                                    PlayerColorChoice.WHITE -> FirstMoveChoice.YOU
                                    PlayerColorChoice.BLACK -> FirstMoveChoice.BOT
                                    PlayerColorChoice.RANDOM -> FirstMoveChoice.RANDOM
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = choice.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) MonotoneColors.AppBackground else MonotoneColors.OnDarkPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Who Goes First",
                style = MaterialTheme.typography.labelSmall,
                color = MonotoneColors.OnDarkSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, MonotoneColors.ControlBorder, RoundedCornerShape(6.dp))
            ) {
                FirstMoveChoice.entries.forEach { choice ->
                    val isSelected = choice == selectedFirstMove
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(
                                if (isSelected) MonotoneColors.OnDarkPrimary else MonotoneColors.AppBackground
                            )
                            .clickable { selectedFirstMove = choice }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = choice.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) MonotoneColors.AppBackground else MonotoneColors.OnDarkPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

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
                        .clickable {
                            onConfirm(selectedDifficulty, selectedColor, selectedFirstMove)
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = confirmText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MonotoneColors.AppBackground
                    )
                }
            }
        }
    }
}
