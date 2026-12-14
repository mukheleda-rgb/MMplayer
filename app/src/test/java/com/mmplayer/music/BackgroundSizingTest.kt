package com.mmplayer.music

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundSizingTest {
    @Test fun viewportSizedImageDoesNotUpscale() {
        assertEquals(720 to 1280, backgroundDecodeSize(720, 1280, 1))
    }
    @Test fun panoramaKeepsViewportAspectRatioWithinPixelBudget() {
        assertEquals(2560 to 1138, backgroundDecodeSize(1080, 2400, 5))
    }
    @Test fun missingConstraintsCannotRequestZeroPixels() {
        assertEquals(1 to 1, backgroundDecodeSize(0, 0, 0))
    }
}
