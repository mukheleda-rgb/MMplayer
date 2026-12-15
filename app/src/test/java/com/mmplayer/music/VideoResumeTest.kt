package com.mmplayer.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoResumeTest {
    @Test fun unloadedMediaDoesNotOverwriteCheckpoint() {
        assertNull(videoResumePosition(0L, -9223372036854775807L))
        assertNull(videoResumePosition(-1L, 45_000L))
    }

    @Test fun keepsCheckpointPartwayThroughVideo() {
        assertEquals(1_000L, videoResumePosition(1_000L, 45_000L))
        assertEquals(19_234L, videoResumePosition(19_234L, 45_000L))
        assertEquals(43_999L, videoResumePosition(43_999L, 45_000L))
    }

    @Test fun beginningAndCompletionDoNotPromptOnReopen() {
        assertEquals(0L, videoResumePosition(999L, 45_000L))
        assertEquals(0L, videoResumePosition(44_000L, 45_000L))
        assertEquals(0L, videoResumePosition(45_000L, 45_000L))
    }

    @Test fun libraryProgressUsesResumeCheckpointAndClampsToDuration() {
        assertEquals(.25f, videoWatchedFraction(10_000L, 40_000L) ?: -1f, .001f)
        assertEquals(1f, videoWatchedFraction(43_000L, 40_000L) ?: -1f, .001f)
        assertNull(videoWatchedFraction(10_000L, 0L))
        assertNull(videoWatchedFraction(0L, 40_000L))
    }

    @Test fun completedVideoShowsFullProgressWithoutAResumePoint() {
        assertEquals(1f, videoWatchedFraction(VIDEO_COMPLETED, 40_000L) ?: -1f, .001f)
        assertEquals(true, VIDEO_COMPLETED <= 0L)
    }

    @Test fun libraryAndPlayerRetainExistingUriKey() {
        val uri = "content://media/external/video/media/42"
        assertEquals(videoOrientationKey(uri), videoResumeKey(uri))
    }
}
