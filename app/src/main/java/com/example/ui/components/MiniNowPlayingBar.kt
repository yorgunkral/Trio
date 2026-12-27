package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.player.PlayerTelemetry
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MiniNowPlayingBar(
    telemetry: PlayerTelemetry,
    onOpenFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(shape)
            .background(accent.activeCardBg)
            .border(1.5.dp, accent.primary.copy(alpha = 0.85f), shape)
            .clickable(onClick = onOpenFullscreen)
            .testTag("mini_now_playing_bar")
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        EqualizerBars(
            color = accent.primary,
            isAnimating = telemetry.isPlaying,
            modifier = Modifier.size(width = 18.dp, height = 14.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = telemetry.title.ifBlank { "Oynatılıyor" },
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onTogglePlayPause) {
            Icon(
                imageVector = if (telemetry.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (telemetry.isPlaying) "Pause" else "Play",
                tint = accent.primary
            )
        }
        IconButton(
            onClick = onOpenFullscreen,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianElevated)
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = "Tam Ekran",
                tint = accent.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = onStop) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Kapat",
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
