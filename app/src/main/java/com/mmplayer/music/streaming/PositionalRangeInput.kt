package com.mmplayer.music.streaming

import java.io.EOFException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Read independent ranges without changing the position of a shared file descriptor.
 * Closing an HTTP response never closes a descriptor owned by the active session.
 */
internal class PositionalRangeInput(
    private val channel: FileChannel,
    private var position: Long,
    private var remaining: Long
) : InputStream() {
    override fun read(): Int {
        val single = ByteArray(1)
        return if (read(single, 0, 1) == -1) -1 else single[0].toInt() and 255
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (offset < 0 || length < 0 || offset > buffer.size - length) {
            throw IndexOutOfBoundsException()
        }
        if (length == 0) return 0
        if (remaining == 0L) return -1
        val count = minOf(remaining, length.toLong()).toInt()
        val n = channel.read(ByteBuffer.wrap(buffer, offset, count), position)
        if (n <= 0) throw EOFException("Media ended before the advertised byte range")
        position += n
        remaining -= n
        return n
    }

    override fun skip(count: Long): Long {
        val skipped = count.coerceAtLeast(0).coerceAtMost(remaining)
        position += skipped
        remaining -= skipped
        return skipped
    }

    override fun available(): Int = remaining.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
