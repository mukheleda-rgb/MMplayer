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
import android.widget.Toast
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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

internal data class DeviceVideo(val uri: Uri,val title:String,val duration:Long,val folder:String,val bytes:Long)
internal fun listVideos(ctx:Context):List<DeviceVideo> {
    val db=MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val keys=arrayOf(MediaStore.Video.Media._ID,MediaStore.Video.Media.DISPLAY_NAME,MediaStore.Video.Media.DURATION,MediaStore.Video.Media.BUCKET_DISPLAY_NAME,MediaStore.Video.Media.SIZE)
    return ctx.contentResolver.query(db,keys,null,null,"${MediaStore.Video.Media.DATE_ADDED} DESC")?.use { c ->
        buildList { while(c.moveToNext()) add(DeviceVideo(ContentUris.withAppendedId(db,c.getLong(0)),c.getString(1).orEmpty(),c.getLong(2),c.getString(3).orEmpty(),c.getLong(4))) }
    }.orEmpty()
}

@Composable internal fun VideoLibrary(
    ar: Boolean,
    modifier: Modifier = Modifier,
    cardColor: Color = Color.Unspecified,
    cardAlpha: Float = 1f,
    requestOnEntry: Boolean = true,
    actions: @Composable () -> Unit = {},
    libraryTheme: AppTheme? = null,
    circular: Boolean = false,
    onEditVideo: (Uri) -> Unit,
    requestedShelf: VideoShelf? = null,
    onShelfOpened: () -> Unit = {},
    tabTitle: (@Composable () -> Unit)? = null,
    onOpen: (List<Uri>, Int) -> Unit,
) {
    fun tr(a:String,e:String)=if(ar)a else e
    val ctx=LocalContext.current
    val prefs=remember{ctx.getSharedPreferences("mmplayer",0)}
    var grid by remember{mutableStateOf(prefs.getBoolean("video_cards",prefs.getString("library_layout","grid")!="list"))}
    var sort by remember{mutableStateOf(prefs.getString("video_sort","newest")?:"newest")}
    val permission = videoReadPermission()
    fun canRead() = ctx.canReadVideos()
    var granted by remember{mutableStateOf(canRead())}
    var refresh by remember{mutableIntStateOf(0)}
    var query by rememberSaveable{mutableStateOf("")}
    var folder by rememberSaveable{mutableStateOf<String?>(null)}
    var foldersOpen by remember{mutableStateOf(false)}
    var sortOpen by remember{mutableStateOf(false)}
    var selectionMode by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var menu by remember { mutableStateOf<DeviceVideo?>(null) }
    var details by remember { mutableStateOf<DeviceVideo?>(null) }
    var deleting by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var addingToLists by remember { mutableStateOf<List<String>>(emptyList()) }
    var shelf by rememberSaveable { mutableStateOf(VideoShelf.ALL) }
    var selectedSeries by rememberSaveable { mutableStateOf<String?>(null) }
    var explicitShelfSort by rememberSaveable { mutableStateOf(false) }
    var activePlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var collectionsOpen by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("video_favorites", emptySet()).orEmpty().toSet()) }
    var playlists by remember { mutableStateOf(readVideoPlaylists(prefs.getString("video_playlists", null))) }
    fun cancelSelection() {
        selectionMode = false
        selected = arrayListOf()
    }
    fun openShelf(next: VideoShelf, resetSearch: Boolean = false) {
        shelf = next
        selectedSeries = null
        activePlaylist = null
        folder = null
        explicitShelfSort = false
        collectionsOpen = false
        if (resetSearch) { query = ""; cancelSelection() }
    }
    LaunchedEffect(requestedShelf) {
        if (requestedShelf != null) {
            openShelf(requestedShelf, resetSearch = true)
            onShelfOpened()
        }
    }
    fun setSelection(values: Collection<String>) { selected = ArrayList(values) }
    fun toggleSelection(video: DeviceVideo) {
        val key = video.uri.toString()
        setSelection(if (key in selected) selected - key else selected + key)
    }
    fun updateFavorites(next: Set<String>) {
        favorites = next
        prefs.edit().putStringSet("video_favorites", next).apply()
    }
    fun savePlaylists(next: Map<String, List<String>>) {
        playlists = next
        val json = JSONObject()
        next.forEach { (key, items) -> json.put(key, JSONArray(items)) }
        prefs.edit().putString("video_playlists", json.toString()).apply()
    }
    fun toast(a: String, e: String) { Toast.makeText(ctx, tr(a, e), Toast.LENGTH_SHORT).show() }
    fun share(uris: List<Uri>) {
        if (!shareVideoItems(ctx, uris, ar)) toast("تعذرت المشاركة", "Unable to share")
    }
    val requestDelete = rememberVideoDeleteRequest { status ->
        when (status) {
            VideoDeleteResult.DELETED -> { cancelSelection(); refresh++; toast("تم الحذف", "Deleted") }
            VideoDeleteResult.UNSUPPORTED -> toast("الحذف من التطبيق غير متاح على هذا الإصدار", "In-app deletion is not available on this Android version")
            VideoDeleteResult.FAILED -> toast("تعذر حذف الفيديو", "Unable to delete video")
            VideoDeleteResult.CANCELLED -> Unit
        }
    }
    BackHandler(enabled = requestOnEntry && selectionMode) { cancelSelection() }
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
    val series = remember(list) { groupLocalVideoSeries(list) { it.title } }
    val activeSeries = series.firstOrNull { it.id == selectedSeries } ?: series.firstOrNull()
    val seriesVideos = remember(activeSeries) { activeSeries?.episodes?.map { it.item }.orEmpty() }
    val statistics by rememberVideoStats()
    val resumeKeys = if (shelf == VideoShelf.CONTINUE) checkpoints.toMap() else emptyMap()
    val filtered = remember(list, query, folder, sort, activePlaylist, playlists, shelf, favorites, statistics, resumeKeys, explicitShelfSort, seriesVideos) {
        if (shelf == VideoShelf.SERIES) return@remember seriesVideos.filter { it.title.contains(query.trim(), ignoreCase = true) || activeSeries?.title?.contains(query.trim(), ignoreCase = true) == true }
        val playlistKeys = activePlaylist?.let { playlists[it].orEmpty() }
        val membership = playlistKeys?.toSet()
        val matching = list.filter {
            (folder == null || it.folder == folder) && it.title.contains(query.trim(), ignoreCase = true) &&
                (membership == null || it.uri.toString() in membership)
        }
        val ranked = orderVideoShelf(matching, shelf, statistics, favorites, resumeKeys)
        when (if (shelf != VideoShelf.ALL && !explicitShelfSort) "shelf" else sort) {
            "name" -> ranked.sortedBy { it.title.lowercase() }
            "duration" -> ranked.sortedByDescending { it.duration }
            "size" -> ranked.sortedByDescending { it.bytes }
            "newest" -> when {
                playlistKeys != null -> {
                    val byUri = ranked.associateBy { it.uri.toString() }
                    playlistKeys.mapNotNull(byUri::get)
                }
                shelf == VideoShelf.ALL -> ranked
                else -> {
                    val included = ranked.mapTo(HashSet()) { it.uri }
                    matching.filter { it.uri in included }
                }
            }
            else -> if (playlistKeys == null) ranked else {
                val byUri = ranked.associateBy { it.uri.toString() }
                playlistKeys.mapNotNull(byUri::get)
            }
        }
    }
    val selectedSet = remember(selected) { selected.toSet() }
    val selectedVideos = remember(list, selectedSet) { list.filter { it.uri.toString() in selectedSet } }
    val queue = remember(filtered, shelf, seriesVideos) { (if (shelf == VideoShelf.SERIES) seriesVideos else filtered).map { it.uri } }
    val queueIndices = remember(queue) { queue.withIndex().associate { it.value to it.index } }
    val folders = remember(list) { list.map { it.folder }.filter { it.isNotBlank() }.distinct().sorted() }
    val contentColor = MaterialTheme.colorScheme.onSurface
    val baseCard = if (cardColor == Color.Unspecified) MaterialTheme.colorScheme.surface else cardColor
    val container = baseCard.copy(alpha = baseCard.alpha * cardAlpha.coerceIn(0f, 1f))
    val barModifier = modifier.fillMaxSize()
    val padding = PaddingValues(vertical = if (grid) 6.dp else 14.dp)
    val tileTheme = libraryTheme ?: AppTheme("Video", MaterialTheme.colorScheme.primary,
        Color.Black, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.secondary)
    fun sortName(value: String) = when (value) {
        "name" -> tr("الاسم", "Name")
        "duration" -> tr("المدة", "Duration")
        "size" -> tr("الحجم", "Size")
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
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    actions()
                    if (granted) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            label = { Text(tr("بحث في الفيديوهات", "Search videos"), maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            modifier = Modifier.weight(1f).padding(start = 4.dp),
                        )
                    }
                }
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
                            IconButton(enabled = shelf != VideoShelf.SERIES, onClick = { sortOpen = true }) {
                                Icon(Icons.Rounded.Sort, tr("الترتيب: ", "Sort: ") +
                                    if (shelf != VideoShelf.ALL && !explicitShelfSort) shelf.title(ar) else sortName(sort))
                            }
                            DropdownMenu(sortOpen, { sortOpen = false }) {
                                listOf("newest", "name", "duration", "size").forEach { value ->
                                    DropdownMenuItem(text = { Text(sortName(value)) }, trailingIcon = {
                                        if (sort == value && (shelf == VideoShelf.ALL || explicitShelfSort)) Icon(Icons.Rounded.Check, null)
                                    }, onClick = {
                                        sort = value
                                        explicitShelfSort = true
                                        prefs.edit().putString("video_sort", value).apply()
                                        sortOpen = false
                                    })
                                }
                            }
                        }
                        Box {
                            IconButton(enabled = shelf != VideoShelf.SERIES, onClick = { foldersOpen = true }) {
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
                        IconButton(onClick = { if (selectionMode) cancelSelection() else selectionMode = true }) {
                            Icon(if (selectionMode) Icons.Rounded.Close else Icons.Rounded.Checklist,
                                if (selectionMode) tr("إلغاء التحديد", "Cancel selection")
                                else tr("تحديد الفيديوهات", "Select videos"))
                        }
                        Box {
                            IconButton(onClick = { collectionsOpen = true }) {
                                Icon(Icons.Rounded.PlaylistPlay, tr("المفضلة وقوائم الفيديو", "Favorites and video playlists"),
                                    tint = if (shelf != VideoShelf.ALL || activePlaylist != null) MaterialTheme.colorScheme.primary else contentColor)
                            }
                            DropdownMenu(collectionsOpen, { collectionsOpen = false }) {
                                VideoShelf.entries.forEach { option ->
                                    DropdownMenuItem(text = { Text(option.title(ar)) },
                                        trailingIcon = { if (activePlaylist == null && shelf == option) Icon(Icons.Rounded.Check, null) },
                                        onClick = { openShelf(option) })
                                }
                                playlists.keys.forEach { name ->
                                    DropdownMenuItem(text = { Text(name) }, onClick = {
                                        activePlaylist = name; shelf = VideoShelf.ALL; folder = null; collectionsOpen = false
                                    })
                                }
                            }
                        }
                    }
                }
                if (granted) {
                    if (activePlaylist != null || shelf != VideoShelf.ALL)
                        Text(activePlaylist ?: shelf.title(ar), style = MaterialTheme.typography.labelMedium)
                    if (shelf == VideoShelf.SERIES) {
                        if (series.isEmpty()) Text(tr("لا توجد ملفات حلقات معرّفة", "No recognized episode files"))
                        else Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            series.forEach { show ->
                                FilterChip(selected = activeSeries?.id == show.id,
                                    onClick = { selectedSeries = show.id; query = ""; cancelSelection() },
                                    label = { Text(show.title, maxLines = 1, overflow = TextOverflow.Ellipsis) })
                            }
                        }
                    }
                    if (selectionMode) {
                        val shown = remember(filtered) { filtered.map { it.uri.toString() }.toSet() }
                        val all = shown.isNotEmpty() && selectedSet.containsAll(shown)
                        Text(selectedVideos.size.toString() + " " + tr("محدد", "selected"), fontSize = 12.sp)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                            IconButton(enabled = shown.isNotEmpty(), onClick = {
                                setSelection(if (all) selectedSet - shown else selectedSet + shown)
                            }) { Icon(Icons.Rounded.SelectAll, if (all) tr("إلغاء تحديد الظاهر", "Clear visible selection")
                                else tr("تحديد الكل الظاهر", "Select all visible")) }
                            IconButton(enabled = selectedVideos.isNotEmpty(), onClick = {
                                val uris = selectedVideos.map { it.uri }
                                onOpen(uris, 0)
                            }) { Icon(Icons.Rounded.PlayArrow, tr("تشغيل المحدد", "Play selected")) }
                            IconButton(enabled = selectedVideos.isNotEmpty(), onClick = {
                                updateFavorites(favorites + selectedVideos.map { it.uri.toString() })
                                toast("أضيفت للمفضلة", "Added to favorites")
                            }) { Icon(Icons.Rounded.FavoriteBorder, tr("إضافة إلى المفضلة", "Add to favorites")) }
                            IconButton(enabled = selectedVideos.isNotEmpty(), onClick = {
                                addingToLists = selectedVideos.map { it.uri.toString() }
                            }) { Icon(Icons.Rounded.PlaylistAdd, tr("إضافة المحدد إلى قائمة", "Add selected to playlist")) }
                            IconButton(enabled = selectedVideos.isNotEmpty(), onClick = { share(selectedVideos.map { it.uri }) }) {
                                Icon(Icons.Rounded.Share, tr("مشاركة المحدد", "Share selected"))
                            }
                            if (activePlaylist != null) {
                                IconButton(enabled = selectedVideos.isNotEmpty(), onClick = {
                                    val name = activePlaylist ?: return@IconButton
                                    savePlaylists(playlists + (name to playlists[name].orEmpty().filterNot(selectedSet::contains)))
                                    cancelSelection()
                                }) { Icon(Icons.Rounded.RemoveCircleOutline, tr("إزالة من القائمة فقط", "Remove from playlist only")) }
                            }
                            IconButton(enabled = selectedVideos.isNotEmpty(), onClick = { deleting = selectedVideos.map { it.uri } }) {
                                Icon(Icons.Rounded.Delete, tr("حذف المحدد من الجهاز", "Delete selected from device"))
                            }
                        }
                    }
                    when {
                        result == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        result?.isFailure == true -> Text(tr("تعذر قراءة المكتبة", "Unable to read library"))
                        filtered.isEmpty() -> Text(tr("لا توجد فيديوهات مطابقة", "No matching videos"))
                    }
                }
            }
        }
    }

    @Composable fun Tile(video: DeviceVideo) {
        val identity = remember(video.uri) { video.uri.toString() }
        val watchKey = remember(identity) { videoResumeKey(identity) }
        val toggle: (() -> Unit)? = if (selectionMode) ({ toggleSelection(video) }) else null
        val selectedNow = identity in selectedSet
        LibraryMediaTile(video.title,
            if (grid || video.folder.isBlank()) mediaTime(video.duration) else "${video.folder} • ${mediaTime(video.duration)}",
            tileTheme, if (selectedNow) tileTheme.accent.copy(alpha = .24f) else container,
            grid = grid, selected = selectedNow, onSelect = toggle, onClick = { open(video) },
            onMenu = { menu = video }, showMenuLabel = tr("خيارات ", "Options for ") + video.title,
            longPressMenu = true, progress = videoWatchedFraction(checkpoints[watchKey] ?: 0L, video.duration)) { artModifier ->
            VideoThumb(video.uri, artModifier, circular)
        }
    }

    @Composable fun Results(resultsModifier: Modifier, inlineHeader: Boolean) {
        if (grid) {
            LazyVerticalGrid(GridCells.Fixed(3), modifier = resultsModifier, contentPadding = padding,
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (inlineHeader) item(key = "video-library-header", span = { GridItemSpan(maxLineSpan) }) { header() }
                gridItems(filtered, key = { it.uri.toString() }) { Tile(it) }
            }
        } else {
            LazyColumn(resultsModifier, contentPadding = padding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (inlineHeader) item(key = "video-library-header") { header() }
                items(filtered, key = { it.uri.toString() }) { Tile(it) }
            }
        }
    }

    if (tabTitle != null) {
        CollapsingLibraryLayout(
            modifier = barModifier,
            header = {
                tabTitle()
                Box(Modifier.padding(top = if (grid) 6.dp else 14.dp)) { header() }
            },
        ) {
            Results(Modifier.weight(1f).fillMaxWidth(), inlineHeader = false)
        }
    } else {
        Results(barModifier, inlineHeader = true)
    }

    menu?.let { video ->
        val id = video.uri.toString()
        VideoItemActions(ar, video.title, id in favorites, onDismiss = { menu = null },
            onPlay = { menu = null; open(video) },
            onEdit = { menu = null; onEditVideo(video.uri) },
            onSelect = {
                menu = null; selectionMode = true; setSelection(selectedSet + id)
            },
            onToggleFavorite = {
                menu = null; updateFavorites(if (id in favorites) favorites - id else favorites + id)
            },
            onAddToPlaylist = { menu = null; addingToLists = listOf(id) },
            onDetails = { menu = null; details = video },
            onShare = { menu = null; share(listOf(video.uri)) },
            onDelete = { menu = null; deleting = listOf(video.uri) })
    }
    details?.let { video ->
        AlertDialog(
            onDismissRequest = { details = null }, title = { Text(video.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("المدة: ", "Duration: ") + mediaTime(video.duration))
                    Text(tr("الحجم: ", "Size: ") + Formatter.formatFileSize(ctx, video.bytes))
                    if (video.folder.isNotBlank()) Text(tr("المجلد: ", "Folder: ") + video.folder)
                }
            }, confirmButton = { TextButton(onClick = { details = null }) { Text(tr("تم", "Done")) } })
    }
    if (addingToLists.isNotEmpty()) {
        var newName by rememberSaveable { mutableStateOf("") }
        fun add(name: String) {
            val normalized = name.trim()
            if (normalized.isEmpty()) return
            savePlaylists(playlists + (normalized to (playlists[normalized].orEmpty() + addingToLists).distinct()))
            addingToLists = emptyList()
            toast("أضيفت إلى القائمة", "Added to playlist")
        }
        AlertDialog(onDismissRequest = { addingToLists = emptyList() }, title = { Text(tr("إضافة إلى قائمة فيديو", "Add to video playlist")) },
            text = {
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    playlists.keys.forEach { name -> TextButton(onClick = { add(name) }) { Text(name) } }
                    OutlinedTextField(newName, { newName = it }, singleLine = true, label = { Text(tr("اسم قائمة جديدة", "New playlist name")) })
                }
            },
            confirmButton = { TextButton(enabled = newName.isNotBlank(), onClick = { add(newName) }) { Text(tr("إنشاء وإضافة", "Create and add")) } },
            dismissButton = { TextButton(onClick = { addingToLists = emptyList() }) { Text(tr("إلغاء", "Cancel")) } })
    }
    VideoDeleteConfirmation(ar, deleting.size, onDismiss = { deleting = emptyList() }) {
        val targets = deleting
        deleting = emptyList()
        requestDelete(targets)
    }
}

private fun readVideoPlaylists(raw: String?): Map<String, List<String>> = runCatching {
    val json = JSONObject(raw ?: "{}")
    buildMap {
        json.keys().forEach { key ->
            val array = json.getJSONArray(key)
            put(key, (0 until array.length()).map(array::getString).distinct())
        }
    }
}.getOrDefault(emptyMap())

@Composable internal fun VideoThumb(uri:Uri,modifier:Modifier,circular:Boolean){
    val ctx=LocalContext.current
    val thumb by produceState<Bitmap?>(null,uri){
        value=withContext(Dispatchers.IO){
            if(Build.VERSION.SDK_INT<29)null else try{
                ctx.contentResolver.loadThumbnail(uri,Size(210,130),null)
            }catch(e:CancellationException){throw e}catch(e:Exception){null}
        }
    }
    val b=thumb
    val artModifier = modifier.clip(if (circular) CircleShape else RoundedCornerShape(13.dp))
    if(b!=null)Image(b.asImageBitmap(),null,artModifier,contentScale=ContentScale.Crop)
    else Box(artModifier.background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
        Icon(Icons.Rounded.OndemandVideo,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
