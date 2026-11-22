package com.fintrack.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

@Composable
fun FintrackTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val fintrackColors = if (darkTheme) DarkFintrackColors else LightFintrackColors

    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = fintrackColors.brand,
            onPrimary = Color.White,
            background = fintrackColors.bg,
            onBackground = fintrackColors.fg,
            surface = fintrackColors.surface,
            onSurface = fintrackColors.fg,
            surfaceVariant = fintrackColors.elevated,
            onSurfaceVariant = fintrackColors.muted,
            outline = fintrackColors.border,
            error = fintrackColors.expense,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = fintrackColors.brand,
            onPrimary = Color.White,
            background = fintrackColors.bg,
            onBackground = fintrackColors.fg,
            surface = fintrackColors.surface,
            onSurface = fintrackColors.fg,
            surfaceVariant = fintrackColors.elevated,
            onSurfaceVariant = fintrackColors.muted,
            outline = fintrackColors.border,
            error = fintrackColors.expense,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalFintrackColors provides fintrackColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content
        )
    }
}
