package com.mmplayer.music

import org.junit.Assert.assertEquals
import org.junit.Test

class TabOrderTest {
    @Test fun restoresCustomOrderAndDropsInvalidAndDuplicateKeys() {
        assertEquals(listOf("video", "settings", "home", "music", "quran", "lists"),
            readTabOrder(" video,settings,,old,home,video "))
    }

    @Test fun defaultsAndRestoresMissingKeys() {
        assertEquals(defaultTabOrder, readTabOrder(null))
        assertEquals(listOf("home", "music", "quran", "lists", "settings", "video"),
            readTabOrder("home,music,quran,lists,settings"))
    }

    @Test fun changesOnlyPositionsAndRoundTrips() {
        val moved = moveTab(defaultTabOrder, 4, 1)
        assertEquals(listOf("home", "video", "music", "quran", "lists", "settings"), moved)
        assertEquals(moved, readTabOrder(moved.joinToString(",")))
        assertEquals(moved, moveTab(moved, 0, -1))
    }
}
