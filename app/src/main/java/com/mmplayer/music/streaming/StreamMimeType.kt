package com.mmplayer.music.streaming

/** Only normalize equivalent MIME aliases; never pretend an unsupported codec is MP4/MP3. */
internal fun streamMimeType(detected: String?, fromExtension: String?, video: Boolean): String {
    val type = sequenceOf(detected, fromExtension)
        .mapNotNull { it?.substringBefore(';')?.trim()?.lowercase() }
        .firstOrNull { (it.startsWith("audio/") || it.startsWith("video/")) && !it.endsWith("/*") }
        ?: return if (video) "video/mp4" else "audio/mpeg"
    return when (type) {
        "audio/x-m4a", "audio/m4a" -> "audio/mp4"
        "audio/mp3", "audio/x-mp3" -> "audio/mpeg"
        "audio/x-wav", "audio/wave", "audio/vnd.wave" -> "audio/wav"
        "audio/x-flac" -> "audio/flac"
        else -> type
    }
}
