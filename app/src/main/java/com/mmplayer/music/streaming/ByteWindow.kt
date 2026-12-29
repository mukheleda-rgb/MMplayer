package com.mmplayer.music.streaming

internal data class ByteWindow(val first: Long, val last: Long) {
    val count: Long get() = last - first + 1
}

// A single RFC 9110 byte range; invalid/multiple ranges are rejected.
internal fun byteWindow(header: String?, size: Long): ByteWindow? {
    if (size <= 0) return null
    if (header == null) return ByteWindow(0, size - 1)
    val match = Regex("""bytes=(\d*)-(\d*)""", RegexOption.IGNORE_CASE).matchEntire(header.trim()) ?: return null
    val (start, end) = match.destructured
    if (start.isEmpty()) {
        val suffix = end.toLongOrNull()?.takeIf { it > 0 } ?: return null
        return ByteWindow((size - suffix.coerceAtMost(size)), size - 1)
    }
    val first = start.toLongOrNull()?.takeIf { it in 0 until size } ?: return null
    val last = if (end.isEmpty()) size - 1 else end.toLongOrNull()?.coerceAtMost(size - 1) ?: return null
    return if (last >= first) ByteWindow(first, last) else null
}
