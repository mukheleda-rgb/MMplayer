package com.mmplayer.music

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

@Composable
internal fun TabReorderControls(
    order: List<String>,
    theme: AppTheme,
    ar: Boolean,
    label: (String) -> String,
    onReorder: (List<String>) -> Unit,
) {
    val rowHeight = 52.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    var source by remember(order) { mutableIntStateOf(-1) }
    var distance by remember(order) { mutableFloatStateOf(0f) }
    val destination by remember(order, rowPx) {
        derivedStateOf { dragTabTarget(source, distance, rowPx, order.size) }
    }
    val commit by rememberUpdatedState(onReorder)

    Column(Modifier.fillMaxWidth()) {
        order.forEachIndexed { index, tab ->
            key(tab) {
                val dragging = source == index
                val shift = when {
                    source < 0 || destination == source -> 0f
                    source < destination && index in (source + 1)..destination -> -rowPx
                    source > destination && index in destination until source -> rowPx
                    else -> 0f
                }
                val displacement = animateFloatAsState(shift, tween(125), label = "tab slot")
                val name = label(tab)
                val actions = buildList {
                    if (index > 0) add(CustomAccessibilityAction(
                        if (ar) "تقديم $name" else "Move $name earlier",
                    ) { commit(moveTab(order, index, index - 1)); true })
                    if (index < order.lastIndex) add(CustomAccessibilityAction(
                        if (ar) "تأخير $name" else "Move $name later",
                    ) { commit(moveTab(order, index, index + 1)); true })
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging) distance else displacement.value }
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (dragging) theme.accent.copy(alpha = 0.24f) else theme.panel)
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${index + 1}. $name", color = theme.primaryText, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.size(48.dp).semantics {
                            contentDescription = if (ar) "اسحب $name" else "Drag $name"
                            customActions = actions
                        }.pointerInput(order, index, rowPx) {
                            detectVerticalDragGestures(
                                onDragStart = { source = index; distance = 0f },
                                onDragCancel = { source = -1; distance = 0f },
                                onDragEnd = {
                                    val target = dragTabTarget(index, distance, rowPx, order.size)
                                    source = -1
                                    distance = 0f
                                    if (index != target) commit(moveTab(order, index, target))
                                },
                            ) { change, delta ->
                                change.consume()
                                distance = (distance + delta).coerceIn(-index * rowPx, (order.lastIndex - index) * rowPx)
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.DragHandle, contentDescription = null, tint = theme.primaryText)
                    }
                }
            }
        }
    }
}
