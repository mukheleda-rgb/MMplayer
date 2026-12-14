package com.mmplayer.music

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Immutable
internal data class LibraryPane(
    val route:String, val search:String, val rows:List<Track>, val current:Track?,
    val selectedIds:Set<Long>, val selectionMode:Boolean, val favoritesOnly:Boolean, val libraryEmpty:Boolean,
    val libraryMessage:String, val hasLists:Boolean, val activeList:String, val playlistTracks:List<Track>,
    val layout:String, val artShape:String, val cardColor:Color, val cardAlpha:Float, val th:AppTheme,
    val ar:Boolean, val fontFamily:FontFamily, val animateHeader:Boolean
)

@Immutable
internal data class LibraryActions(
    val search:(String)->Unit, val sort:(String)->Unit, val select:(Set<Long>)->Unit, val toggleFavorites:()->Unit,
    val play:(Track)->Unit, val menu:(Track)->Unit, val move:(Int,Int)->Unit, val playPlaylist:(List<Track>,Boolean)->Unit,
    val addTracks:()->Unit, val exportList:()->Unit, val bulkAdd:()->Unit, val bulkNew:()->Unit,
    val reclassify:(Boolean)->Unit, val bulkFavorite:()->Unit, val delete:()->Unit, val cancelSelection:()->Unit
)

