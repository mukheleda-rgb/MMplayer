package com.mmplayer.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

private data class DeviceVideo(val uri: Uri,val title:String,val duration:Long,val folder:String)
private fun listVideos(ctx:Context):List<DeviceVideo> {
    val db=MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val keys=arrayOf(MediaStore.Video.Media._ID,MediaStore.Video.Media.DISPLAY_NAME,MediaStore.Video.Media.DURATION,MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
    return ctx.contentResolver.query(db,keys,null,null,"${MediaStore.Video.Media.DATE_ADDED} DESC")?.use { c ->
        buildList { while(c.moveToNext()) add(DeviceVideo(ContentUris.withAppendedId(db,c.getLong(0)),c.getString(1).orEmpty(),c.getLong(2),c.getString(3).orEmpty())) }
    }.orEmpty()
}

@Composable internal fun VideoLibrary(ar:Boolean,onOpen:(List<Uri>,Int)->Unit) {
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val prefs=remember{ctx.getSharedPreferences("mmplayer",0)}
    var grid by remember{mutableStateOf(prefs.getBoolean("video_cards",prefs.getString("library_layout","grid")!="list"))}
    var sort by remember{mutableStateOf(prefs.getString("video_sort","newest")?:"newest")}
    val permission=if(Build.VERSION.SDK_INT>=33)Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    fun canRead()=ctx.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED ||
        (Build.VERSION.SDK_INT>=34 && ctx.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)==PackageManager.PERMISSION_GRANTED)
    var granted by remember{mutableStateOf(canRead())}
    var refresh by remember{mutableIntStateOf(0)}
    var query by rememberSaveable{mutableStateOf("")}
    var folder by rememberSaveable{mutableStateOf<String?>(null)}
    var foldersOpen by remember{mutableStateOf(false)}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){granted=canRead();refresh++}
    val permissions=remember{if(Build.VERSION.SDK_INT>=34)arrayOf(permission,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)else arrayOf(permission)}
    LaunchedEffect(Unit){
        if(!granted&&!prefs.getBoolean("video_permission_prompted",false)){
            prefs.edit().putBoolean("video_permission_prompted",true).apply()
            request.launch(permissions)
        }
    }
    DisposableEffect(granted){
        if(!granted)onDispose{}
        else{
            val observer=object:android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())){
                override fun onChange(selfChange:Boolean){refresh++}
            }
            val registered=runCatching{ctx.contentResolver.registerContentObserver(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,true,observer)}.isSuccess
            onDispose{if(registered)runCatching{ctx.contentResolver.unregisterContentObserver(observer)}}
        }
    }
    val result by produceState<Result<List<DeviceVideo>>?>(null,granted,refresh) {
        value=null
        if(granted)value=withContext(Dispatchers.IO){
            try{Result.success(listVideos(ctx))}catch(e:CancellationException){throw e}catch(e:Exception){Result.failure(e)}
        }
    }
    val list=result?.getOrNull().orEmpty()
    val filtered=remember(list,query,folder,sort){
        val matching=list.filter{(folder==null||it.folder==folder)&&it.title.contains(query.trim(),ignoreCase=true)}
        when(sort){"name"->matching.sortedBy{it.title.lowercase()};"duration"->matching.sortedByDescending{it.duration};else->matching}
    }
    val queue=remember(filtered){filtered.map{it.uri}}
    Column(Modifier.fillMaxSize().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(!granted){
            Text(tr("اسمح بعرض فيديوهات جهازك أو افتح ملفاً واحداً من الأعلى.","Allow video library access or open one file above."))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
            if(!granted || (Build.VERSION.SDK_INT>=34 && ctx.checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED))
                TextButton(onClick={request.launch(permissions)}){Text(tr("إذن مكتبة الفيديو","Video library access"))}
            if(granted){
                TextButton(onClick={grid=!grid;prefs.edit().putBoolean("video_cards",grid).apply()}){
                    Text(if(grid)tr("عرض قائمة","List view")else tr("عرض بطاقات","Cards view"))
                }
                TextButton(onClick={
                    sort=when(sort){"newest"->"name";"name"->"duration";else->"newest"}
                    prefs.edit().putString("video_sort",sort).apply()
                }){Text(when(sort){"name"->tr("الاسم","Name");"duration"->tr("المدة","Duration");else->tr("الأحدث","Newest")})}
                TextButton(onClick={granted=canRead();refresh++}){Text(tr("تحديث","Refresh"))}
            }
        }
        if(granted){
            OutlinedTextField(query,{query=it},singleLine=true,label={Text(tr("بحث في الفيديوهات","Search videos"))},modifier=Modifier.fillMaxWidth())
            Box {
                TextButton(onClick={foldersOpen=true}){Text(folder?:tr("كل المجلدات","All folders"))}
                DropdownMenu(foldersOpen,{foldersOpen=false}){
                    DropdownMenuItem(text={Text(tr("كل المجلدات","All folders"))},onClick={folder=null;foldersOpen=false})
                    list.map{it.folder}.filter{it.isNotBlank()}.distinct().sorted().forEach{f->
                        DropdownMenuItem(text={Text(f)},onClick={folder=f;foldersOpen=false})
                    }
                }
            }
            if(result==null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if(result?.isFailure==true)Text(tr("تعذر قراءة المكتبة","Unable to read library"))
            else if(filtered.isEmpty())Text(tr("لا توجد فيديوهات مطابقة","No matching videos"))
            if(grid)LazyVerticalGrid(GridCells.Adaptive(126.dp),Modifier.weight(1f),
                horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                gridItems(filtered,key={it.uri.toString()}){v->
                    Card(onClick={onOpen(queue,queue.indexOf(v.uri))}){
                        Column(Modifier.padding(6.dp)){
                            VideoThumb(v.uri,Modifier.fillMaxWidth().aspectRatio(1.5f))
                            Text(v.title,maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(mediaTime(v.duration),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }else LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                items(filtered,key={it.uri.toString()}){v->
                    ListItem(
                        headlineContent={Text(v.title,maxLines=1)},
                        supportingContent={Text(listOf(v.folder,mediaTime(v.duration)).filter{it.isNotBlank()}.joinToString(" · "))},
                        leadingContent={VideoThumb(v.uri,Modifier.size(68.dp,46.dp))},
                        modifier=Modifier.clickable{onOpen(queue,queue.indexOf(v.uri))}
                    )
                }
            }
        }
    }
}

@Composable private fun VideoThumb(uri:Uri,modifier:Modifier){
    val ctx=LocalContext.current
    val thumb by produceState<Bitmap?>(null,uri){
        value=withContext(Dispatchers.IO){
            if(Build.VERSION.SDK_INT<29)null else try{
                ctx.contentResolver.loadThumbnail(uri,Size(210,130),null)
            }catch(e:CancellationException){throw e}catch(e:Exception){null}
        }
    }
    val b=thumb
    if(b!=null)Image(b.asImageBitmap(),null,modifier,contentScale=ContentScale.Crop)
    else Box(modifier,contentAlignment=Alignment.Center){Text("▶")}
}
