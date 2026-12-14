package com.mmplayer.music

import org.junit.Assert.*
import org.junit.Test

class PagerPerformanceTest {
    @Test fun detailsKeepTheirParentPages(){
        assertEquals("lists",tabPageFor("playlist"))
        assertEquals("home",tabPageFor("recent"))
        assertEquals("home",tabPageFor("most"))
        assertEquals("quran",tabPageFor("quran"))
    }
    @Test fun rankIndexRetainsFirstPositionAndStableUnrankedOrder(){
        val ranks=firstRanks(listOf(3L,2L,3L,1L))
        assertEquals(mapOf(3L to 0,2L to 1,1L to 3),ranks)
        assertEquals(listOf(3L,2L,1L,5L,4L),listOf(5L,1L,4L,2L,3L).sortedBy{ranks[it]?:Int.MAX_VALUE})
    }
    @Test fun panoramaMovesContinuouslyAndMirrorsRtl(){
        assertEquals(200f,panoramaSlide(100f,5,0f,false),.001f)
        assertEquals(150f,panoramaSlide(100f,5,.5f,false),.001f)
        assertEquals(-200f,panoramaSlide(100f,5,4f,false),.001f)
        assertEquals(-150f,panoramaSlide(100f,5,.5f,true),.001f)
    }
}
