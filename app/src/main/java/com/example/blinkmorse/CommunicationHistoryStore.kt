package com.example.blinkmorse

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.Executors

enum class HistoryEntryKind { SPOKEN, QUICK_RESPONSE, URGENT, DRAFT }

data class HistoryEntry(
    val id: String,
    val timestampMs: Long,
    val text: String,
    val spokenText: String,
    val kind: HistoryEntryKind,
    val repeatCount: Int = 1,
)

object CommunicationHistoryStore {
    private const val FILE_NAME = "communication_history.json"
    private const val MAX_ENTRIES = 200
    private const val PRUNE_DAYS_MS = 30L * 24 * 60 * 60 * 1000
    private const val REPEAT_WINDOW_MS = 5L * 60 * 1000

    private val executor = Executors.newSingleThreadExecutor()

    fun serialize(entries: List<HistoryEntry>): String {
        val array = JSONArray()
        for (entry in entries) {
            val obj = JSONObject()
            obj.put("id", entry.id)
            obj.put("timestampMs", entry.timestampMs)
            obj.put("text", entry.text)
            obj.put("spokenText", entry.spokenText)
            obj.put("kind", entry.kind.name)
            obj.put("repeatCount", entry.repeatCount)
            array.put(obj)
        }
        return array.toString()
    }

    fun deserialize(json: String): List<HistoryEntry> {
        val entries = mutableListOf<HistoryEntry>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                entries.add(
                    HistoryEntry(
                        id = obj.getString("id"),
                        timestampMs = obj.getLong("timestampMs"),
                        text = obj.getString("text"),
                        spokenText = obj.getString("spokenText"),
                        kind = HistoryEntryKind.valueOf(obj.getString("kind")),
                        repeatCount = obj.optInt("repeatCount", 1)
                    )
                )
            }
        } catch (e: Exception) {
            // Malformed JSON gracefully defaults to what we've parsed or empty
        }
        return entries
    }

    fun load(context: Context): List<HistoryEntry> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return try {
            deserialize(file.readText())
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, entries: List<HistoryEntry>) {
        val json = serialize(entries)
        executor.execute {
            try {
                val tempFile = File(context.filesDir, "$FILE_NAME.tmp")
                tempFile.writeText(json)
                tempFile.renameTo(File(context.filesDir, FILE_NAME))
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    fun prune(entries: List<HistoryEntry>, nowMs: Long): List<HistoryEntry> {
        return entries
            .filter { nowMs - it.timestampMs <= PRUNE_DAYS_MS }
            .sortedByDescending { it.timestampMs }
            .take(MAX_ENTRIES)
    }

    fun addSpoken(entries: List<HistoryEntry>, text: String, nowMs: Long): List<HistoryEntry> {
        if (text.isBlank()) return entries
        
        val mutable = entries.toMutableList()
        val newest = mutable.firstOrNull()
        
        if (newest != null && newest.kind == HistoryEntryKind.SPOKEN && newest.text.equals(text, ignoreCase = true) && (nowMs - newest.timestampMs) <= REPEAT_WINDOW_MS) {
            mutable[0] = newest.copy(timestampMs = nowMs, repeatCount = newest.repeatCount + 1)
        } else {
            mutable.add(0, HistoryEntry(
                id = UUID.randomUUID().toString(),
                timestampMs = nowMs,
                text = text,
                spokenText = text,
                kind = HistoryEntryKind.SPOKEN
            ))
        }
        return prune(mutable, nowMs)
    }

    fun addQuickResponse(entries: List<HistoryEntry>, tag: String, label: String, spoken: String, nowMs: Long): List<HistoryEntry> {
        val kind = if (tag == "<QUICK_SOS>" || tag == "<PAIN>") HistoryEntryKind.URGENT else HistoryEntryKind.QUICK_RESPONSE
        val mutable = entries.toMutableList()
        mutable.add(0, HistoryEntry(
            id = UUID.randomUUID().toString(),
            timestampMs = nowMs,
            text = "[$label]",
            spokenText = spoken,
            kind = kind
        ))
        return prune(mutable, nowMs)
    }

    fun addDraft(entries: List<HistoryEntry>, draftText: String, nowMs: Long): List<HistoryEntry> {
        if (draftText.isBlank()) return entries
        val mutable = entries.toMutableList()
        mutable.add(0, HistoryEntry(
            id = UUID.randomUUID().toString(),
            timestampMs = nowMs,
            text = draftText,
            spokenText = draftText,
            kind = HistoryEntryKind.DRAFT
        ))
        return prune(mutable, nowMs)
    }

    fun formatShareSummary(entries: List<HistoryEntry>, nowMs: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        if (entries.isEmpty()) return "No communication history available."
        
        val oneDayMs = 24L * 60 * 60 * 1000
        val recentEntries = entries.filter { nowMs - it.timestampMs <= oneDayMs }.sortedBy { it.timestampMs }
        val entriesToFormat = recentEntries.ifEmpty { entries.sortedBy { it.timestampMs } }
        
        val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.US).apply { this.timeZone = timeZone }
        
        val builder = java.lang.StringBuilder("Patient Communication Log:\n\n")
        for (entry in entriesToFormat) {
            val timeString = formatter.format(Date(entry.timestampMs))
            val badge = when (entry.kind) {
                HistoryEntryKind.URGENT -> "[URGENT] "
                HistoryEntryKind.DRAFT -> "[DRAFT] "
                else -> ""
            }
            val repeat = if (entry.repeatCount > 1) " (x${entry.repeatCount})" else ""
            builder.append("$timeString - $badge${entry.text}$repeat\n")
        }
        return builder.toString()
    }
}
