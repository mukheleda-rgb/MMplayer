package com.mmplayer.music

import android.Manifest
import android.app.Activity
import android.app.RecoverableSecurityException
import android.media.audiofx.Equalizer
import android.provider.OpenableColumns
import android.content.ContentUris
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.*
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import coil.compose.AsyncImage
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import coil.ImageLoader
import coil.Coil
import coil.disk.DiskCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class Track(val id: Long, val title: String, val artist: String, val uri: Uri, val duration: Long, val quran: Boolean, val album: Long, val size: Long, val added: Long, val path: String, val albumName: String = "", val customCover: Uri? = null) {
    val cover: Uri? get() = customCover ?: if (album > 0) Uri.parse("content://media/external/audio/albumart/" + album) else null
}
data class AppTheme(val name: String, val accent: Color, val bg: Color, val panel: Color, val second: Color) { val primaryText: Color get() = if (bg == Color(0xFFF3F5F8)) Color(0xFF17202A) else Color.White; val secondaryText: Color get() = if (bg == Color(0xFFF3F5F8)) Color(0xFF5D6875) else Color(0xFFB8C0CC) }
private val appThemes = listOf(
    AppTheme("Midnight Mint", Color(0xFF72E0C0), Color(0xFF10131A), Color(0xFF202733), Color(0xFFB6A0FF)),
    AppTheme("Ocean Blue", Color(0xFF63B8FF), Color(0xFF081522), Color(0xFF14283A), Color(0xFF8BD8FF)),
    AppTheme("Royal Purple", Color(0xFFC3A0FF), Color(0xFF140F20), Color(0xFF261C38), Color(0xFF8D79FF)),
    AppTheme("Sunset", Color(0xFFFFA36C), Color(0xFF1C1112), Color(0xFF302020), Color(0xFFFFD08A)),
    AppTheme("Emerald", Color(0xFF64D99B), Color(0xFF0C1914), Color(0xFF1A3025), Color(0xFFA2F0C2)),
    AppTheme("Rose", Color(0xFFFF8FAE), Color(0xFF1D1018), Color(0xFF321D2A), Color(0xFFFFC1D2)),
    AppTheme("Graphite", Color(0xFFE0E0E0), Color(0xFF111111), Color(0xFF252525), Color(0xFFAAAAAA)),
    AppTheme("Amber", Color(0xFFFFC45C), Color(0xFF1B160B), Color(0xFF302714), Color(0xFFFFE0A0)),
    AppTheme("Arctic", Color(0xFF8DE8E8), Color(0xFF0B171A), Color(0xFF193034), Color(0xFFB6F5F5)),
    AppTheme("Neon", Color(0xFFB6FF4A), Color(0xFF10140A), Color(0xFF242D16), Color(0xFFE0FF9C))
)

