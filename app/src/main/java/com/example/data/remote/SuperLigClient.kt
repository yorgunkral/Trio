package com.example.data.remote

import com.example.data.local.ErrorLogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class LeagueStandingRow(
    val rank: Int,
    val teamId: String,
    val teamName: String,
    val logoUrl: String,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val goalDiff: Int,
    val points: Int,
    val zoneColorHex: String = ""
)

enum class MatchState {
    LIVE,
    UPCOMING,
    FINISHED
}

data class LeagueMatch(
    val id: String,
    val homeTeam: String,
    val homeLogo: String,
    val awayTeam: String,
    val awayLogo: String,
    val homeScore: String,
    val awayScore: String,
    val statusText: String,
    val venue: String,
    val dateMillis: Long,
    val state: MatchState,
    val matchWeek: String = ""
)

data class TopScorerRow(
    val rank: Int,
    val playerName: String,
    val teamName: String,
    val goals: String,
    val extraStat: String = ""
)

data class SuperLigData(
    val seasonLabel: String = "Trendyol Süper Lig",
    val standings: List<LeagueStandingRow> = emptyList(),
    val matches: List<LeagueMatch> = emptyList(),
    val featuredMatch: LeagueMatch? = null,
    val topScorers: List<TopScorerRow> = emptyList(),
    val lastUpdatedMs: Long = System.currentTimeMillis()
)

class SuperLigClient(private val httpClient: OkHttpClient) {

