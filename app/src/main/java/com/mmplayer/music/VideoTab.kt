package com.mmplayer.music

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Composable
internal fun VideoTab(
    theme: AppTheme,
    ar: Boolean,
    font: FontFamily,
    animateHeader: Boolean,
    cardColor: Color,
    cardAlpha: Float,
    artworkShape: String,
    requestedShelf: VideoShelf?,
    onShelfOpened: () -> Unit,
    onStartPlayback: () -> Unit,
) {
    val context = LocalContext.current
    fun openFile(uri: Uri, edit: Boolean) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        onStartPlayback()
        context.startActivity(Intent(context, VideoActivity::class.java).setData(uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(VIDEO_FROM_TAB, true).putExtra("edit", edit))
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { openFile(it, false) }
    }
    val editorPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { openFile(it, true) }
    }
    Column(Modifier.fillMaxSize()) {
        GlowingSectionTitle("Mira Video", theme, Modifier.fillMaxWidth().padding(vertical = 8.dp), font, animateHeader)
        VideoLibrary(
            ar = ar,
            libraryTheme = theme,
            circular = artworkShape == "circle",
            onEditVideo = { openFile(it, true) },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            cardColor = cardColor,
            cardAlpha = cardAlpha,
            requestOnEntry = animateHeader,
            requestedShelf = requestedShelf,
            onShelfOpened = onShelfOpened,
            actions = {
                IconButton(onClick = { filePicker.launch(arrayOf("video/*", "audio/*")) }) {
                    Icon(Icons.Rounded.FolderOpen, if (ar) "فتح ملف" else "Open file")
                }
                IconButton(onClick = { editorPicker.launch(arrayOf("video/*", "audio/*")) }) {
                    Icon(Icons.Rounded.Edit, if (ar) "تحرير ملف" else "Edit file")
                }
            }
        ) { queue, index -> openVideoQueue(context, queue, index, onStartPlayback) }
    }
}

internal fun openVideoQueue(context: android.content.Context, queue: List<Uri>, index: Int, onStartPlayback: () -> Unit) {
    val uri = queue.getOrNull(index) ?: return
    onStartPlayback()
    val token = TabVideoQueue.store(queue, index)
    context.startActivity(Intent(context, VideoActivity::class.java).setData(uri)
        .putExtra(VIDEO_FROM_TAB, true).putExtra(VIDEO_QUEUE_TOKEN, token))
}
