package com.mmplayer.music

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import android.util.Log
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import org.json.JSONArray
import org.json.JSONObject

private data class MiraWidgetRow(val id: Long, val title: String, val subtitle: String, val playlist: String = "")

class MiraPlayerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateOne(context, manager, it) }
    }

    companion object {
        const val PREFS = "mmplayer"
        const val TAB_KEY = "widget_library_tab"
        const val ACTION_TAB_PREV = "com.mmplayer.music.WIDGET_TAB_PREV"
        const val ACTION_TAB_NEXT = "com.mmplayer.music.WIDGET_TAB_NEXT"
        const val ACTION_CONTROL = "com.mmplayer.music.WIDGET_CONTROL"
        const val ACTION_TRACK = "com.mmplayer.music.WIDGET_TRACK"
        const val EXTRA_CONTROL = "widget_control"
        const val EXTRA_TRACK_ID = "widget_track_id"
        const val EXTRA_PLAYLIST = "widget_playlist"
        private val tabs = listOf("quran", "music", "lists")
        private fun formatTime(ms: Long): String = String.format(java.util.Locale.getDefault(), "%d:%02d", ms / 60000L, (ms / 1000L) % 60L)

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MiraPlayerWidgetProvider::class.java))
            ids.forEach { updateOne(context, manager, it) }
        }

        fun updateProgressAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MiraPlayerWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val cache = runCatching { JSONArray(prefs.getString("library_cache_v1", "[]") ?: "[]") }.getOrDefault(JSONArray())
            val lastId = prefs.getLong("last_track_id", -1L)
            var title = "MIRA • المشغّل"
            var artist = ""
            var duration = 0L
            for (i in 0 until cache.length()) {
                val item = cache.optJSONObject(i) ?: continue
                if (item.optLong("id") == lastId) {
                    title = item.optString("title", title)
                    artist = item.optString("artist", "")
                    duration = item.optLong("duration")
                    break
                }
            }
            val position = prefs.getLong("last_position_ms", 0L).coerceIn(0L, duration.coerceAtLeast(0L))
            val progress = if (duration > 0L) ((position * 100L) / duration).toInt().coerceIn(0, 100) else 0
            ids.forEach { id ->
                val partial = RemoteViews(context.packageName, R.layout.mira_player_widget)
                partial.setTextViewText(R.id.widget_current_title, if (artist.isBlank()) title else "$title\n$artist")
                partial.setProgressBar(R.id.widget_progress, 100, progress, false)
                partial.setTextViewText(R.id.widget_time, "${formatTime(position)} / ${formatTime(duration)}")
                partial.setImageViewResource(R.id.widget_play_pause, if (prefs.getBoolean("playing", false)) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
                manager.partiallyUpdateAppWidget(id, partial)
            }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, id: Int) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val views = RemoteViews(context.packageName, R.layout.mira_player_widget)
            val tab = prefs.getString(TAB_KEY, "music") ?: "music"
            views.setTextViewText(R.id.widget_tab_title, when (tab) {
                "quran" -> "القرآن الكريم"
                "lists" -> "قوائم التشغيل"
                else -> "الموسيقى"
            })
            val cache = runCatching { JSONArray(prefs.getString("library_cache_v1", "[]") ?: "[]") }.getOrDefault(JSONArray())
            val lastId = prefs.getLong("last_track_id", -1L)
            var title = "MIRA • المشغّل"
            var artist = ""
            var duration = 0L
            for (i in 0 until cache.length()) {
                val item = cache.optJSONObject(i) ?: continue
                if (item.optLong("id") == lastId) {
                    title = item.optString("title", title)
                    artist = item.optString("artist", "")
                    duration = item.optLong("duration")
                    break
                }
            }
            views.setTextViewText(R.id.widget_current_title, if (artist.isBlank()) title else "$title\n$artist")
            val position = prefs.getLong("last_position_ms", 0L).coerceIn(0L, duration.coerceAtLeast(0L))
            val progress = if (duration > 0L) ((position * 100L) / duration).toInt().coerceIn(0, 100) else 0
            views.setProgressBar(R.id.widget_progress, 100, progress, false)
            views.setTextViewText(R.id.widget_time, "${formatTime(position)} / ${formatTime(duration)}")

            fun broadcast(action: String, control: String? = null): PendingIntent {
                val intent = Intent(context, MiraWidgetActionReceiver::class.java).setAction(action)
                if (control != null) intent.putExtra(EXTRA_CONTROL, control)
                val requestCode = id * 31 + action.hashCode() + (control?.hashCode() ?: 0)
                return PendingIntent.getBroadcast(context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            views.setOnClickPendingIntent(R.id.widget_tab_prev, broadcast(ACTION_TAB_PREV))
            views.setOnClickPendingIntent(R.id.widget_tab_next, broadcast(ACTION_TAB_NEXT))
            views.setOnClickPendingIntent(R.id.widget_previous, broadcast(ACTION_CONTROL, "previous"))
            views.setOnClickPendingIntent(R.id.widget_play_pause, broadcast(ACTION_CONTROL, "toggle"))
            views.setOnClickPendingIntent(R.id.widget_next, broadcast(ACTION_CONTROL, "next"))
            views.setImageViewResource(R.id.widget_play_pause, if (prefs.getBoolean("playing", false)) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
            // Publish the player surface first. If the launcher cannot bind the
            // remote list service, the widget must still show its controls.
            manager.updateAppWidget(id, views)

            runCatching {
                val serviceIntent = Intent(context, MiraPlayerWidgetRemoteViewsService::class.java)
                    .setData(Uri.parse("mira-widget://tracks/$id"))
                views.setRemoteAdapter(R.id.widget_track_list, serviceIntent)
                views.setEmptyView(R.id.widget_track_list, R.id.widget_list_empty)
                val clickTemplate = PendingIntent.getBroadcast(
                    context, id * 37 + 9,
                    Intent(context, MiraWidgetActionReceiver::class.java).setAction(ACTION_TRACK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                views.setPendingIntentTemplate(R.id.widget_track_list, clickTemplate)
                manager.updateAppWidget(id, views)
                manager.notifyAppWidgetViewDataChanged(id, R.id.widget_track_list)
            }
        }
    }
}

class MiraPlayerWidgetRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = MiraWidgetFactory(applicationContext)

    private class MiraWidgetFactory(private val context: Context) : RemoteViewsFactory {
        private var rows: List<MiraWidgetRow> = emptyList()
        override fun onCreate() = Unit
        override fun onDataSetChanged() {
            val prefs = context.getSharedPreferences(MiraPlayerWidgetProvider.PREFS, Context.MODE_PRIVATE)
            val tab = prefs.getString(MiraPlayerWidgetProvider.TAB_KEY, "music") ?: "music"
            rows = if (tab == "lists") {
                runCatching {
                    val json = JSONObject(prefs.getString("lists", "{}") ?: "{}")
                    json.keys().asSequence().map { name ->
                        val ids = json.optJSONArray(name) ?: JSONArray()
                        MiraWidgetRow(-1L, name, "${ids.length()} ملف", name)
                    }.toList()
                }.getOrDefault(emptyList())
            } else {
                runCatching {
                    val json = JSONArray(prefs.getString("library_cache_v1", "[]") ?: "[]")
                    val overrides = JSONObject(prefs.getString("category_overrides", "{}") ?: "{}")
                    buildList {
                        for (i in 0 until json.length()) {
                            val item = json.optJSONObject(i) ?: continue
                            val id = item.optLong("id")
                            val quran = if (overrides.has(id.toString())) overrides.optBoolean(id.toString()) else item.optBoolean("quran")
                            if ((tab == "quran") == quran) add(MiraWidgetRow(id, item.optString("title", "ملف صوتي"), item.optString("artist", "")))
                        }
                    }
                }.getOrDefault(emptyList())
            }
        }
        override fun getCount() = rows.size
        override fun getViewAt(position: Int): RemoteViews? {
            val item = rows.getOrNull(position) ?: return null
            return RemoteViews(context.packageName, R.layout.mira_widget_track_row).apply {
                setTextViewText(R.id.widget_row_title, item.title)
                setTextViewText(R.id.widget_row_subtitle, item.subtitle)
                val fill = Intent().putExtra(MiraPlayerWidgetProvider.EXTRA_TRACK_ID, item.id)
                    .putExtra(MiraPlayerWidgetProvider.EXTRA_PLAYLIST, item.playlist)
                setOnClickFillInIntent(R.id.widget_track_row, fill)
            }
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = rows.getOrNull(position)?.let { if (it.id > 0) it.id else it.playlist.hashCode().toLong() } ?: position.toLong()
        override fun hasStableIds() = true
        override fun onDestroy() { rows = emptyList() }
    }
}

class MiraWidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(MiraPlayerWidgetProvider.PREFS, Context.MODE_PRIVATE)
        when (intent.action) {
            MiraPlayerWidgetProvider.ACTION_TAB_PREV, MiraPlayerWidgetProvider.ACTION_TAB_NEXT -> {
                val current = prefs.getString(MiraPlayerWidgetProvider.TAB_KEY, "music") ?: "music"
                val index = listOf("quran", "music", "lists").indexOf(current).coerceAtLeast(0)
                val next = if (intent.action == MiraPlayerWidgetProvider.ACTION_TAB_NEXT) (index + 1) % 3 else (index + 2) % 3
                prefs.edit().putString(MiraPlayerWidgetProvider.TAB_KEY, listOf("quran", "music", "lists")[next]).apply()
                MiraPlayerWidgetProvider.updateAll(context)
            }
            MiraPlayerWidgetProvider.ACTION_CONTROL, MiraPlayerWidgetProvider.ACTION_TRACK -> {
                val pendingResult = goAsync()
                connectAndAct(context, intent, pendingResult)
            }
        }
    }

    private fun connectAndAct(context: Context, intent: Intent, pendingResult: PendingResult) {
        // Use the application context: a manifest BroadcastReceiver context must not bind to services.
        val appContext = context.applicationContext
        val future = try {
            val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
            MediaController.Builder(appContext, token).buildAsync()
        } catch (error: Exception) {
            Log.e("MiraWidget", "Unable to create MediaController from widget action", error)
            pendingResult.finish()
            return
        }
        future.addListener({
            try {
                val controller = future.get()
                if (intent.action == MiraPlayerWidgetProvider.ACTION_CONTROL) {
                    when (intent.getStringExtra(MiraPlayerWidgetProvider.EXTRA_CONTROL)) {
                        "previous" -> if (controller.mediaItemCount > 0) controller.seekToPreviousMediaItem()
                        "next" -> if (controller.mediaItemCount > 0) controller.seekToNextMediaItem()
                        else -> {
                            if (controller.playWhenReady) controller.pause()
                            else if (controller.mediaItemCount > 0) {
                                if (controller.playbackState == androidx.media3.common.Player.STATE_IDLE) controller.prepare()
                                controller.play()
                            } else {
                                val lastId = appContext.getSharedPreferences(MiraPlayerWidgetProvider.PREFS, Context.MODE_PRIVATE).getLong("last_track_id", -1L)
                                val fallback = Intent(intent).setAction(MiraPlayerWidgetProvider.ACTION_TRACK).putExtra(MiraPlayerWidgetProvider.EXTRA_TRACK_ID, lastId).putExtra("restore_position", true)
                                // Reuse this connection and resolve the queue below.
                                playWidgetQueue(appContext, fallback, controller)
                            }
                        }
                    }
                } else {
                    playWidgetQueue(appContext, intent, controller)
                }
                // PlaybackService owns playback state; controller state may still be asynchronous.
                MiraPlayerWidgetProvider.updateAll(appContext)
            } catch (error: Exception) {
                Log.e("MiraWidget", "Widget media action failed", error)
            } finally {
                // Keep the connection alive while Media3 resolves and dispatches the queue.
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    runCatching { MediaController.releaseFuture(future) }
                    pendingResult.finish()
                }, 1500L)
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(appContext))
    }

    private fun playWidgetQueue(context: Context, intent: Intent, controller: MediaController) {
        val prefs = context.getSharedPreferences(MiraPlayerWidgetProvider.PREFS, Context.MODE_PRIVATE)
        val selectedId = intent.getLongExtra(MiraPlayerWidgetProvider.EXTRA_TRACK_ID, -1L)
        val playlistName = intent.getStringExtra(MiraPlayerWidgetProvider.EXTRA_PLAYLIST).orEmpty()
        val cache = JSONArray(prefs.getString("library_cache_v1", "[]") ?: "[]")
        val tracks = buildList {
            for (i in 0 until cache.length()) {
                val obj = cache.optJSONObject(i) ?: continue
                val id = obj.optLong("id")
                add(WidgetTrack(id, obj.optString("title", "Audio"), obj.optString("artist", ""), obj.optLong("duration"), obj.optBoolean("quran")))
            }
        }
        val listsJson = JSONObject(prefs.getString("lists", "{}") ?: "{}")
        val queueIds = if (playlistName.isNotBlank()) {
            val ids = listsJson.optJSONArray(playlistName) ?: JSONArray()
            (0 until ids.length()).map { ids.optLong(it) }
        } else {
            val tab = prefs.getString(MiraPlayerWidgetProvider.TAB_KEY, "music") ?: "music"
            val overrides = JSONObject(prefs.getString("category_overrides", "{}") ?: "{}")
            tracks.filter { track ->
                val quran = if (overrides.has(track.id.toString())) overrides.optBoolean(track.id.toString()) else track.quran
                (tab == "quran") == quran
            }.map { it.id }
        }
        // Ignore invalid or stale IDs before handing the queue to Media3.
        val queue = widgetQueue(queueIds, tracks.associateBy { it.id }, selectedId)
        val selectedIndex = queue.indexOfFirst { it.id == selectedId }
        if (queue.isNotEmpty()) {
            val startIndex = selectedIndex.takeIf { it >= 0 } ?: 0
            val mediaItems = queue.map { track ->
                MediaItem.Builder()
                    .setMediaId("mmplayer_track:" + track.id)
                    .setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, track.id))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(track.title)
                            .setArtist(track.artist)
                            .build()
                    )
                    .build()
            }
            val restore = intent.getBooleanExtra("restore_position", false) && queue[startIndex].id == selectedId
            val startPosition = if (restore) prefs.getLong("last_position_ms", 0L).coerceIn(0L, queue[startIndex].duration.coerceAtLeast(0L)) else 0L
            controller.setMediaItems(mediaItems, startIndex, startPosition)
            controller.prepare()
            controller.play()
            prefs.edit()
                .putLong("last_track_id", queue[startIndex].id)
                .putLong("last_position_ms", startPosition)
                .apply()
        }
    }

    private data class WidgetTrack(val id: Long, val title: String, val artist: String, val duration: Long, val quran: Boolean)
}
