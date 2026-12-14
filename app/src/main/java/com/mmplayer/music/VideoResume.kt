package com.mmplayer.music

// Null leaves the last checkpoint intact until the player exposes a real duration.
internal fun videoResumePosition(positionMs: Long, durationMs: Long): Long? = when {
    durationMs <= 0L || positionMs < 0L -> null
    positionMs < 1_000L || positionMs >= durationMs - 1_000L -> 0L
    else -> positionMs
}
