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
internal fun SettingsTab(th: AppTheme, ar: Boolean, cardAlpha: Float, gridCardColor: Color, onSection: (String) -> Unit, refresh: () -> Unit) {
    val primaryText = th.primaryText
    val secondaryText = th.secondaryText
    fun tr(a: String, e: String) = if (ar) a else e
    val openLocalBackup = localBackupAction(ar)
Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
Text(tr("الإعدادات", "Settings"), color = primaryText, fontWeight = FontWeight.Bold, fontSize = 26.sp, modifier = Modifier.padding(bottom = 12.dp))
SettingsCategoryCard(tr("المظهر واللغة", "Appearance & language"), tr("اختيار اللغة ولون التطبيق والثيم", "Choose language, app color and theme"), Icons.Rounded.Palette, th, cardAlpha, gridCardColor) { onSection("appearance") }
SettingsCategoryCard(tr("عرض المكتبة", "Library display"), tr("قائمة أو شبكة، وشكل الأغلفة", "List or grid, and artwork shape"), Icons.Rounded.GridView, th, cardAlpha, gridCardColor) { onSection("library") }
SettingsCategoryCard(tr("الخلفيات والمؤثرات", "Backgrounds & effects"), tr("خلفية لكل تبويب أو خلفية مشتركة أو بانورامية", "Per-tab, shared or panoramic backgrounds"), Icons.Rounded.Wallpaper, th, cardAlpha, gridCardColor) { onSection("backgrounds") }
SettingsCategoryCard(tr("ترتيب التبويبات", "Tab order"), tr("تغيير مواقع التبويبات والسحب بينها", "Reorder navigation and swipe pages"), Icons.Rounded.SwapVert, th, cardAlpha, gridCardColor) { onSection("navigation") }
SettingsCategoryCard(tr("الصوت والتشغيل", "Audio & playback"), tr("الموازن الصوتي والتكرار والتشغيل العشوائي", "Equalizer, repeat and shuffle"), Icons.Rounded.Equalizer, th, cardAlpha, gridCardColor) { onSection("playback") }
SettingsCategoryCard(tr("النسخ الاحتياطي المحلي", "Local backup"), tr("حفظ القوائم والمفضلة والسجل واستعادتها بدون سحابة", "Save and restore playlists, favorites and history without cloud sync"), Icons.Rounded.Save, th, cardAlpha, gridCardColor) { openLocalBackup() }
SettingsCategoryCard(tr("مكتبة الصوت", "Audio library"), tr("تحديث وفحص ملفات الصوت في الهاتف", "Refresh and scan audio files on your phone"), Icons.Rounded.LibraryMusic, th, cardAlpha, gridCardColor) { refresh() }
}
}
