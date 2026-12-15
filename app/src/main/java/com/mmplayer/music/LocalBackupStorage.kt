package com.mmplayer.music

import android.content.ContentUris
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

private const val VIDEO_STATS = "mira_video_play_stats"
private data class InstalledMedia(val key: BackupMediaKey, val id: Long, val uri: String)
internal data class BackupTransferResult(val entries: Int, val unmatched: Int)

private fun installedMedia(context: Context, video: Boolean): List<InstalledMedia> {
    val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val folderField = if (Build.VERSION.SDK_INT >= 29) "relative_path" else "_data"
    return try {
        context.contentResolver.query(collection, arrayOf("_id", "_display_name", "_size", "duration", folderField), null, null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1)?.takeIf { it.isNotBlank() && it.length <= 255 && it.none { x -> x.isISOControl() } } ?: continue
                    val bytes = c.getLong(2).takeIf { it > 0 } ?: continue
                    val path = c.getString(4).orEmpty().trimEnd('/')
                    val leaf = if (Build.VERSION.SDK_INT >= 29) path.substringAfterLast('/') else path.substringBeforeLast('/', "").substringAfterLast('/')
                    val key = BackupMediaKey(video, name, bytes, c.getLong(3).coerceIn(0L, BACKUP_MAX_POSITION), leaf.take(255).filterNot { it.isISOControl() })
                    add(InstalledMedia(key, id, ContentUris.withAppendedId(collection, id).toString()))
                }
            }
        }.orEmpty()
    } catch (_: SecurityException) { emptyList() }
}
private fun prefsList(value: String?): List<Long> = runCatching {
    val a = JSONArray(value ?: "[]"); (0 until a.length()).map { a.getLong(it) }
}.getOrDefault(emptyList())
private fun <T> prefsLists(raw: String?, item: (JSONArray, Int) -> T): Map<String, List<T>> = runCatching {
    val j = JSONObject(raw ?: "{}")
    j.keys().asSequence().associateWith { key -> val a = j.getJSONArray(key); (0 until a.length()).map { item(a, it) } }
}.getOrDefault(emptyMap())
private fun <T> writeLists(values: Map<String, List<T>>) = JSONObject().apply { values.forEach { (k, v) -> put(k, JSONArray(v)) } }.toString()
private fun audioCounts(prefs: SharedPreferences): Map<Long, Int> = runCatching {
    val j = JSONObject(prefs.getString("play_counts", "{}") ?: "{}")
    j.keys().asSequence().mapNotNull { key -> key.toLongOrNull()?.let { it to j.optInt(key, 0).coerceAtLeast(0) } }.toMap()
}.getOrDefault(emptyMap())
private fun stat(raw: String?) = (raw?.substringBefore(':')?.toIntOrNull()?.coerceAtLeast(0) ?: 0) to
    (raw?.substringAfter(':', "")?.toLongOrNull()?.coerceIn(0L, 253_402_300_799_000L) ?: 0L)
private fun validName(name: String) = name.isNotBlank() && name.length <= 200 && name.none { it.isISOControl() }

internal object LocalBackupStorage {
    fun export(context: Context, destination: Uri): BackupTransferResult {
        val prefs = context.getSharedPreferences("mmplayer", Context.MODE_PRIVATE)
        val resumes = context.getSharedPreferences(VIDEO_RESUME_PREFS, Context.MODE_PRIVATE)
        val stats = context.getSharedPreferences(VIDEO_STATS, Context.MODE_PRIVATE)
        val audio = installedMedia(context, false).associateBy { it.id }
        val video = installedMedia(context, true).associateBy { it.uri }
        val audioLists = prefsLists(prefs.getString("lists", null), JSONArray::getLong)
        val videoLists = prefsLists(prefs.getString("video_playlists", null), JSONArray::getString)
        val audioFav = prefsList(prefs.getString("favorite_ids", null)).toSet()
        val videoFav = prefs.getStringSet("video_favorites", emptySet()).orEmpty()
        val recent = prefsList(prefs.getString("recently_played_ids", null)).take(50).withIndex().associate { it.value to it.index }
        val audioHistory = audioCounts(prefs)
        val last = prefs.getLong("last_track_id", -1L)
        val lastQuran = prefs.getLong("last_quran_track_id", -1L)
        val audioIds = (audioLists.values.flatten() + audioFav + recent.keys + audioHistory.keys + last + lastQuran).filter { it > 0 }.toSet()
        val resumeByUri = video.values.mapNotNull { item ->
            val checkpoint = resumes.getLong(videoResumeKey(item.uri), 0L).coerceIn(-1L, BACKUP_MAX_POSITION)
            if (checkpoint != 0L) item.uri to checkpoint else null
        }.toMap()
        val videoIds = (videoLists.values.flatten() + videoFav + stats.all.keys + resumeByUri.keys).toSet()
        val rows = mutableListOf<BackupMediaState>()
        val indexAudio = mutableMapOf<Long, Int>()
        val indexVideo = mutableMapOf<String, Int>()
        audioIds.forEach { id -> audio[id]?.let { item ->
            indexAudio[id] = rows.size
            rows += BackupMediaState(item.key, id in audioFav, audioHistory[id] ?: 0,
                position = if (id == last) prefs.getLong("last_position_ms", 0L).coerceIn(0L, BACKUP_MAX_POSITION) else 0L,
                recent = recent[id] ?: -1, last = id == last, lastQuran = id == lastQuran)
        } }
        videoIds.forEach { uri -> video[uri]?.let { item ->
            indexVideo[uri] = rows.size
            val (count, time) = stat(stats.getString(uri, null))
            rows += BackupMediaState(item.key, uri in videoFav, count, time, resumeByUri[uri] ?: 0L)
        } }
        val payload = LocalMediaBackup(rows, audioLists.filterKeys(::validName).mapValues { (_, ids) -> ids.mapNotNull(indexAudio::get) },
            videoLists.filterKeys(::validName).mapValues { (_, ids) -> ids.mapNotNull(indexVideo::get) }, backupAppearance(prefs.all))
        val text = encodeLocalBackup(payload)
        decodeLocalBackup(text)
        requireNotNull(context.contentResolver.openOutputStream(destination, "wt")).bufferedWriter(StandardCharsets.UTF_8).use { it.write(text) }
        return BackupTransferResult(rows.size, audioIds.size + videoIds.size - rows.size)
    }

