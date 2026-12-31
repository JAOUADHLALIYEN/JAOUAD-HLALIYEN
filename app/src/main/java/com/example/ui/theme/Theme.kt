package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalTerminalPalette = staticCompositionLocalOf { ObsidianPalette }

private val TermAiShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun TermAiTheme(
    palette: TerminalPalette = ObsidianPalette,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = palette.promptUser,
        onPrimary = palette.background,
        primaryContainer = palette.elevated,
        onPrimaryContainer = palette.promptUser,
        secondary = palette.aiAccent,
        onSecondary = palette.background,
        secondaryContainer = palette.elevated,
        onSecondaryContainer = palette.aiAccent,
        tertiary = palette.info,
        onTertiary = palette.background,
        background = palette.background,
        onBackground = palette.output,
        surface = palette.chrome,
        onSurface = palette.output,
        surfaceVariant = palette.elevated,
        onSurfaceVariant = palette.muted,
        surfaceContainerLow = palette.chrome,
        surfaceContainer = palette.elevated,
        surfaceContainerHigh = palette.border,
        outline = palette.border,
        outlineVariant = palette.elevated,
        error = palette.error,
        onError = palette.background
    )

    CompositionLocalProvider(LocalTerminalPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TermAiTypography,
            shapes = TermAiShapes,
            content = content
        )
    }
}
