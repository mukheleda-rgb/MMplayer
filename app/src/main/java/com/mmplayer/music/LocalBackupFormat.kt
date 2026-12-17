package com.mmplayer.music

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.Reader
import java.util.Locale
import kotlin.math.abs

internal const val LOCAL_BACKUP_LIMIT = 4_000_000
internal const val BACKUP_MAX_POSITION = 604_800_000L
private const val FORMAT = "mmplayer-local-1"
private const val MAX_ROWS = 15_000

internal data class BackupMediaKey(val video: Boolean, val name: String, val bytes: Long, val duration: Long, val folder: String) {
    val signature get() = Triple(video, name.lowercase(Locale.ROOT), bytes)
}
internal data class BackupMediaState(val key: BackupMediaKey, val favorite: Boolean = false, val count: Int = 0,
    val playedAt: Long = 0, val position: Long = 0, val recent: Int = -1, val last: Boolean = false, val lastQuran: Boolean = false)
internal data class LocalMediaBackup(val media: List<BackupMediaState>, val audioLists: Map<String, List<Int>>,
    val videoLists: Map<String, List<Int>>, val appearance: Map<String, Any>)

internal fun <T> matchBackupMedia(key: BackupMediaKey, candidates: List<Pair<BackupMediaKey, T>>): T? {
    val matching = candidates.filter { (other, _) -> key.signature == other.signature &&
        (key.duration == 0L || other.duration == 0L || abs(key.duration - other.duration) <= 2_000) }
    if (matching.size == 1) return matching.single().second
    if (key.folder.isBlank()) return null
    return matching.singleOrNull { it.first.folder.equals(key.folder, ignoreCase = true) }?.second
}
internal fun <K, T> mergeBackupLists(local: Map<K, List<T>>, incoming: Map<K, List<T>>): Map<K, List<T>> =
    local.toMutableMap().apply {
        incoming.forEach { (name, items) ->
            val existing = get(name).orEmpty()
            val seen = existing.toMutableSet()
            put(name, existing + items.filter(seen::add))
        }
    }

private val appearanceChoices = mapOf(
    "lang" to setOf("ar", "en"), "theme_mode" to setOf("light", "dark", "system"),
    "library_layout" to setOf("list", "grid"), "artwork_shape" to setOf("square", "circle"),
    "mira_brand_effect" to setOf("aurora", "waves", "particles", "off"),
    "app_font_choice" to setOf("default", "serif", "mono", "cursive", "condensed"),
    "grid_card_color_mode" to setOf("background", "theme", "custom"),
    "background_mode" to setOf("per_tab", "same", "panoramic"),
    WALLPAPER_SOURCE to BuiltInWallpaper.entries.map { it.key }.toSet() + CUSTOM_WALLPAPER,
    "video_sort" to setOf("newest", "name", "duration", "size"),
    "player_theme" to setOf("3d", "glass", "neon", "cinematic", "wave", "minimal", "cassette", "vinyl", "luxury", "ambient"),
    "player_effect" to setOf("off", "none", "glow", "slide", "rise", "drop", "softzoom", "blur", "bounce", "ripple", "shutter", "fade", "accordion", "3d", "stack"),
)
internal fun backupAppearance(values: Map<String, *>): Map<String, Any> = buildMap {
    appearanceChoices.forEach { (k, allowed) -> (values[k] as? String)?.takeIf { it in allowed }?.let { put(k, it) } }
    (values[WALLPAPER_FILTER] as? Number)?.toDouble()
        ?.takeIf { it % 1 == 0.0 && it.toInt() in wallpaperHues }?.let { put(WALLPAPER_FILTER, it.toInt()) }
    (values["theme"] as? Number)?.toDouble()?.takeIf { it % 1 == 0.0 && it in 0.0..9.0 }?.let { put("theme", it.toInt()) }
    (values["grid_card_custom_color"] as? Number)?.toLong()?.takeIf { it in 0L..0xffffffffL }?.let { put("grid_card_custom_color", it) }
    listOf("video_cards", "card_transparency_enabled").forEach { k -> (values[k] as? Boolean)?.let { put(k, it) } }
    val tabs = setOf("home", "music", "quran", "lists", "video", "settings")
    (values["tab_order_v1"] as? String)?.let { raw ->
        val parts = raw.split(',')
        if (parts.size == tabs.size && parts.toSet() == tabs) put("tab_order_v1", raw)
    }
    fun decimal(k: String, low: Float, high: Float) {
        (values[k] as? Number)?.toFloat()?.takeIf { it.isFinite() && it in low..high }?.let { put(k, it) }
    }
    decimal("grid_card_alpha", .10f, 1f)
    decimal("panorama_vertical_position", 0f, 1f)
    decimal("global_background_dim", 0f, .96f)
    decimal("global_background_blur", 0f, 24f)
    tabs.forEach { decimal("dim_" + it, .55f, .96f); decimal("blur_" + it, 0f, 24f) }
}

