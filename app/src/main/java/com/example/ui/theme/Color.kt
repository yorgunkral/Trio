package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.local.AccentTheme

// Core obsidian palette matching Trio TV reference screenshots
val ObsidianBg = Color(0xFF0B0D12)
val ObsidianSurface = Color(0xFF141720)
val ObsidianElevated = Color(0xFF1B1F2B)
val ObsidianInput = Color(0xFF171A24)
val ObsidianBorder = Color(0xFF242937)
val ObsidianDivider = Color(0xFF1F2330)

val TextPrimary = Color(0xFFF5F6F8)
val TextSecondary = Color(0xFF8E95A5)
val TextTertiary = Color(0xFF636A7A)

val LiveRed = Color(0xFFEF4444)
val LiveRedBg = Color(0xCC241114)
val LiveRedBorder = Color(0x80EF4444)
val SuccessGreen = Color(0xFF22C55E)

// Default gold accent
val TrioGold = Color(0xFFE8AE45)
val TrioGoldDeep = Color(0xFFC98A22)
val TrioGoldTint = Color(0xFF251E11)
val TrioGoldBadgeBg = Color(0xFF2B2213)

data class TrioAccentPalette(
    val primary: Color,
    val primaryDeep: Color,
    val activeCardBg: Color,
    val iconBadgeBg: Color,
    val onPrimary: Color
)

fun accentPaletteFor(theme: AccentTheme): TrioAccentPalette = when (theme) {
    AccentTheme.GOLD -> TrioAccentPalette(
        primary = TrioGold,
        primaryDeep = TrioGoldDeep,
        activeCardBg = TrioGoldTint,
        iconBadgeBg = TrioGoldBadgeBg,
        onPrimary = Color(0xFF141008)
    )
    AccentTheme.AMBER -> TrioAccentPalette(
        primary = Color(0xFFF59E0B),
        primaryDeep = Color(0xFFD97706),
        activeCardBg = Color(0xFF291D0B),
        iconBadgeBg = Color(0xFF31220C),
        onPrimary = Color(0xFF160E03)
    )
    AccentTheme.SUNSET -> TrioAccentPalette(
        primary = Color(0xFFFF7A3D),
        primaryDeep = Color(0xFFEA580C),
        activeCardBg = Color(0xFF2B180F),
        iconBadgeBg = Color(0xFF331C11),
        onPrimary = Color(0xFF1A0A04)
    )
    AccentTheme.CORAL -> TrioAccentPalette(
        primary = Color(0xFFFB7185),
        primaryDeep = Color(0xFFE11D48),
        activeCardBg = Color(0xFF2B141A),
        iconBadgeBg = Color(0xFF34171F),
        onPrimary = Color(0xFF1B070C)
    )
    AccentTheme.RUBY -> TrioAccentPalette(
        primary = Color(0xFFF2646D),
        primaryDeep = Color(0xFFD13A45),
        activeCardBg = Color(0xFF2A1417),
        iconBadgeBg = Color(0xFF33181C),
        onPrimary = Color(0xFF1A0709)
    )
    AccentTheme.ROSE -> TrioAccentPalette(
        primary = Color(0xFFF472B6),
        primaryDeep = Color(0xFFDB2777),
        activeCardBg = Color(0xFF291321),
        iconBadgeBg = Color(0xFF321728),
        onPrimary = Color(0xFF1A0613)
    )
    AccentTheme.AMETHYST -> TrioAccentPalette(
        primary = Color(0xFFB388FF),
        primaryDeep = Color(0xFF8C52FF),
        activeCardBg = Color(0xFF1E172E),
        iconBadgeBg = Color(0xFF251D38),
        onPrimary = Color(0xFF120826)
    )
    AccentTheme.INDIGO -> TrioAccentPalette(
        primary = Color(0xFF818CF8),
        primaryDeep = Color(0xFF4F46E5),
        activeCardBg = Color(0xFF15172E),
        iconBadgeBg = Color(0xFF1B1D39),
        onPrimary = Color(0xFF0A0C22)
    )
    AccentTheme.SAPPHIRE -> TrioAccentPalette(
        primary = Color(0xFF56A0F5),
        primaryDeep = Color(0xFF2B74D6),
        activeCardBg = Color(0xFF111C2D),
        iconBadgeBg = Color(0xFF15253B),
        onPrimary = Color(0xFF06111F)
    )
    AccentTheme.CYAN -> TrioAccentPalette(
        primary = Color(0xFF22D3EE),
        primaryDeep = Color(0xFF0891B2),
        activeCardBg = Color(0xFF0D2329),
        iconBadgeBg = Color(0xFF102B33),
        onPrimary = Color(0xFF041418)
    )
    AccentTheme.EMERALD -> TrioAccentPalette(
        primary = Color(0xFF2DD4A0),
        primaryDeep = Color(0xFF10A37F),
        activeCardBg = Color(0xFF0F2420),
        iconBadgeBg = Color(0xFF122C27),
        onPrimary = Color(0xFF061611)
    )
    AccentTheme.MINT -> TrioAccentPalette(
        primary = Color(0xFF5EEAD4),
        primaryDeep = Color(0xFF14B8A6),
        activeCardBg = Color(0xFF0F2523),
        iconBadgeBg = Color(0xFF132F2C),
        onPrimary = Color(0xFF051816)
    )
}
