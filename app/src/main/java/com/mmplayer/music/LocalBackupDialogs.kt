package com.mmplayer.music

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.ContextWrapper
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun Context.backupHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.takeUnless { it === this }?.backupHostActivity()
    else -> null
}

@Composable
internal fun localBackupAction(ar: Boolean): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var show by rememberSaveable { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<Uri?>(null) }
    var visual by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun tr(a: String, e: String) = if (ar) a else e
    fun run(restore: Boolean, action: () -> BackupTransferResult) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { action() }
                val summary = if (restore) tr("الملفات المطابقة: ", "Matched files: ") else tr("الملفات المفهرسة في النسخة: ", "Referenced files in backup: ")
                message = summary + result.entries + tr(". غير المتاحة أو غير المطابقة: ", ". Unavailable or unmatched: ") + result.unmatched
                if (restore) {
                    Toast.makeText(context, tr("اكتمل الاستيراد. ", "Import complete. ") + message, Toast.LENGTH_LONG).show()
                    show = false
                    context.backupHostActivity()?.recreate()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = if (restore) tr("تعذر إكمال الاستيراد. تحقق من الملف ثم أعد المحاولة.", "Could not complete import. Check the file and try again.")
                else tr("لم يُكتب ملف النسخة الاحتياطية. جرّب موقع حفظ آخر أو تحقق من المساحة.", "The backup could not be written. Try another save location or check free space.")
            } finally { busy = false }
        }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) run(false) { LocalBackupStorage.export(context, uri) }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) pending = result.data?.data
    }
    fun localDocument(action: String, mimeType: String) = Intent(action).addCategory(Intent.CATEGORY_OPENABLE)
        .setType(mimeType).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
    fun launchDocument(action: () -> Unit) {
        try { action() } catch (_: android.content.ActivityNotFoundException) {
            message = tr("منتقي الملفات غير متاح على هذا الجهاز.", "A file picker is not available on this device.")
        }
    }
    if (show && pending == null) {
        AlertDialog(onDismissRequest = { if (!busy) show = false },
            title = { Text(tr("النسخ الاحتياطي المحلي", "Local backup")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("احفظ القوائم والمفضلة وسجل التشغيل وإعدادات المظهر في ملف JSON على جهازك. الملف غير مشفّر ولا يحتوي على المقاطع أو الصور أو الخطوط المستوردة.",
                        "Save playlists, favorites, playback history and appearance in a local JSON file. It is not encrypted and does not contain media, images, or imported fonts."))
                    OutlinedButton(onClick = { launchDocument { exporter.launch(localDocument(Intent.ACTION_CREATE_DOCUMENT, "application/json")
                        .putExtra(Intent.EXTRA_TITLE, "MMplayer-backup.json")) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr("تصدير نسخة محلية", "Export local backup")) }
                    OutlinedButton(onClick = { launchDocument { importer.launch(localDocument(Intent.ACTION_OPEN_DOCUMENT, "*/*")
                        .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/json", "text/plain", "application/octet-stream"))) } }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(tr("استيراد نسخة محلية", "Import local backup")) }
                    if (busy) CircularProgressIndicator()
                    if (message.isNotBlank()) Text(message)
                }
            },
            confirmButton = { TextButton(enabled = !busy, onClick = { show = false }) { Text(tr("تم", "Done")) } })
    }
    pending?.let { uri ->
        AlertDialog(onDismissRequest = { pending = null }, title = { Text(tr("دمج النسخة الاحتياطية؟", "Merge local backup?")) },
            text = {
                Column {
                    Text(tr("تُدمج القوائم والمفضلة بدون حذف الموجود، ويُحفظ تقدّم التشغيل المحلي عند التعارض. يلزم وجود نفس الملفات وإذن المكتبة لإعادة الربط. تُتخطى الملفات غير المطابقة ويمكن إعادة الاستيراد لاحقاً.",
                        "Playlists and favorites are merged without deleting existing items. Local progress takes priority. Media files and library permission are required to reconnect them. Unmatched files will be skipped; you can import again later."))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = visual, onCheckedChange = { visual = it })
                        Text(tr("استعادة إعدادات المظهر أيضاً", "Also restore appearance settings"))
                    }
                }
            },
            confirmButton = { TextButton(onClick = {
                pending = null
                val wanted = visual
                run(true) { LocalBackupStorage.restore(context, uri, wanted) }
            }) { Text(tr("استيراد ودمج", "Import and merge")) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(tr("إلغاء", "Cancel")) } })
    }
    return { message = ""; show = true }
}
