package com.mmplayer.music.streaming

import org.junit.Assert.*
import org.junit.Test

class ByteWindowTest {
    @Test fun fullAndPartialRequests() {
        assertEquals(ByteWindow(0, 999), byteWindow(null, 1000))
        assertEquals(ByteWindow(100, 199), byteWindow("bytes=100-199", 1000))
        assertEquals(ByteWindow(900, 999), byteWindow("bytes=-100", 1000))
        assertEquals(ByteWindow(900, 999), byteWindow("bytes=900-", 1000))
        assertEquals(ByteWindow(900, 999), byteWindow("bytes=900-9000", 1000))
        assertEquals(100L, byteWindow("bytes=900-", 1000)?.count)
    }
    @Test fun rejectsInvalidAndMultiRanges() {
        listOf("bytes=1000-", "bytes=20-10", "bytes=-0", "bytes=0-1,5-6", "bytes=-", "bytes=99999999999999999999999-").forEach {
            assertNull(byteWindow(it, 1000))
        }
        assertNull(byteWindow(null, 0))
    }
}
