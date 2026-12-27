package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CategoryCount
import com.example.player.PlayerTelemetry
import com.example.player.TrackOption
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerSheet(
    categories: List<CategoryCount>,
    totalCount: Int,
    selectedCategory: String,
    displayNames: Map<String, String> = emptyMap(),
    onSelectCategory: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = strings.categoriesSheetTitle,
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    CategorySheetRow(
                        title = strings.all,
                        count = totalCount,
                        selected = selectedCategory.isEmpty(),
                        onClick = {
                            onSelectCategory("")
                            onDismiss()
                        }
                    )
                }
                items(categories, key = { it.groupName }) { cat ->
                    CategorySheetRow(
                        title = displayNames[cat.groupName] ?: cat.groupName,
                        count = cat.count,
                        selected = selectedCategory == cat.groupName,
                        onClick = {
                            onSelectCategory(cat.groupName)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategorySheetRow(
    title: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) accent.activeCardBg else ObsidianElevated)
            .border(1.dp, if (selected) accent.primary else ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = if (selected) accent.primary else TextPrimary,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "($count)",
            color = if (selected) accent.primary else TextSecondary,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngineDiagnosticsAndTracksSheet(
    telemetry: PlayerTelemetry,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption?) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val accent = LocalTrioAccent.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.engineTracksTitle,
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            // Stream stats card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianElevated)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.streamStatsLabel,
                        color = accent.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                StatRow("Engine", "Media3 ExoPlayer 1.5.1 (HW + Fallback)")
                if (telemetry.resolutionExact.isNotBlank()) {
                    StatRow("Resolution", "${telemetry.resolutionExact} (${telemetry.resolutionBadge})")
                }
                if (telemetry.fpsBadge.isNotBlank()) StatRow("FPS", telemetry.fpsBadge)
                if (telemetry.videoCodec.isNotBlank()) StatRow("Video Codec", telemetry.videoCodec)
                if (telemetry.audioCodec.isNotBlank()) StatRow("Audio Codec", "${telemetry.audioCodec} ${telemetry.audioBadge}")
                if (telemetry.bitrateKbps > 0) StatRow("Bitrate", "${telemetry.bitrateKbps} kbps")
            }

            // Audio tracks
            if (telemetry.audioTracks.isNotEmpty()) {
                HorizontalDivider(color = ObsidianDivider)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.audioTracksLabel, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                telemetry.audioTracks.forEach { track ->
                    TrackRow(
                        label = track.label,
                        selected = track.isSelected,
                        onClick = { onSelectAudio(track) }
                    )
                }
            }

            // Subtitle tracks
            if (telemetry.subtitleTracks.isNotEmpty()) {
                HorizontalDivider(color = ObsidianDivider)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ClosedCaption, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.subtitleTracksLabel, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                TrackRow(
                    label = strings.subtitleOff,
                    selected = telemetry.subtitleTracks.none { it.isSelected },
                    onClick = { onSelectSubtitle(null) }
                )
                telemetry.subtitleTracks.forEach { track ->
                    TrackRow(
                        label = track.label,
                        selected = track.isSelected,
                        onClick = { onSelectSubtitle(track) }
                    )
                }
            }

            if (telemetry.audioTracks.isEmpty() && telemetry.subtitleTracks.isEmpty()) {
                Text(
                    text = strings.noTracksAvailable,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = TextSecondary, fontSize = 12.sp)
        Text(text = value, color = TextPrimary, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
    }
}

@Composable
private fun TrackRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) accent.activeCardBg else ObsidianElevated)
            .border(1.dp, if (selected) accent.primary else ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) accent.primary else TextPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
        }
    }
}
