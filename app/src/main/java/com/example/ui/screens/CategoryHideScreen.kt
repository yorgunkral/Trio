package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.local.ManagedCategory
import com.example.data.local.StreamType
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

enum class CategoryMoveDirection {
    TOP,
    UP,
    DOWN
}

@Composable
fun CategoryHideScreen(
    hasActivePlaylist: Boolean,
    liveManagedCategories: List<ManagedCategory>,
    vodManagedCategories: List<ManagedCategory>,
    seriesManagedCategories: List<ManagedCategory>,
    liveCategorySortAlpha: Boolean,
    vodCategorySortAlpha: Boolean,
    seriesCategorySortAlpha: Boolean,
    liveContentSortMode: com.example.data.local.SortMode,
    vodContentSortMode: com.example.data.local.SortMode,
    seriesContentSortMode: com.example.data.local.SortMode,
    onSetCategoryHidden: (StreamType, String, Boolean) -> Unit,
    onSetAllHidden: (StreamType, Boolean) -> Unit,
    onRenameCategory: (StreamType, String, String) -> Unit,
    onCreateCategory: (StreamType, String) -> Unit,
    onDeleteCustomCategory: (StreamType, String) -> Unit,
    onMoveCategory: (StreamType, String, CategoryMoveDirection) -> Unit,
    onToggleCategoryOrderAlpha: (StreamType) -> Unit,
    onCycleContentOrderMode: (StreamType) -> Unit,
    onAddPlaylistClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    var selectedType by remember { mutableStateOf(StreamType.LIVE) }
    var menuCategory by remember { mutableStateOf<Pair<ManagedCategory, Int>?>(null) }
    var renameTarget by remember { mutableStateOf<ManagedCategory?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createInput by remember { mutableStateOf("") }

    BackHandler(onBack = onBack)

    val categories = when (selectedType) {
        StreamType.LIVE -> liveManagedCategories
        StreamType.VOD -> vodManagedCategories
        StreamType.SERIES -> seriesManagedCategories
    }
    val categorySortAlpha = when (selectedType) {
        StreamType.LIVE -> liveCategorySortAlpha
        StreamType.VOD -> vodCategorySortAlpha
        StreamType.SERIES -> seriesCategorySortAlpha
    }
    val contentSortMode = when (selectedType) {
        StreamType.LIVE -> liveContentSortMode
        StreamType.VOD -> vodContentSortMode
        StreamType.SERIES -> seriesContentSortMode
    }
    val headerTitle = when (selectedType) {
        StreamType.LIVE -> strings.liveCategoriesScreenTitle
        StreamType.VOD -> strings.vodCategoriesScreenTitle
        StreamType.SERIES -> strings.seriesCategoriesScreenTitle
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp)
            .padding(top = 8.dp)
    ) {
        // Header row matching screenshot: Back square button + dynamic title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .testTag("hide_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backToHome,
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = headerTitle,
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Live / VOD / Series segmented tabs showing visible / total count
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                Triple(StreamType.LIVE, strings.tabLive, liveManagedCategories),
                Triple(StreamType.VOD, strings.tabVod, vodManagedCategories),
                Triple(StreamType.SERIES, strings.tabSeries, seriesManagedCategories)
            ).forEach { (type, label, list) ->
                val selected = selectedType == type
                val visibleCount = list.count { !it.isHidden }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) accent.activeCardBg else ObsidianSurface)
                        .then(
                            if (selected) Modifier.border(1.5.dp, accent.primary, RoundedCornerShape(10.dp))
                            else Modifier
                        )
                        .clickable { selectedType = type }
                        .testTag("hide_tab_${type.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) accent.primary else TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                    Text(
                        text = "$visibleCount/${list.size}",
                        color = if (selected) accent.primary.copy(alpha = 0.9f) else TextTertiary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (!hasActivePlaylist) {
            EmptyPlaylistPlaceholder(onAddPlaylistClick = onAddPlaylistClick)
            return
        }

        // Top action row: Tümünü göster / Tümünü gizle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionOutlineButton(
                icon = Icons.Rounded.Visibility,
                label = strings.showAll,
                onClick = { onSetAllHidden(selectedType, false) },
                testTag = "hide_show_all_btn",
                modifier = Modifier.weight(1f)
            )
            ActionOutlineButton(
                icon = Icons.Rounded.VisibilityOff,
                label = strings.hideAll,
                onClick = { onSetAllHidden(selectedType, true) },
                testTag = "hide_hide_all_btn",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // + Yeni kategori button
        ActionOutlineButton(
            icon = Icons.Rounded.Add,
            label = strings.newCategory,
            onClick = {
                createInput = ""
                showCreateDialog = true
            },
            testTag = "hide_new_category_btn",
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Sort buttons: Kategori sırası / İçerik sırası
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SortModeButton(
                title = strings.categoryOrder,
                valueLabel = if (categorySortAlpha) strings.orderAlpha else strings.orderCustom,
                active = categorySortAlpha,
                onClick = { onToggleCategoryOrderAlpha(selectedType) },
                testTag = "hide_category_order_btn",
                modifier = Modifier.weight(1f)
            )
            SortModeButton(
                title = strings.contentOrder,
                valueLabel = when (contentSortMode) {
                    com.example.data.local.SortMode.DEFAULT -> strings.orderCustom
                    com.example.data.local.SortMode.AZ -> "A–Z"
                    com.example.data.local.SortMode.ZA -> "Z–A"
                },
                active = contentSortMode != com.example.data.local.SortMode.DEFAULT,
                onClick = { onCycleContentOrderMode(selectedType) },
                testTag = "hide_content_order_btn",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (categories.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(strings.noCategoriesFound, color = TextSecondary, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = categories,
                    key = { _, item -> "${selectedType.name}_${item.originalName}" }
                ) { index, cat ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ObsidianSurface)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                                .clickable { onSetCategoryHidden(selectedType, cat.originalName, !cat.isHidden) }
                                .padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (cat.isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (cat.isHidden) strings.showAction else strings.hideAction,
                                tint = if (cat.isHidden) TextTertiary else accent.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat.displayName,
                                    color = if (cat.isHidden) TextTertiary else TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (cat.count > 0 || cat.isCustom) {
                                    Text(
                                        text = if (cat.isCustom) strings.newCategory else "${cat.count}",
                                        color = TextSecondary.copy(alpha = if (cat.isHidden) 0.5f else 0.85f),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = !cat.isHidden,
                                onCheckedChange = { visible ->
                                    onSetCategoryHidden(selectedType, cat.originalName, !visible)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = accent.onPrimary,
                                    checkedTrackColor = accent.primary,
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = ObsidianElevated,
                                    uncheckedBorderColor = ObsidianBorder
                                )
                            )
                        }

                        // Tune / sliders button matching screenshot
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianSurface)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                                .clickable { menuCategory = cat to (index + 1) }
                                .testTag("hide_tune_btn_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = cat.displayName,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Action dialog matching Screenshot exactly (TR ⚡ Premium Belgesel 9/52 -> Adını değiştir / En üste taşı / Yukarı taşı / Aşağı taşı / Gizle / Yeni kategori)
    menuCategory?.let { (cat, posOneBased) ->
        val total = categories.size
        AlertDialog(
            onDismissRequest = { menuCategory = null },
            containerColor = ObsidianElevated,
            titleContentColor = TextPrimary,
            title = {
                Text(
                    text = "${cat.displayName}  $posOneBased/$total",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    DialogMenuOption(strings.rename) {
                        menuCategory = null
                        renameTarget = cat
                        renameInput = cat.displayName
                    }
                    DialogMenuOption(strings.moveToTop) {
                        menuCategory = null
                        onMoveCategory(selectedType, cat.originalName, CategoryMoveDirection.TOP)
                    }
                    DialogMenuOption(strings.moveUp) {
                        menuCategory = null
                        onMoveCategory(selectedType, cat.originalName, CategoryMoveDirection.UP)
                    }
                    DialogMenuOption(strings.moveDown) {
                        menuCategory = null
                        onMoveCategory(selectedType, cat.originalName, CategoryMoveDirection.DOWN)
                    }
                    DialogMenuOption(if (cat.isHidden) strings.showAction else strings.hideAction) {
                        menuCategory = null
                        onSetCategoryHidden(selectedType, cat.originalName, !cat.isHidden)
                    }
                    DialogMenuOption(strings.newCategory) {
                        menuCategory = null
                        createInput = ""
                        showCreateDialog = true
                    }
                    if (cat.isCustom) {
                        DialogMenuOption(strings.deleteCategory, textColor = Color(0xFFFF6B6B)) {
                            menuCategory = null
                            onDeleteCustomCategory(selectedType, cat.originalName)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuCategory = null }) {
                    Text(strings.close, color = accent.primary)
                }
            }
        )
    }

    // Rename dialog
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ObsidianElevated,
            titleContentColor = TextPrimary,
            title = { Text(strings.rename, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    placeholder = { Text(strings.categoryNameHint, color = TextTertiary) },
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
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(strings.cancel, color = TextSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameCategory(selectedType, target.originalName, renameInput.trim())
                        renameTarget = null
                    }
                ) {
                    Text(strings.save, color = accent.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Create custom category dialog
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = ObsidianElevated,
            titleContentColor = TextPrimary,
            title = { Text(strings.newCategory, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = createInput,
                    onValueChange = { createInput = it },
                    placeholder = { Text(strings.categoryNameHint, color = TextTertiary) },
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
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(strings.cancel, color = TextSecondary)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = createInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateCategory(selectedType, trimmed)
                        }
                        showCreateDialog = false
                    }
                ) {
                    Text(strings.save, color = accent.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun ActionOutlineButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SortModeButton(
    title: String,
    valueLabel: String,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) accent.activeCardBg else ObsidianSurface)
            .border(1.dp, if (active) accent.primary else ObsidianBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            color = if (active) accent.primary else TextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
        Text(
            text = valueLabel,
            color = if (active) accent.primary.copy(alpha = 0.85f) else TextTertiary,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun DialogMenuOption(
    label: String,
    textColor: Color = TextPrimary,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal
        )
    }
}
