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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.StreamType
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CategoriesScreen(
    hasActivePlaylist: Boolean,
    liveCategories: List<CategoryCount>,
    vodCategories: List<CategoryCount>,
    seriesCategories: List<CategoryCount>,
    liveDisplayNames: Map<String, String> = emptyMap(),
    vodDisplayNames: Map<String, String> = emptyMap(),
    seriesDisplayNames: Map<String, String> = emptyMap(),
    isCompact: Boolean = false,
    onToggleCompact: () -> Unit = {},
    onOpenCategory: (StreamType, String) -> Unit,
    onAddPlaylistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    var selectedType by remember { mutableStateOf(StreamType.LIVE) }

    if (!hasActivePlaylist) {
        EmptyPlaylistPlaceholder(onAddPlaylistClick = onAddPlaylistClick, modifier = modifier)
        return
    }

    val activeList = when (selectedType) {
        StreamType.LIVE -> liveCategories
        StreamType.VOD -> vodCategories
        StreamType.SERIES -> seriesCategories
    }
    val activeDisplayNames = when (selectedType) {
        StreamType.LIVE -> liveDisplayNames
        StreamType.VOD -> vodDisplayNames
        StreamType.SERIES -> seriesDisplayNames
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .padding(top = 12.dp)
    ) {
        // Segmented selector + compact/list toggle button on the far right
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val liveSum = remember(liveCategories) { liveCategories.sumOf { it.count } }
                val vodSum = remember(vodCategories) { vodCategories.sumOf { it.count } }
                val seriesSum = remember(seriesCategories) { seriesCategories.sumOf { it.count } }
                listOf(
                    Triple(StreamType.LIVE, strings.tabLive, liveSum),
                    Triple(StreamType.VOD, strings.tabVod, vodSum),
                    Triple(StreamType.SERIES, strings.tabSeries, seriesSum)
                ).forEach { (type, label, count) ->
                    val selected = selectedType == type
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) accent.activeCardBg else ObsidianSurface)
                            .then(
                                if (selected) Modifier.border(1.5.dp, accent.primary, RoundedCornerShape(10.dp))
                                else Modifier
                            )
                            .clickable { selectedType = type }
                            .testTag("cat_segment_${type.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) accent.primary else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                        Text(
                            text = count.toString(),
                            color = if (selected) accent.primary.copy(alpha = 0.9f) else TextSecondary.copy(alpha = 0.75f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            // Small compact / list toggle button on the far right
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 60.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCompact) accent.activeCardBg else ObsidianSurface)
                    .border(
                        width = if (isCompact) 1.5.dp else 1.dp,
                        color = if (isCompact) accent.primary else ObsidianBorder,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(onClick = onToggleCompact)
                    .testTag("categories_layout_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isCompact) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = if (isCompact) "Liste görünümü" else "Kompakt görünüm",
                    tint = accent.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (activeList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(strings.noCategoriesFound, color = TextSecondary, fontSize = 14.sp)
            }
        } else if (!isCompact) {
            // Full-width clean List view
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                item(key = "all_list_item") {
                    CategoryListRow(
                        title = strings.all,
                        count = activeList.sumOf { it.count },
                        highlighted = true,
                        onClick = { onOpenCategory(selectedType, "") }
                    )
                }
                items(activeList, key = { "${selectedType.name}_list_${it.groupName}" }) { cat ->
                    CategoryListRow(
                        title = activeDisplayNames[cat.groupName] ?: cat.groupName,
                        count = cat.count,
                        highlighted = false,
                        onClick = { onOpenCategory(selectedType, cat.groupName) }
                    )
                }
            }
        } else {
            // Compact 2-column grid view
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                item {
                    CategoryCompactTile(
                        title = strings.all,
                        count = activeList.sumOf { it.count },
                        highlighted = true,
                        onClick = { onOpenCategory(selectedType, "") }
                    )
                }
                items(activeList, key = { "${selectedType.name}_grid_${it.groupName}" }) { cat ->
                    CategoryCompactTile(
                        title = activeDisplayNames[cat.groupName] ?: cat.groupName,
                        count = cat.count,
                        highlighted = false,
                        onClick = { onOpenCategory(selectedType, cat.groupName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryListRow(
    title: String,
    count: Int,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (highlighted) accent.activeCardBg else ObsidianSurface)
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) accent.primary else ObsidianBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.iconBadgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = accent.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = if (highlighted) accent.primary else TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = count.toString(),
            color = accent.primary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CategoryCompactTile(
    title: String,
    count: Int,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (highlighted) accent.activeCardBg else ObsidianSurface)
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                color = if (highlighted) accent.primary else ObsidianBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = accent.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = count.toString(),
                color = accent.primary,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianElevated)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            color = if (highlighted) accent.primary else TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
