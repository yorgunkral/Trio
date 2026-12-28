package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextSecondary

enum class MainTab {
    CATEGORY,
    LIVE,
    VOD,
    SERIES,
    SETTINGS
}

@Composable
fun TrioBottomBar(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = ObsidianDivider, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTabItem(
                label = strings.tabCategory,
                icon = if (selectedTab == MainTab.CATEGORY) Icons.Rounded.GridView else Icons.Outlined.GridView,
                selected = selectedTab == MainTab.CATEGORY,
                testTag = "nav_category",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.CATEGORY) },
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = strings.tabLive,
                icon = if (selectedTab == MainTab.LIVE) Icons.Rounded.LiveTv else Icons.Outlined.LiveTv,
                selected = selectedTab == MainTab.LIVE,
                testTag = "nav_live",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.LIVE) },
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = strings.tabVod,
                icon = if (selectedTab == MainTab.VOD) Icons.Rounded.Movie else Icons.Outlined.Movie,
                selected = selectedTab == MainTab.VOD,
                testTag = "nav_vod",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.VOD) },
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = strings.tabSeries,
                icon = if (selectedTab == MainTab.SERIES) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                selected = selectedTab == MainTab.SERIES,
                testTag = "nav_series",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.SERIES) },
                modifier = Modifier.weight(1f)
            )
            BottomTabItem(
                label = strings.tabSettings,
                icon = if (selectedTab == MainTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                selected = selectedTab == MainTab.SETTINGS,
                testTag = "nav_settings",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    accentColor: Color,
    activeBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) activeBg else ObsidianSurface,
        animationSpec = tween(180),
        label = "tab_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor else Color(0xFF222634),
        animationSpec = tween(180),
        label = "tab_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) accentColor else TextSecondary,
        animationSpec = tween(180),
        label = "tab_content"
    )
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(shape)
            .background(bgColor)
            .border(width = if (selected) 1.5.dp else 1.dp, color = borderColor, shape = shape)
            .tvClickable(shape = shape, onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TrioNavigationRail(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current

    Row(
        modifier = modifier
            .fillMaxHeight()
            .background(ObsidianBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(88.dp)
                .padding(horizontal = 8.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BottomTabItem(
                label = strings.tabCategory,
                icon = if (selectedTab == MainTab.CATEGORY) Icons.Rounded.GridView else Icons.Outlined.GridView,
                selected = selectedTab == MainTab.CATEGORY,
                testTag = "rail_category",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.CATEGORY) },
                modifier = Modifier.fillMaxWidth()
            )
            BottomTabItem(
                label = strings.tabLive,
                icon = if (selectedTab == MainTab.LIVE) Icons.Rounded.LiveTv else Icons.Outlined.LiveTv,
                selected = selectedTab == MainTab.LIVE,
                testTag = "rail_live",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.LIVE) },
                modifier = Modifier.fillMaxWidth()
            )
            BottomTabItem(
                label = strings.tabVod,
                icon = if (selectedTab == MainTab.VOD) Icons.Rounded.Movie else Icons.Outlined.Movie,
                selected = selectedTab == MainTab.VOD,
                testTag = "rail_vod",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.VOD) },
                modifier = Modifier.fillMaxWidth()
            )
            BottomTabItem(
                label = strings.tabSeries,
                icon = if (selectedTab == MainTab.SERIES) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary,
                selected = selectedTab == MainTab.SERIES,
                testTag = "rail_series",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.SERIES) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.weight(1f))
            BottomTabItem(
                label = strings.tabSettings,
                icon = if (selectedTab == MainTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                selected = selectedTab == MainTab.SETTINGS,
                testTag = "rail_settings",
                accentColor = accent.primary,
                activeBg = accent.activeCardBg,
                onClick = { onTabSelected(MainTab.SETTINGS) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Column(modifier = Modifier.fillMaxHeight().width(1.dp).background(ObsidianDivider)) {}
    }
}
