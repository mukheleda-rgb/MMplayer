package com.mmplayer.music

import android.app.Activity
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun VideoItemActions(
    ar: Boolean,
    title: String,
    favorite: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDetails: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    fun tr(arabic: String, english: String) = if (ar) arabic else english
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                VideoActionRow(Icons.Rounded.PlayArrow, tr("تشغيل الفيديو", "Play video"), onPlay)
                VideoActionRow(Icons.Rounded.Edit, tr("تحرير أو قص الفيديو", "Edit or trim video"), onEdit)
                VideoActionRow(Icons.Rounded.CheckCircle, tr("تحديد هذا الفيديو", "Select this video"), onSelect)
                VideoActionRow(
                    if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (favorite) tr("إزالة من المفضلة", "Remove from favorites")
                    else tr("إضافة إلى المفضلة", "Add to favorites"),
                    onToggleFavorite,
                )
                VideoActionRow(Icons.Rounded.PlaylistAdd, tr("إضافة إلى قائمة تشغيل", "Add to playlist"), onAddToPlaylist)
                VideoActionRow(Icons.Rounded.Info, tr("تفاصيل الملف", "File details"), onDetails)
                VideoActionRow(Icons.Rounded.Share, tr("مشاركة الفيديو", "Share video"), onShare)
                VideoActionRow(Icons.Rounded.Delete, tr("حذف نهائيًا من الجهاز", "Permanently delete from device"),
                    onDelete, danger = true)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("إغلاق", "Close")) } },
    )
}

@Composable
private fun VideoActionRow(icon: ImageVector, label: String, onClick: () -> Unit, danger: Boolean = false) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint)
            Text(label, color = tint)
        }
    }
}

@Composable
internal fun VideoDeleteConfirmation(ar: Boolean, count: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    if (count <= 0) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (ar) "حذف نهائي من الجهاز؟" else "Permanently delete from device?") },
        text = {
            Text(
                if (ar) "هذا يحذف ملفات الفيديو المحددة من الجهاز ($count)، وليس من القائمة فقط."
                else "This deletes the selected video files from the device ($count), not just from the list.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(if (ar) "حذف نهائي" else "Delete permanently", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (ar) "إلغاء" else "Cancel") } },
    )
}

/** Opens the system chooser; the person decides whether and where to share. */
internal fun shareVideoItems(context: Context, uris: List<Uri>, ar: Boolean): Boolean {
    val targets = uris.distinct()
    if (targets.isEmpty() || targets.any { it.scheme != ContentResolver.SCHEME_CONTENT }) return false
    val label = if (ar) "مشاركة الفيديو" else "Share video"
    return runCatching {
        val streams = ClipData.newRawUri(label, targets.first())
        targets.drop(1).forEach { streams.addItem(ClipData.Item(it)) }
        val share = Intent(if (targets.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = "video/*"
            if (targets.size == 1) putExtra(Intent.EXTRA_STREAM, targets.first())
            else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(targets))
            clipData = streams
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, label)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }.isSuccess
}

internal enum class VideoDeleteResult { DELETED, CANCELLED, FAILED, UNSUPPORTED }

/**
 * Call only from the explicit video deletion confirmation. Uses Android's own confirmation,
 * never an unmanaged filesystem path or a fallback ContentResolver.delete.
 */
@Composable
internal fun rememberVideoDeleteRequest(onResult: (VideoDeleteResult) -> Unit): (List<Uri>) -> Unit {
    val resolver = LocalContext.current.contentResolver
    val result by rememberUpdatedState(onResult)
    var pending by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { response ->
        if (pending) {
            pending = false
            result(if (response.resultCode == Activity.RESULT_OK) VideoDeleteResult.DELETED else VideoDeleteResult.CANCELLED)
        }
    }
    return request@{ uris ->
        if (pending) return@request
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            result(VideoDeleteResult.UNSUPPORTED)
            return@request
        }
        val targets = uris.distinct()
        if (targets.isEmpty() || targets.size > 2_000 ||
            targets.any { it.scheme != ContentResolver.SCHEME_CONTENT || it.authority != MediaStore.AUTHORITY }) {
            result(VideoDeleteResult.FAILED)
            return@request
        }
        try {
            pending = true
            launcher.launch(videoDeleteIntent(resolver, targets))
        } catch (_: Exception) {
            pending = false
            result(VideoDeleteResult.FAILED)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun videoDeleteIntent(resolver: ContentResolver, targets: List<Uri>): IntentSenderRequest =
    IntentSenderRequest.Builder(MediaStore.createDeleteRequest(resolver, targets).intentSender).build()
