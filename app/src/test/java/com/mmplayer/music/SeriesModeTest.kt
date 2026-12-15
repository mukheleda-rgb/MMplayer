package com.mmplayer.music

import org.junit.Assert.*
import org.junit.Test

class SeriesModeTest {
    @Test fun groupsOnlyExplicitEpisodesInNumericOrder() {
        val input = listOf("Mira.Show.S02E02.mkv", "Mira_Show_S01_Ep010_720p.mp4", "Mira Show 1x2.mp4",
            "مغامرات الموسم ٢ الحلقة ١.mp4", "مغامرات الموسم ١ الحلقة ١٠.mp4",
            "Wedding 01.mp4", "Wedding 02.mp4", "One episode 2.mp4")
        val groups = groupLocalVideoSeries(input) { it }
        assertEquals(listOf("Mira Show" to listOf(1 to 2, 1 to 10, 2 to 2),
            "مغامرات" to listOf(1 to 10, 2 to 1)),
            groups.map { show -> show.title to show.episodes.map { it.season to it.episode } })
    }

    @Test fun continuesCheckpointThenAdvancesAfterCompletion() {
        val episodes = (1..3).map { SeriesEpisode(it, 1, it) }
        assertEquals(0, nextLocalSeriesEpisode(episodes, { 0L }, { 0L }))
        assertEquals(1, nextLocalSeriesEpisode(episodes, { if (it == 2) 5_000L else 0L }, { if (it == 2) 1L else 0L }))
        assertEquals(2, nextLocalSeriesEpisode(episodes, { if (it <= 2) VIDEO_COMPLETED else 0L }, { if (it == 2) 1L else 0L }))
        assertNull(nextLocalSeriesEpisode(episodes, { VIDEO_COMPLETED }, { it.toLong() }))
    }
}
