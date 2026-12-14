package com.mmplayer.music

import org.junit.Assert.*
import org.junit.Test

class VideoControlsTest {
    @Test fun dragLevelsIncreaseUpwardsAndClamp() {
        assertEquals(.7f, videoDragLevel(.5f,-20f,100,0f,1f),.001f)
        assertEquals(0f, videoDragLevel(4f,90f,100,0f,12f),.001f)
        assertEquals(12f, videoDragLevel(4f,-90f,100,0f,12f),.001f)
        assertEquals(.5f, videoDragLevel(.5f,20f,0,0f,1f),.001f)
    }

    @Test fun volumeBarMatchesTheActualRouteLimits() {
        assertEquals(.5f, videoLevelFraction(6f,2f,10f),.001f)
        assertEquals(1f, videoLevelFraction(12f,2f,10f),.001f)
        assertEquals(0f, videoLevelFraction(0f,0f,0f),.001f)
    }

    @Test fun orientationDefaultsToAutoAndIsKeyedPerVideo() {
        val original="content://media/external/video/media/31"
        assertEquals(VideoOrientation.AUTO,VideoOrientation.read(null))
        assertEquals(VideoOrientation.AUTO,VideoOrientation.read("old-value"))
        assertEquals(VideoOrientation.PORTRAIT,VideoOrientation.read("portrait"))
        assertEquals(VideoOrientation.LANDSCAPE,VideoOrientation.read("landscape"))
        assertEquals(videoOrientationKey(original),videoOrientationKey(original))
        assertNotEquals(videoOrientationKey(original),videoOrientationKey("content://media/external/video/media/32"))
    }
}
