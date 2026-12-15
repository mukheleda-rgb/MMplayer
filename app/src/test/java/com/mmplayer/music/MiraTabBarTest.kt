package com.mmplayer.music

import androidx.compose.ui.graphics.Color
import org.junit.Assert.*
import org.junit.Test

class MiraTabBarTest {
    private val plain = LibraryBracketEdges(false, false)
    private val start = LibraryBracketEdges(true, false)
    private val end = LibraryBracketEdges(false, true)

    @Test fun defaultBracketsSurroundAudioOnly() {
        val tabs = listOf("home", "music", "quran", "lists", "video", "settings")
        assertEquals(listOf(plain, start, plain, end, plain, plain),
            tabs.indices.map { libraryBracketEdges(tabs, it) })
    }

    @Test fun reorderedTabsDoNotDrawBracketsAroundUnrelatedTabs() {
        val tabs = listOf("quran", "home", "lists", "music", "video", "settings")
        assertEquals(listOf(LibraryBracketEdges(true, true), plain, start, end, plain, plain),
            tabs.indices.map { libraryBracketEdges(tabs, it) })
    }

    @Test fun oceanThemeHasDistinctIconTintsAndSelection() {
        val theme = AppTheme("Ocean Blue", Color(0xFF63B8FF), Color(0xFF081522), Color(0xFF14283A), Color(0xFF8BD8FF))
        val tints = listOf("music", "quran", "lists", "video").map { miraTabTint(it, false, theme, theme.panel) }
        assertEquals(4, tints.toSet().size)
        assertTrue(tints.last().red > tints.first().red)
        assertNotEquals(tints.last(), miraTabTint("video", true, theme, theme.panel))
    }
}
