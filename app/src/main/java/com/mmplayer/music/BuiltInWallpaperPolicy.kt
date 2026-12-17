package com.mmplayer.music

import kotlin.math.cos
import kotlin.math.sin

internal const val WALLPAPER_SOURCE = "built_in_wallpaper"
internal const val WALLPAPER_FILTER = "built_in_wallpaper_hue"
internal const val CUSTOM_WALLPAPER = "custom"

internal enum class BuiltInWallpaper(val key: String, private val defaultDim: Float) {
    BLUE("blue", .35f),
    WAVES("waves", .52f),
    ARCS("arcs", .52f);

    fun dim(saved: Float?): Float = saved ?: defaultDim
}

internal fun resolveBuiltInWallpaper(
    source: String?,
    mode: String,
    globalUri: String,
    tabUris: Collection<String>,
): BuiltInWallpaper? {
    if (source == CUSTOM_WALLPAPER) return null
    BuiltInWallpaper.entries.firstOrNull { it.key == source }?.let { return it }
    // Keep previous Android appearance preferences intact across an upgrade.
    if (globalUri.isNotBlank() || tabUris.any { it.isNotBlank() }) return null
    return if (mode.isEmpty()) BuiltInWallpaper.BLUE else null
}

internal val wallpaperHues = setOf(0, -45, 55, 110, 170, 230)

internal fun wallpaperHueMatrix(degrees: Int): FloatArray {
    val radians = Math.toRadians(degrees.toDouble())
    val c = cos(radians).toFloat()
    val s = sin(radians).toFloat()
    return floatArrayOf(
        .213f + .787f * c - .213f * s, .715f - .715f * c - .715f * s,
        .072f - .072f * c + .928f * s, 0f, 0f,
        .213f - .213f * c + .143f * s, .715f + .285f * c + .140f * s,
        .072f - .072f * c - .283f * s, 0f, 0f,
        .213f - .213f * c - .787f * s, .715f - .715f * c + .715f * s,
        .072f + .928f * c + .072f * s, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )
}
