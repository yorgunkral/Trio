package com.example.ui

import com.example.data.local.StreamType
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

data class VoiceMatchSpec(
    val compactQuery: String,
    val brandKeys: List<String>,
    val searchTerms: List<String>,
    val numberTokens: List<String>,
    val expectsSports: Boolean,
    val expectsNews: Boolean,
    val expectsMovies: Boolean,
    val expectsKids: Boolean,
    val expectsDoc: Boolean
)

object VoiceCommandProcessor {
    private val trLocale = Locale("tr", "TR")

    private val numberWords = mapOf(
        "bir" to "1",
        "iki" to "2",
        "uc" to "3",
        "dort" to "4",
        "bes" to "5",
        "alti" to "6",
        "yedi" to "7",
        "sekiz" to "8",
        "dokuz" to "9",
        "on" to "10"
    )

    private val fillerWords = setOf(
        "ac", "acar", "misin", "lutfen",
        "izle", "oynat", "baslat", "goster", "bul", "ara",
        "bana", "getir", "gec", "play", "open", "watch", "show",
        "kanal", "kanali", "kanalini",
        "film", "filmi", "filmini", "dizi", "dizisi", "dizisini", "yayin", "yayini"
    )

    /**
     * Words that are too generic to uniquely identify a channel on their own.
     * Prevents "beinsport" from ever matching random "A Spor" or "S Sport" channels!
     */
    private val genericWords = setOf(
        "spor", "sport", "sports", "tv", "hd", "fhd", "uhd", "4k", "raw", "hevc",
        "h265", "tr", "tur", "turkiye", "turkey", "live", "canli", "kanal", "kanali",
        "haber", "plus", "max", "extra", "ekstra", "vip", "sd", "backup", "yedek",
        "feed", "en", "de", "fr", "uk", "us", "sinema", "movie", "movies", "cinema",
        "series", "dizi", "film", "cocuk", "kids", "belgesel", "doc", "muzik", "music"
    )

    private data class BrandAlias(
        val patterns: List<String>,
        val canonicalKey: String,
        val dbSearchTerms: List<String>,
        val impliesSports: Boolean = false
    )

