package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AspectRatioMode
import com.example.data.local.CategoryCount
import com.example.data.local.ContentViewMode
import com.example.data.local.EpgProgramEntity
import com.example.data.local.SortMode
import com.example.data.local.StreamItemEntity
import com.example.player.PlayerTelemetry
import com.example.player.TrioPlayerEngine
import com.example.ui.components.CategoryPickerSheet
import com.example.ui.components.ChannelLogoBox
import com.example.ui.components.EqualizerBars
import com.example.ui.components.TrioPlayerSurface
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.LiveRedBg
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveScreen(
    engine: TrioPlayerEngine,
    telemetry: PlayerTelemetry,
    aspectRatioMode: AspectRatioMode,
    hasActivePlaylist: Boolean,
    channels: List<StreamItemEntity>,
    totalCount: Int,
    categories: List<CategoryCount>,
    displayNames: Map<String, String> = emptyMap(),
    selectedCategory: String,
    favoritesOnly: Boolean,
    sortMode: SortMode,
    viewMode: ContentViewMode,
    searchQuery: String,
    isRecording: Boolean = false,
    recordingBytes: Long = 0L,
    epgNowMap: Map<String, EpgProgramEntity>,
    onCategorySelected: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onCycleSortMode: () -> Unit,
    onToggleViewMode: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onChannelClick: (StreamItemEntity) -> Unit,
    onToggleFavorite: (StreamItemEntity) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleRecord: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onOpenTracksSheet: () -> Unit,
    onEnterPip: () -> Unit,
    onAddPlaylistClick: () -> Unit,
    onVoiceCommandClick: (() -> Unit)? = null,
    onPreviousChannel: () -> Unit = {},
    onNextChannel: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    var showSearch by remember { mutableStateOf(searchQuery.isNotEmpty()) }
    var showCategorySheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .padding(top = 10.dp)
    ) {
        // Top 16:9 Live Player surface (matching Screenshot 2)
        TrioPlayerSurface(
            engine = engine,
            telemetry = telemetry,
            aspectRatioMode = aspectRatioMode,
            isFullscreen = false,
            hasActivePlaylist = hasActivePlaylist,
            onToggleFullscreen = onToggleFullscreen,
            onCycleAspectRatio = onCycleAspectRatio,
            onOpenTracksSheet = onOpenTracksSheet,
            onEnterPip = onEnterPip,
            onAddPlaylistClick = onAddPlaylistClick,
            onPreviousChannel = onPreviousChannel,
            onNextChannel = onNextChannel,
            onVoiceCommandClick = onVoiceCommandClick,
            isRecording = isRecording,
            recordingBytes = recordingBytes,
            onToggleRecord = onToggleRecord,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Single compact toolbar row: [≡ Tümü] [Search] [AZ/ZA/↕] [Grid/List] [★] [⛶] [● Record]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pillShape = RoundedCornerShape(10.dp)
            val categoryLabel = if (selectedCategory.isEmpty()) strings.all else (displayNames[selectedCategory] ?: selectedCategory)

            Row(
                modifier = Modifier
                    .weight(1.35f)
                    .height(44.dp)
                    .clip(pillShape)
                    .background(accent.activeCardBg)
                    .border(1.5.dp, accent.primary, pillShape)
                    .clickable { showCategorySheet = true }
                    .testTag("live_category_button")
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = strings.categoriesSheetTitle,
                    tint = accent.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = categoryLabel,
                    color = accent.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            ToolbarSquareButton(
                active = showSearch || searchQuery.isNotEmpty(),
                testTag = "live_search_toggle_btn",
                onClick = { showSearch = !showSearch },
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = strings.searchHint,
                    tint = if (showSearch || searchQuery.isNotEmpty()) accent.primary else TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            ToolbarSquareButton(
                active = sortMode != SortMode.DEFAULT,
                testTag = "live_sort_mode_toggle",
                onClick = onCycleSortMode,
                modifier = Modifier.weight(1f)
            ) {
                SortModeButtonContent(mode = sortMode)
            }

            ToolbarSquareButton(
                active = false,
                testTag = "live_view_mode_toggle",
                onClick = onToggleViewMode,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (viewMode == ContentViewMode.GRID_3) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (viewMode == ContentViewMode.GRID_3) "List" else "3-Column Grid",
                    tint = accent.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            ToolbarSquareButton(
                active = favoritesOnly,
                testTag = "live_favorites_toggle",
                onClick = onToggleFavoritesOnly,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = strings.favoritesOnly,
                    tint = if (favoritesOnly) accent.primary else TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            ToolbarSquareButton(
                active = false,
                testTag = "live_fullscreen_button",
                onClick = onToggleFullscreen,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "Fullscreen",
                    tint = TextPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Record dot button: white dot when idle, glowing red dot while recording!
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isRecording) LiveRedBg else ObsidianSurface)
                    .border(
                        width = if (isRecording) 1.5.dp else 1.dp,
                        color = if (isRecording) LiveRed else ObsidianBorder,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable(onClick = onToggleRecord)
                    .testTag("live_record_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (isRecording) LiveRed else Color.White)
                )
            }
        }

        AnimatedVisibility(visible = showSearch || searchQuery.isNotEmpty()) {
            Column {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = strings.searchHint,
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    placeholder = { Text(strings.searchHint, color = TextTertiary, fontSize = 13.sp, maxLines = 1) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            if (searchQuery.isNotEmpty()) onSearchQueryChange("") else showSearch = false
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = TextSecondary)
                        }
                    },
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
                        .testTag("live_search_input")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Channel list or clean empty state
        if (!hasActivePlaylist) {
            EmptyPlaylistPlaceholder(onAddPlaylistClick = onAddPlaylistClick)
        } else if (channels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.noChannelsFound,
                    color = TextSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else if (viewMode == ContentViewMode.GRID_3) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                gridItemsIndexed(channels, key = { _, ch -> ch.id }) { index, channel ->
                    if (index >= channels.size - 20 && channels.size < totalCount) {
                        androidx.compose.runtime.LaunchedEffect(channels.size) { onLoadMore() }
                    }
                    val isSelected = telemetry.streamId == channel.id
                    ChannelGridCard(
                        channel = channel,
                        isPlayingSelected = isSelected,
                        onClick = { onChannelClick(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) }
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(channels, key = { _, ch -> ch.id }) { index, channel ->
                    if (index >= channels.size - 20 && channels.size < totalCount) {
                        androidx.compose.runtime.LaunchedEffect(channels.size) {
                            onLoadMore()
                        }
                    }
                    val isSelected = telemetry.streamId == channel.id
                    val epgKey = channel.tvgId.ifEmpty { channel.remoteId }
                    val currentEpg = epgNowMap[epgKey] ?: epgNowMap[channel.name]
                    ChannelRowCard(
                        channel = channel,
                        epg = currentEpg,
                        isPlayingSelected = isSelected,
                        isActivelyPlaying = isSelected && telemetry.isPlaying,
                        onClick = { onChannelClick(channel) },
                        onToggleFavorite = { onToggleFavorite(channel) }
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
private fun ChannelGridCard(
    channel: StreamItemEntity,
    isPlayingSelected: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isPlayingSelected) accent.activeCardBg else ObsidianSurface)
            .border(
                width = if (isPlayingSelected) 1.5.dp else 1.dp,
                color = if (isPlayingSelected) accent.primary else ObsidianBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag("channel_grid_${channel.id}")
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ChannelLogoBox(
                name = channel.name,
                logoUrl = channel.logoUrl,
                size = 48.dp,
                modifier = Modifier.align(Alignment.Center)
            )
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Icon(
                    imageVector = if (channel.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = "Favorite",
                    tint = if (channel.isFavorite) accent.primary else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = channel.name,
            color = if (isPlayingSelected) accent.primary else TextPrimary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SortModeButtonContent(mode: SortMode) {
    val accent = LocalTrioAccent.current
    when (mode) {
        SortMode.DEFAULT -> Icon(
            imageVector = Icons.Rounded.SwapVert,
            contentDescription = "Varsayılan sıralama",
            tint = TextPrimary,
            modifier = Modifier.size(20.dp)
        )
        SortMode.AZ -> Text(
            text = "AZ",
            color = accent.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        SortMode.ZA -> Text(
            text = "ZA",
            color = accent.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ToolbarSquareButton(
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (active) accent.activeCardBg else ObsidianSurface)
            .border(1.dp, if (active) accent.primary else ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun ChannelRowCard(
    channel: StreamItemEntity,
    epg: EpgProgramEntity?,
    isPlayingSelected: Boolean,
    isActivelyPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)
    val bgBrush = if (isPlayingSelected) {
        Brush.horizontalGradient(
            colors = listOf(accent.activeCardBg, ObsidianSurface)
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(ObsidianSurface, ObsidianSurface)
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(
                width = if (isPlayingSelected) 1.5.dp else 1.dp,
                color = if (isPlayingSelected) accent.primary else ObsidianBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag("channel_row_${channel.id}")
            .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChannelLogoBox(
            name = channel.name,
            logoUrl = channel.logoUrl,
            size = 46.dp
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            if (epg != null) {
                val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
                val startStr = timeFmt.format(Date(epg.startMillis))
                val endStr = timeFmt.format(Date(epg.endMillis))
                val progress = remember(epg.startMillis, epg.endMillis) {
                    val now = System.currentTimeMillis()
                    val span = (epg.endMillis - epg.startMillis).coerceAtLeast(1L)
                    ((now - epg.startMillis).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                }
                Text(
                    text = "$startStr - $endStr · ${epg.title}",
                    color = accent.primary.copy(alpha = 0.9f),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFF2D3140))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent.primary)
                    )
                }
            } else {
                Text(
                    text = channel.groupName,
                    color = if (isPlayingSelected) accent.primary.copy(alpha = 0.85f) else TextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (isPlayingSelected) {
            Spacer(modifier = Modifier.width(8.dp))
            EqualizerBars(
                color = accent.primary,
                isAnimating = isActivelyPlaying
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.testTag("favorite_btn_${channel.id}")
        ) {
            Icon(
                imageVector = if (channel.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                contentDescription = "Favorite",
                tint = if (channel.isFavorite) accent.primary else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun EmptyPlaylistPlaceholder(
    onAddPlaylistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(20.dp))
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.iconBadgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.noPlaylistTitle,
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.noPlaylistSubtitle,
                color = TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onAddPlaylistClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.primary,
                    contentColor = accent.onPrimary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_add_playlist_btn")
            ) {
                Text(strings.addPlaylistBtn, fontWeight = FontWeight.Bold)
            }
        }
    }
}
