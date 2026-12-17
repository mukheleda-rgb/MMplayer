package com.mmplayer.music

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

internal val BuiltInWallpaper.drawable: Int
    get() = when (this) {
        BuiltInWallpaper.BLUE -> R.drawable.mira_wallpaper_blue
        BuiltInWallpaper.WAVES -> R.drawable.mira_wallpaper_waves
        BuiltInWallpaper.ARCS -> R.drawable.mira_wallpaper_arcs
    }

@Composable
internal fun builtInWallpaperFilter(hue: Int): ColorFilter? = remember(hue) {
    if (hue == 0) null else ColorFilter.colorMatrix(ColorMatrix(wallpaperHueMatrix(hue)))
}

@Composable
internal fun BuiltInWallpaperSettings(
    current: BuiltInWallpaper?,
    hue: Int,
    th: AppTheme,
    tr: (String, String) -> String,
    onChoose: (BuiltInWallpaper?) -> Unit,
    onHue: (Int) -> Unit,
) {
    val colorFilter = builtInWallpaperFilter(hue)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr("الخلفيات المدمجة", "Built-in wallpapers"), color = th.accent, fontWeight = FontWeight.Bold)
        Text(
            tr("صور جاهزة بدون إنترنت. اختيار صورة يطبّقها على جميع التبويبات.",
                "Available offline. Choosing an image applies it to all tabs."),
            color = th.secondaryText, fontSize = 12.sp
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BuiltInWallpaper.entries.forEach { wallpaper ->
                val label = when (wallpaper) {
                    BuiltInWallpaper.BLUE -> tr("أزرق", "Blue")
                    BuiltInWallpaper.WAVES -> tr("أمواج", "Waves")
                    BuiltInWallpaper.ARCS -> tr("أقواس", "Arcs")
                }
                val shape = RoundedCornerShape(8.dp)
                Surface(
                    modifier = Modifier.weight(1f).clip(shape)
                        .selectable(current == wallpaper, role = Role.RadioButton, onClick = { onChoose(wallpaper) }),
                    color = th.panel,
                    shape = shape,
                    border = BorderStroke(if (current == wallpaper) 2.dp else 1.dp,
                        if (current == wallpaper) th.accent else th.second.copy(alpha = .45f))
                ) {
                    Column {
                        AsyncImage(
                            model = wallpaper.drawable, contentDescription = null,
                            contentScale = ContentScale.Crop, colorFilter = colorFilter,
                            modifier = Modifier.fillMaxWidth().height(64.dp)
                        )
                        Text(label, Modifier.padding(5.dp), color = th.primaryText, fontSize = 12.sp)
                    }
                }
            }
        }
        FilterChip(
            selected = current == null,
            onClick = { onChoose(null) },
            label = { Text(tr("استخدم إعدادات الخلفيات الأخرى", "Use other background settings")) },
            colors = FilterChipDefaults.filterChipColors(
                labelColor = th.primaryText,
                selectedLabelColor = th.primaryText,
                selectedContainerColor = th.accent.copy(alpha = .22f),
            ),
        )
        Text(tr("فلتر اللون", "Color filter"), color = th.accent, fontWeight = FontWeight.Bold)
        val choices = listOf(
            0 to tr("الأصلي", "Original"), -45 to tr("فيروزي", "Teal"),
            55 to tr("بنفسجي", "Purple"), 110 to tr("وردي", "Pink"),
            170 to tr("دافئ", "Warm"), 230 to tr("أخضر", "Green"),
        )
        choices.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { (angle, label) ->
                    FilterChip(
                        selected = hue == angle,
                        enabled = current != null,
                        onClick = { onHue(angle) },
                        modifier = Modifier.weight(1f),
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            labelColor = th.primaryText,
                            selectedLabelColor = th.primaryText,
                            selectedContainerColor = th.accent.copy(alpha = .22f),
                        ),
                    )
                }
            }
        }
    }
}
