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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
internal fun ListsTab(
    lists: Map<String, List<Long>>, rawById: Map<Long, Track>, visibleById: Map<Long, Track>,
    libraryLayout: String, th: AppTheme, ar: Boolean, cardAlpha: Float, gridCardColor: Color,
    selectedAppFontFamily: FontFamily, animateHeader: Boolean, playPlaylist: (List<Track>, Boolean) -> Unit,
    onNew: () -> Unit, onImport: () -> Unit, onOpen: (String) -> Unit, onExport: (String) -> Unit, onDelete: (String) -> Unit
) {
    val primaryText = th.primaryText
    val secondaryText = th.secondaryText
    fun tr(a: String, e: String) = if (ar) a else e
val names = remember(lists) { lists.keys.toList() }
Column(Modifier.fillMaxSize()) {
    GlowingSectionTitle(tr("قوائم التشغيل", "Playlists"), th, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), selectedAppFontFamily, animateHeader)
    if (lists.isEmpty()) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Icon(Icons.Rounded.QueueMusic, null, tint = th.accent, modifier = Modifier.size(76.dp))
                Text(tr("لا توجد قوائم تشغيل بعد", "No playlists yet"), color = primaryText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(tr("أنشئ قائمتك الأولى أو استورد قائمة M3U", "Create your first playlist or import an M3U file"), color = secondaryText, fontSize = 13.sp)
                Button(onClick = { onNew() }, modifier = Modifier.fillMaxWidth(0.82f).height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = th.accent)) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("إنشاء قائمة تشغيل", "Create playlist"), fontSize = 16.sp)
                }
                OutlinedButton(onClick = { onImport() }, modifier = Modifier.fillMaxWidth(0.82f).height(54.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.FileOpen, null)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("استيراد قائمة M3U", "Import M3U playlist"), fontSize = 16.sp)
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr("قوائم التشغيل المحفوظة", "Saved playlists"), color = primaryText, modifier = Modifier.weight(1f))
            IconButton(onClick = { onNew() }) { Icon(Icons.Rounded.Add, null, tint = th.accent) }
            IconButton(onClick = { onImport() }) { Icon(Icons.Rounded.FileOpen, null, tint = th.accent) }
        }
        if (libraryLayout == "grid") {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                gridItems(names, key = { it }) { name ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(gridCardColor.copy(alpha = cardAlpha)).clickable { onOpen(name) }
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val coverTracks = remember(lists, visibleById, name) {
                            lists[name].orEmpty().asSequence().mapNotNull(visibleById::get).take(4).toList()
                        }
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(listOf(th.accent.copy(alpha = .28f), th.panel))),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverTracks.isEmpty()) {
                                Icon(Icons.Rounded.QueueMusic, null, tint = th.accent, modifier = Modifier.size(42.dp))
                            } else {
                                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Art(coverTracks[0], Modifier.weight(1f).fillMaxHeight(), th)
                                        if (coverTracks.size > 1) Art(coverTracks[1], Modifier.weight(1f).fillMaxHeight(), th)
                                        else Spacer(Modifier.weight(1f).fillMaxHeight())
                                    }
                                    if (coverTracks.size > 2) {
                                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Art(coverTracks[2], Modifier.weight(1f).fillMaxHeight(), th)
                                            if (coverTracks.size > 3) Art(coverTracks[3], Modifier.weight(1f).fillMaxHeight(), th)
                                            else Spacer(Modifier.weight(1f).fillMaxHeight())
                                        }
                                    }
                                }
                            }
                        }
                        Text(name, color = primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        Text(lists[name].orEmpty().size.toString() + " " + tr("ملف", "tracks"), color = secondaryText, fontSize = 12.sp)
                        val playlistTracks = remember(lists, rawById, name) { lists[name].orEmpty().mapNotNull(rawById::get) }
                        PlaylistPlaybackButtons(playlistTracks, playPlaylist, th, ar)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            IconButton(onClick = { onExport(name) }) { Icon(Icons.Rounded.FileDownload, null, tint = th.accent) }
                            IconButton(onClick = { onDelete(name) }) { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF8888)) }
                        }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 12.dp, horizontal = 6.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(names, key = { it }) { name ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp).clip(RoundedCornerShape(18.dp)).background(gridCardColor.copy(alpha = cardAlpha)).clickable { onOpen(name) }.padding(horizontal = 14.dp, vertical = 13.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val cover = remember(lists, visibleById, name) { lists[name].orEmpty().firstNotNullOfOrNull(visibleById::get) }
                        if (cover != null) Art(cover, Modifier.size(48.dp), th) else Icon(Icons.Rounded.QueueMusic, null, tint = th.accent)
                        Text(name, color = primaryText, modifier = Modifier.weight(1f).padding(horizontal = 10.dp))
                        Text(lists[name].orEmpty().size.toString(), color = secondaryText)
                        IconButton(onClick = { onExport(name) }) { Icon(Icons.Rounded.FileDownload, null, tint = th.accent) }
                        IconButton(onClick = { onDelete(name) }) { Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFF8888)) }
                    }
                    val playlistTracks = remember(lists, rawById, name) { lists[name].orEmpty().mapNotNull(rawById::get) }
                PlaylistPlaybackButtons(playlistTracks, playPlaylist, th, ar)
                    }
                }
            }
        }
    }
}
}
