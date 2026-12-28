package com.example.data.local

enum class VideoQualityLimit(val labelTr: String, val maxWidth: Int, val maxHeight: Int) {
    AUTO("Otomatik", Int.MAX_VALUE, Int.MAX_VALUE),
    UHD_4K("4K", 3840, 2160),
    FHD_1080("1080p", 1920, 1080),
    HD_720("720p", 1280, 720),
    SD_576("576p", 1024, 576),
    SD_480("480p", 854, 480)
}

enum class DecoderMode(val labelTr: String) {
    HARDWARE("Donanım"),
    SOFTWARE("Yazılım"),
    AUTO("Otomatik")
}

enum class BufferPreset(
    val labelTr: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playbackMs: Int,
    val rebufferMs: Int
) {
    SMALL("Küçük", 5_000, 15_000, 500, 1_000),
    MEDIUM("Orta", 15_000, 50_000, 800, 1_800),
    LARGE("Büyük", 30_000, 90_000, 1_500, 3_000),
    VERY_LARGE("Çok Büyük", 45_000, 120_000, 2_500, 4_500)
}

enum class ClockFormatMode(val labelTr: String) {
    AUTO("Otomatik"),
    HOUR_24("24 Saat"),
    HOUR_12("12 Saat")
}

enum class StartupScreenMode(val labelTr: String) {
    LIVE("Canlı TV"),
    CATEGORY("Kategoriler"),
    VOD("Filmler"),
    SERIES("Diziler"),
    SETTINGS("Ayarlar")
}

enum class ResumeBehavior(val labelTr: String) {
    CONTINUE("Devam et"),
    RESTART("Baştan başlat"),
    ASK("Sor")
}

enum class SubtitleColorOption(val labelTr: String, val argb: Int) {
    WHITE("Beyaz", 0xFFFFFFFF.toInt()),
    YELLOW("Sarı", 0xFFFFEB3B.toInt()),
    CYAN("Turkuaz", 0xFF22D3EE.toInt()),
    GREEN("Yeşil", 0xFF4ADE80.toInt())
}

enum class AutoRefreshInterval(val labelTr: String, val hours: Int) {
    OFF("Kapalı", 0),
    H6("6 saat", 6),
    H12("12 saat", 12),
    H24("24 saat", 24)
}

enum class EpgRetentionDays(val labelTr: String, val days: Int) {
    D1("1 gün", 1),
    D3("3 gün", 3),
    D7("7 gün", 7),
    D14("14 gün", 14)
}
