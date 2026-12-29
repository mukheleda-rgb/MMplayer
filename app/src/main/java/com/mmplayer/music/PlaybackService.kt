package com.mmplayer.music

import android.content.ContentUris
import android.content.Intent
import android.view.KeyEvent
import com.mmplayer.music.streaming.StreamSession
import com.mmplayer.music.streaming.StreamService
import com.mmplayer.music.streaming.StreamPlayback
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {
    private var mediaLibrarySession: MediaLibrarySession? = null
    private val widgetHandler = Handler(Looper.getMainLooper())
    private val widgetTicker = object : Runnable {
        override fun run() {
            val player = mediaLibrarySession?.player ?: return
            val item = player.currentMediaItem
            val id = item?.mediaId?.removePrefix("mmplayer_track:")?.toLongOrNull() ?: -1L
            getSharedPreferences("mmplayer", MODE_PRIVATE).edit()
                .putLong("last_track_id", id)
                .putLong("last_position_ms", player.currentPosition.coerceAtLeast(0L))
                .putBoolean("playing", player.isPlaying)
                .apply()
            MiraPlayerWidgetProvider.updateProgressAll(this@PlaybackService)
            if (player.isPlaying) widgetHandler.postDelayed(this, 5000L)
        }
    }
    private val widgetPlayerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            widgetHandler.removeCallbacks(widgetTicker)
            MiraPlayerWidgetProvider.updateAll(this@PlaybackService)
            widgetTicker.run()
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putBoolean("playing", isPlaying).apply()
            widgetHandler.removeCallbacks(widgetTicker)
            if (isPlaying) widgetTicker.run() else MiraPlayerWidgetProvider.updateProgressAll(this@PlaybackService)
        }
        override fun onRepeatModeChanged(repeatMode: Int) {
            getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putInt("repeat_mode", repeatMode).apply()
        }
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putBoolean("shuffle_enabled", shuffleModeEnabled).apply()
        }
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        @Suppress("DEPRECATION")
        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            // Android may keep the most recently audible local Media3 session
            // as global media-key target, even when a remote session plays.
            // While streaming, forward those hardware/system keys to the TV.
            if (StreamSession.source == null) return false
            val event = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
            val command = when (event.keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> "play"
                KeyEvent.KEYCODE_MEDIA_PAUSE -> "pause"
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK ->
                    if (StreamSession.playback.value == StreamPlayback.PAUSED) "play" else "pause"
                KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "back"
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, KeyEvent.KEYCODE_MEDIA_NEXT -> "forward"
                KeyEvent.KEYCODE_MEDIA_STOP -> "stop"
                else -> return false
            }
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                StreamService.control(this@PlaybackService, command)
            }
            return true
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>
        ): ListenableFuture<List<MediaItem>> {
            // Resolve browse requests that carry only our stable media ID.
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration != null) item
                else {
                    val id = item.mediaId.removePrefix(TRACK_PREFIX).toLongOrNull()
                    id?.let { findAudioItem(it) } ?: item
                }
            }
            return Futures.immediateFuture(resolved)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = folderItem(ROOT_ID, "MMplayer", "مكتبة الموسيقى والقرآن")
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
            val children = when (parentId) {
                ROOT_ID -> listOf(
                    folderItem(MUSIC_ID, "الموسيقى", "ملفاتك الموسيقية"),
                    folderItem(QURAN_ID, "القرآن الكريم", "التلاوات والقرآن الكريم")
                )
                MUSIC_ID -> queryAudioItems(quranOnly = false)
                QURAN_ID -> queryAudioItems(quranOnly = true)
                else -> emptyList()
            }
            val start = (page.toLong() * pageSize).coerceAtMost(children.size.toLong()).toInt()
            val end = (start + pageSize).coerceAtMost(children.size)
            val paged = if (start < end) children.subList(start, end) else emptyList()
            return Futures.immediateFuture(LibraryResult.ofItemList(paged, params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = mediaId.removePrefix(TRACK_PREFIX).toLongOrNull()?.let { findAudioItem(it) }
            return if (item != null) Futures.immediateFuture(LibraryResult.ofItem(item, null))
            else Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE, null))
        }
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            // Pause immediately when Bluetooth or wired headphones are disconnected.
            .setHandleAudioBecomingNoisy(true)
            .build()
        audioSessionId = player.audioSessionId
        val playbackPrefs = getSharedPreferences("mmplayer", MODE_PRIVATE)
        player.repeatMode = playbackPrefs.getInt("repeat_mode", Player.REPEAT_MODE_OFF)
            .coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        player.shuffleModeEnabled = playbackPrefs.getBoolean("shuffle_enabled", false)
        player.addListener(widgetPlayerListener)
        mediaLibrarySession = MediaLibrarySession.Builder(this, player, libraryCallback).build()
        widgetTicker.run()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onDestroy() {
        widgetHandler.removeCallbacks(widgetTicker)
        mediaLibrarySession?.let { session ->
            session.player.removeListener(widgetPlayerListener)
            session.player.release()
            session.release()
        }
        mediaLibrarySession = null
        audioSessionId = 0
        super.onDestroy()
    }

    private fun folderItem(id: String, title: String, subtitle: String): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .build()
            )
            .build()

    private fun queryAudioItems(quranOnly: Boolean): List<MediaItem> {
        val result = mutableListOf<MediaItem>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val columns = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DATA
        )
        val overrides = runCatching {
            org.json.JSONObject(getSharedPreferences("mmplayer", MODE_PRIVATE).getString("category_overrides", "{}") ?: "{}")
        }.getOrDefault(org.json.JSONObject())
        return try {
            contentResolver.query(
                uri,
                columns,
                null,
                null,
                MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Unknown"
                    val artist = cursor.getString(artistCol) ?: "Unknown artist"
                    val key = id.toString()
                    val override = if (overrides.has(key)) overrides.optBoolean(key) else null
                    val isQuran = QuranClassification.isQuran(title, artist, cursor.getString(pathCol).orEmpty(), override)
                    if (isQuran == quranOnly) result += playableItem(id, title, artist)
                }
                result
            } ?: emptyList()
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun findAudioItem(id: Long): MediaItem? {
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
        val columns = arrayOf(MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST)
        return try {
            contentResolver.query(uri, columns, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) null
                else playableItem(
                    id,
                    cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)) ?: "Unknown",
                    cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)) ?: "Unknown artist"
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun playableItem(id: Long, title: String, artist: String): MediaItem {
        val uri: Uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
        return MediaItem.Builder()
            .setMediaId(TRACK_PREFIX + id)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .build()
            )
            .build()
    }

    companion object {
        private const val ROOT_ID = "mmplayer_root"
        private const val MUSIC_ID = "mmplayer_music"
        private const val QURAN_ID = "mmplayer_quran"
        private const val TRACK_PREFIX = "mmplayer_track:"
        @Volatile
        var audioSessionId: Int = 0
            private set
    }
}
