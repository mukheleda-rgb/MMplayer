package com.mmplayer.music

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInWallpaperTest {
    @Test fun blueDefaultsOnlyWhenExistingAppearancesAreUnconfigured() {
        assertEquals(BuiltInWallpaper.BLUE, resolveBuiltInWallpaper(null, "", "", listOf("")))
        assertNull(resolveBuiltInWallpaper(null, "", "content://global", emptyList()))
        assertNull(resolveBuiltInWallpaper(null, "", "", listOf("", "content://tab")))
        assertNull(resolveBuiltInWallpaper(null, "panoramic", "", emptyList()))
        assertNull(resolveBuiltInWallpaper(null, "same", "", emptyList()))
        assertNull(resolveBuiltInWallpaper(CUSTOM_WALLPAPER, "", "", emptyList()))
    }

    @Test fun selectingABuiltInWallpaperDoesNotRequireClearingExistingPictures() {
        val oldImages = listOf("content://home")
        assertEquals(
            BuiltInWallpaper.ARCS,
            resolveBuiltInWallpaper("arcs", "panoramic", "content://custom", oldImages),
        )
        assertNull(resolveBuiltInWallpaper(CUSTOM_WALLPAPER, "panoramic", "content://custom", oldImages))
    }

    @Test fun huePresetsKeepNeutralsAndRotateBlue() {
        fun filtered(color: FloatArray, hue: Int): FloatArray {
            val m = wallpaperHueMatrix(hue)
            return FloatArray(3) { row -> (0..2).sumOf { (m[row * 5 + it] * color[it]).toDouble() }.toFloat() }
        }
        val blue = floatArrayOf(2f, 48f, 125f)
        assertArrayEquals(blue, filtered(blue, 0), .001f)
        wallpaperHues.forEach { hue ->
            val neutral = floatArrayOf(97f, 97f, 97f)
            assertArrayEquals(neutral, filtered(neutral, hue), .001f)
        }
        val warm = filtered(blue, 170)
        assertTrue(warm[0] > warm[1] && warm[0] > warm[2])
        val green = filtered(blue, 230)
        assertTrue(green[1] > green[0] && green[1] > green[2])
    }

    @Test fun brighterPatternsDefaultToMoreDimWithoutOverridingAUserSlider() {
        val blue = BuiltInWallpaper.BLUE.dim(null)
        assertTrue(BuiltInWallpaper.WAVES.dim(null) > blue)
        assertTrue(BuiltInWallpaper.ARCS.dim(null) > blue)
        BuiltInWallpaper.entries.forEach { assertEquals(.2f, it.dim(.2f), .001f) }
    }

    @Test fun backupOnlyAcceptsKnownWallpaperKeysAndPresets() {
        assertEquals(
            mapOf(WALLPAPER_SOURCE to "waves", WALLPAPER_FILTER to -45),
            backupAppearance(mapOf(WALLPAPER_SOURCE to "waves", WALLPAPER_FILTER to -45)),
        )
        assertTrue(backupAppearance(mapOf(WALLPAPER_SOURCE to "other", WALLPAPER_FILTER to 100)).isEmpty())
    }
}
