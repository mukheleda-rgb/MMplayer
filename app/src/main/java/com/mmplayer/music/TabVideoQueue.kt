package com.mmplayer.music

import android.net.Uri

internal const val VIDEO_FROM_TAB = "mmplayer.video.from_tab"
internal const val VIDEO_QUEUE_TOKEN = "mmplayer.video.queue_token"

/** Keep large MediaStore queues out of the Activity Intent. The Intent still carries the selected URI. */
internal object TabVideoQueue {
    data class Entry(val token: Long, val uris: List<Uri>, val index: Int)
    private var latest: Entry? = null
    private var counter = 0L

    fun store(uris: List<Uri>, index: Int): Long {
        val token = ++counter
        latest = Entry(token, uris, index)
        return token
    }

    fun resolve(token: Long, selected: Uri): Entry? =
        latest?.takeIf { it.token == token && it.uris.getOrNull(it.index) == selected }
}
