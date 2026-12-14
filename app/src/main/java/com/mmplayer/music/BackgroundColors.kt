package com.mmplayer.music

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private data class CachedSample(val color: Color?)
private val backgroundColors = LruCache<String, CachedSample>(24)
private val samplingMutex = Mutex()

internal suspend fun sampledBackgroundColor(context: Context, uri: String): Color? {
    backgroundColors.get(uri)?.let { return it.color }
    return withContext(Dispatchers.IO) {
        samplingMutex.withLock {
            val cached = backgroundColors.get(uri)
            if (cached != null) cached.color else {
                val sample = sampleBackgroundColor(context.applicationContext, uri)
                backgroundColors.put(uri, CachedSample(sample))
                sample
            }
        }
    }
}

private fun sampleBackgroundColor(context: Context, uriString: String): Color? {
    return try {
        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
        val bitmap = context.contentResolver.openInputStream(Uri.parse(uriString))?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        try {
            var red = 0.0; var green = 0.0; var blue = 0.0; var weightTotal = 0.0
            val stepX = (bitmap.width / 24).coerceAtLeast(1)
            val stepY = (bitmap.height / 24).coerceAtLeast(1)
            for (y in 0 until bitmap.height step stepY) for (x in 0 until bitmap.width step stepX) {
                val pixel = bitmap.getPixel(x, y)
                val r = android.graphics.Color.red(pixel).toDouble()
                val g = android.graphics.Color.green(pixel).toDouble()
                val b = android.graphics.Color.blue(pixel).toDouble()
                val maxChannel = maxOf(r, g, b); val minChannel = minOf(r, g, b)
                val saturation = if (maxChannel <= 0.0) 0.0 else (maxChannel - minChannel) / maxChannel
                val weight = 0.35 + saturation
                red += r * weight; green += g * weight; blue += b * weight; weightTotal += weight
            }
            if (weightTotal <= 0.0) null else Color(android.graphics.Color.rgb(
                (red / weightTotal).roundToInt().coerceIn(0, 255),
                (green / weightTotal).roundToInt().coerceIn(0, 255),
                (blue / weightTotal).roundToInt().coerceIn(0, 255)
            ))
        } finally { bitmap.recycle() }
    } catch (_: Exception) { null }
}

