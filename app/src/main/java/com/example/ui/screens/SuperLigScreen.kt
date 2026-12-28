package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.remote.LeagueMatch
import com.example.data.remote.LeagueStandingRow
import com.example.data.remote.MatchState
import com.example.data.remote.SuperLigData
import com.example.data.remote.TopScorerRow
import com.example.data.remote.formatMatchDate
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private enum class SuperLigTab(val label: String) {
    STANDINGS("Puan"),
    MATCHES("Maçlar"),
    SCORERS("Gol Krallığı")
}

private enum class MatchFilter(val label: String) {
    ALL("Tümü"),
    LIVE("Canlı"),
    UPCOMING("Fikstür"),
    FINISHED("Sonuçlar")
}

@Composable
fun SuperLigScreen(
    data: SuperLigData?,
    isLoading: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val accent = LocalTrioAccent.current
    var activeTab by remember { mutableStateOf(SuperLigTab.MATCHES) }
    var matchFilter by remember { mutableStateOf(MatchFilter.ALL) }
    var autoTabSelected by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (data == null && !isLoading) {
            onRefresh()
        }
    }

    LaunchedEffect(data) {
        if (data != null && !autoTabSelected) {
            autoTabSelected = true
            if (data.matches.isEmpty() && data.standings.isNotEmpty()) {
                activeTab = SuperLigTab.STANDINGS
            } else if (data.standings.isEmpty() && data.matches.isNotEmpty()) {
                activeTab = SuperLigTab.MATCHES
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.iconBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = data?.seasonLabel ?: "Trendyol Süper Lig",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Canlı puan durumu, fikstür & sonuçlar",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("superlig_refresh_button")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Yenile", tint = accent.primary)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SuperLigTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) accent.activeCardBg else Color.Transparent)
                        .border(1.dp, if (selected) accent.primary else Color.Transparent, RoundedCornerShape(9.dp))
                        .clickable { activeTab = tab }
                        .testTag("superlig_tab_${tab.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        color = if (selected) accent.primary else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading && data == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = accent.primary)
                    }
                }
                errorMessage != null && data == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(errorMessage, color = LiveRed, fontSize = 13.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onRefresh,
                            colors = ButtonDefaults.buttonColors(containerColor = accent.primary),
                            modifier = Modifier.testTag("superlig_retry_button")
                        ) {
                            Text("Tekrar Dene", color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                data != null -> when (activeTab) {
                    SuperLigTab.MATCHES -> {
                        val filteredMatches = remember(data.matches, matchFilter) {
                            when (matchFilter) {
                                MatchFilter.ALL -> data.matches
                                MatchFilter.LIVE -> data.matches.filter { it.state == MatchState.LIVE }
                                MatchFilter.UPCOMING -> data.matches.filter { it.state == MatchState.UPCOMING }
                                MatchFilter.FINISHED -> data.matches.filter { it.state == MatchState.FINISHED }
                            }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            val featured = data.featuredMatch
                            if (featured != null) {
                                item(key = "featured") {
                                    FeaturedMatchCard(match = featured)
                                }
                            }
                            item(key = "filters") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MatchFilter.entries.forEach { f ->
                                        val selected = matchFilter == f
                                        Box(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) accent.activeCardBg else ObsidianSurface)
                                                .border(1.dp, if (selected) accent.primary else ObsidianBorder, RoundedCornerShape(10.dp))
                                                .clickable { matchFilter = f }
                                                .padding(horizontal = 14.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = f.label,
                                                color = if (selected) accent.primary else TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                            if (filteredMatches.isEmpty()) {
                                item(key = "empty") {
                                    Text(
                                        text = "Bu filtrede maç bulunamadı.",
                                        color = TextSecondary,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 28.dp)
                                    )
                                }
                            } else {
                                items(filteredMatches, key = { it.id }) { m ->
                                    MatchRowCard(match = m)
                                }
                            }
                        }
                    }

                    SuperLigTab.STANDINGS -> {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            item(key = "hdr") {
                                StandingsHeaderRow()
                            }
                            items(data.standings, key = { it.teamId.ifBlank { it.teamName } }) { row ->
                                StandingsItemRow(row = row)
                            }
                        }
                    }

                    SuperLigTab.SCORERS -> {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (data.topScorers.isNotEmpty()) {
                                items(data.topScorers, key = { "${it.rank}_${it.playerName}" }) { s ->
                                    TopScorerItemCard(scorer = s)
                                }
                            } else {
                                item(key = "no_players") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ObsidianSurface)
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                                            .padding(14.dp)
                                    ) {
                                        Text(
                                            text = "Oyuncu gol krallığı verisi şu an kaynakta paylaşılmıyor.",
                                            color = TextSecondary,
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Aşağıda güncel lig verilerine göre en çok gol atan takımlar listelenmiştir:",
                                            color = TextTertiary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                val topAttack = data.standings.sortedByDescending { it.goalsFor }
                                items(topAttack, key = { "atk_${it.teamName}" }) { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(ObsidianSurface)
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${row.rank}.",
                                            color = TextTertiary,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            modifier = Modifier.width(28.dp)
                                        )
                                        TeamBadge(logoUrl = row.logoUrl, sizeDp = 24)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = row.teamName,
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${row.goalsFor} Gol",
                                            color = accent.primary,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedMatchCard(match: LeagueMatch) {
    val accent = LocalTrioAccent.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(accent.activeCardBg)
            .border(1.dp, accent.primary, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "★ HAFTANIN MAÇI",
                color = accent.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Text(
                text = match.statusText,
                color = if (match.state == MatchState.LIVE) LiveRed else TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TeamBadge(logoUrl = match.homeLogo, sizeDp = 42)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = match.homeTeam,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text(
                    text = if (match.state == MatchState.UPCOMING) "VS" else "${match.homeScore} - ${match.awayScore}",
                    color = if (match.state == MatchState.LIVE) LiveRed else accent.primary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                val dateStr = formatMatchDate(match.dateMillis)
                if (dateStr.isNotBlank()) {
                    Text(dateStr, color = TextSecondary, fontSize = 10.sp)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TeamBadge(logoUrl = match.awayLogo, sizeDp = 42)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = match.awayTeam,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
        if (match.venue.isNotBlank()) {
            Text(
                text = match.venue,
                color = TextTertiary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MatchRowCard(match: LeagueMatch) {
    val accent = LocalTrioAccent.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(
                1.dp,
                if (match.state == MatchState.LIVE) LiveRed.copy(alpha = 0.6f) else ObsidianBorder,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                Text(
                    text = match.homeTeam,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                TeamBadge(logoUrl = match.homeLogo, sizeDp = 22)
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (match.state == MatchState.LIVE) LiveRed.copy(alpha = 0.16f) else ObsidianElevated)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (match.state == MatchState.UPCOMING) "-" else "${match.homeScore} : ${match.awayScore}",
                    color = if (match.state == MatchState.LIVE) LiveRed else accent.primary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                TeamBadge(logoUrl = match.awayLogo, sizeDp = 22)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = match.awayTeam,
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatMatchDate(match.dateMillis),
                color = TextTertiary,
                fontSize = 10.sp
            )
            Text(
                text = match.statusText,
                color = when (match.state) {
                    MatchState.LIVE -> LiveRed
                    MatchState.FINISHED -> SuccessGreen
                    MatchState.UPCOMING -> TextSecondary
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StandingsHeaderRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("#", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.width(24.dp))
        Text("Takım", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Text("O", color = TextTertiary, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(24.dp))
        Text("G", color = TextTertiary, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(24.dp))
        Text("B", color = TextTertiary, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(24.dp))
        Text("M", color = TextTertiary, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(24.dp))
        Text("AV", color = TextTertiary, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
        Text("P", color = TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
    }
    HorizontalDivider(color = ObsidianDivider)
}

@Composable
private fun StandingsItemRow(row: LeagueStandingRow) {
    val accent = LocalTrioAccent.current
    val zoneColor = when {
        row.zoneColorHex.startsWith("#") -> runCatching {
            Color(android.graphics.Color.parseColor(row.zoneColorHex))
        }.getOrDefault(Color.Transparent)
        row.rank <= 2 -> SuccessGreen
        row.rank <= 4 -> accent.primary
        row.rank >= 16 -> LiveRed
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSurface)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(22.dp)
                .clip(CircleShape)
                .background(zoneColor)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "${row.rank}",
            color = TextSecondary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            modifier = Modifier.width(20.dp)
        )
        TeamBadge(logoUrl = row.logoUrl, sizeDp = 20)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = row.teamName,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        StatCell("${row.played}", 24)
        StatCell("${row.wins}", 24)
        StatCell("${row.draws}", 24)
        StatCell("${row.losses}", 24)
        StatCell(if (row.goalDiff > 0) "+${row.goalDiff}" else "${row.goalDiff}", 28)
        Text(
            text = "${row.points}",
            color = accent.primary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(28.dp)
        )
    }
}

@Composable
private fun StatCell(text: String, widthDp: Int) {
    Text(
        text = text,
        color = TextSecondary,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.width(widthDp.dp)
    )
}

@Composable
private fun TopScorerItemCard(scorer: TopScorerRow) {
    val accent = LocalTrioAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${scorer.rank}.",
            color = accent.primary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(28.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = scorer.playerName,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (scorer.teamName.isNotBlank()) {
                Text(
                    text = scorer.teamName,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = "${scorer.goals} Gol",
            color = accent.primary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TeamBadge(logoUrl: String, sizeDp: Int) {
    Box(
        modifier = Modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isNotBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.SportsSoccer,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size((sizeDp * 0.75f).dp)
            )
        }
    }
}
