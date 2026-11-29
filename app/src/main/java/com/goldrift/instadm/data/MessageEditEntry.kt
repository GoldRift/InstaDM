package com.goldrift.instadm.data

import org.json.JSONArray
import org.json.JSONObject

/** One historical text revision of an edited message, ordered oldest-to-newest. */
data class MessageEditEntry(
    val text: String,
    val timestampMs: Long = 0L,
)

fun parseEditHistory(array: JSONArray?): List<MessageEditEntry> {
    if (array == null || array.length() == 0) return emptyList()
    val result = ArrayList<MessageEditEntry>(array.length())
    for (index in 0 until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        val text = item.optString("text")
        if (text.isBlank()) continue
        result += MessageEditEntry(
            text = text,
            timestampMs = item.optLong("timestamp_ms").coerceAtLeast(0L),
        )
    }
    return normalizeEditEntries(result)
}

fun parseEditHistoryJson(raw: String?): List<MessageEditEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching { parseEditHistory(JSONArray(raw)) }.getOrDefault(emptyList())
}

fun editHistoryToJson(entries: List<MessageEditEntry>): String {
    val normalized = normalizeEditEntries(entries)
    if (normalized.isEmpty()) return ""
    val array = JSONArray()
    normalized.forEach { entry ->
        val obj = JSONObject().put("text", entry.text)
        if (entry.timestampMs > 0L) {
            obj.put("timestamp_ms", entry.timestampMs)
        }
        array.put(obj)
    }
    return if (array.length() == 0) "" else array.toString()
}

/**
 * Records [previousText] before an edit overwrites a message, avoiding a
 * duplicate tail entry when a local edit is echoed back over realtime.
 */
fun appendEditHistory(
    existing: List<MessageEditEntry>,
    previousText: String,
    previousTimestampMs: Long,
): List<MessageEditEntry> {
    if (previousText.isBlank()) return existing
    val entry = MessageEditEntry(
        text = previousText,
        timestampMs = previousTimestampMs.coerceAtLeast(0L),
    )
    if (existing.lastOrNull() == entry) return existing
    return existing + entry
}

/**
 * Prior revisions to display below the current text. If Instagram included the
 * current text as the trailing entry of `slide_edit_history`, drop that single
 * trailing copy so it is not rendered twice.
 */
fun previousEditRevisions(
    currentText: String,
    history: List<MessageEditEntry>,
): List<MessageEditEntry> {
    if (history.isEmpty()) return emptyList()
    return if (history.last().text == currentText) {
        history.dropLast(1)
    } else {
        history
    }
}

private fun normalizeEditEntries(entries: List<MessageEditEntry>): List<MessageEditEntry> {
    if (entries.isEmpty()) return emptyList()
    val filtered = entries.filter { it.text.isNotBlank() }
    if (filtered.isEmpty()) return emptyList()
    // Preserve relative order when timestamps are missing (0).
    val sorted = if (filtered.all { it.timestampMs > 0L }) {
        filtered.sortedBy { it.timestampMs }
    } else {
        filtered
    }
    val deduped = ArrayList<MessageEditEntry>(sorted.size)
    for (entry in sorted) {
        if (deduped.lastOrNull() != entry) {
            deduped += entry
        }
    }
    return deduped
}
