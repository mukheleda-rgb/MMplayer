package com.mmplayer.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranClassificationTest {
    @Test fun arabicDiacriticsAndReciterSpacing() {
        assertTrue(QuranClassification.isQuran("القُرْآن", ""))
        assertTrue(QuranClassification.isQuran("Track 01", "عبد الباسط"))
    }

    @Test fun explicitFolderAndEnglishNames() {
        assertTrue(QuranClassification.isQuran("001", "", "/storage/Music/Quran/001.mp3"))
        assertTrue(QuranClassification.isQuran("Track 01", "Al-Afasy"))
        assertFalse(QuranClassification.isQuran("Live concert", "Singer", "/storage/Music/Live.mp3"))
    }

    @Test fun userOverrideWinsBothWays() {
        assertFalse(QuranClassification.isQuran("القرآن", "العفاسي", override = false))
        assertTrue(QuranClassification.isQuran("001", "", override = true))
    }
}
