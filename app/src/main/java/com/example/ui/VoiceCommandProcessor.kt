package com.example.ui

import java.util.Locale

enum class VoiceTargetScreen {
    CATEGORY,
    LIVE,
    VOD,
    SERIES,
    SETTINGS,
    LOGIN,
    HIDE_CATEGORIES,
    QR_TRANSFER,
    RADIO,
    SUPER_LIG
}

sealed interface VoiceAction {
    data class OpenScreen(val screen: VoiceTargetScreen) : VoiceAction
    data object StopPlayback : VoiceAction
    data object PausePlayback : VoiceAction
    data object ResumePlayback : VoiceAction
    data object EnterFullscreen : VoiceAction
    data object ExitFullscreen : VoiceAction
    data object Mute : VoiceAction
    data object Unmute : VoiceAction
    data object NextChannel : VoiceAction
    data object PreviousChannel : VoiceAction
    data object ToggleRecord : VoiceAction
    data class SearchAndPlay(val cleanedQuery: String, val preferredHint: StreamHint) : VoiceAction
}

enum class StreamHint {
    ANY, LIVE, VOD, SERIES
}

object VoiceCommandProcessor {
    private val trLocale = Locale("tr", "TR")

    private val numberWords = mapOf(
        "bir" to "1",
        "iki" to "2",
        "üç" to "3",
        "uc" to "3",
        "dört" to "4",
        "dort" to "4",
        "beş" to "5",
        "bes" to "5",
        "altı" to "6",
        "alti" to "6",
        "yedi" to "7",
        "sekiz" to "8",
        "dokuz" to "9",
        "on" to "10"
    )

    private val fillerWords = setOf(
        "aç", "ac", "açar", "acar", "mısın", "misin", "lütfen", "lutfen",
        "izle", "oynat", "başlat", "baslat", "göster", "goster", "bul", "ara",
        "bana", "getir", "geç", "gec", "play", "open", "watch", "show",
        "kanal", "kanalı", "kanali", "kanalını", "kanalini",
        "film", "filmi", "filmini", "dizi", "dizisi", "dizisini", "yayın", "yayini"
    )

    fun parse(rawInput: String): VoiceAction {
        val text = rawInput.trim().lowercase(trLocale)
        if (text.isEmpty()) return VoiceAction.SearchAndPlay("", StreamHint.ANY)

        // Direct playback controls
        when {
            containsAny(text, "yayını durdur", "yayini durdur", "durdur", "kapat", "stop") ->
                return VoiceAction.StopPlayback
            containsAny(text, "duraklat", "beklet", "pause") ->
                return VoiceAction.PausePlayback
            containsAny(text, "devam et", "devam", "oynatmaya devam", "resume") ->
                return VoiceAction.ResumePlayback
            containsAny(text, "tam ekran", "ekranı büyüt", "ekrani buyut", "fullscreen") ->
                return VoiceAction.EnterFullscreen
            containsAny(text, "ekranı küçült", "ekrani kucult", "tam ekrandan çık", "tam ekrandan cik", "küçült") ->
                return VoiceAction.ExitFullscreen
            containsAny(text, "sesi kapat", "sessiz", "mute") ->
                return VoiceAction.Mute
            containsAny(text, "sesi aç", "sesi ac", "unmute") ->
                return VoiceAction.Unmute
            containsAny(text, "sonraki kanal", "kanal değiştir", "kanal ileri", "next channel") ->
                return VoiceAction.NextChannel
            containsAny(text, "önceki kanal", "onceki kanal", "kanal geri", "previous channel") ->
                return VoiceAction.PreviousChannel
            containsAny(text, "kayıt başlat", "kayit baslat", "kaydet", "kaydı durdur", "kaydi durdur") ->
                return VoiceAction.ToggleRecord
        }

        // Direct screen navigation (only when short / clearly a screen command)
        val wordCount = text.split(Regex("""\s+""")).size
        if (wordCount <= 3) {
            when {
                containsAny(text, "ayarlar", "ayar", "settings") -> return VoiceAction.OpenScreen(VoiceTargetScreen.SETTINGS)
                containsAny(text, "süper lig", "super lig", "puan durumu", "fikstür", "maçlar", "gol kralı") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.SUPER_LIG)
                containsAny(text, "radyo", "radio") -> return VoiceAction.OpenScreen(VoiceTargetScreen.RADIO)
                containsAny(text, "qr kod", "qr", "televizyona gönder", "tvye gönder", "tv ye gönder") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.QR_TRANSFER)
                containsAny(text, "gizle", "kategori gizle", "kategorileri yönet") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.HIDE_CATEGORIES)
                containsAny(text, "listeler", "liste ekle", "giriş", "hesap") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.LOGIN)
                containsAny(text, "kategoriler", "kategori") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.CATEGORY)
                text in setOf("canlı", "canli", "canlı tv", "canli tv", "tv", "kanallar") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.LIVE)
                text in setOf("film", "filmler", "sinema", "vod") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.VOD)
                text in setOf("dizi", "diziler", "series") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.SERIES)
            }
        }

        val hint = when {
            containsAny(text, "dizi", "dizisi", "dizisini", "series") -> StreamHint.SERIES
            containsAny(text, "film", "filmi", "filmini", "sinema", "vod") -> StreamHint.VOD
            containsAny(text, "kanal", "kanalı", "canlı", "tv") -> StreamHint.LIVE
            else -> StreamHint.ANY
        }

        val tokens = text
            .replace(Regex("""[.,!?;:'"]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.isNotBlank() && it !in fillerWords }
            .map { tok -> numberWords[tok] ?: tok }

        val cleaned = tokens.joinToString(" ").trim()
        return VoiceAction.SearchAndPlay(cleanedQuery = cleaned.ifBlank { text }, preferredHint = hint)
    }

    private fun containsAny(text: String, vararg phrases: String): Boolean {
        return phrases.any { text == it || text.contains(it) }
    }
}