class MainActivity : ComponentActivity() {
    private lateinit var player: MediaController
    private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private var tracks by mutableStateOf(listOf<Track>())
    private var current by mutableStateOf<Track?>(null)
    private var playing by mutableStateOf(false)
    private var activeQueue by mutableStateOf(listOf<Track>())
    private var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    private var shuffleEnabled by mutableStateOf(false)
    private var equalizer: Equalizer? = null
    private val currentPositionState = mutableLongStateOf(0L)
    private var currentPositionMs by currentPositionState
    private var equalizerLevels by mutableStateOf(listOf<Int>())
    private var equalizerEnabled by mutableStateOf(false)
    private var equalizerRange by mutableStateOf(-1500..1500)
    private var fadeDurationMs by mutableLongStateOf(0L)
    private var fadeGeneration = 0
    private var libraryMessage by mutableStateOf("")
    private var serviceConnectionError by mutableStateOf("")
    private val libraryExecutor = Executors.newSingleThreadExecutor()
    private val scanGeneration = AtomicInteger(0)
    private lateinit var artworkLoader: ImageLoader
    private var deleteResultCallback: ((Boolean) -> Unit)? = null
    private var legacyDeleteItems: List<Track> = emptyList()
    private var legacyDeleteIndex = 0
    private var waitingLegacyDelete: Pair<List<Track>, (Boolean) -> Unit>? = null
    private var pendingExternalUri: Uri? = null
    private val legacyWritePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val pending = waitingLegacyDelete
        waitingLegacyDelete = null
        if (granted && pending != null) {
            legacyDeleteItems = pending.first
            legacyDeleteIndex = 0
            deleteResultCallback = pending.second
            deleteLegacyNext()
        } else pending?.second?.invoke(false)
    }
    private val deleteLauncher = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val approved = result.resultCode == Activity.RESULT_OK
        if (legacyDeleteItems.isNotEmpty()) {
            if (approved) deleteLegacyNext() else finishLegacyDelete(false)
        } else {
            if (approved) scan()
            deleteResultCallback?.invoke(approved)
            deleteResultCallback = null
        }
    }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) scan() else {
            tracks = emptyList()
            libraryMessage = "يجب السماح بالوصول إلى ملفات الصوت حتى تظهر الموسيقى"
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Render immediately; the playback service may take time to connect.
        setContent {
            MaterialTheme {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (serviceConnectionError.isEmpty()) CircularProgressIndicator()
                        Spacer(Modifier.height(14.dp))
                        Text("MIRA", fontSize = 26.sp, fontWeight = FontWeight.Black)
                        Text(
                            if (serviceConnectionError.isEmpty()) "جارٍ تهيئة مشغل الصوت..." else serviceConnectionError,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        val playbackPrefs = getSharedPreferences("mmplayer", MODE_PRIVATE)
        equalizerEnabled = playbackPrefs.getBoolean("equalizer_enabled", false)
        repeatMode = playbackPrefs.getInt("repeat_mode", Player.REPEAT_MODE_OFF)
            .coerceIn(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ALL)
        shuffleEnabled = playbackPrefs.getBoolean("shuffle_enabled", false)
        pendingExternalUri = externalAudioUri(intent)
        fadeDurationMs = getSharedPreferences("mmplayer", MODE_PRIVATE).getLong("fade_duration_ms", 0L).coerceIn(0L, 8000L)
        tracks = loadCachedTracks()
        if (tracks.isNotEmpty()) libraryMessage = "تم تحميل " + tracks.size + " ملف من الذاكرة المحفوظة"
        artworkLoader = ImageLoader.Builder(applicationContext)
            .diskCache {
                DiskCache.Builder()
                    .directory(File(filesDir, "mmplayer_artwork_cache"))
                    .maxSizeBytes(96L * 1024L * 1024L)
                    .build()
            }
            .build()
        Coil.setImageLoader(artworkLoader)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            if (isFinishing || isDestroyed) return@addListener
            player = try {
                future.get()
            } catch (error: Exception) {
                serviceConnectionError = "تعذر الاتصال بخدمة التشغيل. أغلق التطبيق وافتحه مجدداً.\n" + (error.cause?.localizedMessage ?: error.localizedMessage.orEmpty())
                return@addListener
            }
            serviceConnectionError = ""
            restorePlayerState()
            pendingExternalUri?.let { uri -> pendingExternalUri = null; openExternalAudio(uri) }
            player.addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val mediaId = mediaItem?.mediaId.orEmpty()
                    val trackId = mediaId.removePrefix("mmplayer_track:").toLongOrNull()
                    current = activeQueue.getOrNull(player.currentMediaItemIndex)
                        ?: trackId?.let { id -> tracks.firstOrNull { it.id == id } }
                    current?.let { getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putLong("last_track_id", it.id).apply() }
                    playing = player.isPlaying
                    MiraPlayerWidgetProvider.updateAll(this@MainActivity)
                    if (fadeDurationMs > 0L) {
                        val generation = ++fadeGeneration
                        player.volume = 0f
                        val started = android.os.SystemClock.elapsedRealtime()
                        val fadeHandler = android.os.Handler(mainLooper)
                        val fadeIn = object : Runnable {
                            override fun run() {
                                if (generation != fadeGeneration || isFinishing || isDestroyed) return
                                val fraction = ((android.os.SystemClock.elapsedRealtime() - started).toFloat() / fadeDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                player.volume = fraction
                                if (fraction < 1f) fadeHandler.postDelayed(this, 40L) else player.volume = 1f
                            }
                        }
                        fadeHandler.post(fadeIn)
                    } else player.volume = 1f
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                    getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putBoolean("playing", isPlaying).apply()
                    MiraPlayerWidgetProvider.updateAll(this@MainActivity)
                }
                override fun onRepeatModeChanged(mode: Int) {
                    repeatMode = mode
                    getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putInt("repeat_mode", mode).apply()
                }
                override fun onShuffleModeEnabledChanged(enabled: Boolean) {
                    shuffleEnabled = enabled
                    getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putBoolean("shuffle_enabled", enabled).apply()
                }
            })
            setContent {
                MMApp(tracks, current, playing, activeQueue, { track, queue -> play(track, queue) }, { queue, random -> if (queue.isNotEmpty()) { if (shuffleEnabled != random) toggleShuffle(); play(if (random) queue.random() else queue.first(), queue) } }, { resumeLastTrack() }, { toggle() }, { step(1) }, { step(-1) }, { refreshLibrary() }, libraryMessage, repeatMode, { cycleRepeat() }, shuffleEnabled, { toggleShuffle() }, equalizerEnabled, equalizerLevels, equalizerRange, { updateEqualizerEnabled(it) }, { band, level -> setEqualizerBand(band, level) }, fadeDurationMs, { fadeDurationMs = it.coerceIn(0L, 8000L); getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putLong("fade_duration_ms", fadeDurationMs).apply(); player.volume = 1f }, currentPositionState, { position -> if (player.mediaItemCount > 0) player.seekTo(position.coerceIn(0L, player.duration.coerceAtLeast(0L))) }, { items, done -> requestDeleteTracks(items, done) })
            }
            refreshLibrary()
        }, ContextCompat.getMainExecutor(this))
        // Update progress only while the Activity is visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var lastWidgetRefresh = 0L
                while (isActive) {
                    if (equalizerEnabled && equalizer == null) setupEqualizer()
                    if (::player.isInitialized && player.mediaItemCount > 0) {
                        currentPositionMs = player.currentPosition
                        val now = android.os.SystemClock.elapsedRealtime()
                        if (now - lastWidgetRefresh >= 10_000L) {
                            getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putLong("last_track_id", current?.id ?: -1L).putLong("last_position_ms", currentPositionMs).apply()
                            MiraPlayerWidgetProvider.updateAll(this@MainActivity)
                            lastWidgetRefresh = now
                        }
                        if (fadeDurationMs > 0L && player.isPlaying && player.duration > 0L && player.currentMediaItemIndex < player.mediaItemCount - 1) {
                            val remaining = player.duration - player.currentPosition
                            if (remaining in 1..fadeDurationMs) player.volume = (remaining.toFloat() / fadeDurationMs).coerceIn(0f, 1f)
                        }
                    }
                    delay(500L)
                }
            }
        }
    }

    private fun restorePlayerState() {
        if (!::player.isInitialized) return
        val restored = (0 until player.mediaItemCount).mapNotNull { index ->
            val item = player.getMediaItemAt(index)
            val id = item.mediaId.removePrefix("mmplayer_track:").toLongOrNull()
            val known = id?.let { key -> tracks.firstOrNull { it.id == key } }
            known ?: run {
                val uri = item.localConfiguration?.uri ?: return@mapNotNull null
                val title = item.mediaMetadata.title?.toString() ?: "Audio"
                val artist = item.mediaMetadata.artist?.toString() ?: "Unknown artist"
                Track(id ?: -kotlin.math.abs(uri.toString().hashCode().toLong()) - 1L, title, artist, uri, 0L, false, 0L, 0L, 0L, "")
            }
        }
        if (restored.isNotEmpty()) activeQueue = restored
        current = activeQueue.getOrNull(player.currentMediaItemIndex)
            ?: player.currentMediaItem?.let { item ->
                val id = item.mediaId.removePrefix("mmplayer_track:").toLongOrNull()
                id?.let { key -> tracks.firstOrNull { it.id == key } }
            }
        playing = player.isPlaying
        repeatMode = player.repeatMode
        shuffleEnabled = player.shuffleModeEnabled
        currentPositionMs = player.currentPosition
    }

    @Suppress("DEPRECATION")
    private fun externalAudioUri(source: Intent?): Uri? {
        if (source == null) return null
        return when (source.action) {
            Intent.ACTION_VIEW -> source.data
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= 33) source.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else source.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            else -> null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        externalAudioUri(intent)?.let { uri ->
            if (::player.isInitialized) openExternalAudio(uri) else pendingExternalUri = uri
        }
    }

    private fun openExternalAudio(uri: Uri) {
        try {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            val displayName = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Audio"
            val title = displayName.substringBeforeLast('.', displayName).ifBlank { "Audio" }
            val stableId = -kotlin.math.abs(uri.toString().hashCode().toLong()) - 1L
            val item = Track(stableId, title, "ملف خارجي", uri, 0L, false, 0L, 0L, System.currentTimeMillis() / 1000L, "")
            tracks = (tracks.filterNot { it.id == stableId } + item)
            play(item, listOf(item))
            Toast.makeText(this, "يتم تشغيل الملف من التطبيق الخارجي", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, e.localizedMessage ?: "تعذر فتح الملف الصوتي", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestDeleteTracks(items: List<Track>, onResult: (Boolean) -> Unit) {
        val targets = items.distinctBy { it.id }
        if (targets.isEmpty()) { onResult(false); return }
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                val request = MediaStore.createDeleteRequest(contentResolver, targets.map { it.uri })
                deleteResultCallback = onResult
                deleteLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            } catch (e: Exception) {
                Toast.makeText(this, e.localizedMessage ?: "تعذر طلب حذف الملفات", Toast.LENGTH_LONG).show()
                onResult(false)
            }
        } else if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            waitingLegacyDelete = targets to onResult
            legacyWritePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            legacyDeleteItems = targets
            legacyDeleteIndex = 0
            deleteResultCallback = onResult
            deleteLegacyNext()
        }
    }

    private fun deleteLegacyNext() {
        while (legacyDeleteIndex < legacyDeleteItems.size) {
            try {
                contentResolver.delete(legacyDeleteItems[legacyDeleteIndex].uri, null, null)
                legacyDeleteIndex++
            } catch (e: RecoverableSecurityException) {
                deleteLauncher.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
                return
            } catch (e: Exception) {
                Toast.makeText(this, e.localizedMessage ?: "تعذر حذف الملف من الجهاز", Toast.LENGTH_LONG).show()
                finishLegacyDelete(false)
                return
            }
        }
        finishLegacyDelete(true)
    }

    private fun finishLegacyDelete(success: Boolean) {
        legacyDeleteItems = emptyList()
        legacyDeleteIndex = 0
        if (success) scan()
        deleteResultCallback?.invoke(success)
        deleteResultCallback = null
    }

    private fun refreshLibrary() {
        val p = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED) scan() else permission.launch(p)
    }
    private fun loadCachedTracks(): List<Track> {
        val raw = getSharedPreferences("mmplayer", MODE_PRIVATE).getString("library_cache_v1", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    val id = item.getLong("id")
                    add(Track(
                        id, item.optString("title", "Unknown"), item.optString("artist", "Unknown artist"),
                        ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                        item.optLong("duration"), item.optBoolean("quran"),
                        item.optLong("album"), item.optLong("size"), item.optLong("added"), item.optString("path"), item.optString("albumName"), item.optString("customCover").takeIf { it.isNotBlank() }?.let(Uri::parse)
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveCachedTracks(items: List<Track>) {
        val array = JSONArray()
        items.forEach { t ->
            array.put(JSONObject().apply {
                put("id", t.id); put("title", t.title); put("artist", t.artist)
                put("duration", t.duration); put("quran", t.quran); put("album", t.album)
                put("size", t.size); put("added", t.added); put("path", t.path); put("albumName", t.albumName); put("customCover", t.customCover?.toString() ?: "")
            })
        }
        getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putString("library_cache_v1", array.toString()).apply()
    }

    private fun preloadArtwork(items: List<Track>) {
        if (!::artworkLoader.isInitialized) return
        // Warm only a small initial batch; loading every album cover at once can
        // create unnecessary disk I/O and memory pressure on large libraries.
        items.asSequence().mapNotNull { it.cover }.distinct().take(24).forEach { cover ->
            artworkLoader.enqueue(
                ImageRequest.Builder(applicationContext)
                    .data(cover)
                    .size(256, 256)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            )
        }
    }

    private fun scan() {
        val generation = scanGeneration.incrementAndGet()
        libraryExecutor.execute {
            // Ignore queued scans that have already been superseded by a newer refresh.
            if (generation != scanGeneration.get()) return@execute
            val u = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val cols = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.DATA)
            val found = mutableListOf<Track>()
            try {
                contentResolver.query(u, cols, null, null, MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC")?.use { c: Cursor ->
                    val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                    val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                    while (c.moveToNext()) {
                        if (generation != scanGeneration.get()) return@execute
                        val id = c.getLong(idCol)
                        val title = c.getString(titleCol) ?: "Unknown"
                        val artist = c.getString(artistCol) ?: "Unknown artist"
                        val q = (title + " " + artist).contains(Regex("quran|قرآن|قران|سورة|سوره|تلاوة|تلاوه|عبدالباسط|مشاري|السديس|العفاسي", RegexOption.IGNORE_CASE))
                        found.add(Track(id, title, artist, ContentUris.withAppendedId(u, id), c.getLong(durationCol), q, c.getLong(albumCol), c.getLong(sizeCol), c.getLong(addedCol), c.getString(pathCol) ?: ""))
                    }
                }
                if (generation != scanGeneration.get()) return@execute
                saveCachedTracks(found)
                preloadArtwork(found)
                runOnUiThread {
                    if (generation != scanGeneration.get() || isFinishing || isDestroyed) return@runOnUiThread
                    tracks = found
                    libraryMessage = if (found.isEmpty()) "لم يتم العثور على ملفات صوتية. تأكد من وجود ملفات موسيقى في الهاتف." else "تم فحص وحفظ " + found.size + " ملف"
                }
            } catch (e: SecurityException) {
                runOnUiThread {
                    if (generation != scanGeneration.get() || isFinishing || isDestroyed) return@runOnUiThread
                    if (tracks.isEmpty()) tracks = emptyList()
                    libraryMessage = "لا توجد صلاحية للوصول إلى ملفات الصوت. اضغط تحديث واسمح بالوصول."
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (generation != scanGeneration.get() || isFinishing || isDestroyed) return@runOnUiThread
                    libraryMessage = "تعذر فحص ملفات الصوت: " + (e.localizedMessage ?: "خطأ غير معروف")
                }
            }
        }
    }
    private fun play(t: Track, requestedQueue: List<Track>) {
        if (!::player.isInitialized) return
        val queue = requestedQueue.distinctBy { it.id }.ifEmpty { listOf(t) }
        val index = queue.indexOfFirst { it.id == t.id }.coerceAtLeast(0)
        activeQueue = queue
        player.setMediaItems(queue.map { track -> MediaItem.Builder().setMediaId("mmplayer_track:" + track.id).setUri(track.uri).setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).apply { track.cover?.let { setArtworkUri(it) } }.build()).build() }, index, 0L)
        player.repeatMode = repeatMode
        player.shuffleModeEnabled = shuffleEnabled
        player.prepare()
        player.play()
        current = t
        playing = true
        setupEqualizer()
    }
    private fun resumeLastTrack() {
        if (!::player.isInitialized) return
        val prefs = getSharedPreferences("mmplayer", MODE_PRIVATE)
        val lastId = prefs.getLong("last_track_id", -1L)
        val track = tracks.firstOrNull { it.id == lastId } ?: return
        val queue = tracks.filter { it.quran == track.quran }.distinctBy { it.id }.ifEmpty { listOf(track) }
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val savedPosition = prefs.getLong("last_position_ms", 0L).coerceAtLeast(0L)
        val position = if (track.duration > 0L) savedPosition.coerceAtMost((track.duration - 1000L).coerceAtLeast(0L)) else savedPosition
        activeQueue = queue
        player.setMediaItems(
            queue.map { item -> MediaItem.Builder().setMediaId("mmplayer_track:" + item.id).setUri(item.uri).setMediaMetadata(
                MediaMetadata.Builder().setTitle(item.title).setArtist(item.artist)
                    .apply { item.cover?.let { setArtworkUri(it) } }.build()
            ).build() },
            index,
            position
        )
        player.repeatMode = repeatMode
        player.shuffleModeEnabled = shuffleEnabled
        player.prepare()
        player.play()
        current = track
        playing = true
        setupEqualizer()
    }
    private fun toggle() { if (!::player.isInitialized) return; if (player.isPlaying) player.pause() else if (current != null) player.play() }
    private fun step(d: Int) {
        if (::player.isInitialized && player.mediaItemCount > 0) {
            if (d > 0) player.seekToNextMediaItem() else player.seekToPreviousMediaItem()
        }
    }
    private fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = repeatMode
        getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putInt("repeat_mode", repeatMode).apply()
    }
    private fun toggleShuffle() {
        shuffleEnabled = !shuffleEnabled
        player.shuffleModeEnabled = shuffleEnabled
        getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putBoolean("shuffle_enabled", shuffleEnabled).apply()
    }
    private fun setupEqualizer() {
        if (equalizer != null || PlaybackService.audioSessionId == 0) return
        try {
            val eq = Equalizer(0, PlaybackService.audioSessionId)
            val range = eq.bandLevelRange
            equalizerRange = range[0].toInt()..range[1].toInt()
            equalizerLevels = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()).toInt() }
            val savedLevels = runCatching {
                val json = JSONArray(getSharedPreferences("mmplayer", MODE_PRIVATE).getString("equalizer_levels", "[]") ?: "[]")
                (0 until json.length()).map { json.getInt(it) }
            }.getOrDefault(emptyList())
            (0 until eq.numberOfBands.toInt()).forEach { band ->
                savedLevels.getOrNull(band)?.let { level -> eq.setBandLevel(band.toShort(), level.coerceIn(range[0].toInt(), range[1].toInt()).toShort()) }
            }
            equalizerLevels = (0 until eq.numberOfBands.toInt()).map { eq.getBandLevel(it.toShort()).toInt() }
            eq.enabled = equalizerEnabled
            equalizer = eq
        } catch (_: Exception) { equalizer = null }
    }
    private fun updateEqualizerEnabled(enabled: Boolean) {
        setupEqualizer()
        equalizerEnabled = enabled
        getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putBoolean("equalizer_enabled", enabled).apply()
        try { equalizer?.enabled = enabled } catch (_: Exception) { }
    }
    private fun setEqualizerBand(band: Int, level: Int) {
        try {
            equalizer?.setBandLevel(band.toShort(), level.toShort())
            equalizerLevels = equalizerLevels.toMutableList().also { if (band in it.indices) it[band] = level }
            getSharedPreferences("mmplayer", MODE_PRIVATE).edit().putString("equalizer_levels", JSONArray(equalizerLevels).toString()).apply()
        } catch (_: Exception) { }
    }
    override fun onPause() {
        super.onPause()
        if (::player.isInitialized && current != null && player.mediaItemCount > 0) getSharedPreferences("mmplayer", 0).edit().putLong("last_track_id", current!!.id).putLong("last_position_ms", player.currentPosition).apply()
        MiraPlayerWidgetProvider.updateAll(this)
    }
    override fun onDestroy() { equalizer?.release(); controllerFuture?.let { MediaController.releaseFuture(it) }; controllerFuture = null; super.onDestroy() }
}
@Composable
private fun GlowingSectionTitle(title: String, th: AppTheme, modifier: Modifier = Modifier, fontFamily: androidx.compose.ui.text.font.FontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif) {
    val transition = rememberInfiniteTransition(label = "sectionTitleGlow")
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Reverse),
        label = "sectionTitleGlowAlpha"
    )
    Box(modifier.height(58.dp), contentAlignment = Alignment.CenterStart) {
        Text(
            title,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = fontFamily,
                brush = Brush.linearGradient(listOf(th.accent, th.second, th.accent)),
                shadow = androidx.compose.ui.graphics.Shadow(
                    color = th.accent.copy(alpha = glow * 0.72f),
                    blurRadius = 17f
                )
            ),
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun time(ms: Long) = String.format(Locale.getDefault(), "%d:%02d", ms / 60000, (ms / 1000) % 60)
private fun sizeText(n: Long) = if (n >= 1048576) String.format(Locale.US, "%.1f MB", n / 1048576.0) else String.format(Locale.US, "%.0f KB", n / 1024.0)
private fun getLists(c: Context): Map<String, List<Long>> = try {
    val j = JSONObject(c.getSharedPreferences("mmplayer", 0).getString("lists", "{}") ?: "{}")
    buildMap { j.keys().forEach { k -> val a = j.getJSONArray(k); put(k, (0 until a.length()).map { a.getLong(it) }) } }
} catch (_: Exception) { emptyMap() }
private fun putLists(c: Context, m: Map<String, List<Long>>) { val j = JSONObject(); m.forEach { (k, v) -> j.put(k, JSONArray(v)) }; c.getSharedPreferences("mmplayer", 0).edit().putString("lists", j.toString()).apply() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MMApp(tracks: List<Track>, current: Track?, playing: Boolean, playerQueue: List<Track>, play: (Track, List<Track>) -> Unit, playPlaylist: (List<Track>, Boolean) -> Unit, resumeLast: () -> Unit, toggle: () -> Unit, next: () -> Unit, previous: () -> Unit, refresh: () -> Unit, libraryMessage: String, repeatMode: Int, cycleRepeat: () -> Unit, shuffleEnabled: Boolean, toggleShuffle: () -> Unit, equalizerEnabled: Boolean, equalizerLevels: List<Int>, equalizerRange: IntRange, setEqualizerEnabled: (Boolean) -> Unit, setEqualizerBand: (Int, Int) -> Unit, fadeDurationMs: Long, setFadeDuration: (Long) -> Unit, currentPositionMs: State<Long>, seekTo: (Long) -> Unit, deleteTracks: (List<Track>, (Boolean) -> Unit) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("mmplayer", 0) }
    var lang by remember { mutableStateOf(prefs.getString("lang", "ar") ?: "ar") }
    var themeNo by remember { mutableIntStateOf(prefs.getInt("theme", 0).coerceIn(0, 9)) }
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "dark") ?: "dark") }
    var libraryLayout by remember { mutableStateOf((prefs.getString("library_layout", "grid") ?: "grid").let { if (it == "free") "grid" else it }) }
    LaunchedEffect(Unit) { if (!prefs.getBoolean("default_cards_layout_v1", false)) { libraryLayout = "grid"; prefs.edit().putString("library_layout", "grid").putBoolean("default_cards_layout_v1", true).apply() } }
    var artworkShape by remember { mutableStateOf(prefs.getString("artwork_shape", "square") ?: "square") }
    var gridCardAlpha by remember { mutableFloatStateOf(prefs.getFloat("grid_card_alpha", 0.78f).coerceIn(0.10f, 1f)) }
    var cardTransparencyEnabled by remember { mutableStateOf(prefs.getBoolean("card_transparency_enabled", false)) }
    var brandEffect by remember { mutableStateOf(prefs.getString("mira_brand_effect", "aurora") ?: "aurora") }
    var appFontChoice by remember { mutableStateOf(prefs.getString("app_font_choice", "default") ?: "default") }
    var customFontFamily by remember { mutableStateOf<androidx.compose.ui.text.font.FontFamily?>(null) }
    LaunchedEffect(Unit) { val file = java.io.File(ctx.filesDir, "mira_custom_font"); if (file.exists()) customFontFamily = runCatching { androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.createFromFile(file)) }.getOrNull() }
    val selectedAppFontFamily = when (appFontChoice) {
        "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
        "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
        "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
        "custom" -> customFontFamily ?: androidx.compose.ui.text.font.FontFamily.SansSerif
        "condensed" -> androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL))
        else -> androidx.compose.ui.text.font.FontFamily.SansSerif
    }
    var gridCardColorMode by remember { mutableStateOf(prefs.getString("grid_card_color_mode", "background") ?: "background") }
    var gridCardCustomColor by remember { mutableLongStateOf(prefs.getLong("grid_card_custom_color", 0xFF294052L)) }
    var selectedTrackIds by remember { mutableStateOf(setOf<Long>()) }
    var selectionMode by remember { mutableStateOf(false) }
    LaunchedEffect(selectedTrackIds) { if (selectedTrackIds.isEmpty()) selectionMode = false }
    var tab by remember { mutableStateOf("home") }
    var expanded by remember { mutableStateOf(false) }
    var miniDragX by remember { mutableFloatStateOf(0f) }
    var miniDragY by remember { mutableFloatStateOf(0f) }
    val miniOffsetX by animateFloatAsState(miniDragX, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "mini-player-drag-x")
    val miniOffsetY by animateFloatAsState(miniDragY, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "mini-player-drag-y")
    var search by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("manual") }
    var lists by remember { mutableStateOf(getLists(ctx)) }
    var activeList by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Track?>(null) }
    var deleteTargets by remember { mutableStateOf<List<Track>>(emptyList()) }
    var pendingDeletePlaylist by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var addTracksToList by remember { mutableStateOf(setOf<Long>()) }
    var addTrackSearch by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    var equalizerDialog by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf(runCatching { val a = JSONArray(prefs.getString("manual_order", "[]") ?: "[]"); (0 until a.length()).map { a.getLong(it) } }.getOrDefault(emptyList())) }
    var categoryOverrides by remember { mutableStateOf(runCatching { val j = JSONObject(prefs.getString("category_overrides", "{}") ?: "{}"); buildMap<Long, Boolean> { j.keys().forEach { put(it.toLong(), j.getBoolean(it)) } } }.getOrDefault(emptyMap())) }
    var playCounts by remember { mutableStateOf(runCatching { val j = JSONObject(prefs.getString("play_counts", "{}") ?: "{}"); buildMap<Long, Int> { j.keys().forEach { put(it.toLong(), j.getInt(it)) } } }.getOrDefault(emptyMap())) }
    var favoriteIds by remember { mutableStateOf(runCatching { val a = JSONArray(prefs.getString("favorite_ids", "[]") ?: "[]"); (0 until a.length()).map { a.getLong(it) }.toSet() }.getOrDefault(emptySet())) }
    var recentlyPlayedIds by remember { mutableStateOf(runCatching { val a = JSONArray(prefs.getString("recently_played_ids", "[]") ?: "[]"); (0 until a.length()).map { a.getLong(it) } }.getOrDefault(emptyList())) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var quranReciter by remember { mutableStateOf("") }
    LaunchedEffect(current?.id) { current?.let { t ->
        playCounts = playCounts + (t.id to ((playCounts[t.id] ?: 0) + 1))
        recentlyPlayedIds = (listOf(t.id) + recentlyPlayedIds.filterNot { it == t.id }).take(50)
        prefs.edit().putString("recently_played_ids", JSONArray(recentlyPlayedIds).toString()).apply()
        val j = JSONObject(); playCounts.forEach { (id, n) -> j.put(id.toString(), n) }
        val editor = prefs.edit().putString("play_counts", j.toString()).putLong("last_track_id", t.id)
        if (t.quran) editor.putLong("last_quran_track_id", t.id)
        editor.apply()
    } }
    var hiddenFoldersMusic by remember { mutableStateOf(runCatching { val a = JSONArray(prefs.getString("hidden_folders_music", prefs.getString("hidden_folders", "[]")) ?: "[]"); (0 until a.length()).map { a.getString(it) }.toSet() }.getOrDefault(emptySet())) }
    var hiddenFoldersQuran by remember { mutableStateOf(runCatching { val a = JSONArray(prefs.getString("hidden_folders_quran", prefs.getString("hidden_folders", "[]")) ?: "[]"); (0 until a.length()).map { a.getString(it) }.toSet() }.getOrDefault(emptySet())) }
    var showFoldersDialog by remember { mutableStateOf(false) }
    var folderDialogTab by remember { mutableStateOf("music") }
    var selectedFolder by remember { mutableStateOf("") }
    var editingTrack by remember { mutableStateOf<Track?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editArtist by remember { mutableStateOf("") }
    var editAlbum by remember { mutableStateOf("") }
    var editCover by remember { mutableStateOf<Uri?>(null) }
    var metadataEdits by remember { mutableStateOf(runCatching { val j = JSONObject(prefs.getString("track_metadata_edits", "{}") ?: "{}"); buildMap<Long, JSONObject> { j.keys().forEach { put(it.toLong(), j.getJSONObject(it)) } } }.getOrDefault(emptyMap())) }
    val editCoverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) { runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }; editCover = uri } }
    var settingsSection by remember { mutableStateOf("") }
    var playerSettingsDialog by remember { mutableStateOf(false) }
    var playerEffect by remember { mutableStateOf(prefs.getString("player_effect", "glow") ?: "glow") }
    var playerTheme by remember { mutableStateOf(prefs.getString("player_theme", "3d") ?: "3d") }
    var playerTitleEffect by remember { mutableStateOf(prefs.getString("player_title_effect", "edges")?.let { if (it == "none" || it == "gold" || it == "edges") it else "edges" } ?: "edges") }
    var playerBackgroundImage by remember { mutableStateOf(prefs.getString("player_background_image", "") ?: "") }
    var addTrackCategory by remember { mutableStateOf("music") }
    var addTrackSort by remember { mutableStateOf("date") }
    LaunchedEffect(Unit) { if (!prefs.getBoolean("player_theme_default_3d_v1", false)) { playerTheme = "3d"; prefs.edit().putString("player_theme", "3d").putBoolean("player_theme_default_3d_v1", true).apply() } }
    var swipeTabsEnabled by remember { mutableStateOf(true) }
    var backgroundMode by remember { mutableStateOf((prefs.getString("background_mode", "per_tab") ?: "per_tab").let { if (it == "continuous") "panoramic" else it }) }
    var globalBackground by remember { mutableStateOf(prefs.getString("global_background", "") ?: "") }
    var panoramaVerticalPosition by remember { mutableFloatStateOf(prefs.getFloat("panorama_vertical_position", 0.5f).coerceIn(0f, 1f)) }
    var globalBackgroundDim by remember { mutableFloatStateOf(prefs.getFloat("global_background_dim", 0.68f).coerceIn(0f, 0.96f)) }
    var globalBackgroundBlur by remember { mutableFloatStateOf(prefs.getFloat("global_background_blur", 0f).coerceIn(0f, 24f)) }
    var backgroundPickerTab by remember { mutableStateOf("home") }
    val tabKeys = listOf("home", "music", "quran", "lists", "settings")
    val pagerState = rememberPagerState(initialPage = tabKeys.indexOf(if (tab == "playlist") "lists" else tab).coerceAtLeast(0), pageCount = { tabKeys.size })
    LaunchedEffect(tab) { val mappedTab = when (tab) { "playlist" -> "lists"; "most", "recent" -> "home"; else -> tab }; val page = tabKeys.indexOf(mappedTab).coerceAtLeast(0); if (pagerState.currentPage != page) pagerState.animateScrollToPage(page) }
    LaunchedEffect(pagerState.settledPage) { val pageTab = tabKeys[pagerState.settledPage.coerceIn(tabKeys.indices)]; if (!((tab == "playlist" && pageTab == "lists") || (tab in listOf("most", "recent") && pageTab == "home"))) tab = pageTab }
    val tabBackgrounds = remember { mutableStateMapOf<String, String>().apply { tabKeys.forEach { put(it, prefs.getString("bg_" + it, "") ?: "") } } }
    val tabDim = remember { mutableStateMapOf<String, Float>().apply { tabKeys.forEach { val saved = prefs.getFloat("dim_" + it, 0.68f); put(it, if (saved < 0.55f) 0.68f else saved) } } }
    val tabBlur = remember { mutableStateMapOf<String, Float>().apply { tabKeys.forEach { put(it, prefs.getFloat("blur_" + it, 0f)) } } }
    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (backgroundPickerTab == "global") {
                globalBackground = uri.toString()
                prefs.edit().putString("global_background", uri.toString()).apply()
            } else {
                tabBackgrounds[backgroundPickerTab] = uri.toString()
                prefs.edit().putString("bg_" + backgroundPickerTab, uri.toString()).apply()
            }
        } catch (_: Exception) { Toast.makeText(ctx, "تعذر حفظ الصورة", Toast.LENGTH_SHORT).show() }
    }
    val playerBackgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            playerBackgroundImage = uri.toString()
            prefs.edit().putString("player_background_image", playerBackgroundImage).apply()
        }.onFailure { Toast.makeText(ctx, "تعذر حفظ خلفية المشغل", Toast.LENGTH_SHORT).show() }
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            val file = java.io.File(ctx.filesDir, "mira_custom_font")
            ctx.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { output -> input.copyTo(output) } }
                ?: throw IllegalStateException("Unable to read font")
            customFontFamily = androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.createFromFile(file))
            appFontChoice = "custom"
            prefs.edit().putString("app_font_choice", "custom").apply()
            Toast.makeText(ctx, "تم استيراد الخط", Toast.LENGTH_SHORT).show()
        }.onFailure { Toast.makeText(ctx, "تعذر استيراد الخط", Toast.LENGTH_SHORT).show() }
    }
    val folderCounts = remember(tracks) { tracks.groupingBy { it.path.substringBeforeLast('/', "").ifBlank { "Unknown folder" } }.eachCount().toSortedMap() }
    val visibleTracks = remember(tracks, categoryOverrides, metadataEdits) { tracks.map { original ->
        val t = categoryOverrides[original.id]?.let { original.copy(quran = it) } ?: original
        val edit = metadataEdits[t.id]
        if (edit == null) t else t.copy(title = edit.optString("title", t.title), artist = edit.optString("artist", t.artist), albumName = edit.optString("album", t.albumName), customCover = edit.optString("cover").takeIf { it.isNotBlank() }?.let(Uri::parse) ?: t.customCover)
    } }
    val darkMode = when (themeMode) { "light" -> false; "system" -> isSystemInDarkTheme(); else -> true }
    val baseTheme = appThemes[themeNo]
    val baseTh = if (darkMode) baseTheme else baseTheme.copy(bg = Color(0xFFF3F5F8), panel = Color.White, second = Color(0xFF596575))
    // Card transparency is applied only to media/library cards explicitly; keep navigation, settings, dialogs and other app surfaces opaque.
    val th = baseTh
    val primaryText = th.primaryText
    val secondaryText = th.secondaryText
    val ar = lang == "ar"
    fun tr(a: String, e: String) = if (ar) a else e

    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            val raw = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            val nm = uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Imported"
            // Preserve M3U item order exactly as listed in the source file.
            val entries = raw.lineSequence().map { it.trim().removePrefix("\uFEFF") }.filter { it.isNotBlank() && !it.startsWith("#") }.toList()
            val ids = entries.mapNotNull { entry ->
                val path = if (entry.startsWith("file://", true)) Uri.parse(entry).path ?: entry else entry
                val title = path.substringAfterLast('/').substringBeforeLast('.', path.substringAfterLast('/'))
                tracks.firstOrNull { it.path.equals(path, true) }?.id ?: tracks.firstOrNull { it.title.equals(title, true) }?.id
            }
            lists = lists + (nm to ids); putLists(ctx, lists)
            Toast.makeText(ctx, tr("تم استيراد القائمة", "Playlist imported") + " (" + ids.size + ")", Toast.LENGTH_LONG).show()
        } catch (e: Exception) { Toast.makeText(ctx, e.message ?: "Import error", Toast.LENGTH_LONG).show() }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/x-mpegurl")) { uri ->
        if (uri != null) try {
            val text = buildString {
                append("#EXTM3U\n")
                lists[activeList].orEmpty().mapNotNull { id -> tracks.firstOrNull { it.id == id } }.forEach { t ->
                    append("#EXTINF:").append(t.duration / 1000).append(",").append(t.artist).append(" - ").append(t.title).append("\n")
                    append(if (t.path.isBlank()) t.uri.toString() else t.path).append("\n")
                }
            }
            ctx.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(text) }
            Toast.makeText(ctx, tr("تم تصدير القائمة", "Playlist exported"), Toast.LENGTH_SHORT).show()
        } catch (e: Exception) { Toast.makeText(ctx, e.message ?: "Export error", Toast.LENGTH_LONG).show() }
    }

    MaterialTheme(
        colorScheme = if (darkMode) darkColorScheme(primary = th.accent, secondary = th.second, background = th.bg, surface = th.panel) else lightColorScheme(primary = th.accent, secondary = th.second, background = th.bg, surface = th.panel, onSurface = primaryText, onBackground = primaryText),
        typography = androidx.compose.material3.Typography().let { base ->
            val family = selectedAppFontFamily
            base.copy(
                displayLarge = base.displayLarge.copy(fontFamily = family), displayMedium = base.displayMedium.copy(fontFamily = family), displaySmall = base.displaySmall.copy(fontFamily = family),
                headlineLarge = base.headlineLarge.copy(fontFamily = family), headlineMedium = base.headlineMedium.copy(fontFamily = family), headlineSmall = base.headlineSmall.copy(fontFamily = family),
                titleLarge = base.titleLarge.copy(fontFamily = family), titleMedium = base.titleMedium.copy(fontFamily = family), titleSmall = base.titleSmall.copy(fontFamily = family),
                bodyLarge = base.bodyLarge.copy(fontFamily = family), bodyMedium = base.bodyMedium.copy(fontFamily = family), bodySmall = base.bodySmall.copy(fontFamily = family),
                labelLarge = base.labelLarge.copy(fontFamily = family), labelMedium = base.labelMedium.copy(fontFamily = family), labelSmall = base.labelSmall.copy(fontFamily = family)
            )
        }
    ) {
        val canHandleBack = expanded || playerSettingsDialog || equalizerDialog || showFoldersDialog || settingsSection.isNotBlank() || dialog.isNotBlank() || selected != null || pendingDeletePlaylist != null || search.isNotBlank() || tab != "home"
        BackHandler(enabled = canHandleBack) {
            when {
                playerSettingsDialog -> playerSettingsDialog = false
                equalizerDialog -> equalizerDialog = false
                showFoldersDialog -> showFoldersDialog = false
                settingsSection.isNotBlank() -> settingsSection = ""
                dialog.isNotBlank() -> dialog = ""
                pendingDeletePlaylist != null -> pendingDeletePlaylist = null
                selected != null -> selected = null
                expanded -> expanded = false
                search.isNotBlank() -> search = ""
                tab == "playlist" -> { tab = "lists"; activeList = "" }
                tab != "home" -> tab = "home"
            }
        }
        AnimatedContent(targetState = expanded && current != null, transitionSpec = { (fadeIn(tween(230)) + scaleIn(initialScale = 0.94f, animationSpec = tween(230))) togetherWith (fadeOut(tween(170)) + scaleOut(targetScale = 0.97f, animationSpec = tween(170))) }, label = "player-expand-collapse") { showFullPlayer ->
        if (showFullPlayer && current != null) {
            FullPlayer(current, playerQueue, playing, th, ar, playerEffect, playerTheme, playerTitleEffect, playerBackgroundImage, { playerBackgroundPicker.launch(arrayOf("image/*")) }, { playerBackgroundImage = ""; prefs.edit().remove("player_background_image").apply() }, currentPositionMs, { expanded = false }, toggle, next, previous, { play(it, playerQueue) }, { seekTo(it) }, repeatMode, cycleRepeat, shuffleEnabled, toggleShuffle, { playerSettingsDialog = true }, { equalizerDialog = true })
        } else {
            Scaffold(containerColor = th.bg, bottomBar = {
                Column {
                    AnimatedVisibility(visible = current != null, enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 }, exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 }) {
                    if (current != null) Row(
                        Modifier.fillMaxWidth()
                            .animateContentSize()
                            .padding(8.dp)
                            .graphicsLayer {
                                translationX = miniOffsetX
                                translationY = miniOffsetY
                                val zoom = (1f + miniDragY / 900f).coerceIn(0.88f, 1.12f)
                                scaleX = zoom
                                scaleY = zoom
                            }
                            .clip(RoundedCornerShape(15.dp))
                            .background(th.panel)
                            .pointerInput(current.id, playerQueue.size) {
                                val swipeThreshold = 52.dp.toPx()
                                detectDragGestures(
                                    onDragEnd = {
                                        val dx = miniDragX
                                        val dy = miniDragY
                                        miniDragX = 0f
                                        miniDragY = 0f
                                        when {
                                            kotlin.math.abs(dx) > swipeThreshold && kotlin.math.abs(dx) > kotlin.math.abs(dy) -> if (dx < 0f) next() else previous()
                                            dy < -swipeThreshold -> expanded = true
                                        }
                                    },
                                    onDragCancel = { miniDragX = 0f; miniDragY = 0f }
                                ) { change, amount ->
                                    change.consume()
                                    miniDragX += amount.x
                                    miniDragY += amount.y
                                }
                            }
                            .clickable { expanded = true }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Art(current, Modifier.size(42.dp), th)
                        Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                            Text(current.title, color = primaryText, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                            Text(current.artist, color = secondaryText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                        }
                        IconButton(onClick = previous) { Icon(Icons.Rounded.SkipPrevious, null, tint = th.accent) }
                        IconButton(onClick = toggle) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = th.accent) }
                        IconButton(onClick = next) { Icon(Icons.Rounded.SkipNext, null, tint = th.accent) }
                        IconButton(onClick = { expanded = true }) { Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Color.White) }
                    }
                    }
                    NavigationBar(containerColor = th.panel) {
                        listOf(Triple("home", Icons.Rounded.Home, tr("الرئيسية", "Home")), Triple("music", Icons.Rounded.MusicNote, tr("الموسيقى", "Music")), Triple("quran", Icons.Rounded.MenuBook, tr("القرآن", "Quran")), Triple("lists", Icons.Rounded.QueueMusic, tr("قوائمي", "Playlists")), Triple("settings", Icons.Rounded.Settings, tr("الإعدادات", "Settings"))).forEach { item ->
                            NavigationBarItem(selected = tabKeys[pagerState.currentPage.coerceIn(tabKeys.indices)] == item.first, onClick = { tab = item.first }, icon = { AnimatedContent(targetState = tab == item.first, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "nav-icon") { active -> Icon(item.second, null, tint = if (active) th.accent else Color.LightGray) } }, label = { Text(item.third, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = when (appFontChoice) { "serif" -> androidx.compose.ui.text.font.FontFamily.Serif; "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace; "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive; "custom" -> customFontFamily ?: androidx.compose.ui.text.font.FontFamily.SansSerif; "condensed" -> androidx.compose.ui.text.font.FontFamily(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)); else -> androidx.compose.ui.text.font.FontFamily.SansSerif }) })
                        }
                    }
                }
            }) { pad ->
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().padding(pad),
                    userScrollEnabled = true,
                    beyondViewportPageCount = 1,
                    pageSpacing = 0.dp
                ) { page ->
                    val pageKey = tabKeys[page]
                    val activeTab = when { pageKey == "lists" && tab == "playlist" -> "playlist"; pageKey == "home" && tab in listOf("most", "recent") -> tab; else -> pageKey }
                    val bg = if (backgroundMode == "same" || backgroundMode == "panoramic" || backgroundMode == "continuous") globalBackground else tabBackgrounds[pageKey].orEmpty()
                    var sampledGridColor by remember(pageKey) { mutableStateOf<Color?>(null) }
                    LaunchedEffect(bg) {
                        sampledGridColor = if (bg.isBlank()) null else withContext(Dispatchers.IO) {
                            sampleBackgroundColor(ctx, bg)
                        }
                    }
                    val gridCardColor = when (gridCardColorMode) {
                        "theme" -> baseTh.panel
                        "custom" -> Color(gridCardCustomColor)
                        else -> sampledGridColor ?: baseTh.panel
                    }
                    // Each page owns its category data while neighbouring pager pages are composed.
                    val folderSourceTracks = remember(activeTab, visibleTracks) { if (activeTab == "quran") visibleTracks.filter { it.quran } else visibleTracks.filter { !it.quran } }
                    val activeFolderCounts = remember(folderSourceTracks) { folderSourceTracks.groupingBy { it.path.substringBeforeLast("/", "").ifBlank { "Unknown folder" } }.eachCount().toSortedMap() }
                    val pageBase = remember(activeTab, visibleTracks, lists, activeList, hiddenFoldersMusic, hiddenFoldersQuran) {
                        val source = when (activeTab) {
                            "quran" -> visibleTracks.filter { it.quran }
                            "music" -> visibleTracks.filter { !it.quran }
                            "playlist" -> lists[activeList].orEmpty().mapNotNull { id -> visibleTracks.firstOrNull { it.id == id } }
                            else -> visibleTracks.filter { !it.quran }
                        }
                        val hidden = if (activeTab == "quran") hiddenFoldersQuran else hiddenFoldersMusic
                        if (activeTab == "quran" || activeTab == "music") source.filterNot { it.path.substringBeforeLast("/", "").ifBlank { "Unknown folder" } in hidden } else source
                    }
                    val pageFiltered = remember(pageBase, search, favoritesOnly, favoriteIds, quranReciter, activeTab, selectedFolder) { pageBase.filter { (it.title.contains(search, true) || it.artist.contains(search, true)) && (!favoritesOnly || it.id in favoriteIds) && (activeTab != "quran" || quranReciter.isBlank() || it.artist == quranReciter) && (selectedFolder.isBlank() || it.path.substringBeforeLast("/", "").ifBlank { "Unknown folder" } == selectedFolder) } }
                    val pageShown = remember(pageFiltered, sort, manual, playCounts) { when (sort) {
                        "name" -> pageFiltered.sortedBy { it.title.lowercase() }
                        "artist" -> pageFiltered.sortedBy { it.artist.lowercase() }
                        "date" -> pageFiltered.sortedByDescending { it.added }
                        "size" -> pageFiltered.sortedByDescending { it.size }
                        "duration" -> pageFiltered.sortedByDescending { it.duration }
                        "popular" -> pageFiltered.sortedByDescending { playCounts[it.id] ?: 0 }
                        else -> if (manual.isEmpty()) pageFiltered else pageFiltered.sortedBy { manual.indexOf(it.id).let { n -> if (n < 0) Int.MAX_VALUE else n } }
                    } }
                    val usesGlobalBackground = backgroundMode == "same" || backgroundMode == "panoramic" || backgroundMode == "continuous"
                    val pageBackgroundBlur = if (usesGlobalBackground) globalBackgroundBlur else (tabBlur[pageKey] ?: 0f)
                    val pageBackgroundDim = if (usesGlobalBackground) globalBackgroundDim else (tabDim[pageKey] ?: 0.68f)
                    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().background(th.bg)) {
                        if (bg.isNotBlank()) AsyncImage(model = Uri.parse(bg), contentDescription = null, contentScale = ContentScale.Crop, modifier = if (backgroundMode == "panoramic" || backgroundMode == "continuous") Modifier.requiredWidth(maxWidth * tabKeys.size).fillMaxHeight().offset(x = (maxWidth * (tabKeys.size - 1) / 2) - (maxWidth * page)).graphicsLayer { translationY = (panoramaVerticalPosition - 0.5f) * size.height * 0.8f }.blur(pageBackgroundBlur.dp) else Modifier.fillMaxSize().blur(pageBackgroundBlur.dp))
                        Box(Modifier.fillMaxSize().background(if (bg.isBlank()) Color.Transparent else Color.Black.copy(alpha = pageBackgroundDim)))
                        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            Column(Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        "settings" -> {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                            Text(tr("الإعدادات", "Settings"), color = primaryText, fontWeight = FontWeight.Bold, fontSize = 26.sp, modifier = Modifier.padding(bottom = 12.dp))
                            SettingsCategoryCard(tr("المظهر واللغة", "Appearance & language"), tr("اختيار اللغة ولون التطبيق والثيم", "Choose language, app color and theme"), Icons.Rounded.Palette, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { settingsSection = "appearance" }
                            SettingsCategoryCard(tr("عرض المكتبة", "Library display"), tr("قائمة أو شبكة، وشكل الأغلفة", "List or grid, and artwork shape"), Icons.Rounded.GridView, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { settingsSection = "library" }
                            SettingsCategoryCard(tr("الخلفيات والمؤثرات", "Backgrounds & effects"), tr("خلفية لكل تبويب أو خلفية مشتركة أو بانورامية", "Per-tab, shared or panoramic backgrounds"), Icons.Rounded.Wallpaper, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { settingsSection = "backgrounds" }
                            SettingsCategoryCard(tr("الصوت والتشغيل", "Audio & playback"), tr("الموازن الصوتي والتكرار والتشغيل العشوائي", "Equalizer, repeat and shuffle"), Icons.Rounded.Equalizer, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { settingsSection = "playback" }
                            SettingsCategoryCard(tr("مكتبة الصوت", "Audio library"), tr("تحديث وفحص ملفات الصوت في الهاتف", "Refresh and scan audio files on your phone"), Icons.Rounded.LibraryMusic, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { refresh() }
                            }
                        }
                        "lists" -> {
                            Column(Modifier.fillMaxSize()) {
                                GlowingSectionTitle(tr("قوائم التشغيل", "Playlists"), th, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), selectedAppFontFamily)
                                if (lists.isEmpty()) {
                                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                            Icon(Icons.Rounded.QueueMusic, null, tint = th.accent, modifier = Modifier.size(76.dp))
                                            Text(tr("لا توجد قوائم تشغيل بعد", "No playlists yet"), color = primaryText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                            Text(tr("أنشئ قائمتك الأولى أو استورد قائمة M3U", "Create your first playlist or import an M3U file"), color = secondaryText, fontSize = 13.sp)
                                            Button(onClick = { dialog = "new" }, modifier = Modifier.fillMaxWidth(0.82f).height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = th.accent)) {
                                                Icon(Icons.Rounded.Add, null)
                                                Spacer(Modifier.width(8.dp))
                                                Text(tr("إنشاء قائمة تشغيل", "Create playlist"), fontSize = 16.sp)
                                            }
                                            OutlinedButton(onClick = { importFile.launch(arrayOf("text/*", "audio/x-mpegurl", "application/octet-stream")) }, modifier = Modifier.fillMaxWidth(0.82f).height(54.dp), shape = RoundedCornerShape(16.dp)) {
                                                Icon(Icons.Rounded.FileOpen, null)
                                                Spacer(Modifier.width(8.dp))
                                                Text(tr("استيراد قائمة M3U", "Import M3U playlist"), fontSize = 16.sp)
                                            }
                                        }
                                    }
                                } else {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(tr("قوائم التشغيل المحفوظة", "Saved playlists"), color = primaryText, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { dialog = "new" }) { Icon(Icons.Rounded.Add, null, tint = th.accent) }
                                        IconButton(onClick = { importFile.launch(arrayOf("text/*", "audio/x-mpegurl", "application/octet-stream")) }) { Icon(Icons.Rounded.FileOpen, null, tint = th.accent) }
                                    }
                                    if (libraryLayout == "grid") {
                                        LazyVerticalGrid(
                                            columns = GridCells.Fixed(3),
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            contentPadding = PaddingValues(vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            gridItems(lists.keys.toList(), key = { it }) { name ->
                                                Column(
                                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                                                        .background(gridCardColor.copy(alpha = if (cardTransparencyEnabled) gridCardAlpha else 1f)).clickable { activeList = name; tab = "playlist" }
                                                        .padding(12.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    val coverTracks = remember(lists, visibleTracks, name) {
                                                        lists[name].orEmpty().mapNotNull { id -> visibleTracks.firstOrNull { it.id == id } }.take(4)
                                                    }
                                                    Box(
                                                        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                                            .background(Brush.linearGradient(listOf(th.accent.copy(alpha = .28f), th.panel))),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (coverTracks.isEmpty()) {
                                                            Icon(Icons.Rounded.QueueMusic, null, tint = th.accent, modifier = Modifier.size(42.dp))
                                                        } else {
                                                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                    Art(coverTracks[0], Modifier.weight(1f).fillMaxHeight(), th)
                                                                    if (coverTracks.size > 1) Art(coverTracks[1], Modifier.weight(1f).fillMaxHeight(), th)
                                                                    else Spacer(Modifier.weight(1f).fillMaxHeight())
                                                                }
                                                                if (coverTracks.size > 2) {
                                                                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                        Art(coverTracks[2], Modifier.weight(1f).fillMaxHeight(), th)
                                                                        if (coverTracks.size > 3) Art(coverTracks[3], Modifier.weight(1f).fillMaxHeight(), th)
                                                                        else Spacer(Modifier.weight(1f).fillMaxHeight())
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    Text(name, color = primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                                                    Text(lists[name].orEmpty().size.toString() + " " + tr("ملف", "tracks"), color = secondaryText, fontSize = 12.sp)
                                                    val playlistTracks = lists[name].orEmpty().mapNotNull { id -> tracks.firstOrNull { it.id == id } }
                                                    PlaylistPlaybackButtons(playlistTracks, playPlaylist, th, ar)
                                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                        IconButton(onClick = { activeList = name; exportFile.launch(name + ".m3u") }) { Icon(Icons.Rounded.FileDownload, null, tint = th.accent) }
                                                        IconButton(onClick = { pendingDeletePlaylist = name }) { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF8888)) }
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                            items(lists.keys.toList(), key = { it }) { name ->
                                                Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp).clip(RoundedCornerShape(18.dp)).background(gridCardColor.copy(alpha = if (cardTransparencyEnabled) gridCardAlpha else 1f)).clickable { activeList = name; tab = "playlist" }.padding(horizontal = 14.dp, vertical = 13.dp)) {
                                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                    val cover = lists[name].orEmpty().firstNotNullOfOrNull { id -> visibleTracks.firstOrNull { it.id == id } }
                                                    if (cover != null) Art(cover, Modifier.size(48.dp), th) else Icon(Icons.Rounded.QueueMusic, null, tint = th.accent)
                                                    Text(name, color = primaryText, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                                                    Text(lists[name].orEmpty().size.toString(), color = secondaryText)
                                                    IconButton(onClick = { activeList = name; exportFile.launch(name + ".m3u") }) { Icon(Icons.Rounded.FileDownload, null, tint = th.accent) }
                                                    IconButton(onClick = { pendingDeletePlaylist = name }) { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF8888)) }
                                                }
                                                PlaylistPlaybackButtons(lists[name].orEmpty().mapNotNull { id -> tracks.firstOrNull { it.id == id } }, playPlaylist, th, ar)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "home" -> {
                            val recent = remember(visibleTracks) { visibleTracks.sortedByDescending { it.added }.take(10) }
                            val popular = remember(visibleTracks, playCounts) { visibleTracks.sortedByDescending { playCounts[it.id] ?: 0 }.filter { (playCounts[it.id] ?: 0) > 0 }.take(10) }
                            val favorites = remember(visibleTracks, favoriteIds) { visibleTracks.filter { it.id in favoriteIds } }
                            val recentlyPlayed = remember(visibleTracks, recentlyPlayedIds) { recentlyPlayedIds.mapNotNull { id -> visibleTracks.firstOrNull { it.id == id } }.take(10) }
                            val smartMix = remember(visibleTracks, playCounts) {
                                visibleTracks.filter { !it.quran }
                                    .sortedWith(compareByDescending<Track> { playCounts[it.id] ?: 0 }.thenByDescending { it.added })
                                    .take(20)
                            }
                            val last = visibleTracks.firstOrNull { it.id == prefs.getLong("last_track_id", -1L) }
                            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                                val brandTransition = rememberInfiniteTransition(label = "brandGlow")
                                val brandGlow by brandTransition.animateFloat(
                                    initialValue = 0.35f,
                                    targetValue = 1f,
                                    animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
                                    label = "brandGlowAlpha"
                                )
                                Box(Modifier.fillMaxWidth().height(184.dp), contentAlignment = Alignment.Center) {
                                    MiraBrandBackdrop(brandEffect, th, brandGlow, Modifier.fillMaxSize())
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                        Text(
                                            "MIRA",
                                            style = androidx.compose.ui.text.TextStyle(
                                                brush = Brush.linearGradient(listOf(th.accent, th.second, th.accent)),
                                                shadow = androidx.compose.ui.graphics.Shadow(
                                                    color = th.accent.copy(alpha = brandGlow * 0.85f),
                                                    blurRadius = 22f
                                                )
                                            ),
                                            fontSize = 56.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.25.sp
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                                        ) {
                                            Text(
                                                "مساحتك الصوتية",
                                                style = androidx.compose.ui.text.TextStyle(
                                                    brush = Brush.linearGradient(listOf(th.accent, th.second)),
                                                    shadow = androidx.compose.ui.graphics.Shadow(
                                                        color = th.accent.copy(alpha = brandGlow * 0.5f),
                                                        blurRadius = 9f
                                                    )
                                                ),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = 0.1.sp
                                            )
                                            Text(
                                                "by MOKHALAD",
                                                style = androidx.compose.ui.text.TextStyle(
                                                    brush = Brush.linearGradient(listOf(th.second, th.accent)),
                                                    shadow = androidx.compose.ui.graphics.Shadow(
                                                        color = th.second.copy(alpha = brandGlow * 0.55f),
                                                        blurRadius = 10f
                                                    )
                                                ),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Light,
                                                letterSpacing = 1.7.sp
                                            )
                                        }
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeDashboardTile(tr("الموسيقى", "Music"), visibleTracks.count { !it.quran }.toString(), Icons.Rounded.MusicNote, visibleTracks.filter { !it.quran }.take(3), Modifier.weight(1f), th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { tab = "music" }
                                    HomeDashboardTile(tr("القرآن", "Quran"), visibleTracks.count { it.quran }.toString(), Icons.Rounded.MenuBook, visibleTracks.filter { it.quran }.take(3), Modifier.weight(1f), th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { tab = "quran" }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeDashboardTile(tr("الأكثر تشغيلًا", "Most played"), popular.size.toString(), Icons.Rounded.TrendingUp, popular.take(3), Modifier.weight(1f), th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { tab = "most" }
                                    HomeDashboardTile(tr("أُضيفت حديثاً", "Recently added"), recent.size.toString(), Icons.Rounded.LibraryAdd, recent.take(3), Modifier.weight(1f), th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) { tab = "recent" }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeDashboardTile(tr("المفضلة", "Favorites"), favorites.size.toString(), Icons.Rounded.Favorite, favorites.take(3), Modifier.weight(1f), th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) {
                                        favoritesOnly = true
                                        tab = "music"
                                    }
                                    HomeDashboardTile(tr("مزيجك الذكي", "Smart mix"), smartMix.size.toString(), Icons.Rounded.AutoAwesome, smartMix.take(3), Modifier.weight(1f), th, if (cardTransparencyEnabled) gridCardAlpha else 1f, gridCardColor) {
                                        if (smartMix.isNotEmpty()) play(smartMix.first(), smartMix)
                                        else Toast.makeText(ctx, tr("أضف ملفات موسيقية أولاً", "Add music files first"), Toast.LENGTH_SHORT).show()
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = gridCardColor.copy(alpha = if (cardTransparencyEnabled) gridCardAlpha else 1f)), shape = RoundedCornerShape(18.dp)) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (last != null) Art(last, Modifier.size(54.dp), th) else Icon(Icons.Rounded.History, null, tint = th.accent, modifier = Modifier.size(48.dp))
                                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                            Text(tr("آخر ملف تم تشغيله", "Last played"), color = th.accent, fontSize = 11.sp)
                                            Text(last?.title ?: tr("لم يتم تشغيل ملف بعد", "Nothing played yet"), color = primaryText, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                                            CurrentPositionLabel(currentPositionMs, last?.id == current?.id, prefs.getLong("last_position_ms", 0L), secondaryText)
                                        }
                                        IconButton(onClick = previous) { Icon(Icons.Rounded.SkipPrevious, null, tint = th.accent) }
                                        IconButton(onClick = { if (last != null && current?.id != last.id) resumeLast() else toggle() }) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = th.accent) }
                                        IconButton(onClick = next) { Icon(Icons.Rounded.SkipNext, null, tint = th.accent) }
                                    }
                                }
                            Text(tr("الأكثر تشغيلًا", "Most played"), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
                            HomeTrackStrip(popular, current, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, { play(it, visibleTracks.filter { q -> q.quran == it.quran }) }, { selected = it }, gridCardColor)
                            Text(tr("المضاف حديثاً", "Recently added"), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                            HomeTrackStrip(recent, current, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, { play(it, visibleTracks.filter { q -> q.quran == it.quran }) }, { selected = it }, gridCardColor)
                            if (recentlyPlayed.isNotEmpty()) {
                                Text(tr("استمع إليها مجدداً", "Recently played"), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                                HomeTrackStrip(recentlyPlayed, current, th, if (cardTransparencyEnabled) gridCardAlpha else 1f, { play(it, visibleTracks.filter { q -> q.quran == it.quran }) }, { selected = it }, gridCardColor)
                            }
                            }
                        }
                        "most" -> {
                            val rows = visibleTracks.sortedByDescending { playCounts[it.id] ?: 0 }.filter { (playCounts[it.id] ?: 0) > 0 }.take(10)
                            Column(Modifier.fillMaxSize()) {
                                GlowingSectionTitle(tr("الأكثر تشغيلًا", "Most played"), th, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), selectedAppFontFamily)
                                TrackLibraryView(rows, current, th, { play(it, visibleTracks.filter { q -> q.quran == it.quran }) }, { selected = it }, { _, _ -> }, libraryLayout, artworkShape, selectedTrackIds, null, Modifier.weight(1f).fillMaxWidth(), gridCardColor, if (cardTransparencyEnabled) gridCardAlpha else 1f)
                            }
                        }
                        "recent" -> {
                            val rows = visibleTracks.sortedByDescending { it.added }.take(10)
                            Column(Modifier.fillMaxSize()) {
                                GlowingSectionTitle(tr("أُضيفت حديثاً", "Recently added"), th, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), selectedAppFontFamily)
                                TrackLibraryView(rows, current, th, { play(it, visibleTracks.filter { q -> q.quran == it.quran }) }, { selected = it }, { _, _ -> }, libraryLayout, artworkShape, selectedTrackIds, null, Modifier.weight(1f).fillMaxWidth(), gridCardColor, if (cardTransparencyEnabled) gridCardAlpha else 1f)
                            }
                        }
                        else -> {
                                val collapsibleLibraryHeader = activeTab == "music" || activeTab == "quran" || activeTab == "playlist"
                                var libraryHeaderHeightPx by remember(activeTab) { mutableIntStateOf(0) }
                                var libraryHeaderCollapsePx by remember(activeTab) { mutableFloatStateOf(0f) }
                                val libraryHeaderScroll = remember(activeTab, libraryHeaderHeightPx) {
                                    object : NestedScrollConnection {
                                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                            if (!collapsibleLibraryHeader || libraryHeaderHeightPx <= 0) return Offset.Zero
                                            val old = libraryHeaderCollapsePx
                                            val next = (old - available.y).coerceIn(0f, libraryHeaderHeightPx.toFloat())
                                            libraryHeaderCollapsePx = next
                                            return Offset(0f, old - next)
                                        }
                                    }
                                }
                                Column(Modifier.fillMaxSize().nestedScroll(libraryHeaderScroll)) {
                                    Box(
                                        Modifier.fillMaxWidth()
                                            .height(with(LocalDensity.current) { (libraryHeaderHeightPx - libraryHeaderCollapsePx).coerceAtLeast(0f).toDp() })
                                            .clipToBounds()
                                    ) {
                                        Column(
                                            Modifier.fillMaxWidth()
                                                .wrapContentHeight(unbounded = true)
                                                .onSizeChanged { size ->
                                                    libraryHeaderHeightPx = size.height
                                                    if (libraryHeaderCollapsePx > size.height) libraryHeaderCollapsePx = size.height.toFloat()
                                                }
                                                .offset { IntOffset(0, -libraryHeaderCollapsePx.roundToInt()) }
                                        ) {
                                if (activeTab == "music" || activeTab == "quran") {
                                    val sectionTitle = if (activeTab == "quran") tr("القرآن الكريم", "The Holy Quran") else tr("الملفات الموسيقية", "Music Library")
                                    GlowingSectionTitle(sectionTitle, th, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), selectedAppFontFamily)
                                    if (activeTab == "quran") {
                                        // Reciter and folder actions are grouped below the search field.
                                    }
                                }
                                if (activeTab == "playlist") {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(activeList, color = primaryText, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { addTracksToList = emptySet(); addTrackSearch = ""; dialog = "add_tracks_to_list" }) { Icon(Icons.Rounded.Add, null, tint = th.accent) }
                                        IconButton(onClick = { exportFile.launch(activeList + ".m3u") }) { Icon(Icons.Rounded.FileDownload, null, tint = th.accent) }
                                    }
                                }
                                if (activeTab == "playlist") {
                                    PlaylistPlaybackButtons(lists[activeList].orEmpty().mapNotNull { id -> tracks.firstOrNull { it.id == id } }, playPlaylist, th, ar)
                                }
                                var sortMenu by remember { mutableStateOf(false) }
                                Row(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    OutlinedTextField(
                                        value = search, onValueChange = { search = it },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        placeholder = { Text(tr("بحث", "Search"), fontSize = 12.sp, maxLines = 1) },
                                        leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                                        singleLine = true,
                                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = th.primaryText),
                                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = th.primaryText, unfocusedTextColor = th.primaryText, focusedBorderColor = th.accent, unfocusedBorderColor = th.secondaryText.copy(alpha = .55f), cursorColor = th.accent)
                                    )
                                    Box {
                                        IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.Sort, tr("ترتيب الملفات", "Sort files"), tint = th.accent) }
                                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                            listOf("manual" to tr("يدوي", "Manual"), "name" to tr("الاسم", "Name"), "artist" to tr("الفنان", "Artist"), "date" to tr("الأحدث", "Newest"), "size" to tr("الحجم", "File size"), "duration" to tr("المدة", "Duration"), "popular" to tr("الأكثر تشغيلاً", "Most played")).forEach { (v, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { sort = v; sortMenu = false }) }
                                        }
                                    }
                                    if (selectionMode) {
                                        TextButton(onClick = { selectedTrackIds = if (selectedTrackIds.size == pageShown.size) emptySet() else pageShown.map { it.id }.toSet() }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                                            Text(if (selectedTrackIds.size == pageShown.size) tr("إلغاء الكل", "Clear all") else tr("تحديد الكل", "Select all"), color = th.accent, fontSize = 11.sp, maxLines = 1)
                                        }
                                    } else {
                                        Spacer(Modifier.width(4.dp))
                                    }
                                }
                                if (activeTab == "quran") {
                                    val reciters = pageBase.map { it.artist.trim() }.filter { it.isNotBlank() }.distinct().sorted()
                                    var reciterMenuExpanded by remember { mutableStateOf(false) }
                                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (reciters.size > 1) Box(Modifier.weight(1f)) {
                                            OutlinedButton(onClick = { reciterMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)) {
                                                Icon(Icons.Rounded.Person, null, tint = th.accent)
                                                Text(if (quranReciter.isBlank()) tr("كل القراء", "All reciters") else quranReciter, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Icon(Icons.Rounded.ArrowDropDown, null, tint = th.accent)
                                            }
                                            DropdownMenu(expanded = reciterMenuExpanded, onDismissRequest = { reciterMenuExpanded = false }) {
                                                DropdownMenuItem(text = { Text(tr("كل القراء", "All reciters")) }, onClick = { quranReciter = ""; reciterMenuExpanded = false })
                                                reciters.forEach { reciter -> DropdownMenuItem(text = { Text(reciter) }, onClick = { quranReciter = reciter; reciterMenuExpanded = false }) }
                                            }
                                        } else Spacer(Modifier.weight(1f))
                                        var folderMenuExpanded by remember { mutableStateOf(false) }
                                        Box(Modifier.weight(1f)) {
                                            OutlinedButton(onClick = { folderMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)) {
                                                Icon(Icons.Rounded.FolderOpen, null, tint = th.accent)
                                                Text(if (selectedFolder.isBlank()) tr("كل المجلدات", "All folders") else selectedFolder.substringAfterLast("/"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            DropdownMenu(expanded = folderMenuExpanded, onDismissRequest = { folderMenuExpanded = false }) {
                                                DropdownMenuItem(text = { Text(tr("كل المجلدات", "All folders")) }, onClick = { selectedFolder = ""; folderMenuExpanded = false })
                                                activeFolderCounts.forEach { (folder, count) -> DropdownMenuItem(text = { Text(folder.substringAfterLast("/") + " ($count)") }, onClick = { selectedFolder = folder; folderMenuExpanded = false }) }
                                            }
                                        }
                                        IconButton(onClick = { folderDialogTab = "quran"; showFoldersDialog = true }) { Icon(Icons.Rounded.FolderSpecial, tr("إدارة المجلدات", "Manage folders"), tint = th.accent) }
                                    }
                                    val lastQuran = visibleTracks.firstOrNull { it.id == prefs.getLong("last_quran_track_id", -1L) }
                                    if (lastQuran != null) {
                                        Row(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 5.dp).clip(RoundedCornerShape(15.dp)).background(gridCardColor.copy(alpha = if (cardTransparencyEnabled) gridCardAlpha else 1f)).clickable { play(lastQuran, pageBase) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Art(lastQuran, Modifier.size(46.dp), th)
                                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                                Text(tr("متابعة الاستماع", "Continue listening"), color = th.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Text(lastQuran.title, color = primaryText, maxLines = 1, overflow = TextOverflow.Clip, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                                                Text(lastQuran.artist, color = secondaryText, maxLines = 1, fontSize = 10.sp)
                                            }
                                            Icon(Icons.Rounded.PlayCircleFilled, null, tint = th.accent, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                }
                                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(pageShown.size.toString() + " " + tr("ملف", "files"), color = secondaryText, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                    if (activeTab == "music") {
                                        var folderMenuExpanded by remember { mutableStateOf(false) }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box {
                                                TextButton(onClick = { folderMenuExpanded = true }) { Icon(Icons.Rounded.FolderOpen, null, tint = th.accent); Text(if (selectedFolder.isBlank()) tr("كل المجلدات", "All folders") else selectedFolder.substringAfterLast("/"), maxLines = 1) }
                                                DropdownMenu(expanded = folderMenuExpanded, onDismissRequest = { folderMenuExpanded = false }) {
                                                    DropdownMenuItem(text = { Text(tr("كل المجلدات", "All folders")) }, onClick = { selectedFolder = ""; folderMenuExpanded = false })
                                                    activeFolderCounts.forEach { (folder, count) -> DropdownMenuItem(text = { Text(folder.substringAfterLast("/") + " ($count)") }, onClick = { selectedFolder = folder; folderMenuExpanded = false }) }
                                                }
                                            }
                                            IconButton(onClick = { folderDialogTab = if (activeTab == "quran") "quran" else "music"; showFoldersDialog = true }) { Icon(Icons.Rounded.FolderSpecial, tr("إدارة المجلدات", "Manage folders"), tint = th.accent) }
                                        }
                                    }
                                    FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = !favoritesOnly },
                                        label = { Text(tr("المفضلة", "Favorites"), fontSize = 11.sp) },
                                        leadingIcon = { Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(14.dp)) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = th.accent.copy(alpha = .2f), selectedLabelColor = th.accent, selectedLeadingIconColor = th.accent))
                                }
                                if (tracks.isEmpty() || libraryMessage.isNotBlank()) {
                                    Text(libraryMessage, color = if (tracks.isEmpty()) th.second else Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
                                }
                                if (selectionMode) {
                                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(selectedTrackIds.size.toString() + " " + tr("محدد", "selected"), color = secondaryText, modifier = Modifier.weight(1f))
                                        TextButton(enabled = selectedTrackIds.isNotEmpty() && lists.isNotEmpty(), onClick = { dialog = "bulk_add" }) { Text(tr("إضافة لقائمة", "Add to list"), fontSize = 11.sp) }
                                        TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = { newName = ""; dialog = "new_from_selection" }) { Text(tr("إنشاء قائمة", "Create list"), fontSize = 11.sp) }
                                        TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = {
                                            val updated = categoryOverrides + selectedTrackIds.associateWith { true }
                                            categoryOverrides = updated
                                            val json = JSONObject(); updated.forEach { (id, isQuran) -> json.put(id.toString(), isQuran) }
                                            prefs.edit().putString("category_overrides", json.toString()).apply()
                                            selectedTrackIds = emptySet(); selectionMode = false
                                            Toast.makeText(ctx, tr("تم تغيير تصنيف الملفات إلى القرآن", "Selected tracks moved to Quran"), Toast.LENGTH_SHORT).show()
                                        }) { Text(tr("إلى القرآن", "To Quran"), fontSize = 11.sp) }
                                        TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = {
                                            val updated = categoryOverrides + selectedTrackIds.associateWith { false }
                                            categoryOverrides = updated
                                            val json = JSONObject(); updated.forEach { (id, isQuran) -> json.put(id.toString(), isQuran) }
                                            prefs.edit().putString("category_overrides", json.toString()).apply()
                                            selectedTrackIds = emptySet(); selectionMode = false
                                            Toast.makeText(ctx, tr("تم تغيير تصنيف الملفات إلى الموسيقى", "Selected tracks moved to Music"), Toast.LENGTH_SHORT).show()
                                        }) { Text(tr("إلى الموسيقى", "To Music"), fontSize = 11.sp) }
                                        TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = {
                                            favoriteIds = favoriteIds + selectedTrackIds
                                            prefs.edit().putString("favorite_ids", JSONArray(favoriteIds.toList()).toString()).apply()
                                            selectedTrackIds = emptySet(); selectionMode = false
                                            Toast.makeText(ctx, tr("أضيفت الملفات إلى المفضلة", "Tracks added to favorites"), Toast.LENGTH_SHORT).show()
                                        }) { Text(tr("للمفضلة", "Favorite"), fontSize = 11.sp) }
                                        TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = {
                                            if (activeTab == "playlist") {
                                                lists = lists + (activeList to lists[activeList].orEmpty().filterNot { it in selectedTrackIds })
                                                putLists(ctx, lists); selectedTrackIds = emptySet(); selectionMode = false
                                                Toast.makeText(ctx, tr("أزيلت الملفات من القائمة فقط", "Tracks removed from playlist only"), Toast.LENGTH_SHORT).show()
                                            } else {
                                                deleteTargets = pageShown.filter { it.id in selectedTrackIds }; dialog = "delete_tracks"
                                            }
                                        }) { Text(if (activeTab == "playlist") tr("إزالة", "Remove") else tr("حذف", "Delete"), color = Color(0xFFFF7777), fontSize = 11.sp) }
                                        TextButton(onClick = { selectionMode = false; selectedTrackIds = emptySet() }) { Text(tr("إلغاء", "Cancel")) }
                                    }
                                }
                                        }
                                    }
                                TrackLibraryView(
                                    rows = pageShown, current = current, th = th, play = { play(it, pageBase) }, menu = { selected = it },
                                    move = { a, b ->
                                        val ids = pageShown.map { it.id }.toMutableList()
                                        if (a in ids.indices && b in ids.indices) {
                                            val v = ids.removeAt(a); ids.add(b, v); manual = ids
                                            prefs.edit().putString("manual_order", JSONArray(ids).toString()).apply(); sort = "manual"
                                        }
                                    },
                                    layout = libraryLayout, artShape = if (activeTab == "playlist") "square" else artworkShape, selectedIds = selectedTrackIds,
                                    cardColor = gridCardColor, cardAlpha = if (cardTransparencyEnabled) gridCardAlpha else 1f,
                                    onToggleSelect = if (selectionMode) ({ t -> selectedTrackIds = if (t.id in selectedTrackIds) selectedTrackIds - t.id else selectedTrackIds + t.id }) else null,
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )
                            }
                        }
                    }
                            }
                        }
                    }
                }
            }
        }
        }
    }
    if (settingsSection.isNotBlank()) {
        val sectionTitle = when (settingsSection) {
            "appearance" -> tr("المظهر واللغة", "Appearance & language")
            "library" -> tr("عرض المكتبة", "Library display")
            "backgrounds" -> tr("الخلفيات والمؤثرات", "Backgrounds & effects")
            else -> tr("الصوت والتشغيل", "Audio & playback")
        }
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText, iconContentColor = th.accent,
            onDismissRequest = { settingsSection = "" },
            title = { Text(sectionTitle) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                    when (settingsSection) {
                        "appearance" -> {
                            Text(tr("خط التطبيق", "App font"), color = th.accent, fontWeight = FontWeight.Bold)
                            listOf(
                                "default" to tr("الافتراضي (Noto Sans)", "Default (Noto Sans)"),
                                "serif" to tr("كلاسيكي", "Serif"),
                                "mono" to tr("تقني", "Monospace"),
                                "cursive" to tr("ناعم", "Cursive"),
                                "condensed" to tr("مضغوط وأنيق", "Condensed")
                            ).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (appFontChoice == value) th.accent.copy(alpha = .15f) else Color.Transparent).clickable { appFontChoice = value; prefs.edit().putString("app_font_choice", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f))
                                    if (appFontChoice == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr("خط مخصص", "Custom font"), color = primaryText)
                                    Text(tr("استيراد ملف TTF أو OTF من الهاتف", "Import a TTF or OTF file from your device"), color = secondaryText, fontSize = 11.sp)
                                }
                                TextButton(onClick = { fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream")) }) { Text(tr("استيراد", "Import")) }
                            }
                            if (customFontFamily != null) {
                                TextButton(onClick = { appFontChoice = "custom"; prefs.edit().putString("app_font_choice", "custom").apply() }) { Text(tr("استخدام الخط المستورد", "Use imported font")) }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(tr("لغة التطبيق", "App language"), color = th.accent, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FilterChip(selected = ar, onClick = { lang = "ar"; prefs.edit().putString("lang", lang).apply() }, label = { Text("العربية") }, colors = FilterChipDefaults.filterChipColors(containerColor = th.bg, labelColor = th.secondaryText, selectedContainerColor = th.accent.copy(alpha = .22f), selectedLabelColor = th.accent))
                                Spacer(Modifier.width(8.dp))
                                FilterChip(selected = !ar, onClick = { lang = "en"; prefs.edit().putString("lang", lang).apply() }, label = { Text("English") }, colors = FilterChipDefaults.filterChipColors(containerColor = th.bg, labelColor = th.secondaryText, selectedContainerColor = th.accent.copy(alpha = .22f), selectedLabelColor = th.accent))
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(tr("نمط الإضاءة", "Appearance mode"), color = th.accent, fontWeight = FontWeight.Bold)
                            listOf("light" to tr("فاتح", "Light"), "dark" to tr("غامق", "Dark"), "system" to tr("حسب النظام", "Follow system")).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (themeMode == value) th.accent.copy(alpha = .15f) else Color.Transparent).clickable { themeMode = value; prefs.edit().putString("theme_mode", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f))
                                    if (themeMode == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(tr("لون التطبيق والثيم", "App color & theme"), color = th.accent, fontWeight = FontWeight.Bold)
                            appThemes.forEachIndexed { i, item ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(if (themeNo == i) th.accent.copy(alpha = 0.16f) else th.panel).clickable { themeNo = i; prefs.edit().putInt("theme", i).apply() }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(26.dp).clip(CircleShape).background(item.accent))
                                    Text(item.name, color = primaryText, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                                    if (themeNo == i) Icon(Icons.Rounded.Check, null, tint = th.accent)
                                }
                            }
                        }
                        "library" -> {
                            Text(tr("طريقة عرض الملفات", "Track layout"), color = th.accent, fontWeight = FontWeight.Bold)
                            listOf("list" to tr("قائمة", "List"), "grid" to tr("شبكة", "Grid")).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (libraryLayout == value) th.accent.copy(alpha = .15f) else Color.Transparent).clickable { libraryLayout = value; prefs.edit().putString("library_layout", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f))
                                    if (libraryLayout == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(tr("شكل صور الملفات", "Artwork shape"), color = th.accent, fontWeight = FontWeight.Bold)
                            listOf("square" to tr("مربعة", "Square"), "circle" to tr("دائرية", "Circular")).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { artworkShape = value; prefs.edit().putString("artwork_shape", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f))
                                    if (artworkShape == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            Divider(Modifier.padding(vertical = 12.dp), color = th.second.copy(alpha = .25f))
                            Text(tr("شفافية جميع البطاقات", "Transparency for all cards"), color = th.accent, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(if (cardTransparencyEnabled) tr("مفعّلة", "Enabled") else tr("متوقفة", "Off"), color = primaryText, modifier = Modifier.weight(1f))
                                Switch(checked = cardTransparencyEnabled, onCheckedChange = { cardTransparencyEnabled = it; prefs.edit().putBoolean("card_transparency_enabled", it).apply() })
                            }
                            Text(tr("درجة الشفافية", "Opacity") + " • " + (gridCardAlpha * 100).roundToInt() + "%", color = primaryText, fontSize = 12.sp)
                            Slider(value = gridCardAlpha, onValueChange = { gridCardAlpha = it; prefs.edit().putFloat("grid_card_alpha", it).apply() }, valueRange = 0.10f..1f, enabled = cardTransparencyEnabled)
                            Text(tr("مصدر لون البطاقة", "Card color source"), color = primaryText, fontSize = 12.sp)
                            listOf(
                                "background" to tr("ألوان خلفية التبويب تلقائياً", "Match this tab's background"),
                                "theme" to tr("لون الثيم الحالي", "Current app theme"),
                                "custom" to tr("اختيار لون ثابت", "Choose a fixed color")
                            ).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(if (gridCardColorMode == value) th.accent.copy(alpha = .14f) else Color.Transparent)
                                    .clickable { gridCardColorMode = value; prefs.edit().putString("grid_card_color_mode", value).apply() }
                                    .padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                    if (gridCardColorMode == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            if (gridCardColorMode == "custom") {
                                Text(tr("اختر لون البطاقة", "Choose card color"), color = secondaryText, fontSize = 11.sp)
                                val swatches = listOf(0xFF263746L, 0xFF244B50L, 0xFF3A3157L, 0xFF594034L, 0xFF4A2D3DL, 0xFF343A46L, 0xFF38513CL, 0xFF514A2BL)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    swatches.forEach { colorValue ->
                                        Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Color(colorValue))
                                            .border(if (gridCardCustomColor == colorValue) 3.dp else 1.dp, if (gridCardCustomColor == colorValue) th.accent else th.secondaryText, CircleShape)
                                            .clickable { gridCardCustomColor = colorValue; prefs.edit().putLong("grid_card_custom_color", colorValue).apply() })
                                    }
                                }
                            }
                            Text(tr("يُطبّق لون الخلفية تلقائياً على بطاقات شبكة كل تبويب بحسب صورته المختارة.", "Background matching samples each tab's own selected wallpaper."), color = secondaryText, fontSize = 11.sp)
                            Text(tr("يمكنك تحديد عدة ملفات من المكتبة ثم إنشاء قائمة تشغيل منها.", "Select multiple tracks in the library to create a playlist."), color = secondaryText, fontSize = 12.sp)
                        }
                        "backgrounds" -> {
                            Text(tr("تأثير اسم MIRA", "MIRA logo effect"), color = th.accent, fontWeight = FontWeight.Bold)
                            listOf(
                                "aurora" to tr("الشفق والموجات والنقاط", "Aurora waves & particles"),
                                "waves" to tr("موجات صوتية", "Sound waves"),
                                "particles" to tr("نقاط متلاشية", "Fading particles"),
                                "off" to tr("بدون تأثير", "No effect")
                            ).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (brandEffect == value) th.accent.copy(alpha = .15f) else Color.Transparent).clickable { brandEffect = value; prefs.edit().putString("mira_brand_effect", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f))
                                    if (brandEffect == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            Divider(Modifier.padding(vertical = 10.dp), color = th.second.copy(alpha = .25f))
                            Text(tr("طريقة تطبيق الخلفية", "Background layout"), color = th.accent, fontWeight = FontWeight.Bold)
                            listOf("per_tab" to tr("خلفية لكل تبويب", "Background per tab"), "same" to tr("خلفية تطبيق واحد", "One app background"), "panoramic" to tr("خلفية بانورامية", "Panoramic background")).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (backgroundMode == value) th.accent.copy(alpha = .14f) else Color.Transparent).clickable { backgroundMode = value; prefs.edit().putString("background_mode", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                    if (backgroundMode == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            if (backgroundMode != "per_tab") {
                                Text(tr("تعتيم الخلفية العامة", "Global background dim"), color = primaryText, fontSize = 12.sp)
                                Slider(value = globalBackgroundDim, onValueChange = { globalBackgroundDim = it; prefs.edit().putFloat("global_background_dim", it).apply() }, valueRange = 0f..0.96f)
                                Text(tr("التمويه للخلفية العامة", "Global background blur"), color = primaryText, fontSize = 12.sp)
                                Slider(value = globalBackgroundBlur, onValueChange = { globalBackgroundBlur = it; prefs.edit().putFloat("global_background_blur", it).apply() }, valueRange = 0f..24f)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (globalBackground.isBlank()) tr("لم يتم اختيار الخلفية", "No background selected") else tr("تم اختيار الخلفية", "Background selected"), color = primaryText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                    TextButton(onClick = { backgroundPickerTab = "global"; backgroundPicker.launch(arrayOf("image/*")) }) { Text(tr("اختيار الصورة", "Choose image")) }
                                    if (globalBackground.isNotBlank()) IconButton(onClick = { globalBackground = ""; prefs.edit().remove("global_background").apply() }) { Icon(Icons.Rounded.Delete, null, tint = th.second) }
                                }
                            }
                            if (backgroundMode == "panoramic") {
                                Text(tr("تحديد موضع القص للصورة البانورامية", "Adjust panoramic image crop"), color = th.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                                Text(tr("حرّك المؤشر لاختيار الجزء الرأسي من الصورة الذي تريد إظهاره عبر التبويبات. هذا مفيد خصوصاً للصور الطولية.", "Move the slider to choose which vertical part of the image appears across the tabs. Especially useful for portrait images."), color = secondaryText, fontSize = 11.sp)
                                Text(tr("موضع الصورة", "Image position") + " • " + (panoramaVerticalPosition * 100).roundToInt() + "%", color = primaryText, fontSize = 12.sp)
                                Slider(value = panoramaVerticalPosition, onValueChange = { panoramaVerticalPosition = it; prefs.edit().putFloat("panorama_vertical_position", it).apply() }, valueRange = 0f..1f)
                                TextButton(onClick = { panoramaVerticalPosition = 0.5f; prefs.edit().putFloat("panorama_vertical_position", 0.5f).apply() }) { Text(tr("إعادة التوسيط", "Reset crop")) }
                            }
                            Divider(Modifier.padding(vertical = 10.dp), color = th.second.copy(alpha = .25f))
                            Text(tr("الخلفيات المستقلة لكل تبويب", "Individual tab backgrounds"), color = th.accent, fontWeight = FontWeight.Bold)
                            tabKeys.forEach { key ->
                                val label = if (ar) mapOf("home" to "الرئيسية", "music" to "الموسيقى", "quran" to "القرآن", "lists" to "القوائم", "settings" to "الإعدادات")[key].orEmpty() else key.replaceFirstChar { it.uppercase() }
                                Text(label, color = th.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(if (tabBackgrounds[key].orEmpty().isBlank()) tr("لم يتم اختيار صورة", "No image selected") else tr("تم اختيار صورة", "Image selected"), color = primaryText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                                    TextButton(onClick = { backgroundPickerTab = key; backgroundPicker.launch(arrayOf("image/*")) }) { Text(tr("اختيار", "Choose")) }
                                    if (tabBackgrounds[key].orEmpty().isNotBlank()) IconButton(onClick = { tabBackgrounds[key] = ""; prefs.edit().remove("bg_" + key).apply() }) { Icon(Icons.Rounded.Delete, null, tint = th.second) }
                                }
                                Text(tr("التعتيم", "Dim"), color = primaryText, fontSize = 11.sp)
                                Slider(value = tabDim[key] ?: 0.68f, onValueChange = { tabDim[key] = it; prefs.edit().putFloat("dim_" + key, it).apply() }, valueRange = 0.55f..0.96f)
                                Text(tr("التمويه", "Blur"), color = primaryText, fontSize = 11.sp)
                                Slider(value = tabBlur[key] ?: 0f, onValueChange = { tabBlur[key] = it; prefs.edit().putFloat("blur_" + key, it).apply() }, valueRange = 0f..24f)
                            }
                        }
                        "navigation" -> {
                            Text(tr("التنقل بالسحب الأفقي", "Swipe navigation"), color = th.accent, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("تفعيل السحب يميناً ويساراً", "Enable left / right swiping"), color = primaryText, modifier = Modifier.weight(1f))
                                Switch(checked = swipeTabsEnabled, onCheckedChange = { swipeTabsEnabled = it; prefs.edit().putBoolean("swipe_tabs", it).apply() })
                            }
                            Text(tr("تتحرك الصفحات مع إصبعك أثناء السحب، ثم تستقر عند الإفلات.", "Pages follow your finger while dragging, then settle on release."), color = secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
                        }
                        "player" -> {
                            Text(tr("ثيم المشغل", "Player theme"), color = th.accent, fontWeight = FontWeight.Bold)
                            listOf(
                                "3d" to tr("ثلاثي الأبعاد (افتراضي)", "3D Neumorphism (Default)"),
                                "glass" to tr("الزجاج الشفاف", "Glassmorphism"),
                                "neon" to tr("النيون", "Neon"),
                                "cinematic" to tr("السينمائي", "Cinematic"),
                                "wave" to tr("الموجات الصوتية", "Waveform"),
                                "minimal" to tr("البساطة الفاخرة", "Minimal Premium"),
                                "cassette" to tr("الكاسيت القديم", "Retro Cassette"),
                                "vinyl" to tr("الأسطوانة الدوارة", "Vinyl Record")
                            ).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (playerTheme == value) th.accent.copy(alpha = 0.16f) else Color.Transparent).clickable { playerTheme = value; prefs.edit().putString("player_theme", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f))
                                    if (playerTheme == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                            Text(tr("تأثير تغيير الملف أثناء التشغيل", "Track-change effect"), color = th.accent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                            listOf("glow" to tr("تلاشي ناعم", "Soft fade"), "slide" to tr("انزلاق أفقي", "Horizontal slide"), "rise" to tr("صعود", "Rise"), "drop" to tr("هبوط", "Drop"), "softzoom" to tr("تكبير لطيف", "Soft zoom"), "blur" to tr("ضبابي", "Blur dissolve"), "bounce" to tr("ارتداد", "Bounce"), "ripple" to tr("تموّج", "Ripple"), "shutter" to tr("غالق سريع", "Shutter"), "fade" to tr("تلاشي متداخل", "Cross fade")).forEach { (value, label) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (playerEffect == value) th.accent.copy(alpha = 0.16f) else Color.Transparent).clickable { playerEffect = value; prefs.edit().putString("player_effect", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = primaryText, modifier = Modifier.weight(1f))
                                    if (playerEffect == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                                }
                            }
                        }
                        "playback" -> {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("التكرار", "Repeat"), color = primaryText, modifier = Modifier.weight(1f))
                                TextButton(onClick = cycleRepeat) { Text(when (repeatMode) { Player.REPEAT_MODE_ONE -> tr("مقطع واحد", "One"); Player.REPEAT_MODE_ALL -> tr("الكل", "All"); else -> tr("إيقاف", "Off") }) }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("التشغيل العشوائي", "Shuffle"), color = primaryText, modifier = Modifier.weight(1f))
                                Switch(checked = shuffleEnabled, onCheckedChange = { toggleShuffle() })
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { settingsSection = "" }) { Text(tr("تم", "Done")) } }
        )
    }

    if (editingTrack != null) {
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText,
            onDismissRequest = { editingTrack = null }, title = { Text(tr("تعديل بيانات الملف", "Edit track information")) },
            text = { Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text(tr("اسم الأغنية", "Track title")) }, singleLine = true)
                OutlinedTextField(value = editArtist, onValueChange = { editArtist = it }, label = { Text(tr("الفنان / القارئ", "Artist / reciter")) }, singleLine = true)
                OutlinedTextField(value = editAlbum, onValueChange = { editAlbum = it }, label = { Text(tr("الألبوم", "Album")) }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (editCover == null) tr("الغلاف الأصلي", "Original artwork") else tr("تم اختيار غلاف مخصص", "Custom artwork selected"), color = secondaryText, modifier = Modifier.weight(1f), fontSize = 12.sp)
                    TextButton(onClick = { editCoverPicker.launch(arrayOf("image/*")) }) { Text(tr("اختيار صورة", "Choose image")) }
                }
                if (editCover != null) TextButton(onClick = { editCover = null }) { Text(tr("إزالة الغلاف المخصص", "Remove custom artwork")) }
                Text(tr("تحفظ هذه التعديلات داخل MMplayer وتؤثر على عرض المكتبة، ولا تغيّر وسوم الملف الأصلية.", "These edits are saved inside MMplayer and change the library display, not the original file tags."), color = secondaryText, fontSize = 11.sp)
            } },
            confirmButton = { TextButton(onClick = {
                val t = editingTrack!!
                val obj = JSONObject().put("title", editTitle.trim().ifBlank { t.title }).put("artist", editArtist.trim().ifBlank { t.artist }).put("album", editAlbum.trim()).put("cover", editCover?.toString() ?: "")
                metadataEdits = metadataEdits + (t.id to obj)
                val all = JSONObject(); metadataEdits.forEach { (id, value) -> all.put(id.toString(), value) }
                prefs.edit().putString("track_metadata_edits", all.toString()).apply()
                editingTrack = null
                Toast.makeText(ctx, tr("تم حفظ بيانات الملف داخل التطبيق", "Track information saved in the app"), Toast.LENGTH_SHORT).show()
            }) { Text(tr("حفظ", "Save")) } },
            dismissButton = { TextButton(onClick = { editingTrack = null }) { Text(tr("إلغاء", "Cancel")) } }
        )
    }
    if (showFoldersDialog) {
        val dialogFolders = if (folderDialogTab == "quran") visibleTracks.filter { it.quran } else visibleTracks.filter { !it.quran }
        val dialogCounts = dialogFolders.groupingBy { it.path.substringBeforeLast("/", "").ifBlank { "Unknown folder" } }.eachCount().toSortedMap()
        val hiddenForDialog = if (folderDialogTab == "quran") hiddenFoldersQuran else hiddenFoldersMusic
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText, iconContentColor = th.accent,
            onDismissRequest = { showFoldersDialog = false },
            title = { Text(tr("مجلدات ", "Folders: ") + if (folderDialogTab == "quran") tr("القرآن", "Quran") else tr("الموسيقى", "Music")) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("إظهار جميع المجلدات", "Show all folders"), color = primaryText, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            if (folderDialogTab == "quran") { hiddenFoldersQuran = emptySet(); prefs.edit().putString("hidden_folders_quran", "[]").apply() }
                            else { hiddenFoldersMusic = emptySet(); prefs.edit().putString("hidden_folders_music", "[]").apply() }
                        }) { Text(tr("تحديد الكل", "Select all")) }
                    }
                    Text(tr("أوقف المفتاح لإخفاء مجلد من هذا التبويب فقط.", "Turn a switch off to hide a folder in this tab only."), color = secondaryText, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    if (dialogCounts.isEmpty()) Text(tr("لم يتم العثور على مجلدات. حدّث مكتبة الصوت أولاً.", "No folders found. Refresh the audio library first."))
                    else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(dialogCounts.entries.toList(), key = { it.key }) { entry ->
                            val folderPath = entry.key
                            val label = folderPath.substringAfterLast('/').ifBlank { folderPath }
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(label, color = primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(entry.value.toString() + " " + tr("ملف صوتي", "audio files"), color = secondaryText, fontSize = 11.sp, maxLines = 1)
                                }
                                Switch(checked = folderPath !in hiddenForDialog, onCheckedChange = { show ->
                                    if (folderDialogTab == "quran") {
                                        hiddenFoldersQuran = if (show) hiddenFoldersQuran - folderPath else hiddenFoldersQuran + folderPath
                                        prefs.edit().putString("hidden_folders_quran", JSONArray(hiddenFoldersQuran.toList()).toString()).apply()
                                    } else {
                                        hiddenFoldersMusic = if (show) hiddenFoldersMusic - folderPath else hiddenFoldersMusic + folderPath
                                        prefs.edit().putString("hidden_folders_music", JSONArray(hiddenFoldersMusic.toList()).toString()).apply()
                                    }
                                })
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFoldersDialog = false }) { Text(tr("تم", "Done")) } }
        )
    }
    if (playerSettingsDialog) {
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText,
            onDismissRequest = { playerSettingsDialog = false },
            title = { Text(tr("مظهر المشغل والمؤثرات", "Player appearance & effects")) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                    Text(tr("واجهات المشغل", "Player designs"), color = th.accent, fontWeight = FontWeight.Bold)
                    listOf(
                        "3d" to tr("ثلاثي الأبعاد", "3D"),
                        "glass" to tr("زجاجي", "Glass"),
                        "neon" to tr("نيون", "Neon"),
                        "cinematic" to tr("سينمائي", "Cinematic"),
                        "wave" to tr("موجات صوتية", "Waveform"),
                        "luxury" to tr("فاخر", "Luxury"),
                        "cassette" to tr("كاسيت", "Cassette"),
                        "vinyl" to tr("أسطوانة", "Vinyl"),
                        "ambient" to tr("محيطي", "Ambient"),
                        "minimal" to tr("بسيط", "Minimal")
                    ).forEach { (value, label) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (playerTheme == value) th.accent.copy(alpha = .16f) else Color.Transparent).clickable { playerTheme = value; prefs.edit().putString("player_theme", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, color = primaryText, modifier = Modifier.weight(1f))
                            if (playerTheme == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                        }
                    }
                    Divider(Modifier.padding(vertical = 10.dp), color = th.second.copy(alpha = .25f))
                    Text(tr("حركة انتقال الملفات", "Track transition"), color = th.accent, fontWeight = FontWeight.Bold)
                    listOf(
                        "slide" to tr("انزلاق", "Slide"),
                        "accordion" to tr("أكورديون", "Accordion"),
                        "blur" to tr("ضبابي", "Blur"),
                        "3d" to tr("ثلاثي الأبعاد", "3D flip"),
                        "fade" to tr("تلاشي", "Fade"),
                        "stack" to tr("تكديس البطاقات", "Card stack"),
                        "rise" to tr("صعود", "Rise"),
                        "drop" to tr("هبوط", "Drop"),
                        "bounce" to tr("ارتداد", "Bounce"),
                        "ripple" to tr("تموّج", "Ripple")
                    ).forEach { (value, label) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (playerEffect == value) th.accent.copy(alpha = .16f) else Color.Transparent).clickable { playerEffect = value; prefs.edit().putString("player_effect", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, color = primaryText, modifier = Modifier.weight(1f))
                            if (playerEffect == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                        }
                    }
                    Divider(Modifier.padding(vertical = 10.dp), color = th.second.copy(alpha = .25f))
                    Text(tr("إضاءة أطراف شاشة المشغل", "Player edge lighting"), color = th.accent, fontWeight = FontWeight.Bold)
                    Text(tr("تتغير الألوان على حواف الشاشة فقط دون مؤثرات تغطي الخلفية أو تحيط بالمحتوى بمستطيلات.", "Color animation stays on the screen edges only; no full-screen overlays or rectangular frames."), color = secondaryText, fontSize = 11.sp)
                    listOf(
                        "none" to tr("بدون إضاءة", "Off"),
                        "edges" to tr("ألوان متغيرة على الأطراف", "Animated edge colors"),
                        "gold" to tr("ذهبي فاخر", "Luxury gold")
                    ).forEach { (value, label) ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (playerTitleEffect == value) th.accent.copy(alpha = .16f) else Color.Transparent).clickable { playerTitleEffect = value; prefs.edit().putString("player_title_effect", value).apply() }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(label, color = primaryText, modifier = Modifier.weight(1f))
                            if (playerTitleEffect == value) Icon(Icons.Rounded.CheckCircle, null, tint = th.accent)
                        }
                    }
                    Divider(Modifier.padding(vertical = 10.dp), color = th.second.copy(alpha = .25f))
                    Text(tr("خلفية شاشة المشغل", "Player screen background"), color = th.accent, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { playerBackgroundPicker.launch(arrayOf("image/*")) }) { Icon(Icons.Rounded.Image, null); Text(tr("اختيار صورة من الهاتف", "Choose image from phone")) }
                    if (playerBackgroundImage.isNotBlank()) TextButton(onClick = { playerBackgroundImage = ""; prefs.edit().remove("player_background_image").apply() }) { Icon(Icons.Rounded.DeleteOutline, null); Text(tr("إزالة صورة الخلفية", "Remove background image")) }
                    Divider(Modifier.padding(vertical = 10.dp), color = th.second.copy(alpha = .25f))
                    Text(tr("التلاشي الصوتي بين المقاطع", "Audio fade between tracks"), color = th.accent, fontWeight = FontWeight.Bold)
                    Text(if (fadeDurationMs == 0L) tr("متوقف", "Off") else "${fadeDurationMs / 1000f}s", color = primaryText)
                    Slider(value = fadeDurationMs.toFloat(), onValueChange = { setFadeDuration((it / 500f).toLong() * 500L) }, valueRange = 0f..8000f, steps = 15)
                }
            },
            confirmButton = { TextButton(onClick = { playerSettingsDialog = false }) { Text(tr("تم", "Done")) } }
        )
    }
    if (equalizerDialog) {
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText, iconContentColor = th.accent,
            onDismissRequest = { equalizerDialog = false },
            title = { Text(if (ar) "المعادل الصوتي" else "Equalizer") },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (ar) "تفعيل المعادل" else "Enable equalizer", modifier = Modifier.weight(1f))
                        Switch(checked = equalizerEnabled, onCheckedChange = setEqualizerEnabled)
                    }
                    val labels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
                    equalizerLevels.forEachIndexed { index, level ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(labels.getOrElse(index) { "Band " + (index + 1) }, modifier = Modifier.weight(1f))
                                Text((level / 100).toString() + " dB")
                            }
                            Slider(value = level.toFloat().coerceIn(equalizerRange.first.toFloat(), equalizerRange.last.toFloat()), onValueChange = { setEqualizerBand(index, it.toInt()) }, valueRange = equalizerRange.first.toFloat()..equalizerRange.last.toFloat(), enabled = equalizerEnabled)
                        }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(
                            "Bass Boost" to listOf(1400, 900, 100, 0, -100),
                            "Jazz" to listOf(500, 200, -200, 300, 700),
                            "Hip-Hop" to listOf(1200, 700, 100, 300, 500),
                            "Dance" to listOf(900, 400, 100, 500, 900),
                            "Vocal" to listOf(-300, 100, 700, 600, 100),
                            "Classical" to listOf(400, 200, -100, 300, 500),
                            "Rock" to listOf(500, 200, -200, 500, 800),
                            "Pop" to listOf(-100, 300, 700, 200, -100),
                            "Flat" to listOf(0, 0, 0, 0, 0)
                        ).forEach { (name, values) ->
                            TextButton(onClick = { values.forEachIndexed { index, value -> if (index < equalizerLevels.size) setEqualizerBand(index, value.coerceIn(equalizerRange.first, equalizerRange.last)) }; setEqualizerEnabled(true) }, contentPadding = PaddingValues(horizontal = 5.dp)) { Text(name, fontSize = 10.sp, color = th.accent) }
                        }
                    }
                    if (equalizerLevels.isEmpty()) Text(if (ar) "المعادل غير متاح على هذا الجهاز حالياً." else "Equalizer is not currently available on this device.")
                }
            },
            confirmButton = { TextButton(onClick = { equalizerDialog = false }) { Text(if (ar) "تم" else "Done") } }
        )
    }
    if (pendingDeletePlaylist != null) {
        val playlistName = pendingDeletePlaylist!!
        AlertDialog(containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText,
            onDismissRequest = { pendingDeletePlaylist = null },
            title = { Text(tr("تأكيد حذف القائمة", "Confirm playlist deletion")) },
            text = { Text(tr("هل تريد حذف قائمة التشغيل «$playlistName»؟ لن يتم حذف الملفات الصوتية من الهاتف.", "Delete playlist '$playlistName'? Audio files on the phone will remain.")) },
            confirmButton = { TextButton(onClick = { lists = lists - playlistName; putLists(ctx, lists); if (activeList == playlistName) { activeList = ""; tab = "lists" }; pendingDeletePlaylist = null }) { Text(tr("حذف القائمة", "Delete playlist"), color = Color(0xFFFF7777)) } },
            dismissButton = { TextButton(onClick = { pendingDeletePlaylist = null }) { Text(tr("إلغاء", "Cancel")) } })
    }
    if (dialog == "delete_tracks") {
        AlertDialog(containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText,
            onDismissRequest = { dialog = ""; deleteTargets = emptyList() },
            title = { Text(tr("تأكيد الحذف من الجهاز", "Confirm device deletion")) },
            text = { Text(if (deleteTargets.size == 1) tr("سيتم حذف الملف نهائياً من الهاتف بعد موافقة Android. لا يمكن التراجع عن هذه العملية.", "This file will be permanently deleted from the phone after Android approval. This cannot be undone.") else tr("سيتم حذف " + deleteTargets.size + " ملفات نهائياً من الهاتف بعد موافقة Android. لا يمكن التراجع عن هذه العملية.", deleteTargets.size.toString() + " files will be permanently deleted after Android approval. This cannot be undone.")) },
            confirmButton = { TextButton(onClick = { val targets = deleteTargets; deleteTracks(targets) { success -> if (success) { val removed = targets.map { it.id }.toSet(); lists = lists.mapValues { (_, ids) -> ids.filterNot { it in removed } }; putLists(ctx, lists); selectedTrackIds = selectedTrackIds - removed }; deleteTargets = emptyList(); dialog = "" } }) { Text(tr("حذف نهائياً", "Delete permanently"), color = Color(0xFFFF7777)) } },
            dismissButton = { TextButton(onClick = { dialog = ""; deleteTargets = emptyList() }) { Text(tr("إلغاء", "Cancel")) } })
    }
    if (dialog == "new" || dialog == "new_from_selection") AlertDialog(containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText, iconContentColor = th.accent, onDismissRequest = { dialog = "" }, title = { Text(tr("قائمة جديدة", "New playlist"), color = primaryText) }, text = { OutlinedTextField(newName, { newName = it }, label = { Text(tr("اسم القائمة", "Playlist name")) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = th.primaryText, unfocusedTextColor = th.primaryText, focusedBorderColor = th.accent, unfocusedBorderColor = th.secondaryText, focusedLabelColor = th.accent, unfocusedLabelColor = th.secondaryText, cursorColor = th.accent)) }, confirmButton = { TextButton(onClick = { if (newName.isNotBlank()) { val createAndAdd = dialog == "new"; val ids = if (dialog == "new_from_selection") selectedTrackIds.toList() else emptyList(); lists = lists + (newName.trim() to ids); putLists(ctx, lists); activeList = newName.trim(); if (createAndAdd) { tab = "playlist"; addTracksToList = emptySet(); addTrackSearch = ""; addTrackCategory = "music"; addTrackSort = "date" }; selectedTrackIds = emptySet(); selectionMode = false; dialog = if (createAndAdd) "add_tracks_to_list" else "" } else dialog = ""; newName = "" }) { Text(tr("إنشاء", "Create")) } }, dismissButton = { TextButton(onClick = { dialog = ""; selectedTrackIds = emptySet(); selectionMode = false }) { Text(tr("إلغاء", "Cancel")) } })
    if (dialog == "add") AlertDialog(containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText, iconContentColor = th.accent, onDismissRequest = { dialog = "" }, title = { Text(tr("إضافة إلى قائمة", "Add to playlist")) }, text = { Column { lists.keys.forEach { n -> TextButton(onClick = { val t = selected; if (t != null) { lists = lists + (n to (lists[n].orEmpty() + t.id).distinct()); putLists(ctx, lists) }; selected = null; dialog = "" }) { Text(n) } } } }, confirmButton = { TextButton(onClick = { dialog = ""; selected = null }) { Text(tr("إغلاق", "Close")) } })
    if (dialog == "bulk_add") {
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText,
            onDismissRequest = { dialog = "" },
            title = { Text(tr("إضافة الملفات المحددة إلى قائمة", "Add selected tracks to playlist")) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(selectedTrackIds.size.toString() + " " + tr("ملف محدد", "selected tracks"), color = th.accent, fontSize = 12.sp)
                    lists.keys.sorted().forEach { name ->
                        val already = lists[name].orEmpty().toSet()
                        val countToAdd = selectedTrackIds.count { it !in already }
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            lists = lists + (name to (lists[name].orEmpty() + selectedTrackIds).distinct())
                            putLists(ctx, lists)
                            selectedTrackIds = emptySet()
                            selectionMode = false
                            dialog = ""
                            Toast.makeText(ctx, tr("تمت إضافة الملفات إلى القائمة", "Tracks added to playlist"), Toast.LENGTH_SHORT).show()
                        }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.QueueMusic, null, tint = th.accent)
                            Text(name, color = primaryText, modifier = Modifier.weight(1f).padding(horizontal = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (countToAdd == 0) tr("موجودة", "Already added") else "+$countToAdd", color = secondaryText, fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text(tr("إغلاق", "Close")) } }
        )
    }
    if (dialog == "add_tracks_to_list") {
        val addChoicesBase = visibleTracks.filter { it.quran == (addTrackCategory == "quran") && (it.title.contains(addTrackSearch, true) || it.artist.contains(addTrackSearch, true)) }
        val musicChoices = when (addTrackSort) {
            "name" -> addChoicesBase.sortedBy { it.title.lowercase() }
            "size" -> addChoicesBase.sortedByDescending { it.size }
            "popular" -> addChoicesBase.sortedByDescending { playCounts[it.id] ?: 0 }
            else -> addChoicesBase.sortedByDescending { it.added }
        }
        val existingIds = lists[activeList].orEmpty().toSet()
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText,
            onDismissRequest = { dialog = ""; addTracksToList = emptySet(); addTrackSearch = "" },
            title = { Text(if (addTrackCategory == "quran") tr("إضافة ملفات القرآن", "Add Quran tracks") else tr("إضافة ملفات موسيقية", "Add music tracks")) },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                    OutlinedTextField(
                        value = addTrackSearch, onValueChange = { addTrackSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(tr("ابحث عن ملف أو فنان", "Search tracks or artists")) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = th.primaryText, unfocusedTextColor = th.primaryText, focusedBorderColor = th.accent, unfocusedBorderColor = th.secondaryText, cursorColor = th.accent)
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = addTrackCategory == "quran", onClick = { addTrackCategory = "quran" }, label = { Text(tr("القرآن", "Quran")) })
                        FilterChip(selected = addTrackCategory == "music", onClick = { addTrackCategory = "music" }, label = { Text(tr("الأغاني", "Music")) })
                    }
                    var addSortMenu by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(addTracksToList.size.toString() + " " + tr("محدد", "selected"), color = th.accent, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Box { TextButton(onClick = { addSortMenu = true }) { Icon(Icons.Rounded.Sort, null); Text(tr("ترتيب", "Sort")) }
                            DropdownMenu(expanded = addSortMenu, onDismissRequest = { addSortMenu = false }) {
                                listOf("date" to tr("التاريخ", "Date"), "name" to tr("الاسم", "Name"), "size" to tr("الحجم", "Size"), "popular" to tr("الأكثر استماعاً", "Most played")).forEach { (key, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { addTrackSort = key; addSortMenu = false }) }
                            }
                        }
                    }
                    if (musicChoices.isEmpty()) {
                        Text(tr("لا توجد ملفات موسيقية مطابقة. حدّث المكتبة أو غيّر البحث.", "No matching music tracks. Refresh the library or change the search."), color = secondaryText, modifier = Modifier.padding(12.dp))
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(musicChoices, key = { it.id }) { track ->
                                val alreadyAdded = track.id in existingIds
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (track.id in addTracksToList) th.accent.copy(alpha = .12f) else Color.Transparent).clickable(enabled = !alreadyAdded) {
                                    addTracksToList = if (track.id in addTracksToList) addTracksToList - track.id else addTracksToList + track.id
                                }.padding(horizontal = 6.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Art(track, Modifier.size(42.dp), th)
                                    Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                        Text(track.title, color = primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(track.artist, color = secondaryText, fontSize = 11.sp, maxLines = 1)
                                    }
                                    if (alreadyAdded) Text(tr("مضاف", "Added"), color = secondaryText, fontSize = 10.sp)
                                    else Checkbox(checked = track.id in addTracksToList, onCheckedChange = { checked -> addTracksToList = if (checked) addTracksToList + track.id else addTracksToList - track.id }, colors = CheckboxDefaults.colors(checkedColor = th.accent))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = addTracksToList.isNotEmpty(), onClick = {
                    lists = lists + (activeList to (lists[activeList].orEmpty() + addTracksToList).distinct())
                    putLists(ctx, lists)
                    Toast.makeText(ctx, tr("تمت إضافة الملفات إلى القائمة", "Tracks added to playlist"), Toast.LENGTH_SHORT).show()
                    addTracksToList = emptySet(); addTrackSearch = ""; dialog = ""
                }) { Text(tr("إضافة", "Add")) }
            },
            dismissButton = { TextButton(onClick = { addTracksToList = emptySet(); addTrackSearch = ""; dialog = "" }) { Text(tr("إلغاء", "Cancel")) } }
        )
    }

    selected?.let { t ->
        AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText, iconContentColor = th.accent,
            onDismissRequest = { selected = null }, title = { Text(t.title, maxLines = 1) }, text = { Column {
            TextButton(onClick = { val updated = categoryOverrides + (t.id to !t.quran); categoryOverrides = updated; val json = JSONObject(); updated.forEach { (id, isQuran) -> json.put(id.toString(), isQuran) }; prefs.edit().putString("category_overrides", json.toString()).apply(); selected = null; Toast.makeText(ctx, if (t.quran) tr("تم نقل الملف إلى تصنيف الموسيقى", "File moved to Music") else tr("تم نقل الملف إلى تصنيف القرآن", "File moved to Quran"), Toast.LENGTH_SHORT).show() }) { Text(if (t.quran) tr("تغيير التصنيف إلى الموسيقى", "Change category to Music") else tr("تغيير التصنيف إلى القرآن", "Change category to Quran")) }
            TextButton(onClick = {
                val wasFavorite = t.id in favoriteIds
                favoriteIds = if (wasFavorite) favoriteIds - t.id else favoriteIds + t.id
                prefs.edit().putString("favorite_ids", JSONArray(favoriteIds.toList()).toString()).apply()
                Toast.makeText(ctx, if (wasFavorite) tr("أزيل من المفضلة", "Removed from favorites") else tr("أضيف إلى المفضلة", "Added to favorites"), Toast.LENGTH_SHORT).show()
            }) { Text(if (t.id in favoriteIds) tr("إزالة من المفضلة", "Remove from favorites") else tr("إضافة إلى المفضلة", "Add to favorites")) }
            TextButton(onClick = {
                runCatching {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "audio/*"
                        putExtra(Intent.EXTRA_STREAM, t.uri)
                        putExtra(Intent.EXTRA_SUBJECT, t.title)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(share, tr("مشاركة الملف الصوتي", "Share audio")))
                }.onFailure { Toast.makeText(ctx, tr("تعذرت مشاركة الملف", "Unable to share this file"), Toast.LENGTH_SHORT).show() }
                selected = null
            }) { Text(tr("مشاركة الملف", "Share track")) }
            TextButton(onClick = { selectionMode = true; selectedTrackIds = selectedTrackIds + t.id; selected = null }) { Text(tr("تحديد هذا الملف", "Select this track")) }
            TextButton(onClick = { dialog = "add" }) { Text(tr("إضافة إلى قائمة تشغيل", "Add to playlist")) }
            TextButton(onClick = { dialog = "new"; newName = "" }) { Text(tr("إنشاء قائمة جديدة", "Create new playlist")) }
            TextButton(onClick = { dialog = "details" }) { Text(tr("معلومات الملف وموقعه وحجمه", "File details, path and size")) }
            TextButton(onClick = {
                if (tab == "playlist") lists = lists + (activeList to lists[activeList].orEmpty().filterNot { it == t.id })
                else lists = lists.mapValues { (_, ids) -> ids - t.id }
                putLists(ctx, lists); selected = null
                Toast.makeText(ctx, if (tab == "playlist") tr("أزيل الملف من قائمة التشغيل الحالية فقط", "Removed from this playlist only") else tr("أزيل من قوائم التشغيل فقط ولم يُحذف من الجهاز", "Removed from playlists only; file retained"), Toast.LENGTH_LONG).show()
            }) { Text(if (tab == "playlist") tr("إزالة من هذه القائمة", "Remove from this playlist") else tr("إزالة من قوائم التشغيل", "Remove from playlists only")) }
            TextButton(onClick = { deleteTargets = listOf(t); selected = null; dialog = "delete_tracks" }) { Text(tr("حذف نهائياً من الجهاز", "Permanently delete from device"), color = Color(0xFFFF7777)) }
            TextButton(onClick = { editingTrack = visibleTracks.firstOrNull { it.id == t.id } ?: t; editTitle = t.title; editArtist = t.artist; editAlbum = t.albumName; editCover = t.customCover }) { Text(tr("تعديل الاسم / الخصائص", "Edit name / properties")) }
        } }, confirmButton = { TextButton(onClick = { selected = null }) { Text(tr("إغلاق", "Close")) } })
        if (dialog == "details") AlertDialog(
            containerColor = th.panel, titleContentColor = th.primaryText, textContentColor = th.secondaryText, iconContentColor = th.accent,
            onDismissRequest = { dialog = "" }, title = { Text(tr("تفاصيل الملف", "File details")) }, text = { Column { Text(tr("الفنان", "Artist") + ": " + t.artist); Text(tr("المدة", "Duration") + ": " + time(t.duration)); Text(tr("الحجم", "Size") + ": " + sizeText(t.size)); Text(tr("الألبوم", "Album") + ": " + t.albumName); Text(tr("الموقع", "Location") + ": " + t.path) } }, confirmButton = { TextButton(onClick = { dialog = ""; selected = null }) { Text("OK") } })
    }
}

