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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed as lazyListItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.local.CategoryCount
import com.example.data.local.ContentViewMode
import com.example.data.local.SortMode
import com.example.data.local.StreamItemEntity
import com.example.player.MediaDownloadState
import com.example.ui.components.CategoryPickerSheet
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun VodScreen(
    hasActivePlaylist: Boolean,
    movies: List<StreamItemEntity>,
    totalCount: Int,
    categories: List<CategoryCount>,
    displayNames: Map<String, String> = emptyMap(),
    selectedCategory: String,
    favoritesOnly: Boolean,
    sortMode: SortMode,
    viewMode: ContentViewMode,
    searchQuery: String,
    downloadStates: Map<String, MediaDownloadState> = emptyMap(),
    onCategorySelected: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onCycleSortMode: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onMovieClick: (StreamItemEntity) -> Unit,
    onDownloadMovie: (StreamItemEntity) -> Unit = {},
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

        // Filter row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val allCategoriesTotal = remember(categories) { categories.sumOf { it.count } }
            val activeCategoryCount = remember(categories, selectedCategory, totalCount, allCategoriesTotal) {
                if (selectedCategory.isEmpty()) {
                    if (categories.isNotEmpty()) allCategoriesTotal else totalCount
                } else {
                    categories.firstOrNull { it.groupName == selectedCategory }?.count ?: 0
                }
            }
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
                    text = "($activeCategoryCount)",
                    color = accent.primary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sortMode != SortMode.DEFAULT) accent.activeCardBg else ObsidianSurface)
                    .border(1.dp, if (sortMode != SortMode.DEFAULT) accent.primary else ObsidianBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onCycleSortMode)
                    .testTag("vod_sort_mode_toggle"),
                contentAlignment = Alignment.Center
            ) {
                SortModeButtonContent(mode = sortMode)
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleViewMode)
                    .testTag("vod_view_mode_toggle"),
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
                .testTag("vod_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (movies.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(strings.noMoviesFound, color = TextSecondary, fontSize = 14.sp)
            }
        } else if (viewMode == ContentViewMode.LIST) {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                lazyListItemsIndexed(movies, key = { _, m -> m.id }) { index, movie ->
                    if (index >= movies.size - 20 && movies.size < totalCount) {
                        androidx.compose.runtime.LaunchedEffect(movies.size) { onLoadMore() }
                    }
                    PosterListRow(
                        item = movie,
                        subtitle = displayNames[movie.groupName] ?: movie.groupName,
                        downloadState = downloadStates["vod_${movie.id}"],
                        onClick = { onMovieClick(movie) },
                        onDownloadClick = { onDownloadMovie(movie) },
                        onToggleFavorite = { onToggleFavorite(movie) }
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
                itemsIndexed(movies, key = { _, m -> m.id }) { index, movie ->
                    if (index >= movies.size - 20 && movies.size < totalCount) {
                        androidx.compose.runtime.LaunchedEffect(movies.size) {
                            onLoadMore()
                        }
                    }
                    PosterItemCard(
                        item = movie,
                        downloadState = downloadStates["vod_${movie.id}"],
                        onClick = { onMovieClick(movie) },
                        onDownloadClick = { onDownloadMovie(movie) },
                        onToggleFavorite = { onToggleFavorite(movie) }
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
}

@Composable
fun PosterListRow(
    item: StreamItemEntity,
    subtitle: String,
    badgeText: String = "",
    downloadState: MediaDownloadState? = null,
    onClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .testTag("poster_row_${item.id}")
            .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(50.dp)
                .height(68.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0E1118)),
            contentAlignment = Alignment.Center
        ) {
            if (item.logoUrl.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(item.logoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(22.dp))
                        }
                    }
                )
            } else {
                Icon(Icons.Rounded.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = badgeText.ifBlank { if (item.rating.isNotBlank()) "★ ${item.rating}" else "" }
            if (meta.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = meta,
                    color = accent.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        if (onDownloadClick != null) {
            DownloadIconButton(
                state = downloadState,
                onClick = onDownloadClick,
                testTag = "vod_download_row_${item.id}"
            )
        }
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = "Favorite",
                tint = if (item.isFavorite) accent.primary else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun DownloadIconButton(
    state: MediaDownloadState?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    IconButton(
        onClick = onClick,
        modifier = modifier.testTag(testTag)
    ) {
        when (state) {
            is MediaDownloadState.Downloading -> {
                CircularProgressIndicator(
                    color = accent.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            }
            is MediaDownloadState.Completed -> {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "İndirildi",
                    tint = SuccessGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "İndir",
                    tint = accent.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun PosterItemCard(
    item: StreamItemEntity,
    badgeText: String = "",
    downloadState: MediaDownloadState? = null,
    onClick: () -> Unit,
    onDownloadClick: (() -> Unit)? = null,
    onToggleFavorite: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .testTag("poster_card_${item.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .background(Color(0xFF0E1118))
        ) {
            if (item.logoUrl.isNotBlank()) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(item.logoUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(30.dp))
                        }
                    }
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = TextTertiary, modifier = Modifier.size(30.dp))
                }
            }

            // Gradient scrim for legible badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
            )

            val topBadge = badgeText.ifBlank { if (item.rating.isNotBlank()) "★ ${item.rating}" else "" }
            if (topBadge.isNotBlank()) {
                Text(
                    text = topBadge,
                    color = accent.primary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            if (onDownloadClick != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(8.dp))
                        .clickable(onClick = onDownloadClick)
                        .testTag("vod_download_grid_${item.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    when (downloadState) {
                        is MediaDownloadState.Downloading -> CircularProgressIndicator(
                            color = accent.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(14.dp)
                        )
                        is MediaDownloadState.Completed -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "İndirildi",
                            tint = SuccessGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        else -> Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "İndir",
                            tint = accent.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accent.onPrimary, modifier = Modifier.size(18.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.name,
                color = TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (item.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Favorite",
                    tint = if (item.isFavorite) accent.primary else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
