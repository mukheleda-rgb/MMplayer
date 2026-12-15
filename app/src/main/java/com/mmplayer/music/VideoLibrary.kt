package com.mmplayer.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.SharedPreferences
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.List as ListIcon
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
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

@Composable internal fun VideoLibrary(
    ar: Boolean,
    modifier: Modifier = Modifier,
    cardColor: Color = Color.Unspecified,
    cardAlpha: Float = 1f,
    requestOnEntry: Boolean = true,
    actions: @Composable () -> Unit = {},
    onOpen: (List<Uri>, Int) -> Unit,
) {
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
    var sortOpen by remember{mutableStateOf(false)}
    val resumePrefs = remember(ctx) { ctx.getSharedPreferences(VIDEO_RESUME_PREFS, Context.MODE_PRIVATE) }
    val checkpoints = remember(resumePrefs) { mutableStateMapOf<String, Long>() }
    DisposableEffect(resumePrefs) {
        fun refreshCheckpoints() {
            checkpoints.clear()
            resumePrefs.all.forEach { (key, value) -> if (value is Long) checkpoints[key] = value }
        }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null) refreshCheckpoints()
            else {
                val checkpoint = resumePrefs.getLong(key, 0L)
                if (checkpoint == 0L) checkpoints.remove(key) else checkpoints[key] = checkpoint
            }
        }
        resumePrefs.registerOnSharedPreferenceChangeListener(listener)
        refreshCheckpoints()
        onDispose { resumePrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()){granted=canRead();refresh++}
    val permissions=remember{if(Build.VERSION.SDK_INT>=34)arrayOf(permission,Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)else arrayOf(permission)}
    LaunchedEffect(requestOnEntry){
        if(requestOnEntry&&!granted&&!prefs.getBoolean("video_permission_prompted",false)){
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
    val queue = remember(filtered) { filtered.map { it.uri } }
    val queueIndices = remember(queue) { queue.withIndex().associate { it.value to it.index } }
    val folders = remember(list) { list.map { it.folder }.filter { it.isNotBlank() }.distinct().sorted() }
    val contentColor = MaterialTheme.colorScheme.onSurface
    val baseCard = if (cardColor == Color.Unspecified) MaterialTheme.colorScheme.surface else cardColor
    val container = baseCard.copy(alpha = baseCard.alpha * cardAlpha.coerceIn(0f, 1f))
    val barModifier = modifier.fillMaxSize()
    val padding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
    fun sortName(value: String) = when (value) {
        "name" -> tr("الاسم", "Name")
        "duration" -> tr("المدة", "Duration")
        else -> tr("الأحدث", "Newest")
    }
    fun open(video: DeviceVideo) = queueIndices[video.uri]?.let { onOpen(queue, it) }

    @Composable fun header() {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            contentColor = contentColor,
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { actions() }
                if (!granted) Text(tr("اسمح بعرض فيديوهات جهازك أو افتح ملفاً من الأعلى.",
                    "Allow access to your video library or open a file above."))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (!granted || (Build.VERSION.SDK_INT >= 34 &&
                                ctx.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED)) {
                        IconButton(onClick = { request.launch(permissions) }) {
                            Icon(Icons.Rounded.VideoLibrary, tr("إذن مكتبة الفيديو", "Video library access"))
                        }
                    }
                    if (granted) {
                        IconButton(onClick = {
                            grid = !grid
                            prefs.edit().putBoolean("video_cards", grid).apply()
                        }) {
                            Icon(if (grid) Icons.Rounded.ListIcon else Icons.Rounded.GridView,
                                if (grid) tr("عرض قائمة", "List view") else tr("عرض بطاقات", "Cards view"))
                        }
                        Box {
                            IconButton(onClick = { sortOpen = true }) {
                                Icon(Icons.Rounded.Sort, tr("الترتيب: ", "Sort: ") + sortName(sort))
                            }
                            DropdownMenu(sortOpen, { sortOpen = false }) {
                                listOf("newest", "name", "duration").forEach { value ->
                                    DropdownMenuItem(text = { Text(sortName(value)) }, trailingIcon = {
                                        if (sort == value) Icon(Icons.Rounded.Check, null)
                                    }, onClick = {
                                        sort = value
                                        prefs.edit().putString("video_sort", value).apply()
                                        sortOpen = false
                                    })
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { foldersOpen = true }) {
                                Icon(Icons.Rounded.FolderOpen,
                                    tr("المجلدات: ", "Folders: ") + (folder ?: tr("الكل", "All")),
                                    tint = if (folder == null) contentColor else MaterialTheme.colorScheme.primary)
                            }
                            DropdownMenu(foldersOpen, { foldersOpen = false }) {
                                DropdownMenuItem(text = { Text(tr("كل المجلدات", "All folders")) },
                                    onClick = { folder = null; foldersOpen = false })
                                folders.forEach { value ->
                                    DropdownMenuItem(text = { Text(value) },
                                        onClick = { folder = value; foldersOpen = false })
                                }
                            }
                        }
                        IconButton(onClick = { granted = canRead(); refresh++ }) {
                            Icon(Icons.Rounded.Refresh, tr("تحديث", "Refresh"))
                        }
                    }
                }
                if (granted) {
                    OutlinedTextField(query, { query = it }, singleLine = true,
                        label = { Text(tr("بحث في الفيديوهات", "Search videos")) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        modifier = Modifier.fillMaxWidth())
                    when {
                        result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        result?.isFailure == true -> Text(tr("تعذر قراءة المكتبة", "Unable to read library"))
                        filtered.isEmpty() -> Text(tr("لا توجد فيديوهات مطابقة", "No matching videos"))
                    }
                }
            }
        }
    }

    @Composable fun watchedBar(video: DeviceVideo) {
        val key = remember(video.uri) { videoResumeKey(video.uri.toString()) }
        val fraction = videoWatchedFraction(checkpoints[key] ?: 0L, video.duration) ?: return
        LinearProgressIndicator(progress = { fraction },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(3.dp))
    }

    if (grid) {
        LazyVerticalGrid(GridCells.Adaptive(126.dp), modifier = barModifier, contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "video-library-header", span = { GridItemSpan(maxLineSpan) }) { header() }
            gridItems(filtered, key = { it.uri.toString() }) { video ->
                Card(onClick = { open(video) },
                    colors = CardDefaults.cardColors(containerColor = container, contentColor = contentColor)) {
                    Column(Modifier.padding(6.dp)) {
                        VideoThumb(video.uri, Modifier.fillMaxWidth().aspectRatio(1.5f))
                        Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(mediaTime(video.duration), style = MaterialTheme.typography.labelSmall)
                        watchedBar(video)
                    }
                }
            }
        }
    } else {
        LazyColumn(barModifier, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            item(key = "video-library-header") { header() }
            items(filtered, key = { it.uri.toString() }) { video ->
                ListItem(
                    headlineContent = { Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        Column {
                            Text(listOf(video.folder, mediaTime(video.duration)).filter { it.isNotBlank() }.joinToString(" · "))
                            watchedBar(video)
                        }
                    },
                    leadingContent = { VideoThumb(video.uri, Modifier.size(68.dp, 46.dp)) },
                    colors = ListItemDefaults.colors(containerColor = container, headlineColor = contentColor,
                        supportingColor = contentColor, leadingIconColor = contentColor),
                    modifier = Modifier.clickable { open(video) }
                )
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