@Composable
private fun CurrentPositionLabel(position: State<Long>, isCurrent: Boolean, savedPosition: Long, color: Color) {
    Text(time(if (isCurrent) position.value else savedPosition), color = color, fontSize = 11.sp)
}

@Composable
private fun trackTransition(effect: String): AnimatedContentTransitionScope<Track>.() -> ContentTransform = {
    when (effect) {
        "fade" -> fadeIn(tween(180)) togetherWith fadeOut(tween(120))
        "slide" -> (slideInHorizontally(tween(190)) { it / 3 } + fadeIn(tween(160))) togetherWith (slideOutHorizontally(tween(150)) { -it / 4 } + fadeOut(tween(120)))
        "rise" -> (slideInVertically(tween(210)) { it / 2 } + fadeIn(tween(180))) togetherWith (slideOutVertically(tween(150)) { -it / 4 } + fadeOut(tween(120)))
        "drop" -> (slideInVertically(tween(210)) { -it / 2 } + fadeIn(tween(180))) togetherWith (slideOutVertically(tween(150)) { it / 4 } + fadeOut(tween(120)))
        "softzoom" -> (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220))) togetherWith (fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150)))
        "blur" -> (fadeIn(tween(240)) + scaleIn(initialScale = 0.98f, animationSpec = tween(240))) togetherWith fadeOut(tween(160))
        "bounce" -> (slideInHorizontally(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) { it / 2 } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(170)) { -it / 5 } + fadeOut(tween(140)))
        "ripple" -> (fadeIn(tween(260)) + scaleIn(initialScale = 0.90f, animationSpec = tween(260))) togetherWith (fadeOut(tween(170)) + scaleOut(targetScale = 1.04f, animationSpec = tween(170)))
        "shutter" -> (slideInHorizontally(tween(180)) { it } + fadeIn(tween(140))) togetherWith (slideOutHorizontally(tween(150)) { -it } + fadeOut(tween(110)))
        "accordion" -> (slideInVertically(tween(280)) { it / 2 } + scaleIn(initialScale = 0.82f, animationSpec = tween(280)) + fadeIn(tween(220))) togetherWith (slideOutVertically(tween(190)) { -it / 3 } + scaleOut(targetScale = 0.86f, animationSpec = tween(190)) + fadeOut(tween(150)))
        "3d" -> (slideInHorizontally(tween(280)) { it / 2 } + scaleIn(initialScale = 0.78f, animationSpec = tween(280)) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(200)) { -it / 3 } + scaleOut(targetScale = 0.84f, animationSpec = tween(200)) + fadeOut(tween(150)))
        "stack" -> (slideInHorizontally(tween(260)) { it / 3 } + scaleIn(initialScale = 0.88f, animationSpec = tween(260)) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(180)) { -it / 5 } + scaleOut(targetScale = 0.92f, animationSpec = tween(180)) + fadeOut(tween(140)))
        else -> (fadeIn(tween(200)) + scaleIn(initialScale = 0.97f, animationSpec = tween(200))) togetherWith fadeOut(tween(140))
    }
}

