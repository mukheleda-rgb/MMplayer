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
    @Test fun verticalDragMovesAfterHalfRowInEitherDirection() {
        assertEquals(3, dragTabTarget(3, -23f, 48f, 6))
        assertEquals(2, dragTabTarget(3, -24f, 48f, 6))
        assertEquals(4, dragTabTarget(3, 24f, 48f, 6))
        assertEquals(1, dragTabTarget(3, -101f, 48f, 6))
    }

    @Test fun draggingNeverMovesOutsideTheTabs() {
        assertEquals(0, dragTabTarget(3, -10_000f, 48f, 6))
        assertEquals(5, dragTabTarget(3, 10_000f, 48f, 6))
        assertEquals(3, dragTabTarget(3, Float.NaN, 48f, 6))
        assertEquals(-1, dragTabTarget(-1, 0f, 48f, 6))
    }
}
