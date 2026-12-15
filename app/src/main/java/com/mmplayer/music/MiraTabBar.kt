package com.mmplayer.music

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal fun isAudioLibraryTab(tab: String?) = tab == "music" || tab == "quran" || tab == "lists"

internal data class LibraryBracketEdges(val start: Boolean, val end: Boolean)

internal fun libraryBracketEdges(order: List<String>, index: Int): LibraryBracketEdges {
    if (!isAudioLibraryTab(order.getOrNull(index))) return LibraryBracketEdges(false, false)
    return LibraryBracketEdges(
        start = !isAudioLibraryTab(order.getOrNull(index - 1)),
        end = !isAudioLibraryTab(order.getOrNull(index + 1)),
    )
}

private fun Modifier.libraryBrackets(edges: LibraryBracketEdges, color: Color): Modifier {
    if (!edges.start && !edges.end) return this
    return drawWithContent {
        drawContent()
        val leftToRight = layoutDirection == LayoutDirection.Ltr
        val centerY = size.height * .36f
        val top = centerY - 12.dp.toPx()
        val bottom = centerY + 12.dp.toPx()
        val margin = 2.dp.toPx()
        val tip = 4.dp.toPx()
        fun bracket(left: Boolean) {
            val edge = if (left) margin else size.width - margin
            val end = edge + if (left) tip else -tip
            val path = Path().apply {
                moveTo(end, top)
                lineTo(edge, top)
                lineTo(edge, bottom)
                lineTo(end, bottom)
            }
            drawPath(path, color, style = Stroke(width = 1.45.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (edges.start) bracket(leftToRight)
        if (edges.end) bracket(!leftToRight)
    }
}

private fun contrastRatio(a: Color, b: Color): Float {
    val first = a.luminance()
    val second = b.luminance()
    return (maxOf(first, second) + .05f) / (minOf(first, second) + .05f)
}

internal fun miraTabTint(tab: String, selected: Boolean, theme: AppTheme, background: Color): Color {
    val cool = theme.accent.blue >= theme.accent.red
    val blueOrRose = if (cool) Color(0xFF9D99F1) else Color(0xFFE3A5C4)
    val seaOrGold = if (cool) Color(0xFF7DCDBF) else Color(0xFFF1C484)
    val hue = when (tab) {
        "music" -> theme.accent
        "quran" -> lerp(theme.accent, blueOrRose, .45f)
        "lists" -> lerp(theme.second, seaOrGold, .55f)
        "video" -> if (cool) Color(0xFFE8A989) else Color(0xFF84C8DA)
        else -> return if (selected) theme.accent else theme.secondaryText
    }
    val muted = lerp(theme.secondaryText, hue, if (selected) .94f else if (tab == "video") .56f else .42f)
    if (contrastRatio(muted, background) >= 3f) return muted
    val light = background.luminance() < .18f
    val legible = if (light) Color.White else Color(0xFF15212E)
    return (1..10).asSequence().map { lerp(muted, legible, it / 10f) }
        .firstOrNull { contrastRatio(it, background) >= 3f } ?: legible
}

@Composable
internal fun MiraTabBar(
    tabOrder: List<String>,
    selectedTab: String,
    theme: AppTheme,
    font: FontFamily,
    tabLabel: (String) -> String,
    onTab: (String) -> Unit,
) {
    val edgeColor = lerp(theme.secondaryText, theme.accent, .55f).copy(alpha = .64f)
    val groupIndicator = lerp(theme.panel, theme.accent, .16f)
    val videoTone = miraTabTint("video", true, theme, theme.panel)
    val videoIndicator = lerp(theme.panel, videoTone, .17f)
    NavigationBar(containerColor = theme.panel) {
        tabOrder.forEachIndexed { index, tab ->
            key(tab) {
                val icon = when (tab) {
                    "home" -> Icons.Rounded.Home
                    "music" -> Icons.Rounded.MusicNote
                    "quran" -> Icons.Rounded.MenuBook
                    "lists" -> Icons.Rounded.QueueMusic
                    "video" -> Icons.Rounded.VideoLibrary
                    else -> Icons.Rounded.Settings
                }
                val selected = tab == selectedTab
                val indicator = if (tab == "video") videoIndicator else groupIndicator
                val tint = miraTabTint(tab, selected, theme, if (selected) indicator else theme.panel)
                val animatedTint by animateColorAsState(tint, animationSpec = tween(240), label = "tabIconTint")
                NavigationBarItem(
                    selected = selected,
                    onClick = { onTab(tab) },
                    modifier = Modifier.libraryBrackets(libraryBracketEdges(tabOrder, index), edgeColor),
                    colors = if (isAudioLibraryTab(tab) || tab == "video") {
                        NavigationBarItemDefaults.colors(indicatorColor = indicator)
                    } else NavigationBarItemDefaults.colors(),
                    icon = { Icon(icon, null, tint = animatedTint) },
                    label = {
                        Text(tabLabel(tab), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold, fontFamily = font)
                    },
                )
            }
        }
    }
}
