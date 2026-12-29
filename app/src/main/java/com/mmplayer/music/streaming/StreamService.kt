package com.mmplayer.music.streaming

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Network
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

private const val TAG = "MMplayerStream"
private const val CHANNEL = "mira_stream"
private const val NOTIFICATION = 922
private const val EXTRA_SESSION = "stream_session"

internal data class MiraTarget(val host: String, val port: Int, val token: String, val network: Network)
internal enum class StreamPlayback { IDLE, PREPARING, PLAYING, PAUSED, BUFFERING, SUSPENDED }

internal object StreamSession {
    private val mutableActive = MutableStateFlow(false)
    val active = mutableActive.asStateFlow()
    private val mutablePlayback = MutableStateFlow(StreamPlayback.IDLE)
    val playback = mutablePlayback.asStateFlow()
    private val mutableFeedback = MutableStateFlow("")
    val feedback = mutableFeedback.asStateFlow()

    @Volatile var source: MediaSourceServer? = null
        set(value) {
            field = value
            mutableActive.value = value != null
            mutableFeedback.value = ""
            mutablePlayback.value = if (value == null) StreamPlayback.IDLE else StreamPlayback.PREPARING
        }
    @Volatile var target: MiraTarget? = null
    @Volatile var googleCast = false

    fun updatePlayback(expected: MediaSourceServer, value: StreamPlayback) {
        if (source === expected) mutablePlayback.value = value
    }
    fun report(expected: MediaSourceServer, message: String) {
        if (source === expected) mutableFeedback.value = message
    }

    fun stop(context: Context, disconnectCast: Boolean = true) {
        val oldSource = source
        val oldTarget = target
        val wasCast = googleCast
        target = null
        googleCast = false
        source = null
        if (oldTarget != null) Thread {
            runCatching { miraControl(oldTarget, "stop") }
                .onFailure { Log.w(TAG, "MIRA stop command failed", it) }
        }.start()
        if (wasCast && disconnectCast) {
            val end = Runnable {
                runCatching { CastContext.getSharedInstance(context).sessionManager.endCurrentSession(true) }
                    .onFailure { Log.w(TAG, "Cast disconnect failed", it) }
            }
            if (Looper.myLooper() == Looper.getMainLooper()) end.run()
            else Handler(Looper.getMainLooper()).post(end)
        }
        oldSource?.closeStream()
        context.stopService(Intent(context, StreamService::class.java))
    }
}

