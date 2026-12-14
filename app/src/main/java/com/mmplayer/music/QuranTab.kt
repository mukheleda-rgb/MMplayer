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
internal fun QuranTab(pane: LibraryPane, actions: LibraryActions, pageBase: List<Track>, lastQuran: Track?,
    quranReciter: String, selectedFolder: String, activeFolderCounts: Map<String,Int>,
    onReciter: (String) -> Unit, onFolder: (String) -> Unit, manageFolders: () -> Unit) {
    LibraryTab(pane, actions, headerAccessory = {
        val th = pane.th
        val primaryText = th.primaryText
        val secondaryText = th.secondaryText
        val gridCardColor = pane.cardColor
        val cardAlpha = pane.cardAlpha
        val playLast = actions.play
        fun tr(a: String, e: String) = if (pane.ar) a else e
val reciters = remember(pageBase) { pageBase.map { it.artist.trim() }.filter { it.isNotBlank() }.distinct().sorted() }
var reciterMenuExpanded by remember { mutableStateOf(false) }
Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    if (reciters.size > 1) Box(Modifier.weight(1f)) {
        OutlinedButton(onClick = { reciterMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)) {
            Icon(Icons.Rounded.Person, null, tint = th.accent)
            Text(if (quranReciter.isBlank()) tr("كل القراء", "All reciters") else quranReciter, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Rounded.ArrowDropDown, null, tint = th.accent)
        }
        DropdownMenu(expanded = reciterMenuExpanded, onDismissRequest = { reciterMenuExpanded = false }) {
            DropdownMenuItem(text = { Text(tr("كل القراء", "All reciters")) }, onClick = { onReciter(""); reciterMenuExpanded = false })
            reciters.forEach { reciter -> DropdownMenuItem(text = { Text(reciter) }, onClick = { onReciter(reciter); reciterMenuExpanded = false }) }
        }
    } else Spacer(Modifier.weight(1f))
    var folderMenuExpanded by remember { mutableStateOf(false) }
    Box(Modifier.weight(1f)) {
        OutlinedButton(onClick = { folderMenuExpanded = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp)) {
            Icon(Icons.Rounded.FolderOpen, null, tint = th.accent)
            Text(if (selectedFolder.isBlank()) tr("كل المجلدات", "All folders") else selectedFolder.substringAfterLast("/"), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(expanded = folderMenuExpanded, onDismissRequest = { folderMenuExpanded = false }) {
            DropdownMenuItem(text = { Text(tr("كل المجلدات", "All folders")) }, onClick = { onFolder(""); folderMenuExpanded = false })
            activeFolderCounts.forEach { (folder, count) -> DropdownMenuItem(text = { Text(folder.substringAfterLast("/") + " ($count)") }, onClick = { onFolder(folder); folderMenuExpanded = false }) }
        }
    }
    IconButton(onClick = { manageFolders() }) { Icon(Icons.Rounded.FolderSpecial, tr("إدارة المجلدات", "Manage folders"), tint = th.accent) }
}

if (lastQuran != null) {
    Row(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 5.dp).clip(RoundedCornerShape(15.dp)).background(gridCardColor.copy(alpha = cardAlpha)).clickable { playLast(lastQuran) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Art(lastQuran, Modifier.size(46.dp), th)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(tr("متابعة الاستماع", "Continue listening"), color = th.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(lastQuran.title, color = primaryText, maxLines = 1, overflow = TextOverflow.Clip, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
            Text(lastQuran.artist, color = secondaryText, maxLines = 1, fontSize = 10.sp)
        }
        Icon(Icons.Rounded.PlayCircleFilled, null, tint = th.accent, modifier = Modifier.size(30.dp))
    }
}
    })
}
