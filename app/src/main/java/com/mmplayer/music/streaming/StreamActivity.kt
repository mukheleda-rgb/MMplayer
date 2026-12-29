package com.mmplayer.music.streaming

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.mmplayer.music.AppTheme
import com.mmplayer.music.appThemes
import com.mmplayer.music.appThemeForMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.ArrayDeque
import java.util.concurrent.Executors

private const val TAG = "MMplayerStream"
private data class MiraDevice(val name: String, val ip: String, val port: Int)

class StreamActivity : AppCompatActivity() {
    private var host by mutableStateOf("")
    private var port by mutableStateOf("8765")
    private var pin by mutableStateOf("")
    private var status by mutableStateOf("")
    private var castStatus by mutableStateOf("")
    private var castReady by mutableStateOf(false)
    private var castAvailable by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var discoveryStatus by mutableStateOf("")
    private var miraStatus by mutableStateOf("")
    private val devices = mutableStateListOf<MiraDevice>()
    private var nsd: NsdManager? = null
    private var listener: NsdManager.DiscoveryListener? = null
    private var resolving = false
    private val queue = ArrayDeque<NsdServiceInfo>()
    private var cast: CastContext? = null
    private var observedClient: RemoteMediaClient? = null
    private var ar = true
    private lateinit var uri: Uri
    private lateinit var title: String
    private var video = false
    private var position = 0L

    private fun tr(a: String, e: String) = if (ar) a else e

