package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.local.AccentTheme

val LocalTrioAccent = staticCompositionLocalOf { accentPaletteFor(AccentTheme.GOLD) }

@Composable
fun TrioTvTheme(
    accentTheme: AccentTheme = AccentTheme.GOLD,
    content: @Composable () -> Unit
) {
    val accent = accentPaletteFor(accentTheme)
    val colorScheme = darkColorScheme(
        primary = accent.primary,
        onPrimary = accent.onPrimary,
        primaryContainer = accent.activeCardBg,
        onPrimaryContainer = accent.primary,
        secondary = accent.primaryDeep,
        onSecondary = accent.onPrimary,
        background = ObsidianBg,
        onBackground = TextPrimary,
        surface = ObsidianSurface,
        onSurface = TextPrimary,
        surfaceVariant = ObsidianElevated,
        onSurfaceVariant = TextSecondary,
        outline = ObsidianBorder,
        outlineVariant = ObsidianDivider,
        error = LiveRed,
        onError = TextPrimary
    )

    CompositionLocalProvider(LocalTrioAccent provides accent) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TrioTypography,
            content = content
        )
    }
}
