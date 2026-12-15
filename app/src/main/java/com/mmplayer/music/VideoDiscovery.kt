package com.mmplayer.music

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class VideoShelf(val arabic: String, val english: String) {
    ALL("كل الفيديوهات", "All videos"),
    CONTINUE("متابعة المشاهدة", "Continue watching"),
    PLAYED("آخر الفيديوهات المشغّلة", "Recently played videos"),
    ADDED("الفيديوهات المضافة حديثاً", "Recently added videos"),
    POPULAR("الفيديوهات الأكثر تشغيلًا", "Most played videos"),
    FAVORITES("الفيديوهات المفضلة", "Favorite videos"),
    MIX("مزيج الفيديو الذكي", "Smart video mix"),
    SERIES("المسلسلات", "Series");

    fun title(ar: Boolean) = if (ar) arabic else english
}

internal data class VideoPlayStat(val count: Int, val lastPlayed: Long)

private fun SharedPreferences.videoPlayStats() = all.mapNotNull { (uri, raw) ->
    val fields = (raw as? String)?.split(':', limit = 2) ?: return@mapNotNull null
    val count = fields.getOrNull(0)?.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
    val time = fields.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
    uri to VideoPlayStat(count, time)
}.toMap()

internal fun Context.recordVideoPlay(uri: String) {
    val storage = getSharedPreferences("mira_video_play_stats", Context.MODE_PRIVATE)
    val count = storage.getString(uri, null)?.substringBefore(':')?.toIntOrNull()?.coerceIn(0, Int.MAX_VALUE - 1) ?: 0
    storage.edit().putString(uri, "${count + 1}:${System.currentTimeMillis()}").apply()
}

internal fun rankVideoUris(
    newestFirst: List<String>,
    shelf: VideoShelf,
    statistics: Map<String, VideoPlayStat>,
    favorites: Set<String> = emptySet(),
    resumable: Set<String> = emptySet(),
): List<String> {
    val recency = compareByDescending<String> { statistics[it]?.lastPlayed ?: 0L }
    val popularity = compareByDescending<String> { statistics[it]?.count ?: 0 }.then(recency)
    return when (shelf) {
        VideoShelf.ALL, VideoShelf.ADDED, VideoShelf.SERIES -> newestFirst
        VideoShelf.CONTINUE -> newestFirst.filter { it in resumable }.sortedWith(recency)
        VideoShelf.PLAYED -> newestFirst.filter { it in statistics }.sortedWith(recency)
        VideoShelf.POPULAR -> newestFirst.filter { it in statistics }.sortedWith(popularity)
        VideoShelf.FAVORITES -> newestFirst.filter { it in favorites }
        VideoShelf.MIX -> newestFirst.sortedWith(compareByDescending<String> { it in favorites }.then(popularity))
    }
}

internal fun orderVideoShelf(
    videos: List<DeviceVideo>,
    shelf: VideoShelf,
    stats: Map<String, VideoPlayStat>,
    favorites: Set<String>,
    checkpoints: Map<String, Long>,
): List<DeviceVideo> {
    if (shelf == VideoShelf.ALL || shelf == VideoShelf.ADDED) return videos
    val byUri = videos.associateBy { it.uri.toString() }
    val resumable = if (shelf == VideoShelf.CONTINUE) byUri.filter { (uri, video) ->
        val saved = checkpoints[videoResumeKey(uri)] ?: 0L
        saved > 0 && (video.duration <= 0 || saved < video.duration)
    }.keys else emptySet()
    return rankVideoUris(byUri.keys.toList(), shelf, stats, favorites, resumable).mapNotNull(byUri::get)
}

internal fun videoReadPermission(): String = if (Build.VERSION.SDK_INT >= 33)
    Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE

internal fun Context.canReadVideos(): Boolean =
    checkSelfPermission(videoReadPermission()) == PackageManager.PERMISSION_GRANTED ||
        (Build.VERSION.SDK_INT >= 34 && checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED)

@Composable
internal fun <T> rememberVideoPreference(prefs: SharedPreferences, read: SharedPreferences.() -> T): State<T> {
    val latestRead by rememberUpdatedState(read)
    val state = remember(prefs) { mutableStateOf(prefs.read()) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> state.value = prefs.latestRead() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        state.value = prefs.latestRead()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

@Composable
internal fun rememberVideoStats(): State<Map<String, VideoPlayStat>> {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.getSharedPreferences("mira_video_play_stats", Context.MODE_PRIVATE) }
    return rememberVideoPreference(prefs) { videoPlayStats() }
}

@Composable
internal fun rememberHomeVideos(): State<List<DeviceVideo>> {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val owner = ctx as? LifecycleOwner
    DisposableEffect(owner) {
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) { refresh++ }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    val granted = remember(ctx, refresh) { ctx.canReadVideos() }
    DisposableEffect(ctx, granted) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { refresh++ }
        }
        val registered = granted && runCatching {
            ctx.contentResolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer)
        }.isSuccess
        onDispose { if (registered) runCatching { ctx.contentResolver.unregisterContentObserver(observer) } }
    }
    return produceState<List<DeviceVideo>>(emptyList(), ctx, granted, refresh) {
        if (!granted) value = emptyList()
        else value = withContext(Dispatchers.IO) {
            try { listVideos(ctx) } catch (e: CancellationException) { throw e } catch (_: Exception) { emptyList() }
        }
    }
}
