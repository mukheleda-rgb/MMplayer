package com.mmplayer.music.streaming

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import org.json.JSONObject
import com.google.android.gms.cast.framework.CastContext

internal data class MiraTarget(val host: String, val port: Int, val token: String)

internal object StreamSession {
    @Volatile var source: MediaSourceServer? = null
    @Volatile var target: MiraTarget? = null
    @Volatile var googleCast = false

    fun stop(context: Context) {
        val old = target
        target = null
        if (old != null) Thread { runCatching { miraControl(old, "stop") } }.start()
        if (googleCast) {
            googleCast = false
            Handler(Looper.getMainLooper()).post {
                runCatching { CastContext.getSharedInstance(context).sessionManager.endCurrentSession(true) }
            }
        }
        source?.stop()
        source = null
        context.stopService(Intent(context, StreamService::class.java))
    }
}

class StreamService : Service() {
    private var wake: PowerManager.WakeLock? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop" || StreamSession.source == null) {
            StreamSession.stop(this)
            stopSelf()
            return START_NOT_STICKY
        }
        val source = StreamSession.source ?: return START_NOT_STICKY
        val ar = getSharedPreferences("mmplayer", 0).getString("lang", "ar") != "en"
        val channel = "mira_stream"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, if (ar) "البث إلى التلفاز" else "TV streaming", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(this, 920, Intent(this, StreamService::class.java).setAction("stop"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 921, StreamActivity.intent(this, source.uri, source.title, source.mime.startsWith("video/"), 0L), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        startForeground(922, Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(if (ar) "بث MMplayer إلى التلفاز" else "MMplayer TV streaming")
            .setContentText(source.title)
            .setContentIntent(open).setOngoing(true)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_pause, if (ar) "إيقاف البث" else "Stop streaming", stop).build())
            .build())
        if (wake == null) {
            wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MMplayer:TVStream").apply { acquire(6 * 60 * 60 * 1000L) }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wake?.let { if (it.isHeld) it.release() }
        wake = null
        if (StreamSession.source != null) StreamSession.stop(this)
        super.onDestroy()
    }
}

internal fun miraRequest(host: String, port: Int, endpoint: String, data: JSONObject): JSONObject {
    require(isLanIp(host) && port in 1024..65535)
    val conn = java.net.URL("http://$host:$port/$endpoint").openConnection() as java.net.HttpURLConnection
    return try {
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 5000
        conn.readTimeout = 7000
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.use { it.write(data.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode != 200) error("TV rejected request (HTTP " + conn.responseCode + ")")
        JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
    } finally { conn.disconnect() }
}

internal fun miraControl(target: MiraTarget, cmd: String) =
    miraRequest(target.host, target.port, "control", JSONObject().put("token", target.token).put("command", cmd))
