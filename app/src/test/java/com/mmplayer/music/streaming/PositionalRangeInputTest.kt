package com.mmplayer.music.streaming

import org.junit.Assert.*
import org.junit.Test
import java.io.EOFException
import java.io.RandomAccessFile
import java.nio.file.Files

class PositionalRangeInputTest {
    @Test fun rangeReadersDoNotChangeEachOthersPositionOrCloseSessionDescriptor() {
        val path = Files.createTempFile("mira-range", ".bin")
        try {
            RandomAccessFile(path.toFile(), "rw").use { file ->
                file.write(ByteArray(4096) { (it % 251).toByte() })
                val a = PositionalRangeInput(file.channel, 100, 6)
                val b = PositionalRangeInput(file.channel, 2000, 4)
                assertEquals(100, a.read())
                assertEquals(2000 % 251, b.read())
                assertEquals(101, a.read())
                a.close()
                assertArrayEquals(byteArrayOf((2001 % 251).toByte(), (2002 % 251).toByte(),
                    (2003 % 251).toByte()), b.readBytes())
                // A receiver can reconnect after the first HTTP request closes.
                assertArrayEquals(byteArrayOf(5, 6, 7), PositionalRangeInput(file.channel, 5, 3).readBytes())
                assertTrue(file.channel.isOpen)
            }
        } finally { Files.deleteIfExists(path) }
    }

    @Test fun seekNearEndOfLargeSparseFileDoesNotReadOrCopyEarlierBytes() {
        val path = Files.createTempFile("mira-range-large", ".bin")
        try {
            RandomAccessFile(path.toFile(), "rw").use { file ->
                val offset = 3_000_000_000L
                file.seek(offset)
                file.write(byteArrayOf(42, 43, 44))
                val range = PositionalRangeInput(file.channel, offset, 3)
                assertEquals(1L, range.skip(1))
                assertArrayEquals(byteArrayOf(43, 44), range.readBytes())
                assertEquals(-1, range.read())
            }
        } finally { Files.deleteIfExists(path) }
    }

    @Test(expected = EOFException::class)
    fun unexpectedFileTruncationIsNotReportedAsSuccessfulRange() {
        val path = Files.createTempFile("mira-range-short", ".bin")
        try {
            RandomAccessFile(path.toFile(), "rw").use { file ->
                file.write(byteArrayOf(1, 2))
                PositionalRangeInput(file.channel, 0, 4).readBytes()
            }
        } finally { Files.deleteIfExists(path) }
    }
}
