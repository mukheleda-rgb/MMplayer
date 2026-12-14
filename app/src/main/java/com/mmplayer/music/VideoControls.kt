package com.mmplayer.music

import java.util.UUID

internal enum class VideoOrientation(val preference: String) {
    AUTO("auto"), PORTRAIT("portrait"), LANDSCAPE("landscape");

    companion object {
        fun read(value: String?): VideoOrientation = entries.firstOrNull { it.preference == value } ?: AUTO
    }
}

internal fun videoOrientationKey(uri: String): String =
    UUID.nameUUIDFromBytes(uri.toByteArray(Charsets.UTF_8)).toString()

internal fun videoLevelFraction(value: Float, minimum: Float, maximum: Float): Float =
    if (!value.isFinite() || !minimum.isFinite() || !maximum.isFinite() || maximum <= minimum) 0f
    else ((value - minimum) / (maximum - minimum)).coerceIn(0f, 1f)

internal fun videoDragLevel(previous: Float, dragY: Float, height: Int, minimum: Float, maximum: Float): Float {
    if (height <= 0 || !previous.isFinite() || !dragY.isFinite() || !minimum.isFinite() ||
        !maximum.isFinite() || maximum <= minimum) return previous
    return (previous - (dragY / height) * (maximum - minimum)).coerceIn(minimum, maximum)
}
