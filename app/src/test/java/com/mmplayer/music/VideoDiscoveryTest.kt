package com.mmplayer.music

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoDiscoveryTest {
    private val added = listOf("new", "favorite", "popular", "played", "unfinished")
    private val stats = mapOf(
        "popular" to VideoPlayStat(4, 100), "played" to VideoPlayStat(1, 300),
        "unfinished" to VideoPlayStat(4, 200), "deleted" to VideoPlayStat(10, 400),
    )

    @Test fun recentPlaybackAndMostPlayedUseDifferentOrderings() {
        assertEquals(listOf("played", "unfinished", "popular"), rankVideoUris(added, VideoShelf.PLAYED, stats))
        assertEquals(listOf("unfinished", "popular", "played"), rankVideoUris(added, VideoShelf.POPULAR, stats))
        assertEquals(added, rankVideoUris(added, VideoShelf.ADDED, stats))
    }

    @Test fun continueAndFavoritesOnlyIncludeAvailableVideos() {
        assertEquals(listOf("played", "unfinished"), rankVideoUris(added, VideoShelf.CONTINUE, stats,
            resumable = setOf("unfinished", "played", "deleted")))
        assertEquals(listOf("favorite"), rankVideoUris(added, VideoShelf.FAVORITES, stats,
            favorites = setOf("favorite", "deleted")))
    }

    @Test fun mixBalancesFavoritesHistoryAndUnplayedVideos() {
        assertEquals(listOf("favorite", "unfinished", "popular", "played", "new"),
            rankVideoUris(added, VideoShelf.MIX, stats, favorites = setOf("favorite")))
        assertEquals(emptyList<String>(), rankVideoUris(added, VideoShelf.POPULAR, emptyMap()))
    }
}
