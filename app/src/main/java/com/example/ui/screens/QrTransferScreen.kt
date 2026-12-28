package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistType
import com.example.data.local.SyncProgress
import com.example.data.remote.ImportedPlaylistPayload
import com.example.data.remote.LocalTransferServer
import com.example.data.remote.QrCodeGenerator
import com.example.data.remote.QrTransferClient
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.LocalTrioAccent
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianInput
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private enum class QrTransferMode {
    TV_RECEIVER,
    PHONE_SENDER
}

@Composable
fun QrTransferScreen(
    playlists: List<PlaylistEntity>,
    isSyncing: Boolean,
    syncProgress: SyncProgress,
    onPlaylistReceived: (ImportedPlaylistPayload) -> Unit,
    onPingTv: suspend (baseUrl: String) -> Result<Unit>,
    onSendToTv: suspend (baseUrl: String, token: String, payload: ImportedPlaylistPayload) -> Result<String>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val accent = LocalTrioAccent.current
    var mode by remember { mutableStateOf(QrTransferMode.TV_RECEIVER) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Switcher: TV (QR Göster) | Telefon (Tara & Gönder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ModeSegmentButton(
                    icon = Icons.Outlined.Tv,
                    label = "TV (QR Göster)",
                    selected = mode == QrTransferMode.TV_RECEIVER,
                    testTag = "qr_mode_tv_button",
                    onClick = { mode = QrTransferMode.TV_RECEIVER },
                    modifier = Modifier.weight(1f)
                )
                ModeSegmentButton(
                    icon = Icons.Outlined.Smartphone,
                    label = "Telefon (Gönder)",
                    selected = mode == QrTransferMode.PHONE_SENDER,
                    testTag = "qr_mode_phone_button",
                    onClick = { mode = QrTransferMode.PHONE_SENDER },
                    modifier = Modifier.weight(1f)
                )
            }

            when (mode) {
                QrTransferMode.TV_RECEIVER -> TvReceiverSection(
                    isSyncing = isSyncing,
                    syncProgress = syncProgress,
                    onPlaylistReceived = onPlaylistReceived
                )

                QrTransferMode.PHONE_SENDER -> PhoneSenderSection(
                    playlists = playlists,
                    onPingTv = onPingTv,
                    onSendToTv = onSendToTv
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Her iki cihaz aynı Wi-Fi ağında olmalıdır. M3U, Xtream ve Stalker listeleri doğrudan cihazlar arasında aktarılır.",
                color = TextTertiary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ModeSegmentButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalTrioAccent.current
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.activeCardBg else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) accent.primary else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) accent.primary else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = if (selected) accent.primary else TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TvReceiverSection(
    isSyncing: Boolean,
    syncProgress: SyncProgress,
    onPlaylistReceived: (ImportedPlaylistPayload) -> Unit
) {
    val context = LocalContext.current
    val accent = LocalTrioAccent.current
    val scope = rememberCoroutineScope()
    val latestOnReceived by rememberUpdatedState(onPlaylistReceived)

    var restartKey by remember { mutableIntStateOf(0) }
    var serverRunning by remember { mutableStateOf(false) }
    var serverError by remember { mutableStateOf<String?>(null) }
    var pairingUrl by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("") }
    var pairingToken by remember { mutableStateOf("") }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lastReceivedInfo by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf(false) }

    DisposableEffect(restartKey) {
        serverError = null
        serverRunning = false
        val server = LocalTransferServer(
            onPayloadReceived = { payload ->
                scope.launch(Dispatchers.Main) {
                    lastReceivedInfo = "${payload.type.label}: ${payload.name}"
                    latestOnReceived(payload)
                }
            },
            onServerError = { err ->
                scope.launch(Dispatchers.Main) {
                    serverError = err
                    serverRunning = false
                }
            }
        )
        val started = server.start()
        if (started) {
            serverRunning = true
            pairingUrl = server.pairingUrl
            baseUrl = server.baseUrl
            pairingToken = server.token
            scope.launch(Dispatchers.Default) {
                val bmp = QrCodeGenerator.generateBitmap(server.pairingUrl, sizePx = 560)
                withContext(Dispatchers.Main) { qrBitmap = bmp }
            }
        }
        onDispose {
            server.stop()
        }
    }

    LaunchedEffect(copiedNotice) {
        if (copiedNotice) {
            kotlinx.coroutines.delay(1800)
            copiedNotice = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accent.iconBadgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCode2,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "TV'ye Liste Yükle",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Telefondan Trio TV ile okutun veya tarayıcıda açın",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
            IconButton(
                onClick = {
                    lastReceivedInfo = null
                    restartKey++
                },
                modifier = Modifier.testTag("qr_refresh_server_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Yeni QR kodu oluştur",
                    tint = accent.primary
                )
            }
        }

        if (serverError != null) {
            StatusBanner(
                message = serverError.orEmpty(),
                isError = true
            )
            OutlinedButton(
                onClick = { restartKey++ },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("qr_retry_server_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Outlined.Wifi, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tekrar Başlat", color = accent.primary, fontWeight = FontWeight.SemiBold)
            }
        } else if (serverRunning) {
            // Crisp white QR frame for instant scanning from phones
            Box(
                modifier = Modifier
                    .size(236.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .border(2.dp, accent.primary.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                val bmp = qrBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "TV eşleştirme QR kodu",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(32.dp))
                }
            }

            // Address & Token card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianElevated)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("TV Adresi", color = TextTertiary, fontSize = 11.sp)
                        Text(
                            text = baseUrl,
                            color = TextPrimary,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Trio TV Adresi", pairingUrl))
                            copiedNotice = true
                        },
                        modifier = Modifier.testTag("qr_copy_url_button")
                    ) {
                        Icon(
                            imageVector = if (copiedNotice) Icons.Outlined.CheckCircle else Icons.Outlined.ContentCopy,
                            contentDescription = "Bağlantıyı kopyala",
                            tint = if (copiedNotice) SuccessGreen else accent.primary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Eşleştirme Kodu", color = TextTertiary, fontSize = 12.sp)
                    Text(
                        text = pairingToken,
                        color = accent.primary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                }
            }

            // Live status indicator
            when {
                isSyncing -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.activeCardBg)
                            .border(1.dp, accent.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = accent.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = syncProgress.stage.ifBlank { "Liste TV'ye yükleniyor..." },
                            color = TextPrimary,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                lastReceivedInfo != null -> {
                    StatusBanner(
                        message = "Alındı: $lastReceivedInfo",
                        isError = false
                    )
                }

                else -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(SuccessGreen)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Telefon bağlantısı bekleniyor...",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneSenderSection(
    playlists: List<PlaylistEntity>,
    onPingTv: suspend (baseUrl: String) -> Result<Unit>,
    onSendToTv: suspend (baseUrl: String, token: String, payload: ImportedPlaylistPayload) -> Result<String>
) {
    val context = LocalContext.current
    val accent = LocalTrioAccent.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var showScanner by remember { mutableStateOf(false) }
    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    var manualUrl by remember { mutableStateOf("") }
    var manualToken by remember { mutableStateOf("") }
    var pairedUrl by remember { mutableStateOf("") }
    var pairedToken by remember { mutableStateOf("") }
    var isConnecting by remember { mutableStateOf(false) }

    var isSending by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    var inputType by remember { mutableStateOf(PlaylistType.M3U) }
    var formName by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var serverUrl by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var portalUrl by remember { mutableStateOf("") }
    var macAddress by remember { mutableStateOf("") }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            permissionDeniedMsg = null
            showScanner = true
        } else {
            permissionDeniedMsg = "Kamera izni verilmedi. TV adresini ve kodu aşağıdan elle girebilirsiniz."
            showScanner = false
        }
    }

    fun connectToTv(rawUrl: String, rawToken: String) {
        val cleanUrl = QrTransferClient.normalizeBaseUrl(rawUrl)
        val cleanToken = rawToken.trim().uppercase()
        if (!QrTransferClient.isLocalLanUrl(cleanUrl)) {
            statusMsg = "Geçerli bir yerel Wi-Fi TV adresi girin (örn: http://192.168.1.15:8765)."
            statusIsError = true
            return
        }
        if (cleanToken.isBlank()) {
            statusMsg = "Lütfen TV ekranındaki eşleştirme kodunu girin."
            statusIsError = true
            return
        }
        isConnecting = true
        statusMsg = null
        scope.launch {
            val result = onPingTv(cleanUrl)
            isConnecting = false
            result.onSuccess {
                pairedUrl = cleanUrl
                pairedToken = cleanToken
                manualUrl = cleanUrl
                manualToken = cleanToken
                statusMsg = "TV ile bağlantı kuruldu! Liste seçip gönderebilirsiniz."
                statusIsError = false
            }.onFailure { err ->
                statusMsg = err.message ?: "TV'ye ulaşılamadı. Aynı Wi-Fi ağında olduğunuzdan emin olun."
                statusIsError = true
            }
        }
    }

    fun sendPayload(payload: ImportedPlaylistPayload) {
        if (pairedUrl.isBlank() || pairedToken.isBlank()) {
            statusMsg = "Önce TV QR kodunu tarayın veya adresle bağlanın."
            statusIsError = true
            return
        }
        isSending = true
        statusMsg = null
        scope.launch {
            val res = onSendToTv(pairedUrl, pairedToken, payload)
            isSending = false
            res.onSuccess { msg ->
                statusMsg = msg
                statusIsError = false
            }.onFailure { err ->
                statusMsg = err.message ?: "Liste TV'ye gönderilemedi."
                statusIsError = true
            }
        }
    }

    // Pairing card
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ObsidianSurface)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (pairedUrl.isBlank()) "1. TV ile Eşleş" else "Bağlı TV",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            if (pairedUrl.isNotBlank()) {
                Text(
                    text = "Değiştir",
                    color = accent.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            pairedUrl = ""
                            pairedToken = ""
                            statusMsg = null
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("qr_change_tv_button")
                )
            }
        }

        if (pairedUrl.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SuccessGreen.copy(alpha = 0.12f))
                    .border(1.dp, SuccessGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pairedUrl,
                        color = TextPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Kod: $pairedToken",
                        color = TextSecondary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            if (showScanner && hasCameraPermission) {
                QrCameraScannerBox(
                    onQrDecoded = { raw ->
                        val parsed = QrTransferClient.parseQrPairingData(raw)
                        if (parsed != null) {
                            showScanner = false
                            connectToTv(parsed.first, parsed.second)
                        }
                    },
                    onClose = { showScanner = false }
                )
            } else {
                Button(
                    onClick = {
                        if (hasCameraPermission) {
                            showScanner = true
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("qr_scan_camera_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kamerayla QR Tara", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (permissionDeniedMsg != null) {
                StatusBanner(message = permissionDeniedMsg.orEmpty(), isError = true)
            }

            Text(
                text = "veya elle bağlan",
                color = TextTertiary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = manualUrl,
                onValueChange = { manualUrl = it },
                label = { Text("TV Adresi") },
                placeholder = { Text("http://192.168.1.15:8765") },
                singleLine = true,
                colors = trioInputColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_manual_url_input")
            )
            OutlinedTextField(
                value = manualToken,
                onValueChange = { manualToken = it.uppercase() },
                label = { Text("Eşleştirme Kodu") },
                placeholder = { Text("TV ekranındaki 10 haneli kod") },
                singleLine = true,
                colors = trioInputColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_manual_token_input")
            )
            OutlinedButton(
                onClick = { connectToTv(manualUrl, manualToken) },
                enabled = !isConnecting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("qr_connect_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(color = accent.primary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("TV'ye Bağlan", color = accent.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (statusMsg != null) {
        StatusBanner(message = statusMsg.orEmpty(), isError = statusIsError)
    }

    if (pairedUrl.isNotBlank()) {
        // Saved playlists — 1-tap send
        if (playlists.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianSurface)
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "2. Kayıtlı Listeleri Gönder",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                playlists.forEach { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianElevated)
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = playlist.type.label,
                                color = accent.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { sendPayload(ImportedPlaylistPayload.fromEntity(playlist)) },
                            enabled = !isSending,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent.primary,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("qr_send_saved_${playlist.id}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "TV'ye gönder",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gönder", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Manual M3U / Xtream / Stalker form
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(ObsidianSurface)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (playlists.isNotEmpty()) "3. Yeni Liste Gönder" else "2. Yeni Liste Gönder",
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlaylistType.entries.forEach { t ->
                    val selected = inputType == t
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) accent.activeCardBg else ObsidianElevated)
                            .border(1.dp, if (selected) accent.primary else ObsidianBorder, RoundedCornerShape(10.dp))
                            .clickable { inputType = t }
                            .testTag("qr_type_${t.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (t) {
                                PlaylistType.M3U -> "M3U"
                                PlaylistType.XTREAM -> "Xtream"
                                PlaylistType.STALKER -> "Stalker"
                            },
                            color = if (selected) accent.primary else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            OutlinedTextField(
                value = formName,
                onValueChange = { formName = it },
                label = { Text("Liste Adı") },
                placeholder = { Text("Örn: Salon TV") },
                singleLine = true,
                colors = trioInputColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            when (inputType) {
                PlaylistType.M3U -> {
                    OutlinedTextField(
                        value = m3uUrl,
                        onValueChange = { m3uUrl = it },
                        label = { Text("M3U Link") },
                        placeholder = { Text("http://sunucu/get.php?...") },
                        singleLine = true,
                        colors = trioInputColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                PlaylistType.XTREAM -> {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("Sunucu URL") },
                        placeholder = { Text("http://sunucu:8080") },
                        singleLine = true,
                        colors = trioInputColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Kullanıcı Adı") },
                        singleLine = true,
                        colors = trioInputColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Şifre") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showPassword) "Şifreyi gizle" else "Şifreyi göster",
                                    tint = TextSecondary
                                )
                            }
                        },
                        colors = trioInputColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                PlaylistType.STALKER -> {
                    OutlinedTextField(
                        value = portalUrl,
                        onValueChange = { portalUrl = it },
                        label = { Text("Portal URL") },
                        placeholder = { Text("http://portal/c/") },
                        singleLine = true,
                        colors = trioInputColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = macAddress,
                        onValueChange = { macAddress = it },
                        label = { Text("MAC Adresi") },
                        placeholder = { Text("00:1A:79:XX:XX:XX") },
                        singleLine = true,
                        colors = trioInputColors(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Button(
                onClick = {
                    val payload = when (inputType) {
                        PlaylistType.M3U -> ImportedPlaylistPayload(
                            type = PlaylistType.M3U,
                            name = formName.trim().ifBlank { "M3U Liste" },
                            url = m3uUrl.trim()
                        )
                        PlaylistType.XTREAM -> ImportedPlaylistPayload(
                            type = PlaylistType.XTREAM,
                            name = formName.trim().ifBlank { "Xtream Liste" },
                            url = serverUrl.trim(),
                            username = username.trim(),
                            password = password
                        )
                        PlaylistType.STALKER -> ImportedPlaylistPayload(
                            type = PlaylistType.STALKER,
                            name = formName.trim().ifBlank { "Stalker Portal" },
                            url = portalUrl.trim(),
                            mac = macAddress.trim()
                        )
                    }
                    sendPayload(payload)
                },
                enabled = !isSending,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent.primary,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("qr_send_manual_button")
            ) {
                if (isSending) {
                    CircularProgressIndicator(color = Color.Black, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("TV'ye Gönder", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun QrCameraScannerBox(
    onQrDecoded: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accent = LocalTrioAccent.current
    val latestOnDecoded by rememberUpdatedState(onQrDecoded)
    val decodedOnce = remember { AtomicBoolean(false) }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner) {
        val executor = Executors.newSingleThreadExecutor()
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val reader = MultiFormatReader().apply {
                    setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { imageProxy ->
                    decodeQrFrame(imageProxy, reader)?.let { raw ->
                        if (QrTransferClient.parseQrPairingData(raw) != null &&
                            decodedOnce.compareAndSet(false, true)
                        ) {
                            previewView.post { latestOnDecoded(raw) }
                        }
                    }
                    imageProxy.close()
                }
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { cameraProviderFuture.get().unbindAll() }
            executor.shutdown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black)
            .border(2.dp, accent.primary, RoundedCornerShape(16.dp))
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        // Subtle targeting frame
        Box(
            modifier = Modifier
                .size(190.dp)
                .align(Alignment.Center)
                .border(2.dp, accent.primary.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.65f))
                .testTag("qr_close_scanner_button")
        ) {
            Icon(Icons.Outlined.Close, contentDescription = "Kamerayı kapat", tint = Color.White)
        }
        Text(
            text = "TV ekranındaki QR kodu çerçeveye hizalayın",
            color = Color.White,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(vertical = 8.dp, horizontal = 12.dp)
        )
    }
}

private fun decodeQrFrame(imageProxy: ImageProxy, reader: MultiFormatReader): String? {
    return runCatching {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val data = if (rowStride == width) {
            ByteArray(buffer.remaining()).also { buffer.get(it) }
        } else {
            ByteArray(width * height).also { out ->
                val rowBuf = ByteArray(rowStride)
                for (y in 0 until height) {
                    val remaining = buffer.remaining()
                    if (remaining <= 0) break
                    val toRead = minOf(rowStride, remaining)
                    buffer.get(rowBuf, 0, toRead)
                    System.arraycopy(rowBuf, 0, out, y * width, minOf(width, toRead))
                }
            }
        }
        val source = PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap).text
    }.getOrNull().also {
        reader.reset()
    }
}

@Composable
private fun StatusBanner(message: String, isError: Boolean) {
    val color = if (isError) LiveRed else SuccessGreen
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = message,
            color = TextPrimary,
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun trioInputColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = ObsidianInput,
    unfocusedContainerColor = ObsidianInput,
    focusedBorderColor = LocalTrioAccent.current.primary,
    unfocusedBorderColor = ObsidianBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = LocalTrioAccent.current.primary,
    unfocusedLabelColor = TextSecondary,
    cursorColor = LocalTrioAccent.current.primary
)
