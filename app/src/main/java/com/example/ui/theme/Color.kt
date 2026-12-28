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

// Default accents
val TrioBlue = Color(0xFF3B82F6)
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
    AccentTheme.BLUE_DEFAULT -> TrioAccentPalette(Color(0xFF3B82F6), Color(0xFF2563EB), Color(0xFF111E36), Color(0xFF142744), Color.White)
    AccentTheme.GOLD -> TrioAccentPalette(TrioGold, TrioGoldDeep, TrioGoldTint, TrioGoldBadgeBg, Color(0xFF141008))
    AccentTheme.BROWN_MINT -> TrioAccentPalette(Color(0xFF5EEAD4), Color(0xFF14B8A6), Color(0xFF261D19), Color(0xFF332621), Color(0xFF0A1F1C))
    AccentTheme.BROWN_BEIGE -> TrioAccentPalette(Color(0xFFE7CFA8), Color(0xFFC9A66B), Color(0xFF261D18), Color(0xFF332620), Color(0xFF1E140B))
    AccentTheme.BURGUNDY_GOLD -> TrioAccentPalette(Color(0xFFF5C542), Color(0xFFD4A017), Color(0xFF2B1218), Color(0xFF3A1820), Color(0xFF1B1203))
    AccentTheme.BURGUNDY_PINK -> TrioAccentPalette(Color(0xFFF472B6), Color(0xFFDB2777), Color(0xFF2B121A), Color(0xFF3B1723), Color(0xFF1E0614))
    AccentTheme.TEAL_LAVENDER -> TrioAccentPalette(Color(0xFFC4B5FD), Color(0xFF8B5CF6), Color(0xFF12262A), Color(0xFF173136), Color(0xFF120926))
    AccentTheme.TEAL_AQUA -> TrioAccentPalette(Color(0xFF2DD4BF), Color(0xFF0D9488), Color(0xFF0F2629), Color(0xFF143236), Color(0xFF041A18))
    AccentTheme.DARK_TEAL_PEACH -> TrioAccentPalette(Color(0xFFFDBA74), Color(0xFFEA580C), Color(0xFF102426), Color(0xFF153033), Color(0xFF210F03))
    AccentTheme.DARK_TEAL_CYAN -> TrioAccentPalette(Color(0xFF22D3EE), Color(0xFF0891B2), Color(0xFF0D2329), Color(0xFF112E36), Color(0xFF03171B))
    AccentTheme.BLUE_ORANGE -> TrioAccentPalette(Color(0xFFFB923C), Color(0xFFEA580C), Color(0xFF111E33), Color(0xFF172944), Color(0xFF1C0A02))
    AccentTheme.BLUE_SKY -> TrioAccentPalette(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF0F2033), Color(0xFF142B44), Color(0xFF04131E))
    AccentTheme.NAVY_CYAN -> TrioAccentPalette(Color(0xFF06B6D4), Color(0xFF0E7490), Color(0xFF0E1B30), Color(0xFF12243F), Color(0xFF03151A))
    AccentTheme.NAVY_BLUE -> TrioAccentPalette(Color(0xFF60A5FA), Color(0xFF2563EB), Color(0xFF0F1B33), Color(0xFF142544), Color(0xFF041022))
    AccentTheme.INDIGO_LIME -> TrioAccentPalette(Color(0xFFA3E635), Color(0xFF65A30D), Color(0xFF191836), Color(0xFF222048), Color(0xFF0F1A03))
    AccentTheme.INDIGO_LILAC -> TrioAccentPalette(Color(0xFFD8B4FE), Color(0xFF9333EA), Color(0xFF1B1736), Color(0xFF241E48), Color(0xFF140724))
    AccentTheme.NAVY_PURPLE -> TrioAccentPalette(Color(0xFFA78BFA), Color(0xFF7C3AED), Color(0xFF121833), Color(0xFF192144), Color(0xFF0F0622))
    AccentTheme.NAVY_LAVENDER -> TrioAccentPalette(Color(0xFFDDD6FE), Color(0xFF8B5CF6), Color(0xFF131933), Color(0xFF1B2344), Color(0xFF130926))
    AccentTheme.PURPLE_LIME -> TrioAccentPalette(Color(0xFFBEF264), Color(0xFF84CC16), Color(0xFF211533), Color(0xFF2C1D44), Color(0xFF121D03))
    AccentTheme.PURPLE_VIOLET -> TrioAccentPalette(Color(0xFFC084FC), Color(0xFF9333EA), Color(0xFF221433), Color(0xFF2D1A44), Color(0xFF140624))
    AccentTheme.BLACK_CYAN -> TrioAccentPalette(Color(0xFF22D3EE), Color(0xFF0891B2), Color(0xFF12181E), Color(0xFF172028), Color(0xFF03171B))
    AccentTheme.BLACK_GOLD -> TrioAccentPalette(Color(0xFFFACC15), Color(0xFFCA8A04), Color(0xFF1C1A12), Color(0xFF262317), Color(0xFF161102))
    AccentTheme.EMERALD -> TrioAccentPalette(Color(0xFF2DD4A0), Color(0xFF10A37F), Color(0xFF0F2420), Color(0xFF122C27), Color(0xFF061611))
    AccentTheme.SAPPHIRE -> TrioAccentPalette(Color(0xFF56A0F5), Color(0xFF2B74D6), Color(0xFF111C2D), Color(0xFF15253B), Color(0xFF06111F))
    AccentTheme.RUBY -> TrioAccentPalette(Color(0xFFF2646D), Color(0xFFD13A45), Color(0xFF2A1417), Color(0xFF33181C), Color(0xFF1A0709))
    AccentTheme.AMETHYST -> TrioAccentPalette(Color(0xFFB388FF), Color(0xFF8C52FF), Color(0xFF1E172E), Color(0xFF251D38), Color(0xFF120826))
}
