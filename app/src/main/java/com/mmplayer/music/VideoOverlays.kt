package com.mmplayer.music

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal enum class VideoHudKind { VOLUME, BRIGHTNESS, SEEK }

internal class VideoHud(val kind: VideoHudKind, val level: Float = 0f, val seekLabel: String = "")

@Composable
internal fun VideoIconButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = if (selected) MaterialTheme.colorScheme.primary else Color.White,
            containerColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .13f) else Color.Transparent
        )
    ) { Icon(icon, contentDescription = label) }
}

@Composable
internal fun VideoGestureFeedback(
    hud: MutableState<VideoHud?>,
    dragging: State<Boolean>,
    ar: Boolean,
    modifier: Modifier = Modifier
) {
    val current = hud.value
    val active = dragging.value
    LaunchedEffect(current, active) {
        if (current != null && !active) {
            delay(950)
            if (hud.value === current) hud.value = null
        }
    }
    if (current == null) return
    val level = current.level.coerceIn(0f, 1f)
    val icon = when (current.kind) {
        VideoHudKind.VOLUME -> if (level == 0f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp
        VideoHudKind.BRIGHTNESS -> Icons.Rounded.Brightness6
        VideoHudKind.SEEK -> Icons.Rounded.FastForward
    }
    val label = when (current.kind) {
        VideoHudKind.VOLUME -> if (ar) "مستوى الصوت" else "Volume level"
        VideoHudKind.BRIGHTNESS -> if (ar) "مستوى السطوع" else "Brightness level"
        VideoHudKind.SEEK -> if (ar) "موضع التشغيل" else "Playback position"
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.Black.copy(alpha = .76f),
        contentColor = Color.White
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
            if (current.kind == VideoHudKind.SEEK) Text(current.seekLabel)
            else {
                LinearProgressIndicator(progress = { level }, modifier = Modifier.width(108.dp))
                Text("${(level * 100).roundToInt()}%")
            }
        }
    }
}

@Composable
internal fun VideoOrientationMenu(
    mode: VideoOrientation,
    ar: Boolean,
    onChange: (VideoOrientation) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    fun icon(value: VideoOrientation) = when (value) {
        VideoOrientation.AUTO -> Icons.Rounded.ScreenRotation
        VideoOrientation.PORTRAIT -> Icons.Rounded.StayCurrentPortrait
        VideoOrientation.LANDSCAPE -> Icons.Rounded.StayCurrentLandscape
    }
    fun label(value: VideoOrientation) = when (value) {
        VideoOrientation.AUTO -> if (ar) "تدوير تلقائي" else "Auto rotate"
        VideoOrientation.PORTRAIT -> if (ar) "تثبيت عمودي" else "Lock portrait"
        VideoOrientation.LANDSCAPE -> if (ar) "تثبيت أفقي" else "Lock landscape"
    }
    Box {
        VideoIconButton(icon(mode), label(mode), selected = mode != VideoOrientation.AUTO) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            VideoOrientation.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    leadingIcon = { Icon(icon(option), null) },
                    trailingIcon = { if (mode == option) Icon(Icons.Rounded.Check, null) },
                    onClick = { open = false; onChange(option) }
                )
            }
        }
    }
}
