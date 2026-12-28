package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ClockFormatMode
import com.example.ui.strings.LocalAppStrings
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TrioTopBar(
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    clockFormat: ClockFormatMode = ClockFormatMode.HOUR_24,
    weatherLabel: String = "",
    onVoiceCommandClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    val strings = LocalAppStrings.current
    var clockText by remember(clockFormat) { mutableStateOf(formatNow(clockFormat)) }

    LaunchedEffect(clockFormat) {
        while (true) {
            clockText = formatNow(clockFormat)
            delay(1000L)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = if (showBackButton) 8.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.testTag("top_bar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.backToHome,
                            tint = TextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Image(
                    painter = painterResource(id = R.drawable.trio_tv_logo),
                    contentDescription = "Trio TV",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                color = TextPrimary,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            )
                        ) {
                            append("TRIO ")
                        }
                        withStyle(
                            SpanStyle(
                                color = accent.primary,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        ) {
                            append("TV")
                        }
                    },
                    fontSize = 18.sp
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onVoiceCommandClick != null) {
                    IconButton(
                        onClick = onVoiceCommandClick,
                        modifier = Modifier
                            .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                            .testTag("top_bar_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Sesli komut",
                            tint = TrioRemoteBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (weatherLabel.isNotBlank()) {
                    Text(
                        text = weatherLabel,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                }
                Text(
                    text = clockText,
                    color = TextPrimary,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.testTag("live_clock_text")
                )
            }
        }
        HorizontalDivider(color = ObsidianDivider, thickness = 1.dp)
    }
}

private fun formatNow(mode: ClockFormatMode): String {
    val pattern = when (mode) {
        ClockFormatMode.HOUR_12 -> "hh:mm:ss a"
        ClockFormatMode.HOUR_24, ClockFormatMode.AUTO -> "HH:mm:ss"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
}