    private val brandAliases = listOf(
        BrandAlias(
            patterns = listOf("beinsports", "beinsport", "beinspor", "beyinspor", "beyinsport", "binsport", "binspor", "bainsport", "beinsp", "bein"),
            canonicalKey = "bein",
            dbSearchTerms = listOf("beinsport", "bein"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("ssports", "ssport", "sspor", "esport", "espor"),
            canonicalKey = "ssport",
            dbSearchTerms = listOf("ssport", "sspor"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("aspor", "asport", "asports"),
            canonicalKey = "aspor",
            dbSearchTerms = listOf("aspor", "asport"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("tivibuspor", "tivibusport", "tivibu"),
            canonicalKey = "tivibu",
            dbSearchTerms = listOf("tivibuspor", "tivibu"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("exxenspor", "exxensport", "exxen"),
            canonicalKey = "exxen",
            dbSearchTerms = listOf("exxenspor", "exxen"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("tabiispor", "tabiisport", "tabii"),
            canonicalKey = "tabii",
            dbSearchTerms = listOf("tabiispor", "tabii"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("trtspor", "trtsport"),
            canonicalKey = "trtspor",
            dbSearchTerms = listOf("trtspor"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("eurosport", "eurospor"),
            canonicalKey = "eurosport",
            dbSearchTerms = listOf("eurosport"),
            impliesSports = true
        ),
        BrandAlias(
            patterns = listOf("fbTV", "fbtv", "fenerbahcetv"),
            canonicalKey = "fbtv",
            dbSearchTerms = listOf("fbtv", "fenerbahce")
        ),
        BrandAlias(
            patterns = listOf("gstv", "galatasaraytv"),
            canonicalKey = "gstv",
            dbSearchTerms = listOf("gstv", "galatasaray")
        ),
        BrandAlias(
            patterns = listOf("trthaber"),
            canonicalKey = "trthaber",
            dbSearchTerms = listOf("trthaber")
        ),
        BrandAlias(
            patterns = listOf("trtbelgesel"),
            canonicalKey = "trtbelgesel",
            dbSearchTerms = listOf("trtbelgesel")
        ),
        BrandAlias(
            patterns = listOf("trtcocuk"),
            canonicalKey = "trtcocuk",
            dbSearchTerms = listOf("trtcocuk")
        ),
        BrandAlias(
            patterns = listOf("trtmuzik"),
            canonicalKey = "trtmuzik",
            dbSearchTerms = listOf("trtmuzik")
        ),
        BrandAlias(
            patterns = listOf("haberturk"),
            canonicalKey = "haberturk",
            dbSearchTerms = listOf("haberturk")
        ),
        BrandAlias(
            patterns = listOf("cnnturk", "cnn"),
            canonicalKey = "cnnturk",
            dbSearchTerms = listOf("cnnturk", "cnn")
        ),
        BrandAlias(
            patterns = listOf("ahaber"),
            canonicalKey = "ahaber",
            dbSearchTerms = listOf("ahaber")
        ),
        BrandAlias(
            patterns = listOf("sozcu", "szctv", "szc"),
            canonicalKey = "sozcu",
            dbSearchTerms = listOf("szc", "sozcu")
        ),
        BrandAlias(
            patterns = listOf("halktv", "halk"),
            canonicalKey = "halktv",
            dbSearchTerms = listOf("halktv", "halk")
        ),
        BrandAlias(
            patterns = listOf("showtv", "show"),
            canonicalKey = "show",
            dbSearchTerms = listOf("showtv", "show")
        ),
        BrandAlias(
            patterns = listOf("startv", "star"),
            canonicalKey = "star",
            dbSearchTerms = listOf("startv", "star")
        ),
        BrandAlias(
            patterns = listOf("kanald"),
            canonicalKey = "kanald",
            dbSearchTerms = listOf("kanald")
        ),
        BrandAlias(
            patterns = listOf("tv8", "tvsekiz"),
            canonicalKey = "tv8",
            dbSearchTerms = listOf("tv8")
        ),
        BrandAlias(
            patterns = listOf("nowtv", "foxtv", "fox", "now"),
            canonicalKey = "now",
            dbSearchTerms = listOf("nowtv", "now", "fox")
        ),
        BrandAlias(
            patterns = listOf("atv"),
            canonicalKey = "atv",
            dbSearchTerms = listOf("atv")
        ),
        BrandAlias(
            patterns = listOf("ntv"),
            canonicalKey = "ntv",
            dbSearchTerms = listOf("ntv")
        ),
        BrandAlias(
            patterns = listOf("trt1", "trtbir"),
            canonicalKey = "trt1",
            dbSearchTerms = listOf("trt1")
        ),
        BrandAlias(
            patterns = listOf("trt2", "trtiki"),
            canonicalKey = "trt2",
            dbSearchTerms = listOf("trt2")
        ),
        BrandAlias(
            patterns = listOf("trt3", "trtuc"),
            canonicalKey = "trt3",
            dbSearchTerms = listOf("trt3")
        ),
        BrandAlias(
            patterns = listOf("tele1", "telebir"),
            canonicalKey = "tele1",
            dbSearchTerms = listOf("tele1")
        )
    )

    fun normalizeTr(raw: String): String {
        val lower = raw.trim().lowercase(trLocale)
        val sb = StringBuilder(lower.length)
        for (ch in lower) {
            sb.append(
                when (ch) {
                    'ç' -> 'c'
                    'ğ' -> 'g'
                    'ı', 'İ' -> 'i'
                    'ö' -> 'o'
                    'ş' -> 's'
                    'ü' -> 'u'
                    else -> ch
                }
            )
        }
        return sb.toString()
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun compact(raw: String): String = normalizeTr(raw).replace(" ", "")

    fun parse(rawInput: String): VoiceAction {
        val text = normalizeTr(rawInput)
        if (text.isEmpty()) return VoiceAction.SearchAndPlay("", StreamHint.ANY)

        // Direct playback controls
        when {
            containsAny(text, "yayini durdur", "durdur", "kapat", "stop") ->
                return VoiceAction.StopPlayback
            containsAny(text, "duraklat", "beklet", "pause") ->
                return VoiceAction.PausePlayback
            containsAny(text, "devam et", "devam", "oynatmaya devam", "resume") ->
                return VoiceAction.ResumePlayback
            containsAny(text, "tam ekran", "ekrani buyut", "fullscreen") ->
                return VoiceAction.EnterFullscreen
            containsAny(text, "ekrani kucult", "tam ekrandan cik", "kucult") ->
                return VoiceAction.ExitFullscreen
            containsAny(text, "sesi kapat", "sessiz", "mute") ->
                return VoiceAction.Mute
            containsAny(text, "sesi ac", "unmute") ->
                return VoiceAction.Unmute
            containsAny(text, "sonraki kanal", "kanal degistir", "kanal ileri", "next channel") ->
                return VoiceAction.NextChannel
            containsAny(text, "onceki kanal", "kanal geri", "previous channel") ->
                return VoiceAction.PreviousChannel
            containsAny(text, "kayit baslat", "kaydet", "kaydi durdur", "kayit durdur") ->
                return VoiceAction.ToggleRecord
        }

        // Direct screen navigation (only when short / clearly a screen command)
        val wordCount = text.split(' ').size
        if (wordCount <= 3) {
            when {
                containsAny(text, "ayarlar", "ayar", "settings") -> return VoiceAction.OpenScreen(VoiceTargetScreen.SETTINGS)
                containsAny(text, "super lig", "puan durumu", "fikstur", "maclar", "gol krali", "turkiye ligi") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.SUPER_LIG)
                containsAny(text, "radyo", "radio") -> return VoiceAction.OpenScreen(VoiceTargetScreen.RADIO)
                containsAny(text, "qr kod", "qr", "televizyona gonder", "tvye gonder", "tv ye gonder") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.QR_TRANSFER)
                containsAny(text, "gizle", "kategori gizle", "kategorileri yonet") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.HIDE_CATEGORIES)
                containsAny(text, "listeler", "liste ekle", "giris", "hesap") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.LOGIN)
                containsAny(text, "kategoriler", "kategori") ->
                    return VoiceAction.OpenScreen(VoiceTargetScreen.CATEGORY)
                text in setOf("canli", "canli tv", "tv", "kanallar") ->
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
            containsAny(text, "kanal", "kanali", "canli", "tv", "spor", "sport", "bein", "trt", "haber") -> StreamHint.LIVE
            else -> StreamHint.ANY
        }

        val tokens = text
            .split(' ')
            .filter { it.isNotBlank() && it !in fillerWords }
            .map { tok -> numberWords[tok] ?: tok }

        val cleaned = tokens.joinToString(" ").trim()
        return VoiceAction.SearchAndPlay(cleanedQuery = cleaned.ifBlank { text }, preferredHint = hint)
    }

    fun buildMatchSpec(cleanedQuery: String): VoiceMatchSpec {
        val norm = normalizeTr(cleanedQuery)
        val tokens = norm.split(' ').filter { it.isNotBlank() }.map { numberWords[it] ?: it }
        val normalizedCompact = tokens.joinToString("")
        val digits = Regex("""\d+""").findAll(normalizedCompact).map { it.value }.toList()

        val expectsSports = tokens.any { it.contains("spor") } ||
            normalizedCompact.contains("spor") || normalizedCompact.contains("sport")
        val expectsNews = tokens.any { it.contains("haber") || it.contains("news") }
        val expectsMovies = tokens.any { it.contains("movie") || it.contains("sinema") || it.contains("film") }
        val expectsKids = tokens.any { it.contains("cocuk") || it.contains("kids") }
        val expectsDoc = tokens.any { it.contains("belgesel") || it.contains("natgeo") || it.contains("discovery") }

        val matchedAlias = brandAliases.firstOrNull { alias ->
            alias.patterns.any { pat -> normalizedCompact.contains(pat.lowercase(Locale.US)) }
        }

        val brandKeys: List<String>
        val searchTerms: List<String>
        if (matchedAlias != null) {
            brandKeys = listOf(matchedAlias.canonicalKey)
            searchTerms = buildList {
                if (normalizedCompact.length >= 3) add(normalizedCompact)
                addAll(matchedAlias.dbSearchTerms)
            }.distinct()
        } else {
            val specificTokens = tokens.filter { it !in genericWords && it.all { ch -> !ch.isDigit() } && it.length >= 2 }
            brandKeys = specificTokens.ifEmpty {
                tokens.filter { it !in genericWords && it.length >= 2 }
            }
            searchTerms = buildList {
                if (normalizedCompact.length >= 2) add(normalizedCompact)
                val joinedBrand = brandKeys.joinToString("")
                if (joinedBrand.length >= 2) add(joinedBrand)
                brandKeys.sortedByDescending { it.length }.forEach { if (it.length >= 2) add(it) }
            }.distinct()
        }

        return VoiceMatchSpec(
            compactQuery = normalizedCompact,
            brandKeys = brandKeys,
            searchTerms = searchTerms,
            numberTokens = digits,
            expectsSports = expectsSports || (matchedAlias?.impliesSports == true && !expectsMovies),
            expectsNews = expectsNews,
            expectsMovies = expectsMovies,
            expectsKids = expectsKids,
            expectsDoc = expectsDoc
        )
    }

    /**
     * Returns a ranking score where LOWER is better, or Int.MAX_VALUE to reject
     * unrelated channels (e.g. rejects "A Spor" when user asked for "beinsport").
     */
    fun scoreCandidate(
        spec: VoiceMatchSpec,
        candidateName: String,
        streamType: StreamType,
        preferredHint: StreamHint
    ): Int {
        val strippedName = stripPrefix(normalizeTr(candidateName))
        val compactName = strippedName.replace(" ", "")
        if (compactName.isEmpty()) return Int.MAX_VALUE

        // Enforce mandatory brand match whenever we have specific brand keys!
        if (spec.brandKeys.isNotEmpty()) {
            val allBrandsPresent = spec.brandKeys.all { key -> compactName.contains(key) }
            if (!allBrandsPresent) return Int.MAX_VALUE
        } else if (spec.compactQuery.isNotEmpty() && !compactName.contains(spec.compactQuery)) {
            return Int.MAX_VALUE
        }

        var score = 0

        // Stream type preference
        score += when (preferredHint) {
            StreamHint.LIVE -> if (streamType == StreamType.LIVE) 0 else 400
            StreamHint.VOD -> if (streamType == StreamType.VOD) 0 else 400
            StreamHint.SERIES -> if (streamType == StreamType.SERIES) 0 else 400
            StreamHint.ANY -> when (streamType) {
                StreamType.LIVE -> 0
                StreamType.VOD -> 120
                StreamType.SERIES -> 180
            }
        }

        // Exact / prefix match bonuses
        when {
            compactName == spec.compactQuery -> score -= 300
            compactName.startsWith(spec.compactQuery) -> score -= 180
            compactName.contains(spec.compactQuery) -> score -= 110
            spec.brandKeys.firstOrNull()?.let { compactName.startsWith(it) } == true -> score -= 70
        }

        // Category intent bonuses (prevents "bein sport" from opening "beIN Movies")
        if (spec.expectsSports) {
            if (compactName.contains("sport") || compactName.contains("spor")) score -= 160 else score += 160
        }
        if (spec.expectsMovies) {
            if (compactName.contains("movie") || compactName.contains("sinema") || compactName.contains("film")) score -= 120 else score += 120
        }
        if (spec.expectsNews) {
            if (compactName.contains("haber") || compactName.contains("news")) score -= 120 else score += 80
        }
        if (spec.expectsKids) {
            if (compactName.contains("cocuk") || compactName.contains("kids")) score -= 120
        }
        if (spec.expectsDoc) {
            if (compactName.contains("belgesel") || compactName.contains("doc")) score -= 120
        }

        // Channel number precision ("beinsport 1" strictly beats "beinsport 2")
        val nameDigits = Regex("""\d+""").findAll(strippedName).map { it.value }.toList()
        if (spec.numberTokens.isNotEmpty()) {
            val allNumsMatch = spec.numberTokens.all { num -> nameDigits.contains(num) }
            score += if (allNumsMatch) -220 else 280
        } else if (spec.expectsSports && nameDigits.contains("1")) {
            // When user says just "beinsport" without a number, prefer main channel "1" over "5" or "max"
            score -= 65
        } else if (spec.expectsSports && nameDigits.isNotEmpty()) {
            score += (nameDigits.firstOrNull()?.toIntOrNull() ?: 5).coerceAtMost(9) * 3
        }

        // Slight Turkish & clean HD preference
        val rawNorm = normalizeTr(candidateName)
        if (rawNorm.startsWith("tr ") || rawNorm.startsWith("tur ")) score -= 35
        if (compactName.contains("hd") || compactName.contains("fhd")) score -= 12
        if (compactName.contains("raw")) score -= 10
        if (compactName.contains("backup") || compactName.contains("yedek")) score += 20

        // Prefer shorter clean titles over long variants
        score += (compactName.length / 4).coerceAtMost(25)

        return score
    }

    private fun stripPrefix(normName: String): String {
        return normName
            .replace(Regex("""^(tr|tur|turkiye|turkey|en|de|fr|uk|us|vip|raw|hd|fhd|uhd|4k)\s+"""), "")
            .trim()
    }

    private fun containsAny(text: String, vararg phrases: String): Boolean {
        return phrases.any { text == it || text.contains(it) }
    }
}
