package com.mmplayer.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TimestampBookmarksTest {
    @Test fun sourceAndMediaKindIdentifyDifferentBookmarkLists() {
        val first = "content://media/external/video/media/12"
        val second = "content://media/external/video/media/13"
        assertEquals("video:" + first, timestampBookmarkKey(true, first))
        assertNotEquals(timestampBookmarkKey(true, first), timestampBookmarkKey(false, first))
        assertNotEquals(timestampBookmarkKey(true, first), timestampBookmarkKey(true, second))
    }

    @Test fun seekStaysInsideMediaAndNeverUsesTheEndedPosition() {
        assertEquals(0L, timestampBookmarkPosition(-90L, 1000L))
        assertEquals(4300L, timestampBookmarkPosition(4300L, 5000L))
        assertEquals(4999L, timestampBookmarkPosition(5000L, 5000L))
        assertEquals(9600L, timestampBookmarkPosition(9600L, 0L))
    }

    @Test fun namesAreTrimmedAndCannotEndInAHalfSurrogate() {
        assertEquals("المقدمة", timestampBookmarkName("  المقدمة  "))
        assertEquals("x".repeat(79), timestampBookmarkName("x".repeat(79) + "🎬"))
        assertEquals("", timestampBookmarkName("   "))
        assertEquals(TIMESTAMP_BOOKMARK_MAX_NAME, timestampBookmarkName("x".repeat(120)).length)
    }
}
