package com.mmplayer.music

import java.util.Locale

internal data class SeriesEpisode<T>(val item: T, val season: Int, val episode: Int)
internal data class LocalVideoSeries<T>(val id: String, val title: String, val episodes: List<SeriesEpisode<T>>)

private val videoExtension = Regex("""\.(mp4|mkv|avi|mov|webm|m4v|ts|wmv|3gp|mpg|mpeg|flv)$""", RegexOption.IGNORE_CASE)
private val seasonEpisode = Regex("""^(.+?)[ ._\-]+(?:s(\d{1,3})[ ._\-]*e(?:p)?[ ._\-]*(\d{1,4})|(\d{1,3})x(\d{1,4}))(?=$|[ ._\-\[(])""", RegexOption.IGNORE_CASE)
private val arEpisode = Regex("""^(.+?)[ ._\-]+(?:الموسم\s+(\d{1,3})[ ._\-]+)?الحلقة\s+(\d{1,4})(?=$|[ ._\-\[(])""")
private val explicitEpisode = Regex("""^(.+?)[ ._\-]+(?:episode|ep)[ ._\-]*(\d{1,4})(?=$|[ ._\-\[(])""", RegexOption.IGNORE_CASE)

private fun normalizeSeriesDigits(s: String) = s.map { ch ->
    when (ch) {
        in '٠'..'٩' -> '0' + (ch - '٠')
        in '۰'..'۹' -> '0' + (ch - '۰')
        else -> ch
    }
}.joinToString("")

/** Only explicit episode markers are accepted; unrelated numbered clips remain ordinary videos. */
internal fun <T> groupLocalVideoSeries(items: List<T>, title: (T) -> String): List<LocalVideoSeries<T>> {
    val groups = linkedMapOf<String, Pair<String, MutableList<SeriesEpisode<T>>>>()
    for (item in items) {
        val raw = normalizeSeriesDigits(title(item).trim()).replace(videoExtension, "")
        val match = seasonEpisode.find(raw)
        val arabic = if (match == null) arEpisode.find(raw) else null
        val plain = if (match == null && arabic == null) explicitEpisode.find(raw) else null
        val display = (match ?: arabic ?: plain)?.groupValues?.get(1)?.replace(Regex("""[._]+"""), " ")
            ?.trim(' ', '-', '_')?.replace(Regex("""\s+"""), " ")?.takeIf { it.isNotBlank() } ?: continue
        val season = match?.let { (it.groupValues[2].ifEmpty { it.groupValues[4] }).toIntOrNull() }
            ?: arabic?.groupValues?.get(2)?.toIntOrNull() ?: 1
        val episode = when {
            match != null -> match.groupValues[3].ifEmpty { match.groupValues[5] }.toIntOrNull()
            arabic != null -> arabic.groupValues[3].toIntOrNull()
            else -> plain?.groupValues?.get(2)?.toIntOrNull()
        } ?: continue
        val key = display.lowercase(Locale.ROOT)
        groups.getOrPut(key) { display to mutableListOf() }.second.add(SeriesEpisode(item, season, episode))
    }
    return groups.mapNotNull { (key, group) ->
        val unique = group.second.distinctBy { it.season to it.episode }.sortedWith(
            compareBy<SeriesEpisode<T>> { it.season }.thenBy { it.episode }
        )
        if (unique.size < 2) null else LocalVideoSeries(key, group.first, unique)
    }.sortedBy { it.id }
}

internal fun <T> nextLocalSeriesEpisode(
    episodes: List<SeriesEpisode<T>>,
    checkpoint: (T) -> Long,
    lastPlayed: (T) -> Long,
): Int? {
    val latest = episodes.indices.filter { lastPlayed(episodes[it].item) > 0L }
        .maxByOrNull { lastPlayed(episodes[it].item) }
    if (latest != null && checkpoint(episodes[latest].item) > 0L) return latest
    val from = if (latest != null && checkpoint(episodes[latest].item) == VIDEO_COMPLETED) latest + 1 else 0
    return episodes.indices.firstOrNull { it >= from && checkpoint(episodes[it].item) != VIDEO_COMPLETED }
        ?: episodes.indices.firstOrNull { checkpoint(episodes[it].item) != VIDEO_COMPLETED }
}