    private val mediaCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            if (!StreamSession.googleCast) return
            val client = observedClient ?: return
            if (client.isPlaying) {
                status = tr("يعمل الآن على التلفاز.", "Now playing on TV.")
            } else if (client.isPaused) {
                status = tr("البث متوقف مؤقتاً.", "Streaming paused.")
            } else if (client.isBuffering) {
                status = tr("جارٍ تحميل الملف على التلفاز…", "TV is buffering media…")
            }
        }

        override fun onMediaError(error: com.google.android.gms.cast.MediaError) {
            if (!StreamSession.googleCast) return
            Log.w(TAG, "Cast receiver reported a media error")
            StreamSession.stop(this@StreamActivity, disconnectCast = false)
            status = tr(
                "تعذر تشغيل الملف على التلفاز. جرّب MP4 (H.264/AAC) أو MP3.",
                "The TV could not play this file. Try MP4 (H.264/AAC) or MP3."
            )
        }
    }

    private val castListener = object : CastSessionCallbacks() {
        override fun onSessionStarting(session: CastSession) {
            castReady = false
            castStatus = tr("جارٍ الاتصال بجهاز Cast…", "Connecting to Cast…")
        }

        override fun onSessionStarted(session: CastSession, id: String) {
            showConnected(session)
            // Choosing a receiver is an explicit send action on this screen.
            // Do not resend after automatic reconnection or while MIRA is active.
            if (StreamSession.source == null && !busy && !isFinishing) sendCast()
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            castDisconnected(tr(
                "تعذر بدء اتصال Cast (رمز $error). تحقق من الشبكة وخدمات Google Cast على التلفاز.",
                "Cast connection could not start (code $error). Check Wi-Fi and Google Cast on the TV."
            ))
            Log.w(TAG, "Cast session start failed: $error")
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            castReady = false
            castStatus = tr(
                "الاتصال معلّق مؤقتاً (رمز $reason). بانتظار إعادة الاتصال…",
                "Cast temporarily disconnected (code $reason). Waiting to reconnect…"
            )
            Log.w(TAG, "Cast session suspended: $reason")
            // The SDK handles reconnection. Keep the source alive.
        }

        override fun onSessionResuming(session: CastSession, id: String) {
            castReady = false
            castStatus = tr("جارٍ استعادة الاتصال…", "Reconnecting…")
        }

        override fun onSessionResumed(session: CastSession, suspended: Boolean) {
            showConnected(session)
            // Never restart the media automatically at the old position.
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            castDisconnected(tr(
                "لم يستعد Cast الاتصال (رمز $error). اختر التلفاز من جديد.",
                "Cast could not reconnect (code $error). Choose the TV again."
            ))
            Log.w(TAG, "Cast session resume failed: $error")
        }

        override fun onSessionEnded(session: CastSession, error: Int) {
            castDisconnected(if (error == 0) tr("تم قطع اتصال Cast.", "Cast disconnected.") else tr(
                "انتهى اتصال Cast (رمز $error). اختر التلفاز من جديد.",
                "Cast disconnected (code $error). Choose the TV again."
            ))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val mode = getSharedPreferences("mmplayer", MODE_PRIVATE).getString("theme_mode", "dark")
        delegate.localNightMode = when (mode) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "system" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_YES
        }
        super.onCreate(savedInstanceState)
        uri = intent.data ?: run { finish(); return }
        title = intent.getStringExtra("title") ?: "MMplayer"
        video = intent.getBooleanExtra("video", false)
        position = intent.getLongExtra("position", 0L).coerceAtLeast(0)
        val prefs = getSharedPreferences("mmplayer", MODE_PRIVATE)
        ar = prefs.getString("lang", "ar") != "en"
        host = savedInstanceState?.getString("host").orEmpty()
        port = savedInstanceState?.getString("port") ?: "8765"
        pin = savedInstanceState?.getString("pin").orEmpty()
        val dark = when (prefs.getString("theme_mode", "dark")) {
            "light" -> false
            "system" -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
            else -> true
        }
        val themeIndex = prefs.getInt("theme", 1).coerceIn(appThemes.indices)
        val theme = appThemeForMode(appThemes[themeIndex], dark)
        window.statusBarColor = theme.bg.toArgb()
        window.navigationBarColor = theme.bg.toArgb()
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        status = if (StreamSession.source != null) tr(
            "توجد جلسة بث نشطة.", "A stream session is active."
        ) else tr("لم يجرِ البث بعد.", "Not streaming yet.")
        castStatus = tr("جارٍ تهيئة Google Cast…", "Initializing Google Cast…")
        setContent { StreamScreen(theme, dark) }
        initializeCast()
        startDiscovery()
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 923)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("host", host)
        outState.putString("port", port)
        outState.putString("pin", pin)
        super.onSaveInstanceState(outState)
    }

    @Composable
    private fun StreamScreen(th: AppTheme, dark: Boolean) {
        val active by StreamSession.active.collectAsState()
        val scheme = if (dark) darkColorScheme(
            primary = th.accent, secondary = th.second, background = th.bg,
            surface = th.panel, onSurface = th.primaryText, onBackground = th.primaryText
        ) else lightColorScheme(
            primary = th.accent, secondary = th.second, background = th.bg,
            surface = th.panel, onSurface = th.primaryText, onBackground = th.primaryText
        )
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(
                LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                // Android 15 forces edge-to-edge; keep every button out of
                // the system navigation/status bars and above the keyboard.
                Column(Modifier.fillMaxSize().background(th.bg)
                    .windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StreamIcon(Icons.AutoMirrored.Rounded.ArrowBack, tr("العودة للمشغل", "Back to player"), th,
                            enabled = !busy) { finish() }
                        Text(tr("البث إلى التلفاز", "Stream to TV"), style = MaterialTheme.typography.titleLarge,
                            color = th.primaryText, modifier = Modifier.weight(1f))
                        if (busy) CircularProgressIndicator(Modifier.size(23.dp), color = th.accent, strokeWidth = 2.dp)
                    }
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StreamCard(th) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (video) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
                                    contentDescription = null, tint = th.accent, modifier = Modifier.size(36.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(title, color = th.primaryText, style = MaterialTheme.typography.titleMedium)
                                    Text(status, color = th.secondaryText, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                val controlsEnabled = active && !busy && (!StreamSession.googleCast || castReady)
                                StreamIcon(Icons.Rounded.Replay10, tr("رجوع 10 ثوانٍ", "Back 10 seconds"), th,
                                    controlsEnabled) { control("back") }
                                StreamIcon(Icons.Rounded.PlayArrow, tr("تشغيل", "Play"), th,
                                    controlsEnabled) { control("play") }
                                StreamIcon(Icons.Rounded.Pause, tr("إيقاف مؤقت", "Pause"), th,
                                    controlsEnabled) { control("pause") }
                                StreamIcon(Icons.Rounded.Forward10, tr("تقديم 10 ثوانٍ", "Forward 10 seconds"), th,
                                    controlsEnabled) { control("forward") }
                                StreamIcon(Icons.Rounded.Stop, tr("إنهاء البث", "Stop streaming"), th,
                                    active && !busy) {
                                    StreamSession.stop(this@StreamActivity)
                                    status = tr("تم إيقاف البث.", "Streaming stopped.")
                                }
                            }
                        }
                        StreamCard(th) {
                            Text("Google Cast / Chromecast", color = th.primaryText,
                                style = MaterialTheme.typography.titleMedium)
                            Text(castStatus, color = th.secondaryText,
                                style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (castAvailable) {
                                    AndroidView(
                                        modifier = Modifier.size(48.dp),
                                        factory = { context ->
                                            MediaRouteButton(context).apply {
                                                contentDescription = tr("اختر جهاز Cast", "Choose Cast device")
                                                CastButtonFactory.setUpMediaRouteButton(
                                                    context, ContextCompat.getMainExecutor(context), this
                                                ).addOnFailureListener { error ->
                                                    Log.w(TAG, "Cast route button unavailable", error)
                                                    castAvailable = false
                                                    castStatus = tr("تعذر فتح قائمة Cast.", "Cast device picker unavailable.")
                                                }
                                            }
                                        }
                                    )
                                } else Icon(Icons.Rounded.Cast, null, tint = th.secondaryText,
                                    modifier = Modifier.padding(12.dp).size(24.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tr("اختر التلفاز ثم أرسل الملف.", "Choose a TV and send the media."),
                                    color = th.secondaryText, modifier = Modifier.weight(1f))
                                StreamIcon(Icons.Rounded.Send, tr("تشغيل على جهاز Cast", "Play on Cast device"),
                                    th, castReady && !active && !busy) { sendCast() }
                            }
                        }
                        StreamCard(th) {
                            Text("MIRA TV", color = th.primaryText, style = MaterialTheme.typography.titleMedium)
                            Text(tr("افتح استقبال البث في MIRA TV على نفس الشبكة.",
                                "Open Receive stream in MIRA TV on the same network."),
                                color = th.secondaryText)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("أجهزة MIRA المكتشفة", "Discovered MIRA TVs"),
                                    color = th.primaryText, modifier = Modifier.weight(1f))
                                StreamIcon(Icons.Rounded.Refresh, tr("إعادة البحث", "Discover again"), th,
                                    enabled = !busy) { restartDiscovery() }
                            }
                            if (devices.isEmpty()) Text(discoveryStatus.ifBlank {
                                tr("لم يُكتشف جهاز بعد. أدخل بيانات التلفاز يدوياً.", "No devices found; enter TV details manually.")
                            }, color = th.secondaryText, style = MaterialTheme.typography.bodySmall)
                            devices.forEach { device ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Tv, null, tint = th.accent)
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(device.name, color = th.primaryText)
                                        Text(device.ip + ":" + device.port, color = th.secondaryText,
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                    StreamIcon(Icons.Rounded.Add, tr("اختيار " + device.name, "Select " + device.name),
                                        th, !busy && !active) {
                                        host = device.ip
                                        port = device.port.toString()
                                    }
                                }
                            }
                            if (miraStatus.isNotBlank()) {
                                Text(miraStatus, color = th.secondaryText, style = MaterialTheme.typography.bodyMedium)
                            }
                            OutlinedTextField(host, { host = it }, Modifier.fillMaxWidth(),
                                label = { Text(tr("عنوان IP للتلفاز", "TV IPv4 address")) },
                                singleLine = true, enabled = !busy && !active,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(port, { port = it.filter(Char::isDigit).take(5) },
                                    Modifier.weight(.7f), singleLine = true, enabled = !busy && !active,
                                    label = { Text(tr("المنفذ", "Port")) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                OutlinedTextField(pin, { pin = it.filter(Char::isDigit).take(6) },
                                    Modifier.weight(1.1f), singleLine = true, enabled = !busy && !active,
                                    label = { Text(tr("رمز الاقتران", "Pairing code")) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                                StreamIcon(Icons.Rounded.Send, tr("بث إلى MIRA TV", "Stream to MIRA TV"),
                                    th, !busy && !active) { sendMira() }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    @Composable
    private fun StreamCard(th: AppTheme, content: @Composable ColumnScope.() -> Unit) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = th.panel) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }

    @Composable
    private fun StreamIcon(icon: ImageVector, description: String, th: AppTheme,
                           enabled: Boolean = true, action: () -> Unit) {
        IconButton(onClick = action, enabled = enabled,
            modifier = Modifier.size(48.dp)) {
            Icon(icon, description, tint = if (enabled) th.accent else th.secondaryText.copy(alpha = .45f))
        }
    }

    private fun initializeCast() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            CastContext.getSharedInstance(applicationContext, executor)
                .addOnCompleteListener { executor.shutdown() }
                .addOnSuccessListener { context ->
                    if (isDestroyed) return@addOnSuccessListener
                    cast = context
                    castAvailable = true
                    context.sessionManager.addSessionManagerListener(castListener, CastSession::class.java)
                    val session = context.sessionManager.currentCastSession
                    if (session?.isConnected == true) showConnected(session)
                    else castStatus = tr("اختر جهاز Cast من زر البث.", "Choose a device using the Cast icon.")
                }
                .addOnFailureListener { error ->
                    Log.w(TAG, "Cast initialization failed", error)
                    castStatus = tr("Google Cast غير متاح. تحقق من خدمات Google Play.",
                        "Google Cast unavailable. Check Google Play services.")
                }
        } catch (error: Exception) {
            executor.shutdown()
            Log.w(TAG, "Cast initialization failed", error)
            castStatus = tr("Google Cast غير متاح على هذا الهاتف.", "Google Cast is unavailable on this phone.")
        }
    }

    private fun showConnected(session: CastSession) {
        castReady = session.isConnected && session.remoteMediaClient != null
        castStatus = tr("متصل بـ ", "Connected to ") + (session.castDevice?.friendlyName ?: "Cast")
        val client = session.remoteMediaClient
        if (observedClient !== client) {
            observedClient?.unregisterCallback(mediaCallback)
            observedClient = client
            client?.registerCallback(mediaCallback)
        }
    }

    private fun castDisconnected(message: String) {
        castReady = false
        castStatus = message
        observedClient?.unregisterCallback(mediaCallback)
        observedClient = null
        if (StreamSession.googleCast) {
            StreamSession.stop(this, disconnectCast = false)
            status = message
        }
    }

    private suspend fun openSource(receiverIp: String?, restrictPeer: Boolean): MediaSourceServer {
        check(StreamSession.source == null) { tr("أوقف جلسة البث الحالية أولاً.", "Stop the current stream first.") }
        val app = applicationContext
        var created: MediaSourceServer? = null
        try {
            val source = withContext(Dispatchers.IO) {
                val address = lanAddress(app, receiverIp) ?: error(tr(
                    "اتصل أولاً بشبكة Wi-Fi محلية.", "Connect to local Wi-Fi first."
                ))
                MediaSourceServer(address, app, uri, title, video).also {
                    created = it
                    it.allowedIp = receiverIp.takeIf { restrictPeer }
                    it.start(5000, false)
                }
            }
            StreamSession.source = source
            ContextCompat.startForegroundService(this, Intent(this, StreamService::class.java))
            return source
        } catch (error: Exception) {
            created?.stop()
            if (StreamSession.source === created) StreamSession.source = null
            throw error
        }
    }

    private fun sendMira() {
        if (busy || StreamSession.source != null) return
        val ip = host.trim()
        val targetPort = port.toIntOrNull()
        val code = pin.trim()
        if (!isLanIp(ip) || targetPort == null || targetPort !in 1024..65535 ||
            !code.matches(Regex("""\d{6}"""))) {
            miraStatus = tr("تحقق من عنوان التلفاز والمنفذ والرمز.", "Check the TV IP, port and pairing code.")
            return
        }
        busy = true
        miraStatus = tr("جارٍ الاتصال بالتلفاز…", "Connecting to TV…")
        status = miraStatus
        lifecycleScope.launch {
            try {
                val source = openSource(ip, restrictPeer = true)
                val response = withContext(Dispatchers.IO) {
                    miraRequest(ip, targetPort, "load", JSONObject().put("pin", code).put("url", source.url)
                        .put("title", title.take(200)).put("mime", source.mime).put("position", position))
                }
                StreamSession.target = MiraTarget(ip, targetPort, response.getString("token"))
                miraStatus = tr("تم إرسال الملف إلى MIRA TV.", "Media sent to MIRA TV.")
                status = miraStatus
            } catch (error: CancellationException) {
                StreamSession.stop(this@StreamActivity, disconnectCast = false)
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "MIRA load failed", error)
                StreamSession.stop(this@StreamActivity, disconnectCast = false)
                miraStatus = tr("تعذر البث: ", "Streaming failed: ") + (error.localizedMessage ?: "")
                status = miraStatus
            } finally {
                busy = false
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun sendCast() {
        if (busy || StreamSession.source != null) return
        val session = cast?.sessionManager?.currentCastSession
        val client = session?.remoteMediaClient
        if (session?.isConnected != true || client == null) {
            status = tr("اختر جهاز Cast وانتظر الاتصال أولاً.", "Choose a Cast device and wait for connection.")
            return
        }
        val receiverIp = session.castDevice?.ipAddress?.hostAddress?.takeIf(::isLanIp)
        busy = true
        status = tr("جارٍ إرسال الملف…", "Sending media…")
        lifecycleScope.launch {
            try {
                val source = openSource(receiverIp, restrictPeer = false)
                // Reject the old pending connection if the device changed while opening the file.
                check(session.isConnected && cast?.sessionManager?.currentCastSession === session) {
                    tr("تغير اتصال Cast؛ حاول الإرسال من جديد.", "Cast changed; send the file again.")
                }
                StreamSession.googleCast = true
                val metadata = MediaMetadata(
                    if (video) MediaMetadata.MEDIA_TYPE_MOVIE else MediaMetadata.MEDIA_TYPE_MUSIC_TRACK
                ).apply { putString(MediaMetadata.KEY_TITLE, title) }
                val info = MediaInfo.Builder(source.url)
                    .setContentUrl(source.url)
                    .setContentType(source.mime)
                    .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                    .setMetadata(metadata)
                    .build()
                client.load(MediaLoadRequestData.Builder().setMediaInfo(info)
                    .setCurrentTime(position).setAutoplay(true).build()).setResultCallback { result ->
                    busy = false
                    if (StreamSession.source !== source) return@setResultCallback
                    if (result.status.isSuccess) {
                        status = tr("تم إرسال الملف إلى Cast.", "Media sent to Cast.")
                    } else {
                        // Rejecting a media item is not a transport disconnect.
                        // Keep the receiver selected so a retry doesn't force reconnection.
                        val code = result.status.statusCode
                        Log.w(TAG, "Cast media load failed: $code")
                        val reachedPhone = source.receivedMediaRequest
                        StreamSession.stop(this@StreamActivity, disconnectCast = false)
                        status = if (reachedPhone) tr(
                            "تعذر تشغيل الملف (رمز $code). جرّب MP4 (H.264/AAC) أو MP3.",
                            "Media failed (code $code). Try MP4 (H.264/AAC) or MP3."
                        ) else tr(
                            "لم يصل التلفاز لملف الهاتف (رمز $code). تحقق من الشبكة وأوقف عزل الأجهزة أو VPN.",
                            "TV could not reach the phone (code $code). Check Wi-Fi, device isolation or VPN."
                        )
                    }
                }
            } catch (error: CancellationException) {
                busy = false
                StreamSession.stop(this@StreamActivity, disconnectCast = false)
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Cast load setup failed", error)
                busy = false
                StreamSession.stop(this@StreamActivity, disconnectCast = false)
                status = tr("تعذر البث: ", "Streaming failed: ") + (error.localizedMessage ?: "")
            }
        }
    }

    private fun control(command: String) {
        if (busy) return
        val target = StreamSession.target
        if (target != null) {
            busy = true
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) { miraControl(target, command) }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w(TAG, "MIRA control failed", error)
                    status = tr("فقد الاتصال بتطبيق استقبال MIRA TV.", "MIRA receiver connection lost.")
                } finally {
                    busy = false
                }
            }
        } else if (StreamSession.googleCast) {
            val client = observedClient
            if (!castReady || client == null) {
                status = tr("اتصال Cast غير جاهز؛ انتظر إعادة الاتصال.", "Cast is not ready; wait for reconnection.")
                return
            }
            runCatching {
                when (command) {
                    "play" -> client.play()
                    "pause" -> client.pause()
                    "back" -> client.seek((client.approximateStreamPosition - 10000).coerceAtLeast(0))
                    "forward" -> client.seek((client.approximateStreamPosition + 10000)
                        .coerceAtMost(client.streamDuration.takeIf { it > 0 } ?: Long.MAX_VALUE))
                    else -> client.stop()
                }.setResultCallback { result ->
                    if (!result.status.isSuccess) {
                        status = tr("تعذر تنفيذ أمر Cast (رمز ${result.status.statusCode}).",
                            "Cast control failed (code ${result.status.statusCode}).")
                    }
                }
            }.onFailure {
                Log.w(TAG, "Cast control failed", it)
                status = tr("تعذر التحكم بجهاز Cast.", "Cast control failed.")
            }
        }
    }

    private fun restartDiscovery() {
        listener?.let { previous ->
            runCatching { nsd?.stopServiceDiscovery(previous) }
                .onFailure { Log.w(TAG, "Stop discovery failed", it) }
        }
        listener = null
        queue.clear()
        devices.clear()
        startDiscovery()
    }

    private fun startDiscovery() {
        val manager = getSystemService(NsdManager::class.java)
        nsd = manager
        discoveryStatus = tr("جارٍ البحث عن أجهزة MIRA…", "Looking for MIRA TVs…")
        val discovery = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, code: Int) {
                runOnUiThread {
                    discoveryStatus = tr("تعذر الاكتشاف (رمز $code). استخدم عنوان IP.", "Discovery failed (code $code). Enter TV IP.")
                }
            }
            override fun onStopDiscoveryFailed(type: String, code: Int) {
                Log.w(TAG, "NSD stop failed: $code")
            }
            override fun onServiceFound(service: NsdServiceInfo) {
                runOnUiThread {
                    if (listener !== this || isDestroyed) return@runOnUiThread
                    queue.add(service)
                    resolveNext()
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) {
                runOnUiThread {
                    if (listener === this) devices.removeAll { it.name == service.serviceName }
                }
            }
        }
        listener = discovery
        runCatching { manager.discoverServices("_mira-stream._tcp.", NsdManager.PROTOCOL_DNS_SD, discovery) }
            .onFailure {
                Log.w(TAG, "Discovery unavailable", it)
                discoveryStatus = tr("تعذر الاكتشاف؛ أدخل عنوان IP.", "Discovery unavailable; enter TV IP.")
            }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (resolving || isFinishing || isDestroyed || queue.isEmpty()) return
        val service = queue.removeFirst()
        val manager = nsd ?: return
        val discovery = listener
        resolving = true
        val resolver = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) {
                runOnUiThread { resolving = false; resolveNext() }
            }
            override fun onServiceResolved(info: NsdServiceInfo) {
                runOnUiThread {
                    resolving = false
                    val ip = info.host?.hostAddress
                    if (discovery === listener && !isDestroyed && ip != null && isLanIp(ip)) {
                        devices.removeAll { it.name == info.serviceName }
                        devices.add(MiraDevice(info.serviceName, ip, info.port))
                    }
                    resolveNext()
                }
            }
        }
        runCatching { manager.resolveService(service, resolver) }.onFailure {
            Log.w(TAG, "MIRA discovery resolution failed", it)
            resolving = false
            resolveNext()
        }
    }

    override fun onDestroy() {
        listener?.let { runCatching { nsd?.stopServiceDiscovery(it) } }
        observedClient?.unregisterCallback(mediaCallback)
        cast?.sessionManager?.removeSessionManagerListener(castListener, CastSession::class.java)
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context, uri: Uri, title: String, video: Boolean, position: Long) =
            Intent(context, StreamActivity::class.java).setData(uri).putExtra("title", title)
                .putExtra("video", video).putExtra("position", position)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
