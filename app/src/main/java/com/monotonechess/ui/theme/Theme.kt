package com.monotonechess.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MonotoneColorScheme = darkColorScheme(
    primary = MonotoneColors.OnDarkPrimary,
    onPrimary = MonotoneColors.AppBackground,
    primaryContainer = MonotoneColors.DialogSurface,
    onPrimaryContainer = MonotoneColors.OnDarkPrimary,
    secondary = MonotoneColors.OnDarkSecondary,
    onSecondary = MonotoneColors.AppBackground,
    background = MonotoneColors.AppBackground,
    onBackground = MonotoneColors.OnDarkPrimary,
    surface = MonotoneColors.DialogSurface,
    onSurface = MonotoneColors.OnDarkPrimary,
    surfaceVariant = MonotoneColors.DialogSurface,
    onSurfaceVariant = MonotoneColors.OnDarkSecondary,
    outline = MonotoneColors.ControlBorder,
    outlineVariant = MonotoneColors.Divider
)

@Composable
fun MonotoneChessTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonotoneColorScheme,
        typography = MonotoneTypography,
        content = content
    )
}
