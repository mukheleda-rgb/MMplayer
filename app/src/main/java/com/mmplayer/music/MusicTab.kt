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
internal fun MusicTab(pane: LibraryPane, actions: LibraryActions, selectedFolder: String, activeFolderCounts: Map<String,Int>, onFolder: (String) -> Unit, manageFolders: () -> Unit) {
    LibraryTab(pane, actions, rowAccessory = {
        val th = pane.th
        fun tr(a: String, e: String) = if (pane.ar) a else e
var folderMenuExpanded by remember { mutableStateOf(false) }
Row(verticalAlignment = Alignment.CenterVertically) {
    Box {
        TextButton(onClick = { folderMenuExpanded = true }) { Icon(Icons.Rounded.FolderOpen, null, tint = th.accent); Text(if (selectedFolder.isBlank()) tr("كل المجلدات", "All folders") else selectedFolder.substringAfterLast("/"), maxLines = 1) }
        DropdownMenu(expanded = folderMenuExpanded, onDismissRequest = { folderMenuExpanded = false }) {
            DropdownMenuItem(text = { Text(tr("كل المجلدات", "All folders")) }, onClick = { onFolder(""); folderMenuExpanded = false })
            activeFolderCounts.forEach { (folder, count) -> DropdownMenuItem(text = { Text(folder.substringAfterLast("/") + " ($count)") }, onClick = { onFolder(folder); folderMenuExpanded = false }) }
        }
    }
    IconButton(onClick = { manageFolders() }) { Icon(Icons.Rounded.FolderSpecial, tr("إدارة المجلدات", "Manage folders"), tint = th.accent) }
}
    })
}
