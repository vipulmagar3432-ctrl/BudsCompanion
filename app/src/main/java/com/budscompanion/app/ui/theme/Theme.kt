package com.budscompanion.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val OneUiDarkColorScheme = darkColorScheme(
    primary = OneUiBlue,
    onPrimary = OneUiBlack,
    primaryContainer = OneUiBlueSoft,
    onPrimaryContainer = TextPrimary,
    secondary = BoraPurple,
    onSecondary = OneUiBlack,
    background = OneUiBlack,
    onBackground = TextPrimary,
    surface = OneUiSurface,
    onSurface = TextPrimary,
    surfaceVariant = OneUiSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = OneUiBorder,
    error = BatteryRed
)

@Composable
fun BudsCompanionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OneUiDarkColorScheme,
        typography = OneUiTypography,
        content = content
    )
}
