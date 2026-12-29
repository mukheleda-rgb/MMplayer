package com.mmplayer.music.streaming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamingNetworkTest {
    @Test fun receiverUsesMatchingInterfaceRatherThanActiveUnrelatedNetwork() {
        val candidates = listOf(LanCandidate("10.1.0.8", 24), LanCandidate("192.168.1.6", 24))
        assertEquals("192.168.1.6", selectLanAddress(candidates, "192.168.1.42"))
        assertEquals("10.1.0.8", selectLanAddress(candidates, null))
    }

    @Test fun longestReceiverPrefixWinsAndRoutedSubnetsFallBackToActiveNetwork() {
        val candidates = listOf(LanCandidate("192.168.0.9", 16), LanCandidate("192.168.2.8", 24))
        assertEquals("192.168.2.8", selectLanAddress(candidates, "192.168.2.99"))
        assertEquals("192.168.0.9", selectLanAddress(candidates, "10.0.10.5"))
    }

    @Test fun noPublicOrMalformedAddressIsAdvertised() {
        val candidates = listOf(LanCandidate("8.8.8.8", 24), LanCandidate("999.1.1.1", 24))
        assertNull(selectLanAddress(candidates, "192.168.1.42"))
    }

    @Test fun mimeAliasesSentToReceiverAreEquivalent() {
        assertEquals("audio/mp4", streamMimeType("audio/x-m4a", null, false))
        assertEquals("audio/mpeg", streamMimeType("audio/x-mp3", null, false))
        assertEquals("audio/wav", streamMimeType("audio/x-wav; charset=utf-8", null, false))
        assertEquals("audio/flac", streamMimeType(null, "audio/x-flac", false))
    }

    @Test fun realFormatIsNotMislabeledAndGenericProviderFallsBackToExtension() {
        assertEquals("video/x-matroska", streamMimeType("video/x-matroska", "video/mp4", true))
        assertEquals("video/mp4", streamMimeType("application/octet-stream", "video/mp4", true))
        assertEquals("audio/aac", streamMimeType("audio/*", "audio/aac", false))
    }
}
