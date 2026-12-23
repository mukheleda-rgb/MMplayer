package com.mmplayer.music

import java.util.Locale

/** A local heuristic, not a religious-content detector. Manual choices always win. */
internal object QuranClassification {
    private val diacritics = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val explicit = Regex("qur[’' -]?an|koran|قران|سوره|سورة|تلاوه|تلاوة")
    private val reciters = Regex("عبد\\s*الباسط|مشاري|السديس|العفاسي|الحصري|المنشاوي|عبد الرحمن السديس")
    private val latinReciters = Regex("\\b(?:al[ -]?(?:afasy|sudais|husary|minshawi)|abd[ -]?ul[ -]?basit)\\b")
    private val folderMarkers = Regex("qur[’' -]?an|koran|قران|تلاوه|تلاوة|تلاوات|المصحف")

    private fun normalize(value: String): String = value.lowercase(Locale.ROOT)
        .replace(diacritics, "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ٱ', 'ا')
        .replace('_', ' ').replace('-', ' ')

    fun isQuran(title: String, artist: String, path: String = "", override: Boolean? = null): Boolean {
        if (override != null) return override
        val metadata = normalize("$title $artist")
        if (explicit.containsMatchIn(metadata) || reciters.containsMatchIn(metadata) ||
            latinReciters.containsMatchIn(metadata)) return true
        // Only explicit folder markers; duration alone cannot distinguish sermons or music.
        return folderMarkers.containsMatchIn(normalize(path.substringBeforeLast('/', "")))
    }
}
