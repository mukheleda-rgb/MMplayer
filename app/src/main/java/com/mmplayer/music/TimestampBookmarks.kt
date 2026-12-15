package com.mmplayer.music

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal const val TIMESTAMP_BOOKMARK_PREFS = "timestamp_bookmarks"
internal const val TIMESTAMP_BOOKMARK_MAX_NAME = 80
private const val TIMESTAMP_BOOKMARK_MAX_PER_MEDIA = 100

internal fun timestampBookmarkKey(video: Boolean, sourceUri: String): String =
    (if (video) "video:" else "audio:") + sourceUri

internal fun timestampBookmarkPosition(positionMs: Long, durationMs: Long): Long {
    val nonnegative = positionMs.coerceAtLeast(0L)
    return if (durationMs > 0L) nonnegative.coerceAtMost(durationMs - 1L) else nonnegative
}

internal fun timestampBookmarkName(name: String): String =
    name.trim().take(TIMESTAMP_BOOKMARK_MAX_NAME).let { text ->
        if (text.lastOrNull()?.isHighSurrogate() == true) text.dropLast(1) else text
    }.trimEnd()

private fun bookmarkClock(positionMs: Long): String {
    val seconds = positionMs / 1000L
    val hours = seconds / 3600L
    val minutes = ((seconds / 60L) % 60L).toString()
    val remainder = (seconds % 60L).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.padStart(2, '0')}:$remainder" else "$minutes:$remainder"
}

private data class TimestampBookmark(val id: String, val name: String, val positionMs: Long)

private class TimestampBookmarkStore(context: Context) {
    private val prefs = context.getSharedPreferences(TIMESTAMP_BOOKMARK_PREFS, Context.MODE_PRIVATE)

    fun read(key: String): List<TimestampBookmark> {
        val data = runCatching { JSONArray(prefs.getString(key, "[]") ?: "[]") }.getOrNull()
            ?: return emptyList()
        return (0 until data.length().coerceAtMost(TIMESTAMP_BOOKMARK_MAX_PER_MEDIA)).mapNotNull { i ->
            val item = data.optJSONObject(i) ?: return@mapNotNull null
            val id = item.optString("id").take(80)
            val name = timestampBookmarkName(item.optString("name"))
            val position = item.optLong("positionMs", -1L)
            if (id.isBlank() || name.isBlank() || position < 0L) null
            else TimestampBookmark(id, name, position)
        }.distinctBy { it.id }.sortedBy { it.positionMs }
    }

    fun append(key: String, name: String, positionMs: Long): List<TimestampBookmark> {
        val items = read(key)
        if (items.size >= TIMESTAMP_BOOKMARK_MAX_PER_MEDIA || name.isBlank()) return items
        return write(key, items + TimestampBookmark(UUID.randomUUID().toString(), name, positionMs))
    }

    fun remove(key: String, id: String): List<TimestampBookmark> = write(key, read(key).filterNot { it.id == id })

    private fun write(key: String, items: List<TimestampBookmark>): List<TimestampBookmark> {
        val sorted = items.sortedBy { it.positionMs }
        val editor = prefs.edit()
        if (sorted.isEmpty()) editor.remove(key) else {
            val array = JSONArray()
            sorted.forEach { item ->
                array.put(JSONObject().put("id", item.id).put("name", item.name).put("positionMs", item.positionMs))
            }
            editor.putString(key, array.toString())
        }
        editor.apply()
        return sorted
    }
}

/** The add action captures the current timestamp immediately, not when the name is saved. */
@Composable
internal fun TimestampBookmarkButton(
    source: Uri,
    video: Boolean,
    ar: Boolean,
    durationMs: Long,
    readPositionMs: () -> Long,
    onSeek: (Long) -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val context = LocalContext.current
    val store = remember(context) { TimestampBookmarkStore(context) }
    val key = remember(source, video) { timestampBookmarkKey(video, source.toString()) }
    var items by remember(key) { mutableStateOf(store.read(key)) }
    var open by remember(key) { mutableStateOf(false) }
    var captured by remember(key) { mutableStateOf<Long?>(null) }
    var name by remember(key) { mutableStateOf("") }
    var removing by remember(key) { mutableStateOf<TimestampBookmark?>(null) }
    fun tr(a: String, e: String) = if (ar) a else e
    fun close() { open = false; captured = null; removing = null }

    IconButton(enabled = enabled, onClick = { items = store.read(key); open = true }) {
        Icon(
            if (items.isEmpty()) Icons.Rounded.BookmarkBorder else Icons.Rounded.Bookmark,
            tr("العلامات الزمنية", "Timestamp bookmarks"),
            tint = if (enabled) tint else tint.copy(alpha = .4f),
        )
    }

    if (!open) return
    val position = captured
    val selected = removing
    when {
        selected != null -> AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(tr("حذف العلامة؟", "Remove bookmark?")) },
            text = { Text(selected.name) },
            confirmButton = {
                TextButton(onClick = { items = store.remove(key, selected.id); removing = null }) {
                    Text(tr("حذف", "Remove"))
                }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(tr("إلغاء", "Cancel")) } },
        )
        position != null -> AlertDialog(
            onDismissRequest = { captured = null },
            title = { Text(tr("علامة جديدة", "New bookmark")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(bookmarkClock(position))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(TIMESTAMP_BOOKMARK_MAX_NAME) },
                        label = { Text(tr("اسم العلامة", "Bookmark name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                val cleaned = timestampBookmarkName(name)
                TextButton(enabled = cleaned.isNotBlank(), onClick = {
                    items = store.append(key, cleaned, position)
                    captured = null
                }) { Text(tr("حفظ", "Save")) }
            },
            dismissButton = { TextButton(onClick = { captured = null }) { Text(tr("إلغاء", "Cancel")) } },
        )
        else -> AlertDialog(
            onDismissRequest = ::close,
            title = { Text(tr("العلامات الزمنية", "Timestamp bookmarks")) },
            text = {
                if (items.isEmpty()) Text(tr("لا توجد علامات لهذا المقطع.", "No bookmarks for this file."))
                else LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(items, key = { it.id }) { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                Modifier.weight(1f).clickable {
                                    onSeek(timestampBookmarkPosition(item.positionMs, durationMs)); close()
                                }.semantics { contentDescription = tr("الانتقال إلى ", "Jump to ") + item.name }
                                    .padding(vertical = 8.dp),
                            ) {
                                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bookmarkClock(item.positionMs), style = MaterialTheme.typography.labelMedium)
                            }
                            IconButton(onClick = { removing = item }) {
                                Icon(Icons.Rounded.Delete, tr("حذف العلامة", "Remove bookmark"))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = durationMs > 0L && items.size < TIMESTAMP_BOOKMARK_MAX_PER_MEDIA, onClick = {
                    captured = timestampBookmarkPosition(readPositionMs(), durationMs)
                    name = ""
                }) { Text(tr("إضافة علامة", "Add bookmark")) }
            },
            dismissButton = { TextButton(onClick = ::close) { Text(tr("إغلاق", "Close")) } },
        )
    }
}
