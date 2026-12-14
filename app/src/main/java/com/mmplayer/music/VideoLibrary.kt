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
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

@Composable internal fun VideoLibrary(ar:Boolean,onOpen:(Uri)->Unit) {
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val permission=if(Build.VERSION.SDK_INT>=33)Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    fun canRead()=ctx.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED ||
        (Build.VERSION.SDK_INT>=34 && ctx.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)==PackageManager.PERMISSION_GRANTED)
    var granted by remember{mutableStateOf(canRead())}
    var refresh by remember{mutableIntStateOf(0)}
    var query by remember{mutableStateOf("")}
    var folder by remember{mutableStateOf<String?>(null)}
    var foldersOpen by remember{mutableStateOf(false)}
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){granted=canRead();refresh++}
    val result by produceState<Result<List<DeviceVideo>>?>(null,granted,refresh) {
        value=null
        if(granted)value=withContext(Dispatchers.IO){
            try{Result.success(listVideos(ctx))}catch(e:CancellationException){throw e}catch(e:Exception){Result.failure(e)}
        }
    }
    val list=result?.getOrNull().orEmpty()
    val filtered=remember(list,query,folder){list.filter{(folder==null||it.folder==folder)&&it.title.contains(query.trim(),ignoreCase=true)}}
    Column(Modifier.fillMaxSize().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(!granted){
            Text(tr("اسمح بعرض فيديوهات جهازك أو افتح ملفاً واحداً من الأعلى.","Allow video library access or open one file above."))
        }
        Row(verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick={request.launch(if(Build.VERSION.SDK_INT>=34)arrayOf(permission,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)else arrayOf(permission))}){
                Text(tr("اختيار صلاحية الفيديو","Choose video access"))
            }
            if(granted)TextButton(onClick={granted=canRead();refresh++}){Text(tr("تحديث","Refresh"))}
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
            LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                items(filtered,key={it.uri.toString()}){v->
                    val thumb by produceState<Bitmap?>(null,v.uri){
                        value=withContext(Dispatchers.IO){
                            if(Build.VERSION.SDK_INT<29)null else try{
                                ctx.contentResolver.loadThumbnail(v.uri,Size(144,96),null)
                            }catch(e:CancellationException){throw e}catch(e:Exception){null}
                        }
                    }
                    ListItem(
                        headlineContent={Text(v.title)},
                        supportingContent={Text(listOf(v.folder,mediaTime(v.duration)).filter{it.isNotBlank()}.joinToString(" · "))},
                        leadingContent={thumb?.let{Image(it.asImageBitmap(),null,Modifier.size(68.dp,46.dp),contentScale=ContentScale.Crop)}?:Text("▶")},
                        modifier=Modifier.clickable{onOpen(v.uri)}
                    )
                }
            }
        }
    }
}
