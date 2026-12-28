package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ErrorLogEntry(
    val timestampMs: Long,
    val source: String,
    val message: String
) {
    fun formattedTime(): String {
        val sdf = SimpleDateFormat("dd.MM HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestampMs))
    }
}

object ErrorLogStore {
    private const val PREF_NAME = "trio_error_log"
    private const val KEY_ENTRIES = "entries"
    private const val MAX_ENTRIES = 50

    private val _entries = MutableStateFlow<List<ErrorLogEntry>>(emptyList())
    val entries: StateFlow<List<ErrorLogEntry>> = _entries.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        _entries.value = loadFromPrefs(ctx)
    }

    fun record(source: String, message: String) {
        val cleanMsg = message.trim()
        if (cleanMsg.isEmpty()) return
        val newEntry = ErrorLogEntry(
            timestampMs = System.currentTimeMillis(),
            source = source.trim().ifBlank { "Sistem" },
            message = cleanMsg.take(280)
        )
        val updated = (listOf(newEntry) + _entries.value).take(MAX_ENTRIES)
        _entries.value = updated
        appContext?.let { saveToPrefs(it, updated) }
    }

    fun clear() {
        _entries.value = emptyList()
        appContext?.let { ctx ->
            runCatching {
                ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_ENTRIES)
                    .apply()
            }
        }
    }

    private fun loadFromPrefs(ctx: Context): List<ErrorLogEntry> = runCatching {
        val raw = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return emptyList()
        val arr = JSONArray(raw)
        val list = ArrayList<ErrorLogEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                ErrorLogEntry(
                    timestampMs = o.optLong("t", 0L),
                    source = o.optString("s", "Sistem"),
                    message = o.optString("m", "")
                )
            )
        }
        list
    }.getOrDefault(emptyList())

    private fun saveToPrefs(ctx: Context, list: List<ErrorLogEntry>) {
        runCatching {
            val arr = JSONArray()
            for (e in list) {
                arr.put(
                    JSONObject().apply {
                        put("t", e.timestampMs)
                        put("s", e.source)
                        put("m", e.message)
                    }
                )
            }
            ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ENTRIES, arr.toString())
                .apply()
        }
    }
}
