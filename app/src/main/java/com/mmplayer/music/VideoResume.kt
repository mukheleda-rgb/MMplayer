package com.mmplayer.music

// Null leaves the last checkpoint intact until the player exposes a real duration.
internal fun videoResumePosition(positionMs: Long, durationMs: Long): Long? = when {
    durationMs <= 0L || positionMs < 0L -> null
    positionMs < 1_000L || positionMs >= durationMs - 1_000L -> 0L
    else -> positionMs
}

internal const val VIDEO_RESUME_PREFS = "video_resume"
internal const val VIDEO_COMPLETED = -1L

// Keep the original hashed URI keys so existing checkpoints show up in the library.
internal fun videoResumeKey(uri: String): String = videoOrientationKey(uri)

internal fun videoWatchedFraction(checkpoint: Long, durationMs: Long): Float? = when {
    checkpoint == VIDEO_COMPLETED -> 1f
    checkpoint <= 0L || durationMs <= 0L -> null
    else -> (checkpoint.toDouble() / durationMs).coerceIn(0.0, 1.0).toFloat()
}
