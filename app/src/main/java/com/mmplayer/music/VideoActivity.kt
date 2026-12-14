package com.mmplayer.music

import android.app.Activity
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.*
import androidx.media3.transformer.Composition
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class VideoActivity : ComponentActivity() {
    private var engine:ExoPlayer?=null
    private var export:Transformer?=null
    private val work=mutableSetOf<File>()
    private fun temporary(ext:String)=File(cacheDir,"mira-edit-${UUID.randomUUID()}.$ext").also{work.add(it)}
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val ar=getSharedPreferences("mmplayer",0).getString("lang","ar")!="en"
        val autoEdit=intent.getBooleanExtra("edit",false)
        val player=ExoPlayer.Builder(this).build().apply{
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),true)
            setHandleAudioBecomingNoisy(true)
        }
        engine=player
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides if(ar)LayoutDirection.Rtl else LayoutDirection.Ltr) {
                MaterialTheme(colorScheme=darkColorScheme()){Workspace(player,ar,intent.data,autoEdit)}
            }
        }
    }

    @Composable private fun Workspace(p:ExoPlayer,ar:Boolean,initial:Uri?,autoEdit:Boolean) {
        fun tr(a:String,e:String)=if(ar)a else e
        val scope=rememberCoroutineScope()
        val libraryState=rememberSaveableStateHolder()
        var source by remember{mutableStateOf(initial)}
        var library by remember{mutableStateOf(initial==null&&!autoEdit)}
        var editing by remember{mutableStateOf(autoEdit)}
        var locked by remember{mutableStateOf(false)}
        var full by remember{mutableStateOf(false)}
        var controls by remember{mutableStateOf(true)}
        var aspect by remember{mutableIntStateOf(0)}
        var speed by remember{mutableFloatStateOf(1f)}
        var repeat by remember{mutableStateOf(false)}
        var duration by remember{mutableLongStateOf(0)}
        var position by remember{mutableLongStateOf(0)}
        var playing by remember{mutableStateOf(false)}
        var tracks by remember{mutableStateOf(Tracks.EMPTY)}
        var error by remember{mutableStateOf("")}
        var status by remember{mutableStateOf("")}
        var hud by remember{mutableStateOf("")}
        var hudKey by remember{mutableIntStateOf(0)}
        var start by remember{mutableFloatStateOf(0f)}
        var end by remember{mutableFloatStateOf(1f)}
        var gain by remember{mutableFloatStateOf(1f)}
        var height by remember{mutableIntStateOf(0)}
        var quality by remember{mutableIntStateOf(0)}
        var previewEnd by remember{mutableLongStateOf(-1L)}
        var append by remember{mutableStateOf(emptyList<Uri>())}
        var trackMenu by remember{mutableIntStateOf(0)}
        var progress by remember{mutableIntStateOf(-1)}
        var busy by remember{mutableStateOf(false)}
        var saving by remember{mutableStateOf(false)}
        var postProcess by remember{mutableStateOf<Job?>(null)}
        var held by remember{mutableStateOf<File?>(null)}
        var ready by remember{mutableStateOf<Pair<File,EditFormat>?>(null)}
        var format by remember{mutableStateOf(EditFormat.MP4)}
        val audio=getSystemService(AUDIO_SERVICE) as AudioManager
        val sourceAudio=remember(source){runCatching{source?.let{contentResolver.getType(it)}?.startsWith("audio/")==true}.getOrDefault(false)} ||
            (tracks.containsType(C.TRACK_TYPE_AUDIO)&&!tracks.containsType(C.TRACK_TYPE_VIDEO))
        fun showHud(s:String){hud=s;hudKey++}
        fun setSource(uri:Uri){
            source=uri;append=emptyList();start=0f;end=1f;duration=0L;position=0L
            previewEnd=-1L;error="";status="";tracks=Tracks.EMPTY
            format=if(runCatching{contentResolver.getType(uri)?.startsWith("audio/")==true}.getOrDefault(false))EditFormat.AAC else EditFormat.MP4
        }
        fun load(uri:Uri,queue:List<Uri> = listOf(uri),index:Int=0){
            p.pause();p.stop();p.clearMediaItems()
            setSource(uri);library=false
            p.trackSelectionParameters=p.trackSelectionParameters.buildUpon().clearOverrides().setTrackTypeDisabled(C.TRACK_TYPE_TEXT,false).build()
            p.setMediaItems(queue.map{MediaItem.fromUri(it)},index,0L);p.prepare()
            if(!editing)p.play()
        }
        fun remove(file:File?){file?.let{it.delete();work.remove(it)}}
        fun halt(){
            export?.cancel();export=null;postProcess?.cancel();postProcess=null
            remove(held);held=null;busy=false;progress=-1;status=tr("أُلغي التحويل","Export canceled")
        }
        val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){it?.let{u->load(u)}}
        val addAudio=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){if(it.isNotEmpty())append=(append+it).take(12)}
        val pickSubtitle=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->
            val media=source
            if(u!=null&&media!=null){
                val name=mediaName(u)
                val mime=when(name.substringAfterLast('.',"").lowercase()){
                    "srt"->MimeTypes.APPLICATION_SUBRIP
                    "vtt"->MimeTypes.TEXT_VTT
                    "ass","ssa"->MimeTypes.TEXT_SSA
                    else->null
                }
                if(mime==null)status=tr("اختر ترجمة SRT أو VTT أو ASS/SSA","Choose SRT, VTT or ASS/SSA subtitles")
                else{
                    val config=MediaItem.SubtitleConfiguration.Builder(u).setMimeType(mime).setLabel(name)
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
                    val at=p.currentPosition
                    val resume=p.playWhenReady
                    p.trackSelectionParameters=p.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT,false).build()
                    val index=p.currentMediaItemIndex
                    p.replaceMediaItem(index,MediaItem.Builder().setUri(media).setSubtitleConfigurations(listOf(config)).build())
                    p.seekTo(index,at)
                    p.prepare()
                    if(resume)p.play()
                    status=""
                }
            }
        }
        val save=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){r->
            val dest=r.data?.data
            val pair=ready
            if(r.resultCode==Activity.RESULT_OK&&dest!=null&&pair!=null)scope.launch {
                saving=true
                try{
                    withContext(Dispatchers.IO){checkNotNull(contentResolver.openOutputStream(dest,"w")).use{out->pair.first.inputStream().use{it.copyTo(out)}}}
                    remove(pair.first);ready=null;status=tr("تم حفظ نسخة جديدة","New copy saved")
                }catch(e:CancellationException){throw e}
                catch(e:Exception){status=tr("تعذر الحفظ؛ جرّب موقعاً آخر","Save failed; try another location")}
                finally{saving=false}
            }
        }
        fun saveReady(){
            val f=ready?.second?:return
            runCatching{save.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(f.mime).putExtra(Intent.EXTRA_TITLE,"MIRA-edit.${f.extension}"))}
                .onFailure{status=tr("تعذر فتح نافذة الحفظ","Unable to open save dialog")}
        }
        fun exportCopy(){
            val original=source?:return
            val range=mediaRange(duration,start,end)?:return
            if(busy||saving)return
            previewEnd=-1L;p.pause();error=""
            ready?.first?.let(::remove);ready=null
            val targetFormat=if(sourceAudio&&format==EditFormat.MP4)EditFormat.AAC else format
            val f=temporary(if(targetFormat==EditFormat.MP4)"mp4" else "m4a")
            held=f;busy=true;progress=-1;status=tr("جارٍ التحويل…","Exporting…")
            try {
                export=runMediaExport(this,original,range,append,targetFormat,height,listOf(0,2_000_000,5_000_000,9_000_000)[quality],gain,f,
                    object:Transformer.Listener{
                        override fun onCompleted(composition:Composition,exportResult:ExportResult) {
                            export=null
                            if(targetFormat!=EditFormat.WAV){
                                held=null;ready=f to targetFormat;busy=false;status=tr("النسخة جاهزة للحفظ","Copy ready to save")
                            }else {
                                val wav=temporary("wav")
                                progress=-1
                                postProcess=scope.launch {
                                    try{
                                        withContext(Dispatchers.IO){exportPcmWave(f,wav)}
                                        ready=wav to targetFormat;status=tr("النسخة جاهزة للحفظ","Copy ready to save")
                                    }catch(e:CancellationException){remove(wav);throw e}
                                    catch(e:Exception){remove(wav);status=tr("تعذر تحويل WAV على هذا الجهاز","WAV conversion failed on this device")}
                                    finally{remove(f);held=null;busy=false;postProcess=null}
                                }
                            }
                        }
                        override fun onError(composition:Composition,exportResult:ExportResult,exportException:ExportException){
                            export=null;remove(f);held=null;busy=false
                            status=tr("تعذر التصدير؛ تحقق من صيغة المصدر أو اختر جودة أقل","Export failed; check the input or try lower quality")+" (${exportException.errorCode})"
                        }
                    })
            }catch(e:Exception){remove(f);held=null;busy=false;status=tr("تعذر بدء التصدير","Unable to start export")}
        }
        LaunchedEffect(Unit){initial?.let{load(it)}}
        DisposableEffect(p){
            val listener=object:Player.Listener{
                override fun onIsPlayingChanged(isPlaying:Boolean){playing=isPlaying}
                override fun onTracksChanged(value:Tracks){tracks=value}
                override fun onMediaItemTransition(item:MediaItem?,reason:Int){
                    val next=item?.localConfiguration?.uri
                    if(next!=null&&next!=source){if(editing)p.pause();setSource(next)}
                }
                override fun onPlayerError(e:PlaybackException){error=tr("تعذر التشغيل. تحقق من الملف أو ترميزه.","Unable to play. Check the file or codec.")+" (${e.errorCodeName})"}
            }
            p.addListener(listener)
            onDispose{p.removeListener(listener)}
        }
        LaunchedEffect(busy){if(busy){
            val holder=ProgressHolder()
            while(busy){val t=export
                if(t!=null&&t.getProgress(holder)==Transformer.PROGRESS_STATE_AVAILABLE)progress=holder.progress
                delay(250)
            }
        }}
        LaunchedEffect(p,source,playing,previewEnd){
            do{
                duration=p.duration.coerceAtLeast(0L)
                position=p.currentPosition.coerceAtLeast(0L)
                if(previewEnd>=0&&position>=previewEnd){p.pause();previewEnd=-1L}
                if(!playing&&p.playbackState==Player.STATE_READY)break
                delay(if(previewEnd>=0)75 else 250)
            }while(source!=null)
        }
        LaunchedEffect(hudKey){delay(1200);hud=""}
        val ui=remember{WindowCompat.getInsetsController(window,window.decorView)}
        LaunchedEffect(full){
            if(full){ui.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE;ui.hide(WindowInsetsCompat.Type.systemBars())}
            else ui.show(WindowInsetsCompat.Type.systemBars())
        }
        LaunchedEffect(playing){if(playing)window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)}
        BackHandler(locked||full||editing||!library||busy||saving){
            when{
                saving->Unit
                busy->halt()
                locked->{locked=false;controls=true}
                full->full=false
                editing->editing=false
                !library->{p.pause();library=true}
            }
        }
        Column(Modifier.fillMaxSize().background(Color.Black).then(if(full)Modifier else Modifier.systemBarsPadding())){
            if(!locked&&(!full||controls)){
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                    TextButton(enabled=!busy&&!saving,onClick={if(library)finish()else{p.pause();library=true;full=false}}){Text(if(library)tr("رجوع","Back")else tr("المكتبة","Library"))}
                    TextButton(enabled=!busy&&!saving,onClick={picker.launch(arrayOf("video/*","audio/*"))}){Text(tr("فتح ملف","Open file"))}
                    TextButton(enabled=!busy&&!saving,onClick={editing=!editing;full=false;if(editing){p.pause();library=false;if(source==null)picker.launch(arrayOf("video/*","audio/*"))}}){Text(if(editing)tr("المشغل","Player")else tr("التحرير","Editor"))}
                }
            }
            if(library)libraryState.SaveableStateProvider("device-videos"){
                VideoLibrary(ar){queue,index->
                    if(index in queue.indices){editing=false;load(queue[index],queue,index)}
                }
            }
            else if(source==null)Text(tr("اختر فيديو أو ملفاً صوتياً","Choose a video or audio file"),Modifier.padding(16.dp))
            else {
                Box(Modifier.weight(1f).fillMaxWidth()){
                    AndroidView(
                        factory={c->PlayerView(c).apply{player=p;useController=false}},
                        update={v->
                            v.resizeMode=when(aspect){1->AspectRatioFrameLayout.RESIZE_MODE_FILL;2->AspectRatioFrameLayout.RESIZE_MODE_ZOOM;3->AspectRatioFrameLayout.RESIZE_MODE_FILL;4->AspectRatioFrameLayout.RESIZE_MODE_FILL;else->AspectRatioFrameLayout.RESIZE_MODE_FIT}
                        },modifier=when(aspect){
                            3,4->Modifier.align(Alignment.Center).aspectRatio(if(aspect==3)16f/9 else 4f/3).fillMaxSize()
                            else->Modifier.fillMaxSize()
                        }
                    )
                    if(!locked&&!busy&&!saving){
                        val activeDuration by rememberUpdatedState(duration)
                        Box(Modifier.matchParentSize()
                            .pointerInput(Unit){detectTapGestures(onTap={controls=!controls},onDoubleTap={point->
                                val jump=if(point.x<size.width/2)-10_000L else 10_000L
                                if(activeDuration>0)p.seekTo((p.currentPosition+jump).coerceIn(0L,activeDuration))
                            })}
                            .pointerInput(Unit){
                                var mode=0;var x=0f;var y=0f;var delta=0f;var from=0L;var seek=0L
                                var vol=0f;var brightness=.5f
                                val max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                detectDragGestures(onDragStart={pos->
                                    mode=0;x=pos.x;y=0f;delta=0f;from=p.currentPosition;seek=from
                                    vol=audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                                    brightness=window.attributes.screenBrightness.takeIf{it>=0f}?:.5f
                                },onDragEnd={if(mode==3&&activeDuration>0){p.seekTo(seek);position=seek}}){change,drag->
                                    if(size.height==0||size.width==0)return@detectDragGestures
                                    change.consume()
                                    delta+=drag.x;y+=drag.y
                                    if(mode==0)mode=if(abs(delta)>abs(y))3 else if(x<size.width/2)1 else 2
                                    when(mode){
                                        1->{brightness=(brightness-drag.y/size.height).coerceIn(.05f,1f)
                                            window.attributes=window.attributes.apply{screenBrightness=brightness}
                                            showHud(tr("السطوع","Brightness")+" ${(brightness*100).roundToInt()}%")}
                                        2->{vol=(vol-drag.y/size.height*max).coerceIn(0f,max.toFloat())
                                            runCatching{audio.setStreamVolume(AudioManager.STREAM_MUSIC,vol.roundToInt(),0)}
                                            showHud(tr("الصوت","Volume")+" ${vol.roundToInt()}/$max")}
                                        3->{seek=(from+(delta/size.width*120_000).toLong()).coerceIn(0L,activeDuration);showHud(mediaTime(seek))}
                                    }
                                }
                            })
                    }
                    if(locked||controls)TextButton(enabled=!busy&&!saving,onClick={locked=!locked;if(!locked)controls=true},modifier=Modifier.align(Alignment.TopEnd)){
                        Text(if(locked)tr("فتح القفل","Unlock")else tr("قفل","Lock"))
                    }
                    if(hud.isNotEmpty()&&!locked)Surface(Modifier.align(Alignment.Center),color=Color.Black.copy(alpha=.7f)){Text(hud,Modifier.padding(10.dp))}
                    if(error.isNotBlank())Text(error,Modifier.align(Alignment.BottomCenter).padding(10.dp),color=MaterialTheme.colorScheme.error)
                }
                if(!locked&&controls){
                    Column(Modifier.fillMaxWidth().padding(horizontal=10.dp)){
                        val active=source
                        if(active!=null)Text(remember(active){mediaName(active)},maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text("${mediaTime(position)} / ${mediaTime(duration)}")
                        Slider(value=if(duration>0)(position.toDouble()/duration).toFloat().coerceIn(0f,1f)else 0f,
                            onValueChange={position=(duration.toDouble()*it).toLong();p.seekTo(position)},enabled=duration>0&&!busy)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                            TextButton(enabled=!busy,onClick={
                                if(p.isPlaying)p.pause()else{
                                    if(p.playbackState==Player.STATE_ENDED)p.seekToDefaultPosition()
                                    p.play()
                                }
                            }){Text(if(playing)tr("إيقاف مؤقت","Pause")else tr("تشغيل","Play"))}
                            TextButton(enabled=p.currentMediaItemIndex>0&&!busy,onClick={p.seekTo(p.currentMediaItemIndex-1,0L)}){Text(tr("السابق","Previous"))}
                            TextButton(enabled=p.currentMediaItemIndex<p.mediaItemCount-1&&!busy,onClick={p.seekTo(p.currentMediaItemIndex+1,0L)}){Text(tr("التالي","Next"))}
                            TextButton(enabled=duration>0&&!busy,onClick={p.seekTo((p.currentPosition-10_000).coerceAtLeast(0));position=p.currentPosition}){Text("−10")}
                            TextButton(enabled=duration>0&&!busy,onClick={p.seekTo((p.currentPosition+10_000).coerceAtMost(duration));position=p.currentPosition}){Text("+10")}
                            TextButton(onClick={aspect=(aspect+1)%5}){Text(listOf(tr("احتواء","Fit"),tr("ملء","Fill"),tr("تكبير","Zoom"),"16:9","4:3")[aspect])}
                            TextButton(enabled=!editing,onClick={full=!full}){Text(if(full)tr("تصغير","Exit full screen")else tr("ملء الشاشة","Full screen"))}
                        }
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
                            TextButton(onClick={speed=if(speed>=2f).5f else speed+.25f;p.setPlaybackSpeed(speed)}){Text("${speed}×")}
                            TextButton(onClick={repeat=!repeat;p.repeatMode=if(repeat)Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF}){Text(if(repeat)tr("التكرار يعمل","Repeat on")else tr("تكرار","Repeat"))}
                            TextButton(onClick={trackMenu=C.TRACK_TYPE_AUDIO}){Text(tr("مسار الصوت","Audio track"))}
                            TextButton(onClick={trackMenu=C.TRACK_TYPE_TEXT}){Text(tr("الترجمة","Subtitles"))}
                            TextButton(enabled=!busy&&!saving,onClick={pickSubtitle.launch(arrayOf("*/*"))}){Text(tr("ملف ترجمة","Subtitle file"))}
                        }
                    }
                }
                if(!locked&&editing&&!full)Column(Modifier.weight(1.25f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)){
                    val enabled=!busy&&!saving
                    Text(tr("قص وإخراج نسخة من الملف","Trim and export a copy"))
                    Text(tr("البداية: ","Start: ")+mediaTime((duration*start).toLong()))
                    Slider(start,{start=it.coerceAtMost(end)},enabled=enabled&&duration>0)
                    Text(tr("النهاية: ","End: ")+mediaTime((duration*end).toLong()))
                    Slider(end,{end=it.coerceAtLeast(start)},enabled=enabled&&duration>0)
                    Row(Modifier.horizontalScroll(rememberScrollState())){
                        EditFormat.entries.filter{!sourceAudio||it.audioOnly}.forEach{f->
                            FilterChip(selected=format==f||(sourceAudio&&format==EditFormat.MP4&&f==EditFormat.AAC),onClick={format=f},enabled=enabled,label={Text(f.extension.uppercase())})
                            Spacer(Modifier.width(6.dp))
                        }
                    }
                    Text(tr("مستوى صوت الناتج","Output volume")+" ${(gain*100).roundToInt()}%")
                    Slider(gain,{gain=it},valueRange=0f..2f,enabled=enabled)
                    if(format.audioOnly||sourceAudio){
                        TextButton(enabled=enabled,onClick={addAudio.launch(arrayOf("audio/*"))}){Text(tr("إضافة ملفات للدمج","Add audio to merge"))}
                        append.forEachIndexed{i,u->
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Text(remember(u){mediaName(u)},Modifier.weight(1f),maxLines=1)
                                TextButton(enabled=enabled&&i>0,onClick={append=append.toMutableList().apply{add(i-1,removeAt(i))}}){Text("↑")}
                                TextButton(enabled=enabled,onClick={append=append.filterIndexed{j,_->j!=i}}){Text(tr("إزالة","Remove"))}
                            }
                        }
                    }else {
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            TextButton(enabled=enabled,onClick={val h=listOf(0,480,720,1080);height=h[(h.indexOf(height)+1)%h.size]}){
                                Text(tr("الدقة: ","Resolution: ")+(if(height==0)tr("الأصلية","Original")else "${height}p"))
                            }
                            TextButton(enabled=enabled,onClick={quality=(quality+1)%4}){
                                Text(tr("الجودة: ","Quality: ")+listOf(tr("تلقائية","Auto"),tr("منخفضة","Low"),tr("متوسطة","Medium"),tr("عالية","High"))[quality])
                            }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())){
                        TextButton(enabled=enabled&&mediaRange(duration,start,end)!=null,onClick={
                            mediaRange(duration,start,end)?.let{p.seekTo(it.first);previewEnd=it.last;p.play()}
                        }){Text(tr("معاينة القص","Preview trim"))}
                        Button(enabled=enabled&&mediaRange(duration,start,end)!=null,onClick=::exportCopy){Text(tr("تصدير","Export"))}
                        if(busy)TextButton(onClick=::halt){Text(tr("إلغاء التحويل","Cancel export"))}
                        if(ready!=null)TextButton(enabled=enabled,onClick=::saveReady){Text(tr("حفظ نسخة","Save copy"))}
                    }
                    if(busy||saving){if(progress>=0&&busy)LinearProgressIndicator(progress={progress/100f},modifier=Modifier.fillMaxWidth())else LinearProgressIndicator(Modifier.fillMaxWidth())}
                    if(status.isNotBlank())Text(status)
                }else if(status.isNotBlank()&&!locked)Text(status,Modifier.padding(8.dp))
            }
        }
        if(trackMenu!=0){
            val kind=trackMenu
            val choices=tracks.groups.filter{it.type==kind}
            AlertDialog(onDismissRequest={trackMenu=0},title={Text(if(kind==C.TRACK_TYPE_AUDIO)tr("مسار الصوت","Audio track")else tr("الترجمة","Subtitles"))},
                text={Column(Modifier.heightIn(max=300.dp).verticalScroll(rememberScrollState())){
                    TextButton(onClick={
                        p.trackSelectionParameters=p.trackSelectionParameters.buildUpon().clearOverridesOfType(kind).setTrackTypeDisabled(kind,kind==C.TRACK_TYPE_TEXT).build();trackMenu=0
                    }){Text(if(kind==C.TRACK_TYPE_TEXT)tr("إيقاف الترجمة","Subtitles off")else tr("تلقائي","Automatic"))}
                    if(choices.isEmpty())Text(tr("لا توجد مسارات متاحة","No tracks available"))
                    choices.forEachIndexed{g,group->
                        (0 until group.length).forEach{i->
                            val f=group.getTrackFormat(i)
                            TextButton(enabled=group.isTrackSupported(i),onClick={
                                p.trackSelectionParameters=p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(kind,false)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup,i)).build();trackMenu=0
                            }){Text((if(group.isTrackSelected(i))"✓ " else "")+(f.label?:f.language?:tr("مسار","Track")+" ${g+1}.${i+1}"))}
                        }
                    }
                }},confirmButton={TextButton(onClick={trackMenu=0}){Text(tr("إغلاق","Close"))}})
        }
    }

    private fun mediaName(uri:Uri):String=runCatching{
        contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0)else null}
    }.getOrNull()?:uri.lastPathSegment.orEmpty()
    override fun onStop(){engine?.pause();super.onStop()}
    override fun onDestroy(){
        export?.cancel();export=null
        engine?.release();engine=null
        work.forEach{it.delete()};work.clear()
        super.onDestroy()
    }
}
