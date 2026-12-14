package com.mmplayer.music

import kotlin.math.roundToInt

// Limit the decoded pixels, not the rendered panorama geometry.
internal fun backgroundDecodeSize(viewportWidth:Int, viewportHeight:Int, pages:Int):Pair<Int,Int> {
    val width = viewportWidth.coerceAtLeast(1).toDouble() * pages.coerceAtLeast(1)
    val height = viewportHeight.coerceAtLeast(1).toDouble()
    val factor = minOf(1.0, 2560.0 / width, 1600.0 / height)
    return (width * factor).roundToInt().coerceAtLeast(1) to (height * factor).roundToInt().coerceAtLeast(1)
}
