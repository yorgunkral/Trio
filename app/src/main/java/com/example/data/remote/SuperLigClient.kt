package com.example.data.remote

import kotlinx.coroutines.Dispatchers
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
        try {
            val standings = runCatching { fetchEspnStandings() }.getOrDefault(emptyList())
                .ifEmpty { runCatching { fetchTheSportsDbStandings() }.getOrDefault(emptyList()) }

            val matches = runCatching { fetchEspnScoreboardWindow() }.getOrDefault(emptyList())
                .ifEmpty { runCatching { fetchTheSportsDbMatches() }.getOrDefault(emptyList()) }

            val topScorers = runCatching { fetchEspnTopScorers() }.getOrDefault(emptyList())

            if (standings.isEmpty() && matches.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Türkiye Süper Lig verileri şu an alınamadı. İnternet bağlantınızı kontrol edin.")
                )
            }

            val featured = pickFeaturedMatch(matches, standings)
            Result.success(
                SuperLigData(
                    seasonLabel = computeSeasonLabel(),
                    standings = standings,
                    matches = matches,
                    featuredMatch = featured,
                    topScorers = topScorers,
                    lastUpdatedMs = System.currentTimeMillis()
                )
            )
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun getJson(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) TrioTV/3.2")
            .header("Accept", "application/json")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun fetchEspnStandings(): List<LeagueStandingRow> {
        val body = getJson("https://site.api.espn.com/apis/v2/sports/soccer/tur.1/standings")
        val root = JSONObject(body)
        val entries = root.optJSONArray("children")
            ?.optJSONObject(0)
            ?.optJSONObject("standings")
            ?.optJSONArray("entries")
            ?: root.optJSONObject("standings")?.optJSONArray("entries")
            ?: return emptyList()

        val rows = ArrayList<LeagueStandingRow>(entries.length())
        for (i in 0 until entries.length()) {
            val e = entries.optJSONObject(i) ?: continue
            val team = e.optJSONObject("team") ?: continue
            val logos = team.optJSONArray("logos")
            val logoUrl = logos?.optJSONObject(0)?.optString("href").orEmpty()
            val statsMap = HashMap<String, Double>()
            val statsArr = e.optJSONArray("stats")
            if (statsArr != null) {
                for (j in 0 until statsArr.length()) {
                    val s = statsArr.optJSONObject(j) ?: continue
                    val name = s.optString("name")
                    if (name.isNotBlank()) {
                        statsMap[name] = s.optDouble("value", 0.0)
                    }
                }
            }
            val rank = statsMap["rank"]?.toInt()?.takeIf { it > 0 } ?: (i + 1)
            val noteColor = e.optJSONObject("note")?.optString("color").orEmpty()
            rows.add(
                LeagueStandingRow(
                    rank = rank,
                    teamId = team.optString("id"),
                    teamName = team.optString("displayName").ifBlank { team.optString("name") },
                    logoUrl = logoUrl,
                    played = (statsMap["gamesPlayed"] ?: 0.0).toInt(),
                    wins = (statsMap["wins"] ?: 0.0).toInt(),
                    draws = (statsMap["ties"] ?: 0.0).toInt(),
                    losses = (statsMap["losses"] ?: 0.0).toInt(),
                    goalsFor = (statsMap["pointsFor"] ?: 0.0).toInt(),
                    goalsAgainst = (statsMap["pointsAgainst"] ?: 0.0).toInt(),
                    goalDiff = (statsMap["pointDifferential"] ?: 0.0).toInt(),
                    points = (statsMap["points"] ?: 0.0).toInt(),
                    zoneColorHex = noteColor
                )
            )
        }
        return rows.sortedBy { it.rank }
    }

    private fun fetchEspnScoreboardWindow(): List<LeagueMatch> {
        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -28)
        val start = fmt.format(cal.time)
        cal.add(Calendar.DAY_OF_YEAR, 68) // -28 .. +40 days
        val end = fmt.format(cal.time)

        val body = getJson("https://site.api.espn.com/apis/site/v2/sports/soccer/tur.1/scoreboard?dates=$start-$end&limit=120")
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

            val statusObj = ev.optJSONObject("status")
            val statusType = statusObj?.optJSONObject("type")
            val rawState = statusType?.optString("state").orEmpty()
            val state = when (rawState) {
                "in" -> MatchState.LIVE
                "post" -> MatchState.FINISHED
                else -> MatchState.UPCOMING
            }
            val displayClock = statusObj?.optString("displayClock").orEmpty()
            val shortDetail = statusType?.optString("shortDetail").orEmpty()
            val statusText = when (state) {
                MatchState.LIVE -> if (displayClock.isNotBlank()) "CANLI $displayClock" else "CANLI"
                MatchState.FINISHED -> shortDetail.ifBlank { "MS" }
                MatchState.UPCOMING -> shortDetail.ifBlank { "Yaklaşan" }
            }

            val dateMs = parseIsoDateMillis(ev.optString("date"))
            val venue = comp.optJSONObject("venue")?.optString("fullName").orEmpty()
            val homeTeam = home?.optJSONObject("team")
            val awayTeam = away?.optJSONObject("team")

            list.add(
                LeagueMatch(
                    id = ev.optString("id").ifBlank { "$i" },
                    homeTeam = homeTeam?.optString("displayName").orEmpty().ifBlank { homeTeam?.optString("name").orEmpty() },
                    homeLogo = homeTeam?.optString("logo").orEmpty()
                        .ifBlank { homeTeam?.optJSONArray("logos")?.optJSONObject(0)?.optString("href").orEmpty() },
                    awayTeam = awayTeam?.optString("displayName").orEmpty().ifBlank { awayTeam?.optString("name").orEmpty() },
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
        return list.sortedWith(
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

    private fun fetchEspnTopScorers(): List<TopScorerRow> {
        val urls = listOf(
            "https://site.api.espn.com/apis/site/v2/sports/soccer/tur.1/statistics",
            "https://site.api.espn.com/apis/v2/sports/soccer/tur.1/statistics"
        )
        for (url in urls) {
            val result = runCatching {
                val root = JSONObject(getJson(url))
                val statsRoot = root.optJSONObject("stats") ?: root
                val leadersArr = statsRoot.optJSONArray("leaders") ?: JSONArray()
                val scorers = mutableListOf<TopScorerRow>()
                for (i in 0 until leadersArr.length()) {
                    val cat = leadersArr.optJSONObject(i) ?: continue
                    val catName = cat.optString("name").lowercase(Locale.US)
                    val displayName = cat.optString("displayName").lowercase(Locale.US)
                    if (!catName.contains("goal") && !displayName.contains("goal") && !displayName.contains("scorer")) continue
                    val list = cat.optJSONArray("leaders") ?: continue
                    for (j in 0 until list.length()) {
                        val item = list.optJSONObject(j) ?: continue
                        val athlete = item.optJSONObject("athlete") ?: continue
                        val team = item.optJSONObject("team")
                        scorers.add(
                            TopScorerRow(
                                rank = j + 1,
                                playerName = athlete.optString("displayName").ifBlank { athlete.optString("fullName") },
                                teamName = team?.optString("displayName").orEmpty(),
                                goals = item.optString("displayValue").ifBlank { item.optInt("value", 0).toString() },
                                extraStat = cat.optString("shortDisplayName")
                            )
                        )
                    }
                    if (scorers.isNotEmpty()) break
                }
                scorers
            }.getOrDefault(emptyList())
            if (result.isNotEmpty()) return result
        }
        return emptyList()
    }

    private fun fetchTheSportsDbStandings(): List<LeagueStandingRow> {
        val season = computeSeasonQuery()
        val body = getJson("https://www.thesportsdb.com/api/v1/json/3/lookuptable.php?l=4339&s=$season")
        val table = JSONObject(body).optJSONArray("table") ?: return emptyList()
        val rows = ArrayList<LeagueStandingRow>(table.length())
        for (i in 0 until table.length()) {
            val t = table.optJSONObject(i) ?: continue
            rows.add(
                LeagueStandingRow(
                    rank = t.optInt("intRank", i + 1),
                    teamId = t.optString("idTeam"),
                    teamName = t.optString("strTeam"),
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
            runCatching {
                val arr = JSONObject(getJson(url)).optJSONArray("events") ?: return@runCatching
                for (i in 0 until arr.length()) {
                    val ev = arr.optJSONObject(i) ?: continue
                    val homeScore = ev.optString("intHomeScore").takeIf { it != "null" }.orEmpty()
                    val awayScore = ev.optString("intAwayScore").takeIf { it != "null" }.orEmpty()
                    val dateStr = ev.optString("dateEvent")
                    val timeStr = ev.optString("strTime").take(5)
                    val dateMs = runCatching {
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }.parse("$dateStr ${timeStr.ifBlank { "12:00" }}")?.time ?: 0L
                    }.getOrDefault(0L)
                    results.add(
                        LeagueMatch(
                            id = ev.optString("idEvent").ifBlank { "$defaultState-$i" },
                            homeTeam = ev.optString("strHomeTeam"),
                            homeLogo = ev.optString("strHomeTeamBadge"),
                            awayTeam = ev.optString("strAwayTeam"),
                            awayLogo = ev.optString("strAwayTeamBadge"),
                            homeScore = homeScore,
                            awayScore = awayScore,
                            statusText = if (defaultState == MatchState.FINISHED) "MS" else timeStr.ifBlank { "Yaklaşan" },
                            venue = ev.optString("strVenue"),
                            dateMillis = dateMs,
                            state = defaultState,
                            matchWeek = ev.optString("intRound")
                        )
                    )
                }
            }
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
        val patterns = listOf("yyyy-MM-dd'T'HH:mm'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'")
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
