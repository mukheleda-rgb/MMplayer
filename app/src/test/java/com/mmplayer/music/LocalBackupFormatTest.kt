package com.mmplayer.music

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.StringReader

class LocalBackupFormatTest {
    private val audio = BackupMediaKey(false, "صوت.mp3", 321, 50_000, "Audio")
    private val video = BackupMediaKey(true, "clip.mp4", 12345, 100_000, "Videos")
    private val data = LocalMediaBackup(
        listOf(BackupMediaState(audio, favorite = true, count = 7, position = 25_000, recent = 0, last = true),
            BackupMediaState(video, favorite = true, count = 2, playedAt = 12_000, position = VIDEO_COMPLETED)),
        mapOf("قائمتي" to listOf(0)), mapOf("My clips" to listOf(1)),
        mapOf("theme" to 1, "theme_mode" to "dark", "grid_card_alpha" to .78f, "card_transparency_enabled" to true),
    )

    @Test fun roundTripPreservesLocalMetadataAndPlaybackStates() {
        val raw = encodeLocalBackup(data)
        val decoded = decodeLocalBackup(raw)
        assertEquals(data, decoded)
        assertFalse(raw.contains("content://"))
        assertFalse(raw.contains("/storage/"))
    }

    @Test fun remapsIdsAndRejectsAmbiguousOrWrongMedia() {
        val moved = audio.copy(folder = "Copied", duration = 50_400)
        assertEquals(77, matchBackupMedia(audio, listOf(moved to 77)))
        assertEquals(1, matchBackupMedia(audio, listOf(audio to 1, moved to 2)))
        assertNull(matchBackupMedia(audio, listOf(moved to 1, moved to 2)))
        assertNull(matchBackupMedia(audio, listOf(moved.copy(video = true) to 1)))
        assertNull(matchBackupMedia(audio, listOf(moved.copy(bytes = 320) to 1)))
    }

    @Test fun mergeKeepsExistingPlaylistOrderAndDoesNotDuplicate() {
        val existing = linkedMapOf("one" to listOf(5, 6), "untouched" to listOf(4))
        val imported = mapOf("one" to listOf(6, 7, 5), "new" to listOf(8, 8))
        val merged = mergeBackupLists(existing, imported)
        assertEquals(mapOf("one" to listOf(5, 6, 7), "untouched" to listOf(4), "new" to listOf(8)), merged)
        assertEquals(merged, mergeBackupLists(merged, imported))
    }

    @Test fun appearanceOnlyRestoresValidWhitelistedValues() {
        val filtered = backupAppearance(mapOf("theme" to 9, "card_transparency_enabled" to true,
            "video_permission_prompted" to true, "global_background" to "file:///tmp/private",
            "app_font_choice" to "custom", "grid_card_alpha" to 99, "tab_order_v1" to "music,home,home"))
        assertEquals(mapOf("theme" to 9, "card_transparency_enabled" to true), filtered)
    }

    @Test fun rejectsWrongTypeAndMalformedOrOversizedFilesBeforeWrites() {
        val valid = encodeLocalBackup(data)
        val wrongKind = JSONObject(valid).apply { getJSONObject("audioLists").put("bad", JSONArray(listOf(1))) }
        assertTrue(runCatching { decodeLocalBackup(wrongKind.toString()) }.isFailure)
        assertTrue(runCatching { decodeLocalBackup(valid + "{}") }.isFailure)
        assertTrue(runCatching { readBackupText(StringReader("12345"), 4) }.isFailure)
        assertEquals("1234", readBackupText(StringReader("1234"), 4))
    }
}
