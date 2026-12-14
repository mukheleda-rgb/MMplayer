package com.mmplayer.music

import android.os.Bundle
import android.net.Uri
import android.media.AudioManager
import android.content.Context
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.Composition
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class VideoActivity : ComponentActivity() {
    private var engine: ExoPlayer? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = ExoPlayer.Builder(this).build()
        engine = p
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var uri by remember { mutableStateOf<Uri?>(intent?.data) }
                var locked by remember { mutableStateOf(false) }
                var fit by remember { mutableIntStateOf(0) }
                var speed by remember { mutableFloatStateOf(1f) }
                var editing by remember { mutableStateOf(false) }
                var busy by remember { mutableStateOf(false) }
                var status by remember { mutableStateOf("") }
                var duration by remember { mutableLongStateOf(0L) }
                var start by remember { mutableFloatStateOf(0f) }
                var end by remember { mutableFloatStateOf(1f) }
                var output by remember { mutableStateOf<File?>(null) }
                var transformer by remember { mutableStateOf<Transformer?>(null) }
                val scope = rememberCoroutineScope()
                val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { if(it != null) uri = it }
                val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { dest ->
                    val file = output
                    if(dest != null && file != null) scope.launch {
                        status = try { withContext(Dispatchers.IO) { contentResolver.openOutputStream(dest)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: error("تعذر فتح الملف") }; file.delete(); output = null; "تم الحفظ" } catch(e: Exception) { "تعذر الحفظ: "+e.message }
                    }
                }
                LaunchedEffect(uri) {
                    uri?.let { p.setMediaItem(MediaItem.fromUri(it)); p.prepare(); p.play() }
                    start = 0f; end = 1f
                }
                LaunchedEffect(p) { while(true) { duration = p.duration.coerceAtLeast(0L); delay(500) } }
                DisposableEffect(Unit) { onDispose { transformer?.cancel() } }
                BackHandler(locked) { locked = false }
                fun export(audioOnly: Boolean) {
                    val source = uri ?: return
                    if(duration <= 0 || end <= start || busy) return
                    p.pause()
                    val file = File(cacheDir, "mira-"+System.currentTimeMillis()+".mp4")
                    val item = MediaItem.Builder().setUri(source).setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs((duration*start).toLong()).setEndPositionMs((duration*end).toLong()).build()).build()
                    val edited = EditedMediaItem.Builder(item).setRemoveVideo(audioOnly).build()
                    busy = true; status = "جارٍ التحويل..."
                    try {
                        val t = Transformer.Builder(this@VideoActivity).addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) { busy = false; output = file; status = "اكتمل التحويل"; save.launch(if(audioOnly) "MIRA-audio.m4a" else "MIRA-video.mp4") }
                            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { busy = false; file.delete(); status = "تعذر التحويل: "+exportException.message }
                        }).build()
                        transformer = t
                        t.start(edited, file.absolutePath)
                    } catch(e: Exception) { busy = false; file.delete(); status = "تعذر التحويل: "+e.message }
                }
                Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
                    if(!locked) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(onClick = { finish() }) { Text("رجوع") }
                        TextButton(onClick = { pick.launch(arrayOf("video/*","audio/*")) }, enabled = !busy) { Text("فتح ملف") }
                        TextButton(onClick = { editing = !editing }) { Text("تحرير") }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = p; layoutParams = ViewGroup.LayoutParams(-1,-1) } }, update = { v ->
                            v.useController = !locked
                            v.resizeMode = when(fit) { 1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL; 2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM; else -> AspectRatioFrameLayout.RESIZE_MODE_FIT }
                        }, modifier = Modifier.fillMaxSize())
                        if(!locked) Box(Modifier.fillMaxWidth().fillMaxHeight(.72f).pointerInput(Unit) {
                            var mode = 0
                            var volume = 0f
                            var brightness = .5f
                            detectDragGestures(onDragStart = { pos ->
                                mode = if(pos.x < size.width/2) 1 else 2
                                volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                brightness = window.attributes.screenBrightness.takeIf { it >= 0 } ?: .5f
                            }) { change, drag ->
                                change.consume()
                                if(mode == 1) { brightness = (brightness - drag.y/size.height).coerceIn(.05f,1f); window.attributes = window.attributes.apply { screenBrightness = brightness } }
                                else { val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC); volume = (volume - drag.y/size.height*max).coerceIn(0f,max.toFloat()); audio.setStreamVolume(AudioManager.STREAM_MUSIC,volume.toInt(),0) }
                            }
                        })
                        TextButton(onClick = { locked = !locked }, modifier = Modifier.align(Alignment.TopEnd)) { Text(if(locked) "فتح القفل" else "قفل") }
                    }
                    if(!locked) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            TextButton(onClick = { fit = (fit+1)%3 }) { Text(listOf("احتواء","ملء","تكبير")[fit]) }
                            TextButton(onClick = { speed = if(speed >= 2f) .5f else speed+.25f; p.playbackParameters = PlaybackParameters(speed) }) { Text("$speed x") }
                            TextButton(onClick = { p.seekTo((p.currentPosition-10000).coerceAtLeast(0)) }) { Text("-10") }
                            TextButton(onClick = { p.seekTo((p.currentPosition+10000).coerceAtMost(duration)) }) { Text("+10") }
                        }
                        if(editing) Column(Modifier.padding(12.dp)) {
                            Text("بداية القص: ${(duration*start/1000).toInt()} ثانية")
                            Slider(value=start,onValueChange={start=it.coerceAtMost(end)},enabled=!busy)
                            Text("نهاية القص: ${(duration*end/1000).toInt()} ثانية")
                            Slider(value=end,onValueChange={end=it.coerceAtLeast(start)},enabled=!busy)
                            Row { Button(onClick={export(false)},enabled=!busy && duration>0) { Text("قص وحفظ") }; Spacer(Modifier.width(8.dp)); Button(onClick={export(true)},enabled=!busy && duration>0) { Text("استخراج الصوت") } }
                            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(status)
                        }
                    }
                }
            }
        }
    }
    override fun onStop() { engine?.pause(); super.onStop() }
    override fun onDestroy() { engine?.release(); engine = null; super.onDestroy() }
}