    fun restore(context: Context, source: Uri, restoreAppearance: Boolean): BackupTransferResult {
        val text = requireNotNull(context.contentResolver.openInputStream(source)).use {
            InputStreamReader(it, StandardCharsets.UTF_8.newDecoder()).buffered().use { reader -> readBackupText(reader) }
        }
        val data = decodeLocalBackup(text)
        val catalog = (installedMedia(context, false) + installedMedia(context, true))
            .groupBy { it.key.signature }.mapValues { (_, rows) -> rows.map { it.key to it } }
        val matched = data.media.map { row -> matchBackupMedia(row.key, catalog[row.key.signature].orEmpty()) }
        val prefs = context.getSharedPreferences("mmplayer", Context.MODE_PRIVATE)
        val resumes = context.getSharedPreferences(VIDEO_RESUME_PREFS, Context.MODE_PRIVATE)
        val stats = context.getSharedPreferences(VIDEO_STATS, Context.MODE_PRIVATE)
        val resumeEdit = resumes.edit()
        val statsEdit = stats.edit()
        val prefsEdit = prefs.edit()
        val insertedVideoProgress = mutableSetOf<String>()
        val mergedVideoStats = mutableMapOf<String, Pair<Int, Long>>()
        val currentCounts = audioCounts(prefs).toMutableMap()
        val audioFav = prefsList(prefs.getString("favorite_ids", null)).toMutableSet()
        val videoFav = prefs.getStringSet("video_favorites", emptySet()).orEmpty().toMutableSet()
        val incomingRecent = mutableListOf<Pair<Int, Long>>()
        var haveLastAudio = prefs.getLong("last_track_id", -1L) > 0
        var haveLastQuran = prefs.getLong("last_quran_track_id", -1L) > 0
        data.media.forEachIndexed { index, row -> matched[index]?.let { item ->
            if (!item.key.video) {
                if (row.favorite) audioFav.add(item.id)
                if (row.count > 0) currentCounts[item.id] = maxOf(currentCounts[item.id] ?: 0, row.count)
                if (row.recent >= 0) incomingRecent.add(row.recent to item.id)
                if (row.last && !haveLastAudio) {
                    prefsEdit.putLong("last_track_id", item.id).putLong("last_position_ms", row.position.coerceIn(0L, item.key.duration))
                    haveLastAudio = true
                }
                if (row.lastQuran && !haveLastQuran) { prefsEdit.putLong("last_quran_track_id", item.id); haveLastQuran = true }
            } else {
                val uri = item.uri
                if (row.favorite) videoFav.add(uri)
                if (row.count > 0) {
                    val (oldCount, oldTime) = mergedVideoStats[uri] ?: stat(stats.getString(uri, null))
                    val merged = maxOf(row.count, oldCount) to maxOf(row.playedAt, oldTime)
                    mergedVideoStats[uri] = merged
                    statsEdit.putString(uri, merged.first.toString() + ":" + merged.second)
                }
                val key = videoResumeKey(uri)
                if ((row.position == VIDEO_COMPLETED || row.position in 1L until item.key.duration) && !resumes.contains(key) && insertedVideoProgress.add(key)) {
                    resumeEdit.putLong(key, row.position)
                }
            }
        } }
        val mergedAudio = mergeBackupLists(prefsLists(prefs.getString("lists", null), JSONArray::getLong),
            data.audioLists.mapValues { (_, indices) -> indices.mapNotNull { matched[it]?.id } })
        val mergedVideo = mergeBackupLists(prefsLists(prefs.getString("video_playlists", null), JSONArray::getString),
            data.videoLists.mapValues { (_, indices) -> indices.mapNotNull { matched[it]?.uri } })
        val history = JSONObject().apply { currentCounts.forEach { (key, value) -> put(key.toString(), value) } }
        val recent = (prefsList(prefs.getString("recently_played_ids", null)) + incomingRecent.sortedBy { it.first }.map { it.second }).distinct().take(50)
        prefsEdit.putString("lists", writeLists(mergedAudio)).putString("video_playlists", writeLists(mergedVideo))
            .putString("favorite_ids", JSONArray(audioFav).toString()).putStringSet("video_favorites", videoFav)
            .putString("play_counts", history.toString()).putString("recently_played_ids", JSONArray(recent).toString())
        if (restoreAppearance) {
            data.appearance.forEach { (key, value) -> when (value) {
                is Int -> prefsEdit.putInt(key, value)
                is Long -> prefsEdit.putLong(key, value)
                is Float -> prefsEdit.putFloat(key, value)
                is Boolean -> prefsEdit.putBoolean(key, value)
                is String -> prefsEdit.putString(key, value)
            } }
            if ("player_theme" in data.appearance) prefsEdit.putBoolean("player_theme_default_3d_v1", true)
            if ("library_layout" in data.appearance) prefsEdit.putBoolean("default_cards_layout_v1", true)
        }
        check(prefsEdit.commit())
        check(statsEdit.commit())
        check(resumeEdit.commit())
        return BackupTransferResult(matched.count { it != null }, matched.count { it == null })
    }
}
