package com.mmplayer.music

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MediaBatchTest {
    @Test fun trimsAndRejectsEmptyRanges(){
        assertEquals(1000L..3000L,mediaRange(4000,.25f,.75f))
        assertEquals(0L..1000L,mediaRange(1000,-.5f,1.5f))
        assertNull(mediaRange(1000,.5f,.5f))
        assertNull(mediaRange(1000,Float.NaN,1f))
    }
    @Test fun waveHeaderUsesPcmAndCorrectSizes(){
        val header=ByteBuffer.wrap(waveHeader(400,44100,2)).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(436,header.getInt(4))
        assertEquals(1,header.getShort(20).toInt())
        assertEquals(2,header.getShort(22).toInt())
        assertEquals(44100,header.getInt(24))
        assertEquals(176400,header.getInt(28))
        assertEquals(400,header.getInt(40))
    }
    @Test fun insertionCompensatesForRemovedSource(){
        assertEquals(2,reorderTarget(0,3,false,5))
        assertEquals(3,reorderTarget(0,3,true,5))
        assertEquals(2,reorderTarget(4,2,false,5))
        assertEquals(3,reorderTarget(4,2,true,5))
    }
    @Test fun edgeScrollMovesOnlyAtEdges(){
        assertEquals(0f,edgeScroll(100f,0,200,40f,20f),.001f)
        assertEquals(-10f,edgeScroll(20f,0,200,40f,20f),.001f)
        assertEquals(10f,edgeScroll(180f,0,200,40f,20f),.001f)
    }
    @Test fun widgetQueueKeepsSelectedAndDropsStaleEntries(){
        assertEquals(listOf("selected","other"),widgetQueue(listOf(2,2,3,-1),mapOf(1L to "selected",2L to "other"),1))
    }
}
