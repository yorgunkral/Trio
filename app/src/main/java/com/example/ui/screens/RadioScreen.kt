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
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.remote.RadioStation
import com.example.player.PlayerTelemetry
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private data class RadioCountryOption(val code: String?, val label: String)

private val RADIO_COUNTRIES = listOf(
    RadioCountryOption("TR", "Türkiye"),
    RadioCountryOption("AZ", "Azerbaycan"),
    RadioCountryOption("DE", "Almanya"),
    RadioCountryOption("GB", "İngiltere"),
    RadioCountryOption("US", "ABD"),
    RadioCountryOption(null, "Dünya")
)

private val RADIO_GENRES = listOf(
    "" to "Tümü",
    "pop" to "Pop",
    "news" to "Haber",
    "arabesk" to "Arabesk",
    "turku" to "Türkü",
    "rock" to "Rock",
    "sport" to "Spor",
    "classical" to "Klasik"
)

@Composable
fun RadioScreen(
    stations: List<RadioStation>,
    isLoading: Boolean,
    errorMessage: String?,
    telemetry: PlayerTelemetry,
    onLoadStations: (countryCode: String?, tag: String?, query: String?) -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStopPlayback: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val accent = LocalTrioAccent.current
    var selectedCountry by remember { mutableStateOf<String?>("TR") }
    var selectedGenre by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var infoStation by remember { mutableStateOf<RadioStation?>(null) }

    LaunchedEffect(selectedCountry, selectedGenre) {
        onLoadStations(selectedCountry, selectedGenre.ifBlank { null }, searchQuery.ifBlank { null })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Header + Search
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Radyo ara...", fontSize = 13.sp) },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            onLoadStations(selectedCountry, selectedGenre.ifBlank { null }, null)
                        }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Temizle", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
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
                    .weight(1f)
                    .testTag("radio_search_input")
            )
            IconButton(
                onClick = {
                    onLoadStations(selectedCountry, selectedGenre.ifBlank { null }, searchQuery.ifBlank { null })
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                    .testTag("radio_refresh_button")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Yenile", tint = accent.primary)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Country chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RADIO_COUNTRIES.forEach { option ->
                val selected = selectedCountry == option.code
                FilterChipPill(
                    label = option.label,
                    selected = selected,
                    onClick = { selectedCountry = option.code }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Genre chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RADIO_GENRES.forEach { (tag, label) ->
                val selected = selectedGenre == tag
                FilterChipPill(
                    label = label,
                    selected = selected,
                    compact = true,
                    onClick = { selectedGenre = tag }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Station count line
        Text(
            text = "${stations.size} canlı radyo istasyonu",
            color = TextTertiary,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = accent.primary)
                    }
                }
                errorMessage != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(errorMessage, color = LiveRed, fontSize = 13.sp)
                    }
                }
                stations.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Radyo istasyonu bulunamadı.", color = TextSecondary, fontSize = 13.sp)
                    }
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(stations, key = { it.id }) { station ->
                            val isCurrent = telemetry.url == station.streamUrl && telemetry.url.isNotBlank()
                            RadioStationRow(
                                station = station,
                                isActive = isCurrent,
                                isPlaying = isCurrent && telemetry.isPlaying,
                                onPlay = { onPlayStation(station) },
                                onInfo = { infoStation = station }
                            )
                        }
                    }
                }
            }
        }

        // Now Playing audio bar
        if (telemetry.url.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.activeCardBg)
                    .border(1.dp, accent.primary, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = telemetry.title.ifBlank { "Canlı Radyo" },
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (telemetry.isBuffering) append("Yükleniyor...")
                        else if (telemetry.isPlaying) append("CANLI ÇALIYOR")
                        else append("Duraklatıldı")
                        if (telemetry.audioCodec.isNotBlank()) append(" · ${telemetry.audioCodec}")
                    }
                    Text(text = meta, color = TextSecondary, fontSize = 11.sp)
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.testTag("radio_play_pause_button")) {
                    Icon(
                        imageVector = if (telemetry.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (telemetry.isPlaying) "Duraklat" else "Oynat",
                        tint = accent.primary
                    )
                }
                IconButton(onClick = onStopPlayback, modifier = Modifier.testTag("radio_stop_button")) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Durdur", tint = TextSecondary)
                }
            }
        }
    }

    val station = infoStation
    if (station != null) {
        AlertDialog(
            onDismissRequest = { infoStation = null },
            containerColor = ObsidianSurface,
            titleContentColor = TextPrimary,
            title = { Text(station.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RadioMetaRow("Ülke", listOf(station.country, station.state).filter { it.isNotBlank() }.joinToString(" · "))
                    RadioMetaRow("Dil", station.language)
                    RadioMetaRow("Tür / Etiket", station.tags)
                    RadioMetaRow("Format", listOf(station.codec, if (station.bitrate > 0) "${station.bitrate} kbps" else "").filter { it.isNotBlank() }.joinToString(" · "))
                    RadioMetaRow("Oy", station.votes.toString())
                    RadioMetaRow("Dinlenme", station.clickCount.toString())
                    if (station.homepage.isNotBlank()) RadioMetaRow("Web", station.homepage)
                    HorizontalDivider(color = ObsidianDivider)
                    Text(
                        text = station.streamUrl,
                        color = TextTertiary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { infoStation = null }) {
                    Text("Kapat", color = accent.primary)
                }
            }
        )
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val accent = LocalTrioAccent.current
    Box(
        modifier = Modifier
            .height(if (compact) 48.dp else 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.activeCardBg else ObsidianSurface)
            .border(1.dp, if (selected) accent.primary else ObsidianBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) accent.primary else TextSecondary,
            fontSize = if (compact) 12.sp else 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun RadioStationRow(
    station: RadioStation,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onInfo: () -> Unit
) {
    val accent = LocalTrioAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) accent.activeCardBg else ObsidianSurface)
            .border(1.dp, if (isActive) accent.primary else ObsidianBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianElevated),
            contentAlignment = Alignment.Center
        ) {
            if (station.favicon.isNotBlank()) {
                AsyncImage(
                    model = station.favicon,
                    contentDescription = station.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Radio,
                    contentDescription = null,
                    tint = accent.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                color = if (isActive) accent.primary else TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = buildList {
                if (station.country.isNotBlank()) add(station.country)
                if (station.codec.isNotBlank()) add(station.codec)
                if (station.bitrate > 0) add("${station.bitrate}k")
                if (station.votes > 0) add("♥ ${station.votes}")
            }.joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isPlaying) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Çalıyor",
                tint = accent.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(onClick = onInfo) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "Radyo detayları",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun RadioMetaRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = TextSecondary, fontSize = 12.sp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            color = TextPrimary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
