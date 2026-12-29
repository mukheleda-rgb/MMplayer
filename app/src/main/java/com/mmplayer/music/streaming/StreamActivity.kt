package com.mmplayer.music.streaming

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.ArrayDeque

class StreamActivity : AppCompatActivity() {
    private lateinit var host: EditText
    private lateinit var port: EditText
    private lateinit var pin: EditText
    private lateinit var status: TextView
    private lateinit var devices: LinearLayout
    private var nsd: NsdManager? = null
    private var listener: NsdManager.DiscoveryListener? = null
    private var resolving = false
    private val queue = ArrayDeque<NsdServiceInfo>()
    private val found = mutableMapOf<String, Button>()
    private var cast: CastContext? = null
    private var busy = false
    private var ar = true
    private lateinit var uri: Uri
    private lateinit var title: String
    private var video = false
    private var position = 0L

    private fun tr(a: String, e: String) = if (ar) a else e

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        uri = intent.data ?: run { finish(); return }
        title = intent.getStringExtra("title") ?: "MMplayer"
        video = intent.getBooleanExtra("video", false)
        position = intent.getLongExtra("position", 0L).coerceAtLeast(0)
        ar = getSharedPreferences("mmplayer", 0).getString("lang", "ar") != "en"
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
            layoutDirection = if (ar) android.view.View.LAYOUT_DIRECTION_RTL else android.view.View.LAYOUT_DIRECTION_LTR
        }
        setContentView(ScrollView(this).apply { addView(root) })
        fun label(value: String, size: Float = 16f) = TextView(this).apply {
            text = value; textSize = size; root.addView(this)
        }
        fun button(value: String, action: () -> Unit) = Button(this).apply {
            text = value; setOnClickListener { action() }; root.addView(this)
        }
        label(tr("البث إلى التلفاز", "Stream to TV"), 24f)
        label(title)
        label(tr("اتصل بالشبكة المحلية نفسها. في MIRA TV افتح زر استقبال البث.", "Use the same local network. On MIRA TV open Receive stream."))
        label(tr("أجهزة MIRA المكتشفة", "Discovered MIRA TVs"), 18f)
        devices = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; root.addView(this) }
        host = EditText(this).apply { hint = tr("عنوان IP للتلفاز", "TV IPv4 address"); isSingleLine = true; root.addView(this) }
        port = EditText(this).apply { hint = tr("المنفذ", "Port"); setText("8765"); inputType = android.text.InputType.TYPE_CLASS_NUMBER; root.addView(this) }
        pin = EditText(this).apply { hint = tr("رمز الاقتران (6 أرقام)", "Pairing code (6 digits)"); inputType = android.text.InputType.TYPE_CLASS_NUMBER; root.addView(this) }
        button(tr("بث إلى MIRA TV", "Stream to MIRA TV")) { sendMira() }
        label("Google Cast / Chromecast", 18f)
        try {
            cast = CastContext.getSharedInstance(this)
            val route = MediaRouteButton(this)
            CastButtonFactory.setUpMediaRouteButton(this, route)
            root.addView(route, ViewGroup.LayoutParams(100, 100))
            label(tr("اختر جهاز Cast عبر الزر ثم اضغط تشغيل الملف.", "Select a Cast device, then send the file."))
            button(tr("تشغيل على جهاز Cast", "Play on Cast device")) { sendCast() }
        } catch (_: Exception) {
            label(tr("Google Cast غير متاح على هذا الهاتف.", "Google Cast is unavailable on this phone."))
        }
        status = label(if (StreamSession.source != null) tr("توجد جلسة بث نشطة.", "A stream session is active.") else tr("لم يجرِ البث بعد.", "Not streaming yet."))
        button(tr("تشغيل", "Play")) { control("play") }
        button(tr("إيقاف مؤقت", "Pause")) { control("pause") }
        button(tr("رجوع 10 ثوانٍ", "Back 10 seconds")) { control("back") }
        button(tr("تقديم 10 ثوانٍ", "Forward 10 seconds")) { control("forward") }
        button(tr("إنهاء البث", "Stop streaming")) {
            if (!busy) { StreamSession.stop(this); status.text = tr("تم إيقاف البث.", "Streaming stopped.") }
        }
        button(tr("العودة للمشغل", "Back to player")) { if (!busy) finish() }
        startDiscovery()
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 923)
        }
    }

    private suspend fun openSource(): MediaSourceServer {
        check(StreamSession.source == null) { tr("أوقف جلسة البث الحالية أولاً.", "Stop the current stream first.") }
        val app = applicationContext
        val source = withContext(Dispatchers.IO) {
            val address = lanAddress(app) ?: error(tr("اتصل أولاً بشبكة Wi-Fi محلية.", "Connect to local Wi-Fi first."))
            MediaSourceServer(address, app, uri, title, video).also { it.start(5000, false) }
        }
        StreamSession.source = source
        try { ContextCompat.startForegroundService(this, Intent(this, StreamService::class.java)) }
        catch (e: Exception) { source.stop(); StreamSession.source = null; throw e }
        return source
    }

    private fun sendMira() {
        if (busy) return
        if (StreamSession.source != null) { status.text = tr("أوقف جلسة البث الحالية أولاً.", "Stop the current stream first."); return }
        val ip = host.text.toString().trim()
        val targetPort = port.text.toString().toIntOrNull()
        val code = pin.text.toString().trim()
        if (!isLanIp(ip) || targetPort == null || targetPort !in 1024..65535 || !code.matches(Regex("""\d{6}"""))) {
            status.text = tr("تحقق من عنوان التلفاز والمنفذ والرمز.", "Check the TV IP, port and pairing code."); return
        }
        busy = true
        status.text = tr("جارٍ الاتصال بالتلفاز…", "Connecting to TV…")
        lifecycleScope.launch {
            try {
                val source = openSource()
                source.allowedIp = ip
                val response = withContext(Dispatchers.IO) {
                    miraRequest(ip, targetPort, "load", JSONObject().put("pin", code).put("url", source.url)
                        .put("title", title.take(200)).put("mime", source.mime).put("position", position))
                }
                StreamSession.target = MiraTarget(ip, targetPort, response.getString("token"))
                status.text = tr("تم إرسال الملف إلى MIRA TV. استخدم الأزرار للتحكم.", "Media sent to MIRA TV. Use the controls below.")
            } catch (e: Exception) {
                StreamSession.stop(this@StreamActivity)
                status.text = tr("تعذر البث: ", "Streaming failed: ") + (e.localizedMessage ?: "")
            } finally { busy = false }
        }
    }

    private fun sendCast() {
        if (busy) return
        if (StreamSession.source != null) { status.text = tr("أوقف جلسة البث الحالية أولاً.", "Stop the current stream first."); return }
        val client = cast?.sessionManager?.currentCastSession?.remoteMediaClient
        if (client == null) { status.text = tr("اختر جهاز Cast أولاً.", "Select a Cast device first."); return }
        busy = true
        status.text = tr("جارٍ إرسال الملف…", "Sending media…")
        lifecycleScope.launch {
            try {
                val source = openSource()
                StreamSession.googleCast = true
                val metadata = MediaMetadata(if (video) MediaMetadata.MEDIA_TYPE_MOVIE else MediaMetadata.MEDIA_TYPE_MUSIC_TRACK)
                metadata.putString(MediaMetadata.KEY_TITLE, title)
                val info = MediaInfo.Builder(source.url).setContentType(source.mime).setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                    .setMetadata(metadata).build()
                client.load(MediaLoadRequestData.Builder().setMediaInfo(info).setCurrentTime(position).setAutoplay(true).build())
                    .setResultCallback { result ->
                        busy = false
                        if (result.status.isSuccess) status.text = tr("تم إرسال الملف إلى Cast.", "Media sent to Cast.")
                        else { StreamSession.stop(this@StreamActivity); status.text = tr("رفض جهاز Cast الملف.", "Cast rejected the media.") }
                    }
            } catch (e: Exception) {
                busy = false
                StreamSession.stop(this@StreamActivity)
                status.text = tr("تعذر البث: ", "Streaming failed: ") + (e.localizedMessage ?: "")
            }
        }
    }

    private fun control(command: String) {
        if (busy) return
        val target = StreamSession.target
        if (target != null) {
            busy = true
            lifecycleScope.launch {
                try { withContext(Dispatchers.IO) { miraControl(target, command) } }
                catch (e: Exception) { status.text = tr("فقد الاتصال بالتلفاز.", "TV connection lost.") }
                finally { busy = false }
            }
        } else if (StreamSession.googleCast) {
            val client = cast?.sessionManager?.currentCastSession?.remoteMediaClient ?: return
            runCatching {
                when (command) {
                    "play" -> client.play()
                    "pause" -> client.pause()
                    "back" -> client.seek((client.approximateStreamPosition - 10000).coerceAtLeast(0))
                    "forward" -> client.seek(client.approximateStreamPosition + 10000)
                    else -> client.stop()
                }
            }.onFailure { status.text = tr("تعذر التحكم بجهاز Cast.", "Cast control failed.") }
        } else status.text = tr("لا توجد جلسة نشطة.", "No active stream.")
    }

    private fun startDiscovery() {
        val manager = getSystemService(NsdManager::class.java)
        nsd = manager
        val discovery = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, code: Int) {}
            override fun onStopDiscoveryFailed(type: String, code: Int) {}
            override fun onServiceFound(service: NsdServiceInfo) { runOnUiThread { queue.add(service); resolveNext() } }
            override fun onServiceLost(service: NsdServiceInfo) {
                runOnUiThread { found.remove(service.serviceName)?.let { devices.removeView(it) } }
            }
        }
        listener = discovery
        runCatching { manager.discoverServices("_mira-stream._tcp.", NsdManager.PROTOCOL_DNS_SD, discovery) }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (resolving || isFinishing || isDestroyed || queue.isEmpty()) return
        val service = queue.removeFirst()
        val manager = nsd ?: return
        resolving = true
        val resolver = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, code: Int) { runOnUiThread { resolving = false; resolveNext() } }
            override fun onServiceResolved(info: NsdServiceInfo) {
                runOnUiThread {
                    resolving = false
                    val ip = info.host?.hostAddress
                    if (!isDestroyed && ip != null && isLanIp(ip)) {
                        found.remove(info.serviceName)?.let { devices.removeView(it) }
                        val button = Button(this@StreamActivity).apply {
                            text = info.serviceName + " (" + ip + ")"
                            setOnClickListener { host.setText(ip); port.setText(info.port.toString()); pin.requestFocus() }
                        }
                        found[info.serviceName] = button
                        devices.addView(button)
                    }
                    resolveNext()
                }
            }
        }
        runCatching { manager.resolveService(service, resolver) }.onFailure { resolving = false; resolveNext() }
    }

    override fun onDestroy() {
        listener?.let { runCatching { nsd?.stopServiceDiscovery(it) } }
        super.onDestroy()
    }

    companion object {
        fun intent(context: Context, uri: Uri, title: String, video: Boolean, position: Long) =
            Intent(context, StreamActivity::class.java).setData(uri).putExtra("title", title)
                .putExtra("video", video).putExtra("position", position).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