class StreamService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val commandMutex = Mutex()
    private var wake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null
    private var serviceSource: MediaSourceServer? = null
    private var castContext: CastContext? = null
    private var remoteClient: RemoteMediaClient? = null
    private var session: MediaSession? = null
    private var observer: Job? = null

    private val remoteCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() = updateCastPlayback()
        override fun onMediaError(error: com.google.android.gms.cast.MediaError) {
            val source = serviceSource ?: return
            if (!StreamSession.googleCast || StreamSession.source !== source) return
            // A receiver media error can be recoverable. Do not destroy its URL
            // or disconnect the Cast session while the receiver reconnects.
            StreamSession.report(source, tr("أبلغ Cast عن مشكلة في الملف أو الاتصال؛ أعد المحاولة.",
                "Cast reported a media or network issue; retry."))
        }
    }

    private val castListener = object : CastSessionCallbacks() {
        override fun onSessionEnded(session: CastSession, error: Int) = clearEndedCast()
        override fun onSessionResumeFailed(session: CastSession, error: Int) = clearEndedCast()
        override fun onSessionSuspended(session: CastSession, reason: Int) {
            serviceSource?.let { StreamSession.updatePlayback(it, StreamPlayback.SUSPENDED) }
            // Keep the source and locks alive while Cast SDK reconnects.
        }
        override fun onSessionResumed(session: CastSession, suspended: Boolean) {
            attachCastClient(session.remoteMediaClient)
            updateCastPlayback()
        }
    }

    private fun clearEndedCast() {
        if (StreamSession.googleCast && StreamSession.source === serviceSource) {
            StreamSession.stop(this, disconnectCast = false)
        }
    }

    private fun attachCastClient(client: RemoteMediaClient?) {
        if (remoteClient === client) return
        remoteClient?.unregisterCallback(remoteCallback)
        remoteClient = client
        client?.registerCallback(remoteCallback)
    }

    private fun updateCastPlayback() {
        val source = serviceSource ?: return
        if (!StreamSession.googleCast || StreamSession.source !== source) return
        val client = remoteClient ?: return
        val state = when {
            client.isPlaying -> StreamPlayback.PLAYING
            client.isPaused -> StreamPlayback.PAUSED
            client.isBuffering -> StreamPlayback.BUFFERING
            else -> return
        }
        StreamSession.updatePlayback(source, state)
        if (state == StreamPlayback.PLAYING) StreamSession.report(source, "")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val source = StreamSession.source
        if (source == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        val action = intent?.action
        // An immutable PendingIntent from an earlier stream must never control a new stream.
        if (action != null && intent.getStringExtra(EXTRA_SESSION) != source.sessionId) {
            if (serviceSource == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        if (action == "stop") {
            StreamSession.stop(this)
            return START_NOT_STICKY
        }
        if (serviceSource !== source) {
            serviceSource = source
            ensureChannel()
            // Respond to startForegroundService immediately, before any network operations.
            startForeground(NOTIFICATION, notification(source, StreamSession.playback.value))
            acquireLocks(source)
            observer?.cancel()
            observer = scope.launch {
                StreamSession.playback.combine(StreamSession.feedback) { state, _ -> state }.collect { state ->
                    if (StreamSession.source === source) {
                        updateNotification(source, state)
                    }
                }
            }
        }
        if (StreamSession.googleCast && castContext == null) observeCast()
        if (action != null) dispatch(source, action)
        return START_NOT_STICKY
    }

    private fun observeCast() {
        runCatching { CastContext.getSharedInstance(this) }.onSuccess { context ->
            castContext = context
            context.sessionManager.addSessionManagerListener(castListener, CastSession::class.java)
            attachCastClient(context.sessionManager.currentCastSession?.remoteMediaClient)
        }.onFailure { Log.w(TAG, "Cast background observer unavailable", it) }
    }

    @Suppress("DEPRECATION")
    private fun acquireLocks(source: MediaSourceServer) {
        if (wake == null) {
            wake = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MMplayer:TVStream").apply {
                    setReferenceCounted(false)
                    acquire(6 * 60 * 60 * 1000L)
                }
        }
        if (source.route.wifi && wifi == null) {
            runCatching {
                // A local TV stream requires Wi-Fi even with the display off.
                // The lock is scoped to the explicit foreground stream, not the app lifetime.
                applicationContext.getSystemService(WifiManager::class.java)
                    .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "MMplayer:TVStream")
                    .apply { setReferenceCounted(false); acquire() }
            }.onSuccess { wifi = it }
                .onFailure { Log.w(TAG, "Unable to acquire stream Wi-Fi lock", it) }
        }
    }

    private fun ensureChannel() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, tr("البث إلى التلفاز", "TV streaming"), NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun tr(arabic: String, english: String) =
        if (getSharedPreferences("mmplayer", MODE_PRIVATE).getString("lang", "ar") != "en") arabic else english

    private fun action(source: MediaSourceServer, command: String, icon: Int, title: String): Notification.Action =
        Notification.Action.Builder(icon, title, commandIntent(source, command)).build()

    private fun commandIntent(source: MediaSourceServer, command: String): PendingIntent =
        PendingIntent.getService(
            this, command.hashCode(), Intent(this, StreamService::class.java).setAction(command)
                .setData(android.net.Uri.parse("mira-stream-command://session/${source.sessionId}/$command"))
                .putExtra(EXTRA_SESSION, source.sessionId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun openIntent(source: MediaSourceServer): PendingIntent =
        PendingIntent.getActivity(
            this, 921, StreamActivity.intent(this, source.uri, source.title, source.mime.startsWith("video/"), 0L),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun notification(source: MediaSourceServer, state: StreamPlayback): Notification {
        val paused = state == StreamPlayback.PAUSED
        val ready = state == StreamPlayback.PLAYING || paused || state == StreamPlayback.BUFFERING
        val builder = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(tr("بث MIRA إلى التلفاز", "MIRA TV streaming"))
            .setContentText(source.title)
            .setSubText(StreamSession.feedback.value.ifBlank { when (state) {
                StreamPlayback.PREPARING -> tr("جارٍ الاتصال…", "Connecting…")
                StreamPlayback.BUFFERING -> tr("جارٍ التحميل…", "Buffering…")
                StreamPlayback.SUSPENDED -> tr("بانتظار إعادة الاتصال", "Waiting to reconnect")
                StreamPlayback.PAUSED -> tr("متوقف مؤقتاً", "Paused")
                else -> tr("البث نشط", "Streaming")
            } })
            .setContentIntent(openIntent(source)).setOngoing(true).setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_TRANSPORT)
        if (ready) {
            builder.addAction(action(source, "back", android.R.drawable.ic_media_rew, tr("رجوع 10 ثوانٍ", "Back 10 seconds")))
            builder.addAction(action(source, if (paused) "play" else "pause",
                if (paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (paused) tr("تشغيل", "Play") else tr("إيقاف مؤقت", "Pause")))
            builder.addAction(action(source, "forward", android.R.drawable.ic_media_ff, tr("تقديم 10 ثوانٍ", "Forward 10 seconds")))
        }
        builder.addAction(action(source, "stop", android.R.drawable.ic_menu_close_clear_cancel, tr("إنهاء البث", "Stop streaming")))
        // MIRA's local receiver uses our native session. Google Cast already
        // owns its own media session, so avoid a competing second session.
        session?.let { media ->
            val style = Notification.MediaStyle().setMediaSession(media.sessionToken)
            if (ready) style.setShowActionsInCompactView(0, 1, 2)
            builder.setStyle(style)
        }
        return builder.build()
    }

    private fun updateNotification(source: MediaSourceServer, state: StreamPlayback) {
        if (StreamSession.target != null && !StreamSession.googleCast) {
            val media = session ?: MediaSession(this, "MIRA TV stream").also { created ->
                session = created
                created.setSessionActivity(openIntent(source))
                // Tell Android this is remote playback, not a competing local audio player.
                // The MIRA control protocol does not expose receiver volume, so use a fixed provider.
                created.setPlaybackToRemote(object : android.media.VolumeProvider(
                    android.media.VolumeProvider.VOLUME_CONTROL_FIXED, 1, 1) {})
                created.setMetadata(MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, source.title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "MIRA TV").build())
                created.setCallback(object : MediaSession.Callback() {
                    override fun onPlay() = dispatch(source, "play")
                    override fun onPause() = dispatch(source, "pause")
                    override fun onStop() = dispatch(source, "stop")
                    override fun onRewind() = dispatch(source, "back")
                    override fun onFastForward() = dispatch(source, "forward")
                    override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                        if (action in setOf("back", "forward", "stop")) dispatch(source, action)
                    }
                })
                created.isActive = true
            }
            val platformState = when (state) {
                StreamPlayback.PLAYING -> PlaybackState.STATE_PLAYING
                StreamPlayback.PAUSED -> PlaybackState.STATE_PAUSED
                StreamPlayback.BUFFERING -> PlaybackState.STATE_BUFFERING
                else -> PlaybackState.STATE_CONNECTING
            }
            media.setPlaybackState(
                PlaybackState.Builder().setState(platformState, PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    if (state == StreamPlayback.PLAYING) 1f else 0f)
                    .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
                        PlaybackState.ACTION_REWIND or PlaybackState.ACTION_FAST_FORWARD)
                    .addCustomAction("back", tr("رجوع 10 ثوانٍ", "Back 10 seconds"), android.R.drawable.ic_media_rew)
                    .addCustomAction("forward", tr("تقديم 10 ثوانٍ", "Forward 10 seconds"), android.R.drawable.ic_media_ff)
                    .addCustomAction("stop", tr("إنهاء البث", "Stop streaming"), android.R.drawable.ic_menu_close_clear_cancel)
                    .build()
            )
        }
        if (StreamSession.googleCast && castContext == null) observeCast()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(source, state))
    }

    private fun dispatch(source: MediaSourceServer, command: String) {
        if (StreamSession.source !== source) return
        if (command == "stop") {
            StreamSession.stop(this)
            return
        }
        if (command !in setOf("play", "pause", "back", "forward")) return
        val target = StreamSession.target
        if (target != null) {
            scope.launch {
                commandMutex.withLock {
                    if (StreamSession.source !== source) return@withLock
                    try {
                        withContext(Dispatchers.IO) { miraControl(target, command) }
                        if (command == "play") StreamSession.updatePlayback(source, StreamPlayback.PLAYING)
                        if (command == "pause") StreamSession.updatePlayback(source, StreamPlayback.PAUSED)
                        StreamSession.report(source, "")
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Log.w(TAG, "MIRA remote control failed", error)
                        StreamSession.report(source, tr("تعذر التحكم بالتلفاز؛ حاول مجدداً.", "TV control failed; retry."))
                    }
                }
            }
        } else if (StreamSession.googleCast) {
            val client = remoteClient
            if (client == null || castContext?.sessionManager?.currentCastSession?.isConnected != true) {
                StreamSession.report(source, tr("بانتظار إعادة اتصال Cast.", "Waiting for Cast reconnection."))
                return
            }
            runCatching {
                when (command) {
                    "play" -> client.play()
                    "pause" -> client.pause()
                    "back" -> client.seek((client.approximateStreamPosition - 10_000).coerceAtLeast(0))
                    else -> client.seek((client.approximateStreamPosition + 10_000)
                        .coerceAtMost(client.streamDuration.takeIf { it > 0 } ?: Long.MAX_VALUE))
                }.setResultCallback { result ->
                    if (!result.status.isSuccess) {
                        StreamSession.report(source, tr("تعذر أمر Cast (رمز ${result.status.statusCode}).",
                            "Cast command failed (code ${result.status.statusCode})."))
                    }
                }
            }.onFailure { Log.w(TAG, "Cast remote control failed", it) }
        }
    }

    override fun onDestroy() {
        observer?.cancel()
        scope.cancel()
        session?.release()
        session = null
        attachCastClient(null)
        castContext?.sessionManager?.removeSessionManagerListener(castListener, CastSession::class.java)
        castContext = null
        wifi?.let { if (it.isHeld) it.release() }
        wifi = null
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        if (StreamSession.source != null && StreamSession.source === serviceSource) StreamSession.stop(this)
        super.onDestroy()
    }

    companion object {
        fun control(context: Context, command: String) {
            val source = StreamSession.source ?: return
            val intent = Intent(context, StreamService::class.java).setAction(command)
                .putExtra(EXTRA_SESSION, source.sessionId)
            // Active sessions already own a running foreground service.
            ContextCompat.startForegroundService(context, intent)
        }
    }
}

internal fun miraRequest(host: String, port: Int, endpoint: String, data: JSONObject, network: Network): JSONObject {
    require(isLanIp(host) && port in 1024..65535)
    val conn = network.openConnection(java.net.URL("http://$host:$port/$endpoint"), java.net.Proxy.NO_PROXY) as java.net.HttpURLConnection
    return try {
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode != 200) error("TV rejected request (HTTP " + conn.responseCode + ")")
        JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
    } finally { conn.disconnect() }
}

internal fun miraControl(target: MiraTarget, cmd: String) =
    miraRequest(target.host, target.port, "control",
        JSONObject().put("token", target.token).put("command", cmd), target.network)