    suspend fun fetchAll(): Result<SuperLigData> = withContext(Dispatchers.IO) {
        val errors = mutableListOf<String>()
        try {
            val (standingsPair, matches, topScorers) = coroutineScope {
                val standingsDeferred = async { fetchStandingsWithFallbacks(errors) }
                val matchesDeferred = async { fetchMatchesWithFallbacks(errors) }
                val scorersDeferred = async { fetchTopScorersWithFallbacks(errors) }
                Triple(standingsDeferred.await(), matchesDeferred.await(), scorersDeferred.await())
            }
            val (standings, detectedSeason) = standingsPair

            if (standings.isEmpty() && matches.isEmpty() && topScorers.isEmpty()) {
                val reason = errors.firstOrNull()?.take(120)
                val msg = if (!reason.isNullOrBlank()) {
                    "Süper Lig verileri alınamadı ($reason). Tekrar deneyin."
                } else {
                    "Türkiye Süper Lig verileri şu an alınamadı. İnternet bağlantınızı kontrol edin."
                }
                ErrorLogStore.record("SuperLig", msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val featured = pickFeaturedMatch(matches, standings)
            Result.success(
                SuperLigData(
                    seasonLabel = detectedSeason.ifBlank { computeSeasonLabel() },
                    standings = standings,
                    matches = matches,
                    featuredMatch = featured,
                    topScorers = topScorers,
                    lastUpdatedMs = System.currentTimeMillis()
                )
            )
        } catch (t: Throwable) {
            ErrorLogStore.record("SuperLig", t.message ?: "Bilinmeyen hata")
            Result.failure(t)
        }
    }

    private fun getJson(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun fetchStandingsWithFallbacks(errors: MutableList<String>): Pair<List<LeagueStandingRow>, String> {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val activeStartYear = if (month >= 7) year else year - 1
        val prevStartYear = activeStartYear - 1

        val espnUrls = listOf(
            "https://site.web.api.espn.com/apis/v2/sports/soccer/tur.1/standings",
            "https://site.api.espn.com/apis/v2/sports/soccer/tur.1/standings",
            "https://site.web.api.espn.com/apis/v2/sports/soccer/tur.1/standings?season=$activeStartYear",
            "https://site.api.espn.com/apis/v2/sports/soccer/tur.1/standings?season=$activeStartYear",
            "https://site.web.api.espn.com/apis/v2/sports/soccer/tur.1/standings?season=$prevStartYear"
        )
        for (url in espnUrls) {
            try {
                val (rows, season) = parseEspnStandings(getJson(url))
                if (rows.isNotEmpty()) {
                    return rows to season
                }
            } catch (t: Throwable) {
                errors.add("ESPN puan: ${t.message}")
            }
        }

        val seasons = listOf(
            "$activeStartYear-${activeStartYear + 1}",
            "$prevStartYear-$activeStartYear"
        )
        for (season in seasons) {
            try {
                val rows = fetchTheSportsDbStandings(season)
                if (rows.isNotEmpty()) {
                    return rows to "Trendyol Süper Lig $season"
                }
            } catch (t: Throwable) {
                errors.add("TSDB puan ($season): ${t.message}")
            }
        }
        return emptyList<LeagueStandingRow>() to ""
    }

    private fun parseEspnStandings(body: String): Pair<List<LeagueStandingRow>, String> {
        if (body.isBlank()) return emptyList<LeagueStandingRow>() to ""
        val root = JSONObject(body)
        val seasonName = root.optJSONArray("seasons")
            ?.optJSONObject(0)
            ?.optString("displayName")
            .orEmpty()
            .ifBlank { root.optString("name") }

        var entries: JSONArray? = null
        val children = root.optJSONArray("children")
        if (children != null) {
            for (c in 0 until children.length()) {
                val candidate = children.optJSONObject(c)
                    ?.optJSONObject("standings")
                    ?.optJSONArray("entries")
                if (candidate != null && candidate.length() > 0) {
                    entries = candidate
                    break
                }
            }
        }
        if (entries == null) {
            entries = root.optJSONObject("standings")?.optJSONArray("entries")
        }
        if (entries == null || entries.length() == 0) {
            return emptyList<LeagueStandingRow>() to ""
        }

        val rows = ArrayList<LeagueStandingRow>(entries.length())
        for (i in 0 until entries.length()) {
            val e = entries.optJSONObject(i) ?: continue
            val team = e.optJSONObject("team") ?: continue
            val logos = team.optJSONArray("logos")
            val logoUrl = logos?.optJSONObject(0)?.optString("href").orEmpty()
                .ifBlank { team.optString("logo") }
            val statsMap = HashMap<String, Double>()
            val statsArr = e.optJSONArray("stats")
            if (statsArr != null) {
                for (j in 0 until statsArr.length()) {
                    val s = statsArr.optJSONObject(j) ?: continue
                    val name = s.optString("name")
                    if (name.isBlank()) continue
                    val value = if (s.has("value") && !s.isNull("value")) {
                        s.optDouble("value", 0.0)
                    } else {
                        s.optString("displayValue").toDoubleOrNull() ?: 0.0
                    }
                    statsMap[name] = value
                }
            }
            val rank = statsMap["rank"]?.toInt()?.takeIf { it > 0 } ?: (i + 1)
            val noteColor = e.optJSONObject("note")?.optString("color").orEmpty()
            val teamName = team.optString("displayName")
                .ifBlank { team.optString("shortDisplayName") }
                .ifBlank { team.optString("name") }
            if (teamName.isBlank()) continue

            rows.add(
                LeagueStandingRow(
                    rank = rank,
                    teamId = team.optString("id").ifBlank { teamName },
                    teamName = teamName,
                    logoUrl = logoUrl,
                    played = (statsMap["gamesPlayed"] ?: 0.0).toInt(),
                    wins = (statsMap["wins"] ?: 0.0).toInt(),
                    draws = (statsMap["ties"] ?: statsMap["draws"] ?: 0.0).toInt(),
                    losses = (statsMap["losses"] ?: 0.0).toInt(),
                    goalsFor = (statsMap["pointsFor"] ?: 0.0).toInt(),
                    goalsAgainst = (statsMap["pointsAgainst"] ?: 0.0).toInt(),
                    goalDiff = (statsMap["pointDifferential"] ?: 0.0).toInt(),
                    points = (statsMap["points"] ?: 0.0).toInt(),
                    zoneColorHex = noteColor
                )
            )
        }
        val label = if (seasonName.isNotBlank() && !seasonName.contains("Süper Lig", true)) {
            "Trendyol Süper Lig · $seasonName"
        } else {
            seasonName
        }
        return rows.sortedBy { it.rank } to label
    }

    private fun fetchMatchesWithFallbacks(errors: MutableList<String>): List<LeagueMatch> {
        val merged = LinkedHashMap<String, LeagueMatch>()

        fun addAll(items: List<LeagueMatch>) {
            for (m in items) {
                val key = m.id.ifBlank { "${m.homeTeam}_${m.awayTeam}_${m.dateMillis}" }
                if (!merged.containsKey(key)) merged[key] = m
            }
        }

        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        val calShort = Calendar.getInstance()
        calShort.add(Calendar.DAY_OF_YEAR, -14)
        val shortStart = fmt.format(calShort.time)
        calShort.add(Calendar.DAY_OF_YEAR, 35)
        val shortEnd = fmt.format(calShort.time)

        val calWide = Calendar.getInstance()
        calWide.add(Calendar.DAY_OF_YEAR, -45)
        val wideStart = fmt.format(calWide.time)
        calWide.add(Calendar.DAY_OF_YEAR, 105)
        val wideEnd = fmt.format(calWide.time)

        val espnScoreboardUrls = listOf(
            "https://site.api.espn.com/apis/site/v2/sports/soccer/tur.1/scoreboard",
            "https://site.web.api.espn.com/apis/site/v2/sports/soccer/tur.1/scoreboard",
            "https://site.api.espn.com/apis/site/v2/sports/soccer/tur.1/scoreboard?dates=$shortStart-$shortEnd&limit=100"
        )
        for (url in espnScoreboardUrls) {
            try {
                addAll(parseEspnScoreboard(getJson(url)))
            } catch (t: Throwable) {
                errors.add("ESPN maçlar: ${t.message}")
            }
        }

        if (merged.size < 6) {
            try {
                addAll(
                    parseEspnScoreboard(
                        getJson("https://site.api.espn.com/apis/site/v2/sports/soccer/tur.1/scoreboard?dates=$wideStart-$wideEnd&limit=100")
                    )
                )
            } catch (t: Throwable) {
                errors.add("ESPN geniş maçlar: ${t.message}")
            }
        }

        if (merged.isEmpty()) {
            try {
                addAll(fetchTheSportsDbMatches())
            } catch (t: Throwable) {
                errors.add("TSDB maçlar: ${t.message}")
            }
        }

        if (merged.isEmpty()) {
            try {
                val season = computeSeasonQuery()
                addAll(fetchTheSportsDbSeasonMatches(season))
            } catch (t: Throwable) {
                errors.add("TSDB sezon maçları: ${t.message}")
            }
        }

        return merged.values.sortedWith(
            compareBy<LeagueMatch>(
                {
                    when (it.state) {
                        MatchState.LIVE -> 0
                        MatchState.UPCOMING -> 1
                        MatchState.FINISHED -> 2
                    }
                },
                { if (it.state == MatchState.FINISHED) -it.dateMillis else it.dateMillis }
            )
        )
    }

    private fun parseEspnScoreboard(body: String): List<LeagueMatch> {
        if (body.isBlank()) return emptyList()
        val events = JSONObject(body).optJSONArray("events") ?: return emptyList()
        val list = ArrayList<LeagueMatch>(events.length())

        for (i in 0 until events.length()) {
            val ev = events.optJSONObject(i) ?: continue
            val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
            val competitors = comp.optJSONArray("competitors") ?: continue
            if (competitors.length() < 2) continue

            var home: JSONObject? = null
            var away: JSONObject? = null
            for (c in 0 until competitors.length()) {
                val item = competitors.optJSONObject(c) ?: continue
                when (item.optString("homeAway")) {
                    "home" -> home = item
                    "away" -> away = item
                }
            }
            if (home == null) home = competitors.optJSONObject(0)
            if (away == null) away = competitors.optJSONObject(1)

            val statusObj = ev.optJSONObject("status") ?: comp.optJSONObject("status")
            val statusType = statusObj?.optJSONObject("type")
            val rawState = statusType?.optString("state").orEmpty().lowercase(Locale.US)
            val completed = statusType?.optBoolean("completed", false) == true
            val state = when {
                rawState == "in" -> MatchState.LIVE
                rawState == "post" || completed -> MatchState.FINISHED
                else -> MatchState.UPCOMING
            }
            val displayClock = statusObj?.optString("displayClock").orEmpty()
            val shortDetail = statusType?.optString("shortDetail").orEmpty()
            val statusText = when (state) {
                MatchState.LIVE -> if (displayClock.isNotBlank()) "CANLI $displayClock" else "CANLI"
                MatchState.FINISHED -> if (shortDetail.equals("FT", true)) "MS" else shortDetail.ifBlank { "MS" }
                MatchState.UPCOMING -> shortDetail.ifBlank { "Yaklaşan" }
            }

            val dateMs = parseIsoDateMillis(ev.optString("date").ifBlank { comp.optString("date") })
            val venue = comp.optJSONObject("venue")?.optString("fullName").orEmpty()
            val homeTeam = home?.optJSONObject("team")
            val awayTeam = away?.optJSONObject("team")

            val homeName = homeTeam?.optString("displayName").orEmpty()
                .ifBlank { homeTeam?.optString("shortDisplayName").orEmpty() }
                .ifBlank { homeTeam?.optString("name").orEmpty() }
            val awayName = awayTeam?.optString("displayName").orEmpty()
                .ifBlank { awayTeam?.optString("shortDisplayName").orEmpty() }
                .ifBlank { awayTeam?.optString("name").orEmpty() }
            if (homeName.isBlank() || awayName.isBlank()) continue

            list.add(
                LeagueMatch(
                    id = ev.optString("id").ifBlank { "${homeName}_${awayName}_$dateMs" },
                    homeTeam = homeName,
                    homeLogo = homeTeam?.optString("logo").orEmpty()
                        .ifBlank { homeTeam?.optJSONArray("logos")?.optJSONObject(0)?.optString("href").orEmpty() },
                    awayTeam = awayName,
                    awayLogo = awayTeam?.optString("logo").orEmpty()
                        .ifBlank { awayTeam?.optJSONArray("logos")?.optJSONObject(0)?.optString("href").orEmpty() },
                    homeScore = if (state == MatchState.UPCOMING) "" else home?.optString("score").orEmpty(),
                    awayScore = if (state == MatchState.UPCOMING) "" else away?.optString("score").orEmpty(),
                    statusText = statusText,
                    venue = venue,
                    dateMillis = dateMs,
                    state = state
                )
            )
        }
        return list
    }

    private fun fetchTopScorersWithFallbacks(errors: MutableList<String>): List<TopScorerRow> {
        val urls = listOf(
            "https://site.web.api.espn.com/apis/site/v2/sports/soccer/tur.1/statistics",
            "https://site.api.espn.com/apis/site/v2/sports/soccer/tur.1/statistics",
            "https://site.api.espn.com/apis/site/v2/sports/soccer/tur.1/leaders",
            "https://site.web.api.espn.com/apis/site/v2/sports/soccer/tur.1/leaders",
            "https://site.api.espn.com/apis/v2/sports/soccer/tur.1/statistics"
        )
        for (url in urls) {
            try {
                val body = getJson(url)
                if (body.isBlank()) continue
                val root = JSONObject(body)
                val scorers = extractScorersFromJson(root)
                if (scorers.isNotEmpty()) return scorers
            } catch (t: Throwable) {
                errors.add("Gol krallığı: ${t.message}")
            }
        }
        return emptyList()
    }

    private fun extractScorersFromJson(root: JSONObject): List<TopScorerRow> {
        val statsRoot = root.optJSONObject("stats") ?: root
        val candidateArrays = listOfNotNull(
            statsRoot.optJSONArray("leaders"),
            root.optJSONArray("leaders"),
            statsRoot.optJSONArray("categories"),
            root.optJSONArray("categories"),
            root.optJSONObject("leaders")?.optJSONArray("categories")
        )
        for (arr in candidateArrays) {
            for (i in 0 until arr.length()) {
                val cat = arr.optJSONObject(i) ?: continue
                val catName = cat.optString("name").lowercase(Locale.US)
                val displayName = cat.optString("displayName").lowercase(Locale.US)
                if (!catName.contains("goal") && !displayName.contains("goal") &&
                    !displayName.contains("scorer") && !catName.contains("score")
                ) continue
                val list = cat.optJSONArray("leaders") ?: continue
                val scorers = mutableListOf<TopScorerRow>()
                for (j in 0 until list.length()) {
                    val item = list.optJSONObject(j) ?: continue
                    val athlete = item.optJSONObject("athlete") ?: continue
                    val team = item.optJSONObject("team")
                    val playerName = athlete.optString("displayName")
                        .ifBlank { athlete.optString("fullName") }
                        .ifBlank { athlete.optString("shortName") }
                    if (playerName.isBlank()) continue
                    scorers.add(
                        TopScorerRow(
                            rank = j + 1,
                            playerName = playerName,
                            teamName = team?.optString("displayName").orEmpty(),
                            goals = item.optString("displayValue").ifBlank { item.optInt("value", 0).toString() },
                            extraStat = cat.optString("shortDisplayName")
                        )
                    )
                }
                if (scorers.isNotEmpty()) return scorers
            }
        }
        return emptyList()
    }

    private fun fetchTheSportsDbStandings(season: String): List<LeagueStandingRow> {
        val body = getJson("https://www.thesportsdb.com/api/v1/json/3/lookuptable.php?l=4339&s=$season")
        val table = JSONObject(body).optJSONArray("table") ?: return emptyList()
        val rows = ArrayList<LeagueStandingRow>(table.length())
        for (i in 0 until table.length()) {
            val t = table.optJSONObject(i) ?: continue
            val name = t.optString("strTeam")
            if (name.isBlank()) continue
            rows.add(
                LeagueStandingRow(
                    rank = t.optInt("intRank", i + 1),
                    teamId = t.optString("idTeam").ifBlank { name },
                    teamName = name,
                    logoUrl = t.optString("strBadge").ifBlank { t.optString("strTeamBadge") },
                    played = t.optInt("intPlayed", 0),
                    wins = t.optInt("intWin", 0),
                    draws = t.optInt("intDraw", 0),
                    losses = t.optInt("intLoss", 0),
                    goalsFor = t.optInt("intGoalsFor", 0),
                    goalsAgainst = t.optInt("intGoalsAgainst", 0),
                    goalDiff = t.optInt("intGoalDifference", 0),
                    points = t.optInt("intPoints", 0)
                )
            )
        }
        return rows.sortedBy { it.rank }
    }

    private fun fetchTheSportsDbMatches(): List<LeagueMatch> {
        val results = mutableListOf<LeagueMatch>()
        val urls = listOf(
            "https://www.thesportsdb.com/api/v1/json/3/eventsnextleague.php?id=4339" to MatchState.UPCOMING,
            "https://www.thesportsdb.com/api/v1/json/3/eventspastleague.php?id=4339" to MatchState.FINISHED
        )
        for ((url, defaultState) in urls) {
            val body = getJson(url)
            val arr = JSONObject(body).optJSONArray("events") ?: continue
            results.addAll(parseTheSportsDbEvents(arr, defaultState))
        }
        return results
    }

    private fun fetchTheSportsDbSeasonMatches(season: String): List<LeagueMatch> {
        val body = getJson("https://www.thesportsdb.com/api/v1/json/3/eventsseason.php?id=4339&s=$season")
        val arr = JSONObject(body).optJSONArray("events") ?: return emptyList()
        val now = System.currentTimeMillis()
        val windowMs = 25L * 24L * 60L * 60L * 1000L
        val all = parseTheSportsDbEvents(arr, MatchState.UPCOMING)
        return all.filter { it.dateMillis in (now - windowMs)..(now + windowMs) }
            .ifEmpty { all.takeLast(30) }
    }

    private fun parseTheSportsDbEvents(arr: JSONArray, fallbackState: MatchState): List<LeagueMatch> {
        val results = mutableListOf<LeagueMatch>()
        for (i in 0 until arr.length()) {
            val ev = arr.optJSONObject(i) ?: continue
            val home = ev.optString("strHomeTeam")
            val away = ev.optString("strAwayTeam")
            if (home.isBlank() || away.isBlank()) continue
            val homeScore = ev.optString("intHomeScore").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            val awayScore = ev.optString("intAwayScore").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            val dateStr = ev.optString("dateEvent")
            val timeStr = ev.optString("strTime").take(5)
            val dateMs = runCatching {
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse("$dateStr ${timeStr.ifBlank { "12:00" }}")?.time ?: 0L
            }.getOrDefault(0L)
            val state = when {
                homeScore.isNotEmpty() && awayScore.isNotEmpty() -> MatchState.FINISHED
                else -> fallbackState
            }
            results.add(
                LeagueMatch(
                    id = ev.optString("idEvent").ifBlank { "$state-$i-$home" },
                    homeTeam = home,
                    homeLogo = ev.optString("strHomeTeamBadge"),
                    awayTeam = away,
                    awayLogo = ev.optString("strAwayTeamBadge"),
                    homeScore = homeScore,
                    awayScore = awayScore,
                    statusText = if (state == MatchState.FINISHED) "MS" else timeStr.ifBlank { "Yaklaşan" },
                    venue = ev.optString("strVenue"),
                    dateMillis = dateMs,
                    state = state,
                    matchWeek = ev.optString("intRound")
                )
            )
        }
        return results
    }

    private fun pickFeaturedMatch(matches: List<LeagueMatch>, standings: List<LeagueStandingRow>): LeagueMatch? {
        if (matches.isEmpty()) return null
        val rankByName = standings.associate { it.teamName.lowercase(Locale.US) to it.rank }
        val candidates = matches.filter { it.state == MatchState.LIVE }
            .ifEmpty { matches.filter { it.state == MatchState.UPCOMING } }
            .ifEmpty { matches }

        fun scoreMatch(m: LeagueMatch): Int {
            val h = rankByName[m.homeTeam.lowercase(Locale.US)] ?: 18
            val a = rankByName[m.awayTeam.lowercase(Locale.US)] ?: 18
            val bigFourBonus = listOf(m.homeTeam, m.awayTeam).count { name ->
                val l = name.lowercase(Locale.US)
                l.contains("galatasaray") || l.contains("fenerbah") || l.contains("besiktas") || l.contains("trabzon")
            } * -10
            return (h + a) + bigFourBonus
        }
        return candidates.minByOrNull { scoreMatch(it) }
    }

    private fun parseIsoDateMillis(raw: String): Long {
        if (raw.isBlank()) return 0L
        val patterns = listOf("yyyy-MM-dd'T'HH:mm'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd'T'HH:mm:ssXXX")
        for (p in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(p, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(raw)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }

    private fun computeSeasonQuery(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return if (month >= 7) "$year-${year + 1}" else "${year - 1}-$year"
    }

    private fun computeSeasonLabel(): String = "Trendyol Süper Lig ${computeSeasonQuery()}"
}

fun formatMatchDate(millis: Long): String {
    if (millis <= 0L) return ""
    val fmt = SimpleDateFormat("dd MMM · HH:mm", Locale("tr"))
    return fmt.format(Date(millis))
}
