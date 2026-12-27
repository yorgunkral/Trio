package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CategoryCount
import com.example.data.local.ContentViewMode
import com.example.data.local.SeriesEpisode
import com.example.data.local.StreamItemEntity
import com.example.data.remote.GroupedSeriesCard
import com.example.ui.components.CategoryPickerSheet
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun SeriesScreen(
    hasActivePlaylist: Boolean,
    seriesCards: List<GroupedSeriesCard>,
    totalCount: Int,
    categories: List<CategoryCount>,
    displayNames: Map<String, String> = emptyMap(),
    selectedCategory: String,
    favoritesOnly: Boolean,
    sortAlpha: Boolean,
    viewMode: ContentViewMode,
    searchQuery: String,
    selectedSeries: StreamItemEntity?,
    episodes: List<SeriesEpisode>,
    episodesLoading: Boolean,
    onCategorySelected: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleSortAlpha: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSeriesCardClick: (GroupedSeriesCard) -> Unit,
    onDismissSeriesSheet: () -> Unit,
    onEpisodeClick: (StreamItemEntity, SeriesEpisode) -> Unit,
    onToggleFavorite: (StreamItemEntity) -> Unit,
    onAddPlaylistClick: () -> Unit,
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    var showCategorySheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .padding(top = 12.dp)
    ) {
        if (!hasActivePlaylist) {
            EmptyPlaylistPlaceholder(onAddPlaylistClick = onAddPlaylistClick)
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.activeCardBg)
                    .border(1.5.dp, accent.primary, RoundedCornerShape(12.dp))
                    .clickable { showCategorySheet = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Menu, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedCategory.isEmpty()) strings.all else (displayNames[selectedCategory] ?: selectedCategory),
                        color = accent.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "($totalCount)",
                    color = accent.primary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sortAlpha) accent.activeCardBg else ObsidianSurface)
                    .border(1.dp, if (sortAlpha) accent.primary else ObsidianBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleSortAlpha)
                    .testTag("series_sort_alpha_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SortByAlpha,
                    contentDescription = "A-Z",
                    tint = if (sortAlpha) accent.primary else TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleViewMode)
                    .testTag("series_view_mode_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (viewMode == ContentViewMode.GRID_3) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (viewMode == ContentViewMode.GRID_3) "List" else "3-Column Grid",
                    tint = accent.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (favoritesOnly) accent.activeCardBg else ObsidianSurface)
                    .border(1.dp, if (favoritesOnly) accent.primary else ObsidianBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleFavoritesOnly),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = strings.favoritesOnly,
                    tint = if (favoritesOnly) accent.primary else TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = TextSecondary)
                    }
                }
            },
            placeholder = { Text(strings.searchHint, color = TextTertiary, fontSize = 13.sp) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ObsidianInput,
                unfocusedContainerColor = ObsidianInput,
                focusedBorderColor = accent.primary,
                unfocusedBorderColor = ObsidianBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = accent.primary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("series_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (seriesCards.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(strings.noSeriesFound, color = TextSecondary, fontSize = 14.sp)
            }
        } else if (viewMode == ContentViewMode.LIST) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                lazyListItemsIndexed(seriesCards, key = { _, card -> card.key }) { index, card ->
                    if (index >= seriesCards.size - 20 && seriesCards.size < totalCount) {
                        LaunchedEffect(seriesCards.size) { onLoadMore() }
                    }
                    val badge = when {
                        card.episodeCount > 0 && card.seasonCount > 1 -> "${card.seasonCount}S · ${card.episodeCount}B"
                        card.episodeCount > 0 -> "${card.episodeCount} Bölüm"
                        card.representative.rating.isNotBlank() -> "★ ${card.representative.rating}"
                        else -> ""
                    }
                    PosterListRow(
                        item = card.representative,
                        subtitle = displayNames[card.representative.groupName] ?: card.representative.groupName,
                        badgeText = badge,
                        onClick = { onSeriesCardClick(card) },
                        onToggleFavorite = { onToggleFavorite(card.representative) }
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(seriesCards, key = { _, card -> card.key }) { index, card ->
                    if (index >= seriesCards.size - 20 && seriesCards.size < totalCount) {
                        LaunchedEffect(seriesCards.size) { onLoadMore() }
                    }
                    val badge = when {
                        card.episodeCount > 0 && card.seasonCount > 1 -> "${card.seasonCount}S · ${card.episodeCount}B"
                        card.episodeCount > 0 -> "${card.episodeCount} Bölüm"
                        card.representative.rating.isNotBlank() -> "★ ${card.representative.rating}"
                        else -> ""
                    }
                    PosterItemCard(
                        item = card.representative,
                        badgeText = badge,
                        onClick = { onSeriesCardClick(card) },
                        onToggleFavorite = { onToggleFavorite(card.representative) }
                    )
                }
            }
        }
    }

    if (showCategorySheet) {
        val allSheetTotal = remember(categories, totalCount) {
            if (categories.isNotEmpty()) categories.sumOf { it.count } else totalCount
        }
        CategoryPickerSheet(
            categories = categories,
            totalCount = allSheetTotal,
            selectedCategory = selectedCategory,
            displayNames = displayNames,
            onSelectCategory = onCategorySelected,
            onDismiss = { showCategorySheet = false }
        )
    }

    if (selectedSeries != null) {
        SeriesEpisodesSheet(
            series = selectedSeries,
            episodes = episodes,
            isLoading = episodesLoading,
            onEpisodeClick = { ep -> onEpisodeClick(selectedSeries, ep) },
            onDismiss = onDismissSeriesSheet
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeriesEpisodesSheet(
    series: StreamItemEntity,
    episodes: List<SeriesEpisode>,
    isLoading: Boolean,
    onEpisodeClick: (SeriesEpisode) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val seasons = remember(episodes) { episodes.map { it.seasonNumber }.distinct().sorted() }
    var activeSeason by remember(seasons) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(series.name, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (seasons.isNotEmpty()) "${seasons.size} Sezon · ${episodes.size} Bölüm" else series.groupName,
                color = accent.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (series.plot.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(series.plot, color = TextSecondary, fontSize = 12.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.height(14.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accent.primary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(strings.loadingEpisodes, color = TextSecondary, fontSize = 13.sp)
                    }
                }
            } else if (episodes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(strings.noEpisodesFound, color = TextSecondary, fontSize = 13.sp)
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(seasons) { seasonNum ->
                        val selected = seasonNum == activeSeason
                        val epCountInSeason = remember(episodes, seasonNum) {
                            episodes.count { it.seasonNumber == seasonNum }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) accent.activeCardBg else ObsidianElevated)
                                .border(1.dp, if (selected) accent.primary else ObsidianBorder, RoundedCornerShape(10.dp))
                                .clickable { activeSeason = seasonNum }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "${strings.seasonLabel(seasonNum)} ($epCountInSeason)",
                                color = if (selected) accent.primary else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val seasonEpisodes = remember(episodes, activeSeason) {
                    episodes
                        .filter { it.seasonNumber == activeSeason }
                        .sortedBy { it.episodeNumber }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianElevated)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                                .clickable { onEpisodeClick(ep) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.iconBadgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accent.primary)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ep.episodeNumber}. Bölüm" +
                                        if (ep.title.isNotBlank() && ep.title != "${ep.episodeNumber}. Bölüm") " · ${ep.title}" else "",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ep.duration.isNotBlank()) {
                                    Text(ep.duration, color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