@Composable
internal fun LibraryTab(pane:LibraryPane, actions:LibraryActions, headerAccessory:@Composable ()->Unit = {}, rowAccessory:@Composable ()->Unit = {}) {
    val activeTab=pane.route
    val th=pane.th
    val ar=pane.ar
    val animateHeader=pane.animateHeader
    val selectedAppFontFamily=pane.fontFamily
    val pageShown=pane.rows
    val search=pane.search
    val favoritesOnly=pane.favoritesOnly
    val selectedTrackIds=pane.selectedIds
    val selectionMode=pane.selectionMode
    val libraryMessage=pane.libraryMessage
    val primaryText = th.primaryText
    val secondaryText = th.secondaryText
    fun tr(a: String, e: String) = if (ar) a else e
    val collapsibleLibraryHeader = activeTab == "music" || activeTab == "quran" || activeTab == "playlist"
    var libraryHeaderHeightPx by remember(activeTab) { mutableIntStateOf(0) }
    var libraryHeaderCollapsePx by remember(activeTab) { mutableFloatStateOf(0f) }
    val libraryHeaderScroll = remember(activeTab) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!collapsibleLibraryHeader || libraryHeaderHeightPx <= 0) return Offset.Zero
                val old = libraryHeaderCollapsePx
                val next = (old - available.y).coerceIn(0f, libraryHeaderHeightPx.toFloat())
                libraryHeaderCollapsePx = next
                return Offset(0f, old - next)
            }
        }
    }
    Column(Modifier.fillMaxSize().nestedScroll(libraryHeaderScroll)) {
        Box(
            Modifier.fillMaxWidth()
                .layout { child, constraints ->
                    val height = (libraryHeaderHeightPx - libraryHeaderCollapsePx).roundToInt()
                        .coerceIn(constraints.minHeight, constraints.maxHeight)
                    val placeable = child.measure(constraints.copy(minHeight = height, maxHeight = height))
                    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                }
                .clipToBounds()
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .wrapContentHeight(unbounded = true)
                    .onSizeChanged { size ->
                        libraryHeaderHeightPx = size.height
                        if (libraryHeaderCollapsePx > size.height) libraryHeaderCollapsePx = size.height.toFloat()
                    }
                    .offset { IntOffset(0, -libraryHeaderCollapsePx.roundToInt()) }
            ) {
    if (activeTab == "music" || activeTab == "quran") {
        val sectionTitle = if (activeTab == "quran") tr("القرآن الكريم", "The Holy Quran") else tr("الملفات الموسيقية", "Music Library")
        GlowingSectionTitle(sectionTitle, th, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp), selectedAppFontFamily, animateHeader)

    }
    if (activeTab == "playlist") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(pane.activeList, color = primaryText, modifier = Modifier.weight(1f))
            IconButton(onClick = actions.addTracks) { Icon(Icons.Rounded.Add, null, tint = th.accent) }
            IconButton(onClick = actions.exportList) { Icon(Icons.Rounded.FileDownload, null, tint = th.accent) }
        }
        PlaylistPlaybackButtons(pane.playlistTracks, actions.playPlaylist, th, ar)
    }
    var sortMenu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        OutlinedTextField(
            value = search, onValueChange = actions.search,
            modifier = Modifier.weight(1f).height(50.dp),
            placeholder = { Text(tr("بحث", "Search"), fontSize = 12.sp, maxLines = 1) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, color = th.primaryText),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = th.primaryText, unfocusedTextColor = th.primaryText, focusedBorderColor = th.accent, unfocusedBorderColor = th.secondaryText.copy(alpha = .55f), cursorColor = th.accent)
        )
        Box {
            IconButton(onClick = { sortMenu = true }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.Sort, tr("ترتيب الملفات", "Sort files"), tint = th.accent) }
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                listOf("manual" to tr("يدوي", "Manual"), "name" to tr("الاسم", "Name"), "artist" to tr("الفنان", "Artist"), "date" to tr("الأحدث", "Newest"), "size" to tr("الحجم", "File size"), "duration" to tr("المدة", "Duration"), "popular" to tr("الأكثر تشغيلاً", "Most played")).forEach { (v, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { actions.sort(v); sortMenu = false }) }
            }
        }
        if (selectionMode) {
            TextButton(onClick = { actions.select(if (selectedTrackIds.size == pageShown.size) emptySet() else pageShown.map { it.id }.toSet()) }, contentPadding = PaddingValues(horizontal = 5.dp)) {
                Text(if (selectedTrackIds.size == pageShown.size) tr("إلغاء الكل", "Clear all") else tr("تحديد الكل", "Select all"), color = th.accent, fontSize = 11.sp, maxLines = 1)
            }
        } else {
            Spacer(Modifier.width(4.dp))
        }
    }
    headerAccessory()
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(pageShown.size.toString() + " " + tr("ملف", "files"), color = secondaryText, fontSize = 11.sp, modifier = Modifier.weight(1f))
        rowAccessory()
        FilterChip(selected = favoritesOnly, onClick = { actions.toggleFavorites() },
            label = { Text(tr("المفضلة", "Favorites"), fontSize = 11.sp) },
            leadingIcon = { Icon(Icons.Rounded.Favorite, null, modifier = Modifier.size(14.dp)) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = th.accent.copy(alpha = .2f), selectedLabelColor = th.accent, selectedLeadingIconColor = th.accent))
    }
    if (pane.libraryEmpty || libraryMessage.isNotBlank()) {
        Text(libraryMessage, color = if (pane.libraryEmpty) th.second else Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
    }
    if (selectionMode) {
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(selectedTrackIds.size.toString() + " " + tr("محدد", "selected"), color = secondaryText, modifier = Modifier.weight(1f))
            TextButton(enabled = selectedTrackIds.isNotEmpty() && pane.hasLists, onClick = actions.bulkAdd) { Text(tr("إضافة لقائمة", "Add to list"), fontSize = 11.sp) }
            TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = actions.bulkNew) { Text(tr("إنشاء قائمة", "Create list"), fontSize = 11.sp) }
            TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = { actions.reclassify(true) }) { Text(tr("إلى القرآن", "To Quran"), fontSize = 11.sp) }
            TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = { actions.reclassify(false) }) { Text(tr("إلى الموسيقى", "To Music"), fontSize = 11.sp) }
            TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = actions.bulkFavorite) { Text(tr("للمفضلة", "Favorite"), fontSize = 11.sp) }
            TextButton(enabled = selectedTrackIds.isNotEmpty(), onClick = actions.delete) { Text(if (activeTab == "playlist") tr("إزالة", "Remove") else tr("حذف", "Delete"), color = Color(0xFFFF7777), fontSize = 11.sp) }
            TextButton(onClick = actions.cancelSelection) { Text(tr("إلغاء", "Cancel")) }
        }
    }
            }
        }
    TrackLibraryView(
        rows = pageShown, current = pane.current, th = th, play = actions.play, menu = actions.menu,
        move = actions.move, layout = pane.layout, artShape = if (activeTab == "playlist") "square" else pane.artShape,
        selectedIds = selectedTrackIds, cardColor = pane.cardColor, cardAlpha = pane.cardAlpha,
        onToggleSelect = if (selectionMode) ({ t -> actions.select(if (t.id in selectedTrackIds) selectedTrackIds - t.id else selectedTrackIds + t.id) }) else null,
        modifier = Modifier.weight(1f).fillMaxWidth()
    )
}
}
