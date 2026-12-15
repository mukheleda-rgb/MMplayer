package com.mmplayer.music

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryMediaTile(
    title: String, subtitle: String, th: AppTheme, cardBackground: Color,
    grid: Boolean, selected: Boolean, onSelect: (() -> Unit)?, onClick: () -> Unit,
    onMenu: () -> Unit, showMenuLabel: String? = null, longPressMenu: Boolean = false,
    dragHandle: Boolean = false, active: Boolean = false, progress: Float? = null,
    modifier: Modifier = Modifier, art: @Composable (Modifier) -> Unit,
) {
    val click = onSelect ?: onClick
    val onLongClick = if (longPressMenu) onMenu else null
    val titleText = if (active && !grid) th.accent else th.primaryText

    @Composable fun MenuButton() {
        IconButton(onClick = onMenu, modifier = if (grid) Modifier.size(32.dp) else Modifier) {
            Icon(Icons.Rounded.MoreVert, showMenuLabel, tint = th.secondaryText)
        }
    }
    @Composable fun ArtWithProgress(artModifier: Modifier) {
        Box(artModifier) {
            art(Modifier.matchParentSize())
            if (progress != null) {
                LinearProgressIndicator(progress = { progress },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp))
            }
        }
    }

    if (grid) {
        Column(modifier.clip(RoundedCornerShape(14.dp)).background(cardBackground)
            .combinedClickable(onClick = click, onLongClick = onLongClick).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                ArtWithProgress(Modifier.fillMaxWidth().aspectRatio(1f))
                if (onSelect != null) Checkbox(selected, { onSelect() }, modifier = Modifier.align(Alignment.TopEnd))
            }
            Text(title, color = titleText, maxLines = 1, overflow = TextOverflow.Clip, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
            Text(subtitle, color = th.secondaryText, fontSize = 10.sp, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                MenuButton()
                if (dragHandle) Icon(Icons.Rounded.DragHandle, null, tint = th.accent, modifier = Modifier.size(20.dp))
            }
        }
    } else {
        Row(modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(cardBackground)
            .padding(vertical = 5.dp, horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).combinedClickable(onClick = click, onLongClick = onLongClick),
                verticalAlignment = Alignment.CenterVertically) {
                if (onSelect != null) Checkbox(selected, { onSelect() })
                ArtWithProgress(Modifier.size(46.dp))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(title, color = titleText, maxLines = 1, overflow = TextOverflow.Clip,
                        modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                    Text(subtitle, color = th.secondaryText, fontSize = 11.sp, maxLines = 1)
                }
            }
            MenuButton()
            if (dragHandle) Icon(Icons.Rounded.DragHandle, null, tint = th.accent, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
}