internal fun encodeLocalBackup(data: LocalMediaBackup): String {
    require(data.media.size <= MAX_ROWS)
    fun lists(values: Map<String, List<Int>>) = JSONObject().apply { values.forEach { (k, v) -> put(k, JSONArray(v)) } }
    val rows = JSONArray()
    data.media.forEach { row ->
        val k = row.key
        rows.put(JSONObject().put("video", k.video).put("name", k.name).put("bytes", k.bytes).put("duration", k.duration)
            .put("folder", k.folder).put("favorite", row.favorite).put("count", row.count).put("playedAt", row.playedAt)
            .put("position", row.position).put("recent", row.recent).put("last", row.last).put("lastQuran", row.lastQuran))
    }
    return JSONObject().put("format", FORMAT).put("media", rows).put("audioLists", lists(data.audioLists))
        .put("videoLists", lists(data.videoLists)).put("appearance", JSONObject(backupAppearance(data.appearance))).toString()
        .also { require(it.length <= LOCAL_BACKUP_LIMIT) }
}
internal fun readBackupText(reader: Reader, limit: Int = LOCAL_BACKUP_LIMIT): String {
    require(limit > 0)
    val data = StringBuilder()
    val buffer = CharArray(8192)
    while (true) {
        val count = reader.read(buffer)
        if (count < 0) break
        require(count <= limit - data.length)
        data.append(buffer, 0, count)
    }
    return data.toString()
}
internal fun decodeLocalBackup(text: String): LocalMediaBackup {
    require(text.length <= LOCAL_BACKUP_LIMIT)
    var depth = 0
    var inString = false
    var escaped = false
    for (c in text) {
        if (inString) {
            if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') inString = false
        } else when (c) {
            '"' -> inString = true
            '[', '{' -> require(++depth <= 10)
            ']', '}' -> require(--depth >= 0)
            '\'', '/', '#' -> error("Unexpected JSON syntax")
        }
    }
    require(!inString && depth == 0)
    val parser = JSONTokener(text)
    val root = parser.nextValue() as? JSONObject ?: error("Expected backup object")
    require(parser.nextClean() == '\u0000' && root.get("format") == FORMAT)
    fun JSONObject.whole(key: String, min: Long, max: Long): Long {
        val value = get(key)
        require(value is Int || value is Long)
        return (value as Number).toLong().also { require(it in min..max) }
    }
    fun JSONObject.bool(key: String): Boolean = get(key) as? Boolean ?: error("Invalid Boolean")
    fun JSONObject.label(key: String, optional: Boolean = false): String {
        val value = get(key) as? String ?: error("Invalid label")
        require(value.length <= 255 && (optional || value.isNotBlank()) && value.none { it.isISOControl() })
        return value
    }
    val entries = root.getJSONArray("media")
    require(entries.length() <= MAX_ROWS)
    val rows = (0 until entries.length()).map { i ->
        val o = entries.getJSONObject(i)
        BackupMediaState(BackupMediaKey(o.bool("video"), o.label("name"), o.whole("bytes", 1, Long.MAX_VALUE),
            o.whole("duration", 0, BACKUP_MAX_POSITION), o.label("folder", true)),
            o.bool("favorite"), o.whole("count", 0, Int.MAX_VALUE.toLong()).toInt(), o.whole("playedAt", 0, 253_402_300_799_000),
            o.whole("position", -1, BACKUP_MAX_POSITION), o.whole("recent", -1, MAX_ROWS.toLong()).toInt(), o.bool("last"), o.bool("lastQuran"))
    }
    fun lists(key: String, video: Boolean): Map<String, List<Int>> = buildMap {
        val obj = root.getJSONObject(key)
        require(obj.length() <= 1_000)
        var total = 0
        obj.keys().forEach { name ->
            require(name.isNotBlank() && name.length <= 200 && name.none { it.isISOControl() })
            val items = obj.getJSONArray(name)
            require(items.length() <= MAX_ROWS && total + items.length() <= 60_000)
            total += items.length()
            put(name, (0 until items.length()).map { i ->
                val index = items.get(i) as? Int ?: error("Invalid list reference")
                require(index in rows.indices && rows[index].key.video == video)
                index
            }.distinct())
        }
    }
    val appearance = root.getJSONObject("appearance")
    return LocalMediaBackup(rows, lists("audioLists", false), lists("videoLists", true),
        backupAppearance(appearance.keys().asSequence().associateWith { appearance.get(it) }))
}
