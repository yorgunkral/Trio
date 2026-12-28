package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ErrorLogEntry
import com.example.data.local.SubtitleColorOption
import com.example.data.local.UserPreferences
import com.example.data.remote.TURKISH_WEATHER_CITIES
import com.example.ui.components.TrioRemoteBlue
import com.example.ui.components.TrioRemoteBlueBg
import com.example.ui.components.tvClickable
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianDivider
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
internal fun <T> SingleChoiceSettingsDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (isSelected) TrioRemoteBlueBg else ObsidianElevated)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) TrioRemoteBlue else ObsidianBorder,
                                shape = shape
                            )
                            .tvClickable(shape = shape) {
                                onSelect(value)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) TrioRemoteBlue else TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = TrioRemoteBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat", color = TrioRemoteBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
internal fun WeatherCityDialog(
    selectedCityId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val options = remember {
        listOf("" to "Kapalı (Gizle)") + TURKISH_WEATHER_CITIES.map { it.id to it.name }
    }
    SingleChoiceSettingsDialog(
        title = "Hava Durumu Şehri",
        options = options,
        selected = selectedCityId,
        onSelect = onSelect,
        onDismiss = onDismiss
    )
}

@Composable
internal fun ErrorLogDialog(
    logs: List<ErrorLogEntry>,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text("Sorun Kaydı (${logs.size})", fontWeight = FontWeight.Bold) },
        text = {
            if (logs.isEmpty()) {
                Text(
                    text = "Kayıtlı hata yok. Oynatıcı veya bağlantı hataları burada yalnızca cihazınızda saklanır.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    logs.forEach { entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianElevated)
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = entry.source,
                                    color = TrioRemoteBlue,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = entry.formattedTime(),
                                    color = TextTertiary,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = entry.message,
                                color = TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (logs.isNotEmpty()) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("error_log_clear_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = LiveRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Temizle", color = LiveRed)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat", color = TrioRemoteBlue, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun ParentalControlDialog(
    enabled: Boolean,
    hasExistingPin: Boolean,
    onSave: (Boolean, String) -> Unit,
    onDismiss: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var isEnabled by remember { mutableStateOf(enabled) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text("Ebeveyn Kontrolü (PIN)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Yetişkin / +18 kategorilerini 4 haneli PIN ile gizler ve kilitler.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text(if (hasExistingPin) "Yeni PIN (4-6 rakam)" else "PIN belirle (4-6 rakam)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianInput,
                        unfocusedContainerColor = ObsidianInput,
                        focusedBorderColor = TrioRemoteBlue,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = TrioRemoteBlue
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parental_pin_input")
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, color = LiveRed, fontSize = 11.sp)
                }
                if (enabled) {
                    TextButton(
                        onClick = {
                            onSave(false, "")
                            onDismiss()
                        }
                    ) {
                        Text("Kilidi Tamamen Kapat", color = LiveRed, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = TextSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (pinInput.length < 4) {
                        errorMsg = "En az 4 rakamlı bir PIN girin."
                    } else {
                        isEnabled = true
                        onSave(isEnabled, pinInput)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("parental_pin_save_btn")
            ) {
                Text("Kaydet & Kilitle", color = TrioRemoteBlue, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun AudioSubtitleSettingsDialog(
    preferences: UserPreferences,
    onUpdate: ((UserPreferences) -> UserPreferences) -> Unit,
    onDismiss: () -> Unit
) {
    val audioLangs = remember {
        listOf("tr" to "Türkçe", "en" to "English", "de" to "Deutsch", "fr" to "Français", "auto" to "Otomatik")
    }
    val subLangs = remember {
        listOf("tr" to "Türkçe", "en" to "English", "de" to "Deutsch", "fr" to "Français", "off" to "Kapalı")
    }
    val sizes = remember { listOf(80, 100, 120, 140) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text("Altyazı ve Ses Dili", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Varsayılan Ses Dili", color = TrioRemoteBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    audioLangs.forEach { (code, label) ->
                        SmallPillChoice(
                            label = label,
                            selected = preferences.preferredAudioLang == code,
                            onClick = { onUpdate { it.copy(preferredAudioLang = code) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider(color = ObsidianDivider)
                Text("Varsayılan Altyazı Dili", color = TrioRemoteBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    subLangs.forEach { (code, label) ->
                        SmallPillChoice(
                            label = label,
                            selected = preferences.preferredSubtitleLang == code,
                            onClick = { onUpdate { it.copy(preferredSubtitleLang = code) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider(color = ObsidianDivider)
                Text("Altyazı Boyutu", color = TrioRemoteBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    sizes.forEach { sz ->
                        SmallPillChoice(
                            label = "%$sz",
                            selected = preferences.subtitleSizePercent == sz,
                            onClick = { onUpdate { it.copy(subtitleSizePercent = sz) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                HorizontalDivider(color = ObsidianDivider)
                Text("Altyazı Rengi", color = TrioRemoteBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SubtitleColorOption.entries.forEach { opt ->
                        val selected = preferences.subtitleColor == opt
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdate { it.copy(subtitleColor = opt) } }
                                .padding(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(opt.argb))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) TrioRemoteBlue else ObsidianBorder,
                                        shape = CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(opt.labelTr, color = if (selected) TrioRemoteBlue else TextSecondary, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tamam", color = TrioRemoteBlue, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun SmallPillChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(if (selected) TrioRemoteBlueBg else ObsidianElevated)
            .border(1.dp, if (selected) TrioRemoteBlue else ObsidianBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) TrioRemoteBlue else TextPrimary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
internal fun ConfirmResetSettingsDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = TextPrimary,
        title = { Text("Ayarları Sıfırla", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "Tüm oynatıcı ve görünüm ayarları varsayılana döner. Listeleriniz, diliniz ve ebeveyn kilidi korunur.",
                color = TextSecondary,
                fontSize = 13.sp
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal", color = TextSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_reset_settings_btn")
            ) {
                Text("Sıfırla", color = LiveRed, fontWeight = FontWeight.Bold)
            }
        }
    )
}
