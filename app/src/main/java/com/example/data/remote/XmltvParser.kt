package com.example.data.remote

import com.example.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object XmltvParser {
    private val dateFormats = listOf(
        "yyyyMMddHHmmss Z",
        "yyyyMMddHHmmssZ",
        "yyyyMMddHHmmss"
    )

    /**
     * Streams an XMLTV feed via XmlPullParser keeping only programs within [-2h, +24h] window.
     */
    suspend fun parse(
        inputStream: InputStream,
        playlistId: Long,
        allowedChannelKeys: Set<String> = emptySet(),
        batchSize: Int = 500,
        onBatch: suspend (List<EpgProgramEntity>) -> Unit
    ): Int {
        val now = System.currentTimeMillis()
        val minEnd = now - 2 * 60 * 60 * 1000L
        val maxStart = now + 24 * 60 * 60 * 1000L

        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(inputStream, "UTF-8")

        val batch = ArrayList<EpgProgramEntity>(batchSize)
        var insertedCount = 0

        var inProgramme = false
        var channelKey = ""
        var startMillis = 0L
        var endMillis = 0L
        var title = ""
        var description = ""
        var currentTag = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "programme") {
                        inProgramme = true
                        channelKey = parser.getAttributeValue(null, "channel").orEmpty().trim()
                        startMillis = parseXmltvDate(parser.getAttributeValue(null, "start"))
                        endMillis = parseXmltvDate(parser.getAttributeValue(null, "stop"))
                        title = ""
                        description = ""
                    }
                }

                XmlPullParser.TEXT -> {
                    if (inProgramme) {
                        val txt = parser.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) {
                            when (currentTag) {
                                "title" -> if (title.isEmpty()) title = txt
                                "desc" -> if (description.isEmpty()) description = txt
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    if (parser.name == "programme" && inProgramme) {
                        inProgramme = false
                        val matchesChannel = allowedChannelKeys.isEmpty() || channelKey in allowedChannelKeys
                        if (matchesChannel &&
                            channelKey.isNotBlank() &&
                            title.isNotBlank() &&
                            endMillis > minEnd &&
                            startMillis in 1..maxStart
                        ) {
                            batch.add(
                                EpgProgramEntity(
                                    playlistId = playlistId,
                                    channelKey = channelKey,
                                    title = title,
                                    description = description,
                                    startMillis = startMillis,
                                    endMillis = endMillis
                                )
                            )
                            insertedCount++
                            if (batch.size >= batchSize) {
                                onBatch(ArrayList(batch))
                                batch.clear()
                            }
                        }
                    }
                    currentTag = ""
                }
            }
            eventType = parser.next()
        }

        if (batch.isNotEmpty()) {
            onBatch(ArrayList(batch))
            batch.clear()
        }
        return insertedCount
    }

    private fun parseXmltvDate(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val trimmed = raw.trim()
        for (pattern in dateFormats) {
            val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = runCatching { fmt.parse(trimmed)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }
}
