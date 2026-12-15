package com.mmplayer.music

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal class HomeVideoSections(
    val count: Int,
    val shelves: Map<VideoShelf, List<DeviceVideo>>,
    val checkpoints: Map<String, Long>,
)

@Composable
internal fun rememberHomeVideoSections(): HomeVideoSections {
    val ctx = LocalContext.current
    val videos by rememberHomeVideos()
    val stats by rememberVideoStats()
    val settings = remember(ctx) { ctx.getSharedPreferences("mmplayer", Context.MODE_PRIVATE) }
    val resume = remember(ctx) { ctx.getSharedPreferences(VIDEO_RESUME_PREFS, Context.MODE_PRIVATE) }
    val favorites by rememberVideoPreference(settings) { getStringSet("video_favorites", emptySet()).orEmpty().toSet() }
    val checkpoints by rememberVideoPreference(resume) { all.mapNotNull { (key, value) -> (value as? Long)?.let { key to it } }.toMap() }
    return remember(videos, stats, favorites, checkpoints) {
        val byUri = videos.associateBy { it.uri.toString() }
        val allUris = byUri.keys.toList()
        val resumable = byUri.filter { (uri, video) ->
            val saved = checkpoints[videoResumeKey(uri)] ?: 0L
            saved > 0 && (video.duration <= 0 || saved < video.duration)
        }.keys
        val shelves = listOf(VideoShelf.CONTINUE, VideoShelf.PLAYED, VideoShelf.ADDED, VideoShelf.POPULAR,
            VideoShelf.FAVORITES, VideoShelf.MIX).associateWith { shelf ->
            rankVideoUris(allUris, shelf, stats, favorites, resumable).take(10).mapNotNull(byUri::get)
        }
        HomeVideoSections(videos.size, shelves, checkpoints)
    }
}

@Composable
internal fun HomeVideoLink(count: Int, ar: Boolean, theme: AppTheme, color: Color, onOpen: () -> Unit) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = color)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.OndemandVideo, null, tint = theme.accent)
            Text(if (ar) "مكتبة الفيديو" else "Video library", Modifier.weight(1f), color = theme.primaryText, fontWeight = FontWeight.Bold)
            Text(count.toString(), color = theme.secondaryText)
        }
    }
}

internal fun LazyListScope.homeVideoShelves(
    data: HomeVideoSections, ar: Boolean, theme: AppTheme, color: Color, circular: Boolean,
    onSection: (VideoShelf) -> Unit, onPlay: (List<Uri>, Int) -> Unit,
) {
    data.shelves.forEach { (shelf, videos) ->
        if (videos.isNotEmpty()) item(key = "home-video-${shelf.name}") {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(shelf.title(ar), Modifier.weight(1f), color = theme.primaryText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { onSection(shelf) }) { Text(if (ar) "عرض الكل" else "See all", color = theme.accent) }
            }
            val queue = remember(videos) { videos.map { it.uri } }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(videos, key = { it.uri.toString() }) { video ->
                    val index = remember(queue, video.uri) { queue.indexOf(video.uri) }
                    Card(onClick = { onPlay(queue, index) }, modifier = Modifier.width(148.dp),
                        shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = color)) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            VideoThumb(video.uri, Modifier.fillMaxWidth().height(75.dp), circular)
                            val saved = data.checkpoints[videoResumeKey(video.uri.toString())] ?: 0L
                            val progress = videoWatchedFraction(saved, video.duration)
                            if (progress != null && progress > 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = theme.accent)
                            Text(video.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = theme.primaryText)
                            Text(mediaTime(video.duration), color = theme.secondaryText, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
