package com.mmplayer.music.streaming

import android.content.Context
import java.io.FileInputStream
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import fi.iki.elonen.NanoHTTPD
import java.io.EOFException
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import android.util.Log

internal class MediaSourceServer(
    val route: LanRoute, private val context: Context, val uri: Uri, val title: String, video: Boolean
) : NanoHTTPD(route.candidate.address, 0) {
    private val token = UUID.randomUUID().toString()
    private val path = "/media/$token"
    val address = route.candidate.address
    val sessionId = UUID.randomUUID().toString()
    private val fileName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME),
            null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.takeIf { '.' in it } ?: title
    val mime: String = streamMimeType(
        context.contentResolver.getType(uri),
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(fileName.substringAfterLast('.', "").lowercase()),
        video
    )
    private val asset = context.contentResolver.openAssetFileDescriptor(uri, "r")
    val size: Long = try { asset?.length?.takeIf { it > 0 }
        ?: context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
            if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else -1L
        }?.takeIf { it > 0 } ?: error("Unknown or empty media length")
    } catch (error: Exception) {
        asset?.close()
        throw error
    }
    @Volatile private var retainedFile: FileInputStream? = null
    private val assetOffset = asset?.startOffset ?: 0L
    val url: String get() = "http://$address:$listeningPort$path"
    @Volatile var allowedIp: String? = null
    private val requests = AtomicInteger(0)
    val receivedMediaRequest: Boolean get() = requests.get() > 0

    init {
        if (uri.scheme != "content" && uri.scheme != "file") {
            asset?.close()
            error("Only local media is supported")
        }
        // Hold a seekable descriptor for the entire foreground stream, even if the
        // launching Activity or its temporary URI grant goes away. Non-seekable
        // providers retain the previous reopen/skip fallback.
        if (asset != null) {
            val candidate = try { asset.createInputStream() }
            catch (error: Exception) { asset.close(); throw error }
            try {
                candidate.channel.position()
                retainedFile = candidate
            } catch (error: java.io.IOException) {
                candidate.close()
                Log.w("MMplayerStream", "Provider is non-seekable; using range fallback")
            }
        } else {
            context.contentResolver.openInputStream(uri)?.close() ?: error("Unable to read selected file")
        }
    }

    override fun serve(session: IHTTPSession): Response {
        val peer = session.remoteIpAddress
        if (session.uri != path || !isLanIp(peer) || (allowedIp != null && peer != allowedIp))
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Not found")
        if (session.method == Method.OPTIONS) return headers(newFixedLengthResponse(""), null)
        if (session.method != Method.GET && session.method != Method.HEAD)
            return newFixedLengthResponse(Response.Status.METHOD_NOT_ALLOWED, MIME_PLAINTEXT, "")
        requests.incrementAndGet()
        val range = session.headers["range"]
        val window = byteWindow(range, size)
            ?: return headers(newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, MIME_PLAINTEXT, ""), "bytes */$size")
        val input: InputStream
        try {
            input = if (session.method == Method.HEAD) java.io.ByteArrayInputStream(ByteArray(0)) else openAt(window)
        } catch (error: Exception) {
            Log.w("MMplayerStream", "Unable to read selected media byte range", error)
            return headers(newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Unable to read file"), null)
        }
        val status = if (range == null) Response.Status.OK else Response.Status.PARTIAL_CONTENT
        val response = newFixedLengthResponse(status, mime, input, window.count)
        // NanoHTTPD supplies Content-Length from window.count; adding a manual
        // header would duplicate it in 2.3.1 and can confuse receiver HTTP parsers.
        return headers(response, if (range != null) "bytes " + window.first + "-" + window.last + "/" + size else null)
    }

    private fun headers(r: Response, contentRange: String?): Response = r.apply {
        addHeader("Accept-Ranges", "bytes")
        addHeader("Cache-Control", "no-store")
        addHeader("Access-Control-Allow-Origin", "*")
        addHeader("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS")
        addHeader("Access-Control-Allow-Headers", "Range, Content-Type")
        // Allow a Cast receiver web origin to fetch only this unguessable LAN URL.
        addHeader("Access-Control-Allow-Private-Network", "true")
        addHeader("Access-Control-Expose-Headers", "Content-Length, Content-Range, Accept-Ranges")
        contentRange?.let { addHeader("Content-Range", it) }
    }

    fun closeStream() {
        stop()
        runCatching { retainedFile?.close() }
        retainedFile = null
    }

    private fun openAt(window: ByteWindow): InputStream {
        retainedFile?.let { file ->
            return PositionalRangeInput(file.channel, Math.addExact(assetOffset, window.first), window.count)
        }
        val stream = context.contentResolver.openInputStream(uri) ?: error("Unreadable media")
        try {
            var remaining = window.first
            while (remaining > 0) {
                val skipped = stream.skip(remaining)
                if (skipped > 0) remaining -= skipped
                else if (stream.read() >= 0) remaining-- else throw EOFException()
            }
            return stream
        } catch (e: Exception) { stream.close(); throw e }
    }
}
