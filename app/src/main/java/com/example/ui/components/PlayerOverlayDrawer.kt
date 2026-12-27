package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CategoryCount
import com.example.data.local.StreamItemEntity
import com.example.data.local.StreamType
import com.example.data.remote.GroupedSeriesCard
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class PlayerDrawerMode {
    CATEGORIES,
    CHANNELS
}

@Composable
fun PlayerOverlayDrawer(
    visible: Boolean,
    initialTab: StreamType,
    currentStreamId: Long,
    liveStreams: List<StreamItemEntity>,
    liveCategories: List<CategoryCount>,
    liveDisplayNames: Map<String, String>,
    selectedLiveCategory: String,
    liveTotalCount: Int,
    vodStreams: List<StreamItemEntity>,
    vodCategories: List<CategoryCount>,
    vodDisplayNames: Map<String, String>,
    selectedVodCategory: String,
    vodTotalCount: Int,
    seriesCards: List<GroupedSeriesCard>,
    seriesCategories: List<CategoryCount>,
    seriesDisplayNames: Map<String, String>,
    selectedSeriesCategory: String,
    seriesTotalCount: Int,
    onSelectCategory: (StreamType, String) -> Unit,
    onLoadMore: (StreamType) -> Unit,
    onPlayLive: (StreamItemEntity) -> Unit,
    onPlayVod: (StreamItemEntity) -> Unit,
    onSelectSeries: (GroupedSeriesCard) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    var activeTab by remember(visible, initialTab) { mutableStateOf(initialTab) }
    var mode by remember(visible) { mutableStateOf(PlayerDrawerMode.CATEGORIES) }

    if (visible) {
        BackHandler {
            onDismiss()
        }
    }

    val categories = when (activeTab) {
        StreamType.LIVE -> liveCategories
        StreamType.VOD -> vodCategories
        StreamType.SERIES -> seriesCategories
    }
    val displayNames = when (activeTab) {
        StreamType.LIVE -> liveDisplayNames
        StreamType.VOD -> vodDisplayNames
        StreamType.SERIES -> seriesDisplayNames
    }
    val selectedCategory = when (activeTab) {
        StreamType.LIVE -> selectedLiveCategory
        StreamType.VOD -> selectedVodCategory
        StreamType.SERIES -> selectedSeriesCategory
    }
    val allCategoriesSum = remember(categories) { categories.sumOf { it.count } }
    val headerContentCount = remember(activeTab, categories, selectedCategory, liveTotalCount, vodTotalCount, seriesTotalCount, allCategoriesSum) {
        if (selectedCategory.isNotEmpty()) {
            categories.firstOrNull { it.groupName == selectedCategory }?.count ?: 0
        } else if (categories.isNotEmpty()) {
            allCategoriesSum
        } else {
            when (activeTab) {
                StreamType.LIVE -> liveTotalCount
                StreamType.VOD -> vodTotalCount
                StreamType.SERIES -> seriesTotalCount
            }
        }
    }
    val allTabCount = remember(activeTab, categories, liveTotalCount, vodTotalCount, seriesTotalCount, allCategoriesSum) {
        if (categories.isNotEmpty()) allCategoriesSum else when (activeTab) {
            StreamType.LIVE -> liveTotalCount
            StreamType.VOD -> vodTotalCount
            StreamType.SERIES -> seriesTotalCount
        }
    }

    val categoryDisplayLabel = if (selectedCategory.isEmpty()) {
        "Tümü"
    } else {
        displayNames[selectedCategory] ?: selectedCategory
    }

    val headerTitle = if (mode == PlayerDrawerMode.CATEGORIES) {
        "TÜM KATEGORİLER"
    } else {
        val prefix = when (activeTab) {
            StreamType.LIVE -> "KANALLAR"
            StreamType.VOD -> "FİLMLER"
            StreamType.SERIES -> "DİZİLER"
        }
        "$prefix ($categoryDisplayLabel)"
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.84f)
                    .widthIn(max = 360.dp)
                    .background(ObsidianBg.copy(alpha = 0.97f))
                    .border(width = 1.dp, color = ObsidianBorder)
                    .systemBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("player_overlay_drawer")
            ) {
                // Header: Title + Subtitle + Swap button + Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headerTitle,
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$headerContentCount içerik",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }

                    IconButton(
                        onClick = {
                            mode = if (mode == PlayerDrawerMode.CATEGORIES) {
                                PlayerDrawerMode.CHANNELS
                            } else {
                                PlayerDrawerMode.CATEGORIES
                            }
                        },
                        modifier = Modifier.testTag("player_drawer_swap_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = if (mode == PlayerDrawerMode.CATEGORIES) "Kanallar" else "Tüm Kategoriler",
                            tint = accent.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("player_drawer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = TextPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3-Tab Segmented Pill: CANLI / FİLMLER / DİZİLER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrawerSegmentTab(
                        label = "CANLI",
                        selected = activeTab == StreamType.LIVE,
                        onClick = { activeTab = StreamType.LIVE },
                        testTag = "drawer_tab_live",
                        modifier = Modifier.weight(1f)
                    )
                    DrawerSegmentTab(
                        label = "FİLMLER",
                        selected = activeTab == StreamType.VOD,
                        onClick = { activeTab = StreamType.VOD },
                        testTag = "drawer_tab_vod",
                        modifier = Modifier.weight(1f)
                    )
                    DrawerSegmentTab(
                        label = "DİZİLER",
                        selected = activeTab == StreamType.SERIES,
                        onClick = { activeTab = StreamType.SERIES },
                        testTag = "drawer_tab_series",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (mode == PlayerDrawerMode.CATEGORIES) {
                    val catListState = rememberLazyListState()
                    LazyColumn(
                        state = catListState,
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        item(key = "all_categories_item") {
                            val isSelected = selectedCategory.isEmpty()
                            DrawerCategoryCard(
                                title = "Tümü",
                                count = allTabCount,
                                showCount = !isSelected,
                                selected = isSelected,
                                testTag = "drawer_cat_all",
                                onClick = {
                                    onSelectCategory(activeTab, "")
                                    mode = PlayerDrawerMode.CHANNELS
                                }
                            )
                        }

                        itemsIndexed(
                            items = categories,
                            key = { _, c -> "${activeTab.name}_${c.groupName}" }
                        ) { _, cat ->
                            val isSelected = selectedCategory == cat.groupName
                            DrawerCategoryCard(
                                title = displayNames[cat.groupName] ?: cat.groupName,
                                count = cat.count,
                                showCount = true,
                                selected = isSelected,
                                testTag = "drawer_cat_${cat.groupName}",
                                onClick = {
                                    onSelectCategory(activeTab, cat.groupName)
                                    mode = PlayerDrawerMode.CHANNELS
                                }
                            )
                        }
                    }
                } else {
                    val itemsListState = rememberLazyListState()
                    LaunchedEffect(activeTab, selectedCategory) {
                        itemsListState.scrollToItem(0)
                    }

                    when (activeTab) {
                        StreamType.LIVE -> {
                            if (liveStreams.isEmpty()) {
                                DrawerEmptyMessage("Kanal bulunamadı")
                            } else {
                                LazyColumn(
                                    state = itemsListState,
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
                                    itemsIndexed(
                                        items = liveStreams,
                                        key = { _, item -> "live_${item.id}" }
                                    ) { index, item ->
                                        if (index >= liveStreams.size - 20 && liveStreams.size < headerContentCount) {
                                            LaunchedEffect(liveStreams.size) { onLoadMore(StreamType.LIVE) }
                                        }
                                        val isPlaying = currentStreamId == item.id
                                        DrawerStreamCard(
                                            title = item.name,
                                            subtitle = displayNames[item.groupName] ?: item.groupName,
                                            isActive = isPlaying,
                                            testTag = "drawer_stream_${item.id}",
                                            onClick = { onPlayLive(item) }
                                        )
                                    }
                                }
                            }
                        }

                        StreamType.VOD -> {
                            if (vodStreams.isEmpty()) {
                                DrawerEmptyMessage("Film bulunamadı")
                            } else {
                                LazyColumn(
                                    state = itemsListState,
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
                                    itemsIndexed(
                                        items = vodStreams,
                                        key = { _, item -> "vod_${item.id}" }
                                    ) { index, item ->
                                        if (index >= vodStreams.size - 20 && vodStreams.size < headerContentCount) {
                                            LaunchedEffect(vodStreams.size) { onLoadMore(StreamType.VOD) }
                                        }
                                        val isPlaying = currentStreamId == item.id
                                        DrawerStreamCard(
                                            title = item.name,
                                            subtitle = displayNames[item.groupName] ?: item.groupName,
                                            isActive = isPlaying,
                                            testTag = "drawer_vod_${item.id}",
                                            onClick = { onPlayVod(item) }
                                        )
                                    }
                                }
                            }
                        }

                        StreamType.SERIES -> {
                            if (seriesCards.isEmpty()) {
                                DrawerEmptyMessage("Dizi bulunamadı")
                            } else {
                                LazyColumn(
                                    state = itemsListState,
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp)
                                ) {
                                    itemsIndexed(
                                        items = seriesCards,
                                        key = { _, card -> "series_${card.key}" }
                                    ) { index, card ->
                                        if (index >= seriesCards.size - 20 && seriesCards.size < seriesTotalCount) {
                                            LaunchedEffect(seriesCards.size) { onLoadMore(StreamType.SERIES) }
                                        }
                                        val isPlaying = currentStreamId == card.representative.id
                                        val groupLabel = displayNames[card.representative.groupName] ?: card.representative.groupName
                                        val subtitle = if (card.episodeCount > 0) {
                                            "$groupLabel · ${card.seasonCount}S ${card.episodeCount}B"
                                        } else {
                                            groupLabel
                                        }
                                        DrawerStreamCard(
                                            title = card.representative.name,
                                            subtitle = subtitle,
                                            isActive = isPlaying,
                                            testTag = "drawer_series_${card.key}",
                                            onClick = {
                                                onDismiss()
                                                onSelectSeries(card)
                                            }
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
private fun DrawerSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(if (selected) accent.primary else ObsidianElevated)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accent.onPrimary else TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DrawerCategoryCard(
    title: String,
    count: Int,
    showCount: Boolean,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) accent.activeCardBg else ObsidianSurface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent.primary else ObsidianBorder.copy(alpha = 0.5f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            color = if (selected) accent.primary else TextPrimary,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (showCount) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = count.toString(),
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun DrawerStreamCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isActive) accent.activeCardBg else ObsidianSurface)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) accent.primary else ObsidianBorder.copy(alpha = 0.5f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            color = if (isActive) accent.primary else TextPrimary,
            fontSize = 15.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle.uppercase(),
                color = TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DrawerEmptyMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = TextSecondary,
            fontSize = 14.sp
        )
    }
}