@Composable
private fun WaveformBars(playing: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase = transition.animateFloat(0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "phase")
    Canvas(modifier) {
        val count = 32
        val gap = size.width * 0.012f
        val barWidth = (size.width - gap * (count - 1)) / count
        for (i in 0 until count) {
            val amp = if (playing) 0.2f + 0.8f * abs(sin(phase.value + i * 0.45f) * cos(phase.value * 0.7f + i * 0.2f)) else 0.1f
            val h = size.height * amp
            drawRoundRect(color.copy(alpha = 0.45f + 0.55f * amp), topLeft = Offset(i * (barWidth + gap), (size.height - h) / 2f), size = androidx.compose.ui.geometry.Size(barWidth, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f))
        }
    }
}

@Composable
private fun CassetteDeck(track: Track, th: AppTheme, accent: Color, angle: Float) {
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).aspectRatio(1.45f).shadow(14.dp, shape).clip(shape).background(Brush.verticalGradient(listOf(Color(0xFF5A3A24), Color(0xFF2A1B12)))).border(2.dp, accent.copy(alpha = 0.5f), shape)) {
        Art(track, Modifier.align(Alignment.TopCenter).fillMaxWidth(0.86f).fillMaxHeight(0.5f).padding(top = 12.dp), th)
        Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.86f).fillMaxHeight(0.38f).padding(bottom = 12.dp)) {
            drawRoundRect(Color(0xFF14100C), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f))
            val radius = size.height * 0.42f
            listOf(size.width * 0.28f, size.width * 0.72f).forEach { cx ->
                val center = Offset(cx, size.height / 2f)
                drawCircle(Color(0xFFE8DCC8), radius, center)
                for (k in 0 until 6) {
                    val a = Math.toRadians((k * 60f + angle).toDouble())
                    drawLine(Color(0xFF14100C), center, Offset(center.x + radius * 0.85f * cos(a).toFloat(), center.y + radius * 0.85f * sin(a).toFloat()), strokeWidth = 3.dp.toPx())
                }
                drawCircle(Color(0xFF14100C), radius * 0.35f, center)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FullPlayer(track: Track, queue: List<Track>, playing: Boolean, th: AppTheme, ar: Boolean, playerEffect: String, playerTheme: String, playerTitleEffect: String, playerBackgroundImage: String, choosePlayerBackground: () -> Unit, clearPlayerBackground: () -> Unit, currentPositionMs: State<Long>, close: () -> Unit, toggle: () -> Unit, next: () -> Unit, previous: () -> Unit, play: (Track) -> Unit, seekTo: (Long) -> Unit, repeatMode: Int, cycleRepeat: () -> Unit, shuffleEnabled: Boolean, toggleShuffle: () -> Unit, openPlayerSettings: () -> Unit, openEqualizer: () -> Unit) {
    var dx by remember { mutableFloatStateOf(0f) }; var dy by remember { mutableFloatStateOf(0f) }
    val screenEffectTransition = rememberInfiniteTransition(label = "player-edge-colors")
    val screenPhase by screenEffectTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Restart),
        label = "player-edge-colors-phase"
    )
    val playerBackground = when (playerTheme) {
        "3d" -> Color(0xFF171A22)
        "glass" -> Color(0xCC17212D)
        "neon" -> Color(0xFF080B12)
        "cinematic" -> Color(0xFF090A10)
        "wave" -> Color(0xFF0B1720)
        "minimal" -> Color(0xFF101114)
        "luxury" -> Color(0xFF17130D)
        "ambient" -> if (track.quran) Color(0xFF102923) else Color(0xFF17142C)
        "cassette" -> Color(0xFF17130F)
        "vinyl" -> Color(0xFF0D0D12)
        else -> th.bg
    }
    val playerAccent = when (playerTheme) {
        "3d" -> Color(0xFF83B9E8)
        "neon" -> Color(0xFF39D8F2)
        "cinematic" -> Color(0xFFD8B77A)
        "wave" -> Color(0xFF48D6C8)
        "cassette" -> Color(0xFFE2A56D)
        "vinyl" -> Color(0xFFB8A0FF)
        "minimal" -> Color(0xFFE5E7EB)
        "luxury" -> Color(0xFFD6B56D)
        "ambient" -> if (track.quran) Color(0xFF71D6B2) else Color(0xFFB49AFF)
        else -> th.accent
    }
    var reelAngle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing, playerTheme) {
        if (playing && (playerTheme == "vinyl" || playerTheme == "cassette")) {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                reelAngle = (reelAngle + (now - last) / 1_000_000_000f * if (playerTheme == "vinyl") 36f else 90f) % 360f
                last = now
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (playerBackgroundImage.isNotBlank()) {
            AsyncImage(model = Uri.parse(playerBackgroundImage), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.34f)))
        }
        Column(Modifier.fillMaxSize()
        .background(if (playerBackgroundImage.isBlank()) Brush.verticalGradient(listOf(playerBackground, when (playerTheme) { "3d" -> Color(0xFF202D40); "cinematic" -> Color(0xFF19151D); "vinyl" -> Color(0xFF211B30); else -> playerBackground }, Color(0xFF080A10))) else Brush.verticalGradient(listOf(playerBackground.copy(alpha = .58f), playerBackground.copy(alpha = .64f), Color(0xD9080A10))))
        .drawBehind { if (playerTitleEffect != "none") drawPlayerScreenEffect(playerTitleEffect, playerAccent, screenPhase) }
        .pointerInput(track.id) {
        detectDragGestures(onDragEnd = { if (dy > 85) close() else if (dx < -60) next() else if (dx > 60) previous(); dx = 0f; dy = 0f }) { change, d -> dx += d.x; dy += d.y; change.consume() }
    }.padding(horizontal = 20.dp).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().padding(top = 14.dp), contentAlignment = Alignment.Center) { Box(Modifier.width(42.dp).height(5.dp).clip(CircleShape).background(Color.Gray)) }
        Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(onClick = close) { Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Color.White) }; Text(if (ar) "قيد التشغيل" else "Now playing", color = th.primaryText, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center); Spacer(Modifier.width(48.dp)) }
        Spacer(Modifier.weight(0.3f))
        AnimatedContent(targetState = track, transitionSpec = trackTransition(playerEffect), label = "player-carousel") { shownTrack ->
            val carouselIndex = queue.indexOfFirst { it.id == shownTrack.id }.let { if (it < 0) 0 else it }
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                PlayerNeighborCard(queue.getOrNull(carouselIndex - 1), th, false, { previous() }, Modifier.width(58.dp).height(104.dp))
                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(th.panel, th.bg)))) {
                    when (playerTheme) {
                        "cassette" -> CassetteDeck(shownTrack, th, playerAccent, reelAngle)
                        "vinyl" -> Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = reelAngle }, contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = minOf(size.width, size.height) * .46f
                                drawCircle(Color(0xFF17171D), radius, center)
                                for (ring in 1..9) drawCircle(Color(0xFF77717F).copy(alpha = .13f), radius * (0.48f + ring * .05f), center, style = Stroke(width = 1.dp.toPx()))
                                drawCircle(Color(0xFF0B0B10), radius * .22f, center)
                            }
                            Art(shownTrack, Modifier.size(92.dp).clip(CircleShape), th, circular = true)
                        }
                        "luxury" -> Box(Modifier.fillMaxSize().padding(8.dp).border(1.dp, playerAccent.copy(alpha = .8f), RoundedCornerShape(18.dp)).padding(7.dp)) { Art(shownTrack, Modifier.fillMaxSize(), th) }
                        else -> Art(shownTrack, Modifier.fillMaxSize(), th)
                    }
                    if (playerTheme != "cassette" && playerTheme != "vinyl") Art(shownTrack, Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.72f).height(25.dp).graphicsLayer { scaleY = -1f; alpha = 0.14f }, th)
                }
                PlayerNeighborCard(queue.getOrNull(carouselIndex + 1), th, false, { next() }, Modifier.width(58.dp).height(104.dp))
            }
        }
        if (playerTheme == "wave" || playerTheme == "neon" || playerTheme == "ambient") WaveformBars(playing, playerAccent, Modifier.fillMaxWidth().height(40.dp).padding(top = 8.dp))
        Spacer(Modifier.height(24.dp))
        AnimatedContent(targetState = track, transitionSpec = trackTransition(playerEffect), label = "now-playing-track") { animatedTrack ->
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(animatedTrack.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(animatedTrack.artist, color = th.secondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Slider(value = currentPositionMs.value.coerceIn(0L, track.duration.coerceAtLeast(1L)).toFloat(), onValueChange = { seekTo(it.toLong()) }, valueRange = 0f..track.duration.coerceAtLeast(1L).toFloat(), colors = SliderDefaults.colors(thumbColor = playerAccent, activeTrackColor = playerAccent, inactiveTrackColor = Color.Gray.copy(alpha = 0.45f)))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(time(currentPositionMs.value), color = th.secondaryText, fontSize = 11.sp)
                Text("-" + time((track.duration - currentPositionMs.value).coerceAtLeast(0L)) + " / " + time(track.duration), color = th.secondaryText, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (playerTheme == "3d") {
                NeumorphicPlayerButton(Icons.Rounded.SkipPrevious, if (ar) "السابق" else "Previous", previous, th, Modifier.size(62.dp))
                Spacer(Modifier.width(22.dp))
                NeumorphicPlayerButton(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "إيقاف مؤقت" else "تشغيل", toggle, th, Modifier.size(78.dp), primary = true)
                Spacer(Modifier.width(22.dp))
                NeumorphicPlayerButton(Icons.Rounded.SkipNext, if (ar) "التالي" else "Next", next, th, Modifier.size(62.dp))
            } else {
                IconButton(onClick = previous) { Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(42.dp)) }
                IconButton(onClick = toggle, modifier = Modifier.padding(horizontal = 22.dp).size(66.dp).background(playerAccent, CircleShape)) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = th.bg, modifier = Modifier.size(36.dp)) }
                IconButton(onClick = next) { Icon(Icons.Rounded.SkipNext, null, tint = Color.White, modifier = Modifier.size(42.dp)) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = toggleShuffle) {
                Icon(Icons.Rounded.Shuffle, null, tint = if (shuffleEnabled) th.accent else Color.LightGray)
                Text(if (ar) "عشوائي" else "Shuffle", color = if (shuffleEnabled) th.accent else Color.LightGray)
            }
            TextButton(onClick = cycleRepeat) {
                Icon(if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, null, tint = if (repeatMode != Player.REPEAT_MODE_OFF) th.accent else Color.LightGray)
                Text(when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> if (ar) "تكرار ملف" else "Repeat one"
                    Player.REPEAT_MODE_ALL -> if (ar) "تكرار الكل" else "Repeat all"
                    else -> if (ar) "بدون تكرار" else "Repeat off"
                }, color = if (repeatMode != Player.REPEAT_MODE_OFF) th.accent else Color.LightGray)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { TextButton(onClick = openPlayerSettings) { Icon(Icons.Rounded.Tune, null, tint = playerAccent); Text(if (ar) "المظهر والمؤثرات" else "Appearance & effects", color = playerAccent) }; TextButton(onClick = openEqualizer) { Icon(Icons.Rounded.Equalizer, null, tint = playerAccent); Text(if (ar) "المعادل" else "Equalizer", color = playerAccent) } }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (ar) "قائمة التشغيل الحالية" else "Current playlist", color = th.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(queue.size.toString() + " " + if (ar) "ملف" else "tracks", color = th.secondaryText, fontSize = 10.sp)
        }
        LazyRow(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(queue, key = { it.id }) { item ->
                Column(
                    Modifier.width(104.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (item.id == track.id) th.accent.copy(alpha = 0.20f) else th.panel.copy(alpha = 0.72f))
                        .border(if (item.id == track.id) 1.dp else 0.dp, if (item.id == track.id) th.accent.copy(alpha = 0.75f) else Color.Transparent, RoundedCornerShape(13.dp))
                        .clickable { play(item) }
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Art(item, Modifier.size(68.dp), th)
                    Spacer(Modifier.height(5.dp))
                    Text(item.title, color = if (item.id == track.id) th.accent else th.primaryText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Text(item.artist, color = th.secondaryText, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    if (item.id == track.id) Icon(Icons.Rounded.GraphicEq, null, tint = th.accent, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
    }
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPlayerScreenEffect(effect: String, accent: Color, phase: Float) {
    val w = size.width
    val h = size.height
    val shift = (sin(phase) + 1f) * 0.5f
    val gold = Color(0xFFFFD98A)
    val palette = if (effect == "gold") {
        listOf(Color(0xFFFFE7A8), Color(0xFFC58A35), Color(0xFFFFF4D2), Color(0xFF9B6A25))
    } else {
        listOf(accent, Color(0xFF63D8F2), Color(0xFFB58CFF), Color(0xFF63D8C0))
    }
    val c1 = palette[(phase / 1.5708f).toInt().mod(palette.size)]
    val c2 = palette[((phase / 1.5708f).toInt() + 1).mod(palette.size)]
    val edgeAlpha = if (effect == "gold") 0.82f else 0.62f
    val thickness = 3.2f.dp.toPx()
    val topBrush = Brush.horizontalGradient(listOf(Color.Transparent, c1.copy(alpha = edgeAlpha * (0.65f + shift * 0.35f)), c2.copy(alpha = edgeAlpha), Color.Transparent))
    val bottomBrush = Brush.horizontalGradient(listOf(Color.Transparent, c2.copy(alpha = edgeAlpha), c1.copy(alpha = edgeAlpha * (0.65f + (1f - shift) * 0.35f)), Color.Transparent))
    val leftBrush = Brush.verticalGradient(listOf(Color.Transparent, c2.copy(alpha = edgeAlpha), c1.copy(alpha = edgeAlpha * (0.65f + shift * 0.35f)), Color.Transparent))
    val rightBrush = Brush.verticalGradient(listOf(Color.Transparent, c1.copy(alpha = edgeAlpha), c2.copy(alpha = edgeAlpha * (0.65f + (1f - shift) * 0.35f)), Color.Transparent))
    drawLine(topBrush, Offset(0f, thickness / 2f), Offset(w, thickness / 2f), thickness)
    drawLine(bottomBrush, Offset(0f, h - thickness / 2f), Offset(w, h - thickness / 2f), thickness)
    drawLine(leftBrush, Offset(thickness / 2f, 0f), Offset(thickness / 2f, h), thickness)
    drawLine(rightBrush, Offset(w - thickness / 2f, 0f), Offset(w - thickness / 2f, h), thickness)
    if (effect == "gold") {
        for (i in 0..17) {
            val x = (i * 113f + sin(phase + i) * 13f).mod(w)
            val y = if (i % 2 == 0) 8.dp.toPx() + (i % 5) * 3.dp.toPx() else h - 8.dp.toPx() - (i % 5) * 3.dp.toPx()
            drawCircle(gold.copy(alpha = 0.32f + 0.30f * shift), (1.1f + (i % 2) * 0.7f).dp.toPx(), Offset(x, y))
        }
    }
}

@Composable
private fun PlayerTrackTitleEffect(title: String, artist: String, effect: String, accent: Color, secondary: Color) {
    val transition = rememberInfiniteTransition(label = "player-title-effect")
    val phase by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse), label = "title-phase")
    val pulse = 0.97f + phase * 0.06f
    val colors = when (effect) {
        "rainbow" -> listOf(Color(0xFFFF668A), Color(0xFFFFD166), Color(0xFF70E1C1), Color(0xFF69B7FF), Color(0xFFB88CFF))
        "gold" -> listOf(Color(0xFFFFE6A3), Color(0xFFC58A35), Color(0xFFFFF0BD))
        "neon" -> listOf(Color(0xFF66F7FF), Color(0xFFB58CFF), Color(0xFF66F7FF))
        "glitch" -> listOf(Color(0xFFFF6B9D), Color(0xFF72F5FF), Color(0xFFFF6B9D))
        else -> listOf(accent.copy(alpha = 0.72f), accent, Color.White.copy(alpha = 0.92f), accent)
    }
    if (effect == "none") {
        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, color = secondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        return
    }
    Box(Modifier.fillMaxWidth().padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
        if (effect == "waves" || effect == "aurora" || effect == "orbit") {
            Canvas(Modifier.fillMaxWidth().height(54.dp)) {
                val mid = size.height / 2f
                when (effect) {
                    "waves", "aurora" -> for (line in 0..2) {
                        val path = androidx.compose.ui.graphics.Path()
                        for (x in 0..size.width.toInt() step 5) {
                            val y = mid + sin(x / 24f + phase * 5f + line) * (5f + line * 2f)
                            if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
                        }
                        drawPath(path, accent.copy(alpha = if (effect == "aurora") 0.22f else 0.3f), style = Stroke(width = 1.2.dp.toPx()))
                    }
                    "orbit" -> for (i in 0..2) {
                        val x = size.width * (0.2f + i * 0.3f) + sin(phase * 6f + i) * 12.dp.toPx()
                        drawCircle(accent.copy(alpha = 0.45f), 2.dp.toPx(), Offset(x, mid + cos(phase * 6f + i) * 12.dp.toPx()))
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().then(if (effect == "neon") Modifier.border(1.dp, accent.copy(alpha = 0.45f + phase * 0.4f), RoundedCornerShape(14.dp)).padding(vertical = 8.dp) else Modifier), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                if (effect == "glitch") {
                    Text(title, color = Color(0xFF35E9FF).copy(alpha = 0.35f), fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.offset(x = 1.5.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
                    Text(title, color = Color(0xFFFF4F8B).copy(alpha = 0.35f), fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.offset(x = (-1.5).dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
                }
                Text(title, style = androidx.compose.ui.text.TextStyle(
                    brush = Brush.linearGradient(colors, start = androidx.compose.ui.geometry.Offset(phase * 120f, 0f), end = androidx.compose.ui.geometry.Offset(phase * 120f + 420f, 0f)),
                    shadow = androidx.compose.ui.graphics.Shadow(color = (if (effect == "gold") Color(0xFFD9A441) else accent).copy(alpha = if (effect == "minimal") 0.18f else 0.35f + phase * 0.35f), blurRadius = if (effect == "minimal") 4f else 16f)
                ), fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE).graphicsLayer { if (effect == "pulse") { scaleX = pulse; scaleY = pulse } },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Clip)
            }
            Spacer(Modifier.height(3.dp))
            Text(artist, color = secondary, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.padding(top = 6.dp).width(if (effect == "minimal") 42.dp else 76.dp).height(if (effect == "minimal") 1.dp else 2.dp).clip(CircleShape).background(Brush.horizontalGradient(colors)).graphicsLayer { alpha = if (effect == "shimmer") 0.25f + phase * 0.75f else 0.55f })
        }
    }
}

@Composable
private fun PlayerNeighborCard(track: Track?, th: AppTheme, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (track == null) {
        Spacer(modifier.width(54.dp).height(86.dp))
    } else {
        Column(
            modifier.width(68.dp)
                .graphicsLayer { alpha = 0.82f; scaleX = 0.94f; scaleY = 0.94f }
                .clip(RoundedCornerShape(12.dp))
                .background(th.panel.copy(alpha = 0.82f))
                .clickable(onClick = onClick)
                .padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Art(track, Modifier.size(46.dp), th)
            // A faint mirrored tail gives the side covers a glass-reflection finish.
            Art(track, Modifier.size(46.dp, 11.dp).graphicsLayer {
                scaleY = -1f
                alpha = 0.20f
            }, th)
            Text(track.title, color = th.secondaryText, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
        }
    }
}

@Composable
private fun Art(t: Track, m: Modifier, th: AppTheme, circular: Boolean = false) {
    Box(m.clip(if (circular) CircleShape else RoundedCornerShape(13.dp)).background(th.panel), contentAlignment = Alignment.Center) {
        if (t.cover != null) { AsyncImage(model = t.cover, contentDescription = t.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop); Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f))) } else DefaultCoverArtwork(t, Modifier.fillMaxSize(), th)
    }
}
@Composable
private fun MiraBrandBackdrop(effect: String, th: AppTheme, glow: Float, modifier: Modifier = Modifier) {
    if (effect == "off") return
    val transition = rememberInfiniteTransition(label = "mira-backdrop")
    val phase by transition.animateFloat(0f, 6.28318f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "mira-phase")
    Canvas(modifier) {
        if (effect == "waves" || effect == "aurora") for (wave in 0..3) {
            val path = androidx.compose.ui.graphics.Path()
            for (x in 0..size.width.toInt() step 5) {
                val y = size.height * (0.48f + wave * 0.05f) + sin(x / (28f + wave * 7f) + phase + wave * 0.8f) * size.height * 0.06f
                if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
            }
            drawPath(path, th.accent.copy(alpha = (0.16f + (3-wave)*0.025f) * glow), style = Stroke(width = 1.5.dp.toPx()))
        }
        if (effect == "particles" || effect == "aurora") for (i in 0..26) {
            val x = (i * 43f + phase * 18f) % size.width
            val y = size.height * (0.22f + ((i * 17) % 58) / 100f) + sin(phase + i * 0.7f) * 5f
            drawCircle(th.second.copy(alpha = (0.16f + 0.15f * (0.5f + 0.5f * sin(phase + i))) * glow), (1.2f + (i % 3) * 0.7f).dp.toPx(), Offset(x, y))
        }
    }
}

@Composable
private fun SettingsCategoryCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, th: AppTheme, cardAlpha: Float = 1f, cardColor: Color = th.panel, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { onClick() }, colors = CardDefaults.cardColors(containerColor = cardColor.copy(alpha = cardAlpha)), shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = th.accent, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(horizontal = 13.dp)) {
                Text(title, color = th.primaryText, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = th.secondaryText, fontSize = 11.sp)
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = th.accent)
        }
    }
}

@Composable
private fun HomeDashboardTile(title: String, count: String, icon: androidx.compose.ui.graphics.vector.ImageVector, covers: List<Track>, modifier: Modifier, th: AppTheme, cardAlpha: Float = 1f, cardColor: Color = th.panel, click: () -> Unit) {
    Card(modifier.height(112.dp).clickable { click() }, colors = CardDefaults.cardColors(containerColor = cardColor.copy(alpha = cardAlpha)), shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.fillMaxSize().padding(12.dp)) {
            Row(Modifier.align(Alignment.TopEnd), horizontalArrangement = Arrangement.spacedBy((-18).dp)) {
                covers.take(3).forEachIndexed { index, track ->
                    Box(Modifier.size(43.dp).rotate(30f + index * 2).clip(RoundedCornerShape(8.dp)).background(th.bg)) {
                        if (track.cover != null) AsyncImage(track.cover, track.title, Modifier.fillMaxSize())
                        else Art(track, Modifier.fillMaxSize(), th)
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomStart)) {
                Icon(icon, null, tint = th.accent, modifier = Modifier.size(19.dp))
                Text(count, color = th.primaryText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(title, color = th.secondaryText, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun HomeTrackStrip(rows: List<Track>, current: Track?, th: AppTheme, cardAlpha: Float = 1f, play: (Track) -> Unit, menu: (Track) -> Unit, cardColor: Color = th.panel) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
        items(rows, key = { it.id }) { t ->
            Column(Modifier.width(112.dp).clip(RoundedCornerShape(13.dp)).background(if (current?.id == t.id) th.accent.copy(alpha = 0.22f) else cardColor.copy(alpha = cardAlpha)).combinedClickable(onClick = { play(t) }, onLongClick = { menu(t) }).padding(8.dp)) {
                Art(t, Modifier.size(92.dp).align(Alignment.CenterHorizontally), th)
                Text(t.title, color = th.primaryText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                Text(t.artist, color = th.secondaryText, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Tile(title: String, count: String, icon: androidx.compose.ui.graphics.vector.ImageVector, m: Modifier, th: AppTheme, click: () -> Unit) {
    Card(m.clickable { click() }, colors = CardDefaults.cardColors(containerColor = th.panel), shape = RoundedCornerShape(18.dp)) { Column(Modifier.padding(15.dp)) { Icon(icon, null, tint = th.accent); Text(count, color = th.primaryText, fontSize = 24.sp, fontWeight = FontWeight.Bold); Text(title, color = th.secondaryText) } }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackRows(rows: List<Track>, current: Track?, th: AppTheme, play: (Track) -> Unit, menu: (Track) -> Unit, move: (Int, Int) -> Unit, modifier: Modifier = Modifier, selectedIds: Set<Long> = emptySet(), onToggleSelect: ((Track) -> Unit)? = null, circular: Boolean = false, cardColor: Color = th.panel, cardAlpha: Float = 1f) {
    val listState = rememberLazyListState()
    var draggingTrack by remember { mutableStateOf<Track?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dropIndex by remember { mutableIntStateOf(-1) }
    var dragPointerY by remember { mutableFloatStateOf(0f) }
    var draggedHeight by remember { mutableFloatStateOf(72f) }
    val latestRows by rememberUpdatedState(rows)
    val latestMove by rememberUpdatedState(move)
    val scope = rememberCoroutineScope()

    LaunchedEffect(draggingTrack?.id) {
        while (draggingTrack != null) {
            val info = listState.layoutInfo
            val edge = 72f
            when {
                dragPointerY < info.viewportStartOffset + edge -> listState.scrollBy(-18f)
                dragPointerY > info.viewportEndOffset - edge -> listState.scrollBy(18f)
            }
            val target = listState.layoutInfo.visibleItemsInfo
                .filter { it.key != draggingTrack?.id }
                .minByOrNull { kotlin.math.abs(dragPointerY - (it.offset + it.size / 2f)) }
            if (target != null) {
                val center = target.offset + target.size / 2f
                dropIndex = (if (dragPointerY > center) target.index + 1 else target.index)
                    .coerceIn(0, (latestRows.size - 1).coerceAtLeast(0))
            }
            delay(16L)
        }
    }

    Box(
        modifier = modifier.fillMaxWidth().pointerInput(Unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { point ->
                    val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { point.y >= it.offset && point.y <= it.offset + it.size }
                    val track = hit?.key?.let { key -> latestRows.firstOrNull { it.id == (key as? Long) } }
                    if (hit != null && track != null) {
                        draggingTrack = track
                        dragStartIndex = latestRows.indexOfFirst { it.id == track.id }
                        dropIndex = dragStartIndex
                        dragPointerY = point.y
                        draggedHeight = hit.size.toFloat()
                    }
                },
                onDragEnd = {
                    val from = dragStartIndex
                    val to = dropIndex
                    if (from >= 0 && to >= 0 && from != to) latestMove(from, to.coerceIn(0, (latestRows.size - 1).coerceAtLeast(0)))
                    draggingTrack = null
                    dragStartIndex = -1
                    dropIndex = -1
                },
                onDragCancel = {
                    draggingTrack = null
                    dragStartIndex = -1
                    dropIndex = -1
                }
            ) { change, amount ->
                if (draggingTrack != null) {
                    dragPointerY = (dragPointerY + amount.y).coerceIn(0f, size.height.toFloat())
                    change.consume()
                    val target = listState.layoutInfo.visibleItemsInfo
                        .filter { it.key != draggingTrack?.id }
                        .minByOrNull { kotlin.math.abs(dragPointerY - (it.offset + it.size / 2f)) }
                    if (target != null) {
                        val center = target.offset + target.size / 2f
                        dropIndex = (if (dragPointerY > center) target.index + 1 else target.index)
                            .coerceIn(0, (latestRows.size - 1).coerceAtLeast(0))
                    }
                    val info = listState.layoutInfo
                    if (dragPointerY < info.viewportStartOffset + 72f) scope.launch { listState.scrollBy(-22f) }
                    else if (dragPointerY > info.viewportEndOffset - 72f) scope.launch { listState.scrollBy(22f) }
                }
            }
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
        ) {
            items(rows, key = { it.id }) { t ->
                val isDragging = draggingTrack?.id == t.id
                Row(
                    Modifier.fillMaxWidth()
                        .graphicsLayer { alpha = if (isDragging) .12f else 1f }
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            when {
                                draggingTrack != null && dropIndex == rows.indexOfFirst { it.id == t.id } -> th.accent.copy(alpha = .16f)
                                current?.id == t.id -> th.accent.copy(alpha = .24f)
                                else -> cardColor.copy(alpha = cardAlpha)
                            }
                        )
                        .padding(vertical = 5.dp, horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(Modifier.weight(1f).clickable { if (onToggleSelect != null) onToggleSelect(t) else play(t) }, verticalAlignment = Alignment.CenterVertically) {
                        if (onToggleSelect != null) Checkbox(checked = t.id in selectedIds, onCheckedChange = { onToggleSelect(t) })
                        Art(t, Modifier.size(46.dp), th, circular)
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Text(t.title, color = if (current?.id == t.id) th.accent else Color.White, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                            Text(t.artist + " • " + time(t.duration), color = th.secondaryText, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    IconButton(onClick = { menu(t) }) { Icon(Icons.Rounded.MoreVert, null, tint = Color.LightGray) }
                    Icon(Icons.Rounded.DragHandle, null, tint = th.accent, modifier = Modifier.padding(horizontal = 8.dp))
                }
            }
        }
        draggingTrack?.let { t ->
            Row(
                Modifier.fillMaxWidth()
                    .zIndex(10f)
                    .offset { IntOffset(0, (dragPointerY - draggedHeight / 2f).roundToInt()) }
                    .graphicsLayer { scaleX = 1.035f; scaleY = 1.035f; shadowElevation = 16.dp.toPx() }
                    .clip(RoundedCornerShape(13.dp))
                    .background(th.accent.copy(alpha = .48f))
                    .padding(vertical = 5.dp, horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Art(t, Modifier.size(46.dp), th, circular)
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(t.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(t.artist + " • " + time(t.duration), color = Color.White.copy(alpha = .78f), fontSize = 11.sp, maxLines = 1)
                }
                Icon(Icons.Rounded.DragHandle, null, tint = Color.White, modifier = Modifier.padding(horizontal = 8.dp))
            }
        }
    }
}


private fun sampleBackgroundColor(context: Context, uriString: String): Color? {
    return try {
        val options = BitmapFactory.Options().apply { inSampleSize = 8 }
        val bitmap = context.contentResolver.openInputStream(Uri.parse(uriString))?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        try {
            var red = 0.0; var green = 0.0; var blue = 0.0; var weightTotal = 0.0
            val stepX = (bitmap.width / 24).coerceAtLeast(1)
            val stepY = (bitmap.height / 24).coerceAtLeast(1)
            for (y in 0 until bitmap.height step stepY) for (x in 0 until bitmap.width step stepX) {
                val pixel = bitmap.getPixel(x, y)
                val r = android.graphics.Color.red(pixel).toDouble()
                val g = android.graphics.Color.green(pixel).toDouble()
                val b = android.graphics.Color.blue(pixel).toDouble()
                val maxChannel = maxOf(r, g, b); val minChannel = minOf(r, g, b)
                val saturation = if (maxChannel <= 0.0) 0.0 else (maxChannel - minChannel) / maxChannel
                val weight = 0.35 + saturation
                red += r * weight; green += g * weight; blue += b * weight; weightTotal += weight
            }
            if (weightTotal <= 0.0) null else Color(android.graphics.Color.rgb(
                (red / weightTotal).roundToInt().coerceIn(0, 255),
                (green / weightTotal).roundToInt().coerceIn(0, 255),
                (blue / weightTotal).roundToInt().coerceIn(0, 255)
            ))
        } finally { bitmap.recycle() }
    } catch (_: Exception) { null }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrackLibraryView(rows: List<Track>, current: Track?, th: AppTheme, play: (Track) -> Unit, menu: (Track) -> Unit, move: (Int, Int) -> Unit, layout: String, artShape: String, selectedIds: Set<Long>, onToggleSelect: ((Track) -> Unit)?, modifier: Modifier = Modifier, cardColor: Color = th.panel, cardAlpha: Float = 0.78f) {
    val circular = artShape == "circle"
    when (layout) {
        "grid" -> {
            val gridState = rememberLazyGridState()
            var draggingTrack by remember { mutableStateOf<Track?>(null) }
            var dragStartIndex by remember { mutableIntStateOf(-1) }
            var dropIndex by remember { mutableIntStateOf(-1) }
            var dragPointer by remember { mutableStateOf(Offset.Zero) }
            var draggedSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
            val latestRows by rememberUpdatedState(rows)
            val latestMove by rememberUpdatedState(move)
            val scope = rememberCoroutineScope()
            LaunchedEffect(draggingTrack?.id) {
                while (draggingTrack != null) {
                    val info = gridState.layoutInfo
                    when {
                        dragPointer.y < info.viewportStartOffset + 78f -> gridState.scrollBy(-18f)
                        dragPointer.y > info.viewportEndOffset - 78f -> gridState.scrollBy(18f)
                    }
                    val target = gridState.layoutInfo.visibleItemsInfo.filter { it.key != draggingTrack?.id }
                        .minByOrNull { item ->
                            val dx = dragPointer.x - (item.offset.x + item.size.width / 2f)
                            val dy = dragPointer.y - (item.offset.y + item.size.height / 2f)
                            dx * dx + dy * dy
                        }
                    if (target != null) {
                        val centerX = target.offset.x + target.size.width / 2f
                        val centerY = target.offset.y + target.size.height / 2f
                        val after = dragPointer.y > centerY || (kotlin.math.abs(dragPointer.y - centerY) < target.size.height * .25f && dragPointer.x > centerX)
                        dropIndex = (target.index + if (after) 1 else 0).coerceIn(0, (latestRows.size - 1).coerceAtLeast(0))
                    }
                    delay(16L)
                }
            }
            Box(modifier.pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { point ->
                        val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull {
                            point.x >= it.offset.x && point.x <= it.offset.x + it.size.width &&
                            point.y >= it.offset.y && point.y <= it.offset.y + it.size.height
                        }
                        val track = hit?.key?.let { key -> latestRows.firstOrNull { it.id == (key as? Long) } }
                        if (hit != null && track != null) {
                            draggingTrack = track
                            dragStartIndex = latestRows.indexOfFirst { it.id == track.id }
                            dropIndex = dragStartIndex
                            dragPointer = point
                            draggedSize = hit.size
                        }
                    },
                    onDragEnd = {
                        val from = dragStartIndex
                        val to = dropIndex
                        if (from >= 0 && to >= 0 && from != to) latestMove(from, to.coerceIn(0, (latestRows.size - 1).coerceAtLeast(0)))
                        draggingTrack = null
                        dragStartIndex = -1
                        dropIndex = -1
                    },
                    onDragCancel = {
                        draggingTrack = null
                        dragStartIndex = -1
                        dropIndex = -1
                    }
                ) { change, amount ->
                    if (draggingTrack != null) {
                        dragPointer += amount
                        change.consume()
                        val target = gridState.layoutInfo.visibleItemsInfo.filter { it.key != draggingTrack?.id }
                            .minByOrNull { item ->
                                val dx = dragPointer.x - (item.offset.x + item.size.width / 2f)
                                val dy = dragPointer.y - (item.offset.y + item.size.height / 2f)
                                dx * dx + dy * dy
                            }
                        if (target != null) {
                            val centerX = target.offset.x + target.size.width / 2f
                            val centerY = target.offset.y + target.size.height / 2f
                            val after = dragPointer.y > centerY || (kotlin.math.abs(dragPointer.y - centerY) < target.size.height * .25f && dragPointer.x > centerX)
                            dropIndex = (target.index + if (after) 1 else 0).coerceIn(0, (latestRows.size - 1).coerceAtLeast(0))
                        }
                        val info = gridState.layoutInfo
                        if (dragPointer.y < info.viewportStartOffset + 78f) scope.launch { gridState.scrollBy(-22f) }
                        else if (dragPointer.y > info.viewportEndOffset - 78f) scope.launch { gridState.scrollBy(22f) }
                    }
                }
            }) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3), state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    gridItems(rows, key = { it.id }) { t ->
                        val isDragging = draggingTrack?.id == t.id
                        Column(
                            Modifier.graphicsLayer { alpha = if (isDragging) .12f else 1f }
                                .clip(RoundedCornerShape(14.dp))
                                .background(when {
                                    draggingTrack != null && dropIndex == rows.indexOfFirst { it.id == t.id } -> th.accent.copy(alpha = .16f)
                                    current?.id == t.id -> th.accent.copy(alpha = maxOf(.18f, cardAlpha * .34f))
                                    else -> cardColor.copy(alpha = cardAlpha)
                                })
                                .clickable { if (onToggleSelect != null) onToggleSelect(t) else play(t) }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box {
                                Art(t, Modifier.fillMaxWidth().aspectRatio(1f), th, circular)
                                if (onToggleSelect != null) Checkbox(checked = t.id in selectedIds, onCheckedChange = { onToggleSelect(t) }, modifier = Modifier.align(Alignment.TopEnd))
                            }
                            Text(t.title, color = th.primaryText, maxLines = 1, overflow = TextOverflow.Clip, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                            Text(time(t.duration), color = th.secondaryText, fontSize = 10.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { menu(t) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Rounded.MoreVert, null, tint = th.secondaryText) }
                                Icon(Icons.Rounded.DragHandle, null, tint = th.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                draggingTrack?.let { t ->
                    Column(
                        Modifier.offset { IntOffset((dragPointer.x - draggedSize.width / 2f).roundToInt(), (dragPointer.y - draggedSize.height / 2f).roundToInt()) }
                            .zIndex(10f).width(with(LocalDensity.current) { draggedSize.width.toDp() })
                            .graphicsLayer { scaleX = 1.04f; scaleY = 1.04f; shadowElevation = 16.dp.toPx() }
                            .clip(RoundedCornerShape(14.dp)).background(th.accent.copy(alpha = .48f)).padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Art(t, Modifier.fillMaxWidth().aspectRatio(1f), th, circular)
                        Text(t.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                        Text(time(t.duration), color = Color.White.copy(alpha = .8f), fontSize = 10.sp)
                    }
                }
            }
        }
        "free" -> {
            val horizontal = rememberScrollState()
            val vertical = rememberScrollState()
            BoxWithConstraints(modifier = modifier) {
                val canvasWidth = maxWidth * 2.15f
                Column(Modifier.width(canvasWidth).horizontalScroll(horizontal).verticalScroll(vertical).padding(10.dp)) {
                    rows.chunked(4).forEachIndexed { rowIndex, group ->
                        Row(Modifier.fillMaxWidth().padding(start = if (rowIndex % 2 == 0) 0.dp else 48.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                            group.forEach { t ->
                                Column(Modifier.width(112.dp).clip(RoundedCornerShape(18.dp)).background(if (current?.id == t.id) th.accent.copy(alpha = .18f) else cardColor.copy(alpha = cardAlpha)).clickable { if (onToggleSelect != null) onToggleSelect(t) else play(t) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box {
                                        Art(t, Modifier.size(76.dp), th, circular)
                                        if (onToggleSelect != null) Checkbox(checked = t.id in selectedIds, onCheckedChange = { onToggleSelect(t) }, modifier = Modifier.align(Alignment.TopEnd))
                                    }
                                    Text(t.title, color = th.primaryText, maxLines = 1, overflow = TextOverflow.Clip, fontSize = 11.sp, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                                    Text(t.artist, color = th.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
        else -> TrackRows(rows, current, th, play, menu, move, modifier, selectedIds, onToggleSelect, circular, cardColor, cardAlpha)
    }
}

@Composable
private fun DefaultCoverArtwork(track: Track, modifier: Modifier, th: AppTheme) {
    val base = if (track.quran) Color(0xFF142D32) else Color(0xFF17152E)
    val glow = if (track.quran) Color(0xFF56C6AE) else Color(0xFF8C79FF)
    Box(modifier.clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(base, th.panel, Color(0xFF080B16)))), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = minOf(size.width, size.height) * 0.30f
            for (i in 1..4) {
                drawCircle(glow.copy(alpha = 0.12f / i), radius = radius * (0.72f + i * 0.22f), center = center, style = Stroke(width = (1.5f + i).dp.toPx()))
            }
            val bars = listOf(.20f,.36f,.58f,.82f,.56f,.34f,.68f,.42f,.22f)
            val gap = size.width * .035f
            val barW = (size.width * .58f - gap * (bars.size - 1)) / bars.size
            val startX = (size.width - (barW * bars.size + gap * (bars.size - 1))) / 2f
            bars.forEachIndexed { i, h ->
                val height = size.height * h * .34f
                drawRoundRect(glow.copy(alpha = .42f + (i % 3) * .16f), topLeft = Offset(startX + i * (barW + gap), center.y - height / 2f), size = androidx.compose.ui.geometry.Size(barW, height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW))
            }
        }
        Icon(if (track.quran) Icons.Rounded.MenuBook else Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size( if (track.quran) 38.dp else 42.dp ))
    }
}

@Composable
private fun NeumorphicPlayerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    th: AppTheme,
    modifier: Modifier = Modifier,
    primary: Boolean = false
) {
    val shape = CircleShape
    val face = if (primary) Brush.linearGradient(listOf(th.accent, th.accent.copy(alpha = 0.72f))) else Brush.linearGradient(listOf(Color(0xFF303642), Color(0xFF171B23)))
    Box(
        modifier
            .shadow(if (primary) 18.dp else 12.dp, shape)
            .clip(shape)
            .background(face)
            .border(1.dp, if (primary) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f), shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxSize().padding(3.dp).border(1.dp, Color.Black.copy(alpha = if (primary) 0.06f else 0.25f), shape))
        Icon(icon, contentDescription = description, tint = if (primary) Color(0xFF10141B) else Color(0xFFE5EAF3), modifier = Modifier.size(if (primary) 38.dp else 30.dp))
    }
}


@Composable
private fun PlaylistPlaybackButtons(queue: List<Track>, playPlaylist: (List<Track>, Boolean) -> Unit, th: AppTheme, ar: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        IconButton(enabled = queue.isNotEmpty(), onClick = { playPlaylist(queue, false) }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.PlayArrow, if (ar) "تشغيل القائمة" else "Play playlist", tint = th.accent.copy(alpha = if (queue.isNotEmpty()) 1f else .35f))
        }
        IconButton(enabled = queue.isNotEmpty(), onClick = { playPlaylist(queue, true) }, modifier = Modifier.weight(1f)) {
            Icon(Icons.Rounded.Shuffle, if (ar) "تشغيل عشوائي للقائمة" else "Shuffle playlist", tint = th.accent.copy(alpha = if (queue.isNotEmpty()) 1f else .35f))
        }
    }
}
