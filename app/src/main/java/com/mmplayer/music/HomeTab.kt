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
internal fun HomeTab(
    recentTracks: List<Track>, popularTracks: List<Track>, visibleTracks: List<Track>, visibleById: Map<Long,Track>,
    musicTracks: List<Track>, quranTracks: List<Track>, favoriteIds: Set<Long>, recentlyPlayedIds: List<Long>, playCounts: Map<Long,Int>,
    last: Track?, current: Track?, savedPosition: Long, currentPositionMs: State<Long>, playing: Boolean,
    brandEffect: String, animateHeader: Boolean, th: AppTheme, ar: Boolean, cardAlpha: Float, gridCardColor: Color,
    navigateTo: (String) -> Unit, onFavorites: () -> Unit, onTrackMenu: (Track) -> Unit, play: (Track,List<Track>) -> Unit,
    previous: () -> Unit, next: () -> Unit, resumeLast: () -> Unit, toggle: () -> Unit,
    videoArtworkCircular: Boolean, onVideoShelf: (VideoShelf) -> Unit,
    onVideoPlay: (List<android.net.Uri>, Int) -> Unit,
) {
    val ctx = LocalContext.current
    val videoSections = rememberHomeVideoSections()
    val homeCard = gridCardColor.copy(alpha = cardAlpha)
    val primaryText = th.primaryText
    val secondaryText = th.secondaryText
    fun tr(a: String, e: String) = if (ar) a else e
val recent = recentTracks
val popular = popularTracks
val favorites = remember(visibleTracks, favoriteIds) { visibleTracks.filter { it.id in favoriteIds } }
val recentlyPlayed = remember(visibleTracks, recentlyPlayedIds) { recentlyPlayedIds.asSequence().mapNotNull(visibleById::get).take(10).toList() }
val smartMix = remember(musicTracks, playCounts) {
    musicTracks
        .sortedWith(compareByDescending<Track> { playCounts[it.id] ?: 0 }.thenByDescending { it.added })
        .take(20)
}

    LazyColumn(Modifier.fillMaxWidth()) {
        item(key = "title") { MiraHomeTitle(brandEffect, th, animateHeader) }
        item(key = "libraries") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeDashboardTile(tr("الموسيقى", "Music"), musicTracks.size.toString(), Icons.Rounded.MusicNote, musicTracks.take(3), Modifier.weight(1f), th, cardAlpha, gridCardColor) { navigateTo("music") }
                    HomeDashboardTile(tr("القرآن", "Quran"), quranTracks.size.toString(), Icons.Rounded.MenuBook, quranTracks.take(3), Modifier.weight(1f), th, cardAlpha, gridCardColor) { navigateTo("quran") }
                }
        }
        item(key = "video-link") {
            Spacer(Modifier.height(10.dp))
            HomeVideoLink(videoSections.count, ar, th, homeCard) { onVideoShelf(VideoShelf.ALL) }
        }
        item(key = "discover") {
            Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeDashboardTile(tr("الأكثر تشغيلًا", "Most played"), popular.size.toString(), Icons.Rounded.TrendingUp, popular.take(3), Modifier.weight(1f), th, cardAlpha, gridCardColor) { navigateTo("most") }
                    HomeDashboardTile(tr("أُضيفت حديثاً", "Recently added"), recent.size.toString(), Icons.Rounded.LibraryAdd, recent.take(3), Modifier.weight(1f), th, cardAlpha, gridCardColor) { navigateTo("recent") }
                }
        }
        item(key = "favorites") {
            Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeDashboardTile(tr("المفضلة", "Favorites"), favorites.size.toString(), Icons.Rounded.Favorite, favorites.take(3), Modifier.weight(1f), th, cardAlpha, gridCardColor) {
                        onFavorites()
                    }
                    HomeDashboardTile(tr("مزيجك الذكي", "Smart mix"), smartMix.size.toString(), Icons.Rounded.AutoAwesome, smartMix.take(3), Modifier.weight(1f), th, cardAlpha, gridCardColor) {
                        if (smartMix.isNotEmpty()) play(smartMix.first(), smartMix)
                        else Toast.makeText(ctx, tr("أضف ملفات موسيقية أولاً", "Add music files first"), Toast.LENGTH_SHORT).show()
                    }
                }
        }
        item(key = "resume") {
            Spacer(Modifier.height(10.dp))
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = gridCardColor.copy(alpha = cardAlpha)), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (last != null) Art(last, Modifier.size(54.dp), th) else Icon(Icons.Rounded.History, null, tint = th.accent, modifier = Modifier.size(48.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(tr("آخر ملف تم تشغيله", "Last played"), color = th.accent, fontSize = 11.sp)
                            Text(last?.title ?: tr("لم يتم تشغيل ملف بعد", "Nothing played yet"), color = primaryText, maxLines = 1, overflow = TextOverflow.Clip, modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE))
                            CurrentPositionLabel(currentPositionMs, last?.id == current?.id, savedPosition, secondaryText)
                        }
                        IconButton(onClick = previous) { Icon(Icons.Rounded.SkipPrevious, null, tint = th.accent) }
                        IconButton(onClick = { if (last != null && current?.id != last.id) resumeLast() else toggle() }) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = th.accent) }
                        IconButton(onClick = next) { Icon(Icons.Rounded.SkipNext, null, tint = th.accent) }
                    }
                }
        }
        item(key = "popular") {
            Text(tr("الأكثر تشغيلًا", "Most played"), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            HomeTrackStrip(popular, current, th, cardAlpha, { play(it, if (it.quran) quranTracks else musicTracks) }, { onTrackMenu(it) }, gridCardColor)
        }
        item(key = "recent") {
            Text(tr("المضاف حديثاً", "Recently added"), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            HomeTrackStrip(recent, current, th, cardAlpha, { play(it, if (it.quran) quranTracks else musicTracks) }, { onTrackMenu(it) }, gridCardColor)
        }
        if (recentlyPlayed.isNotEmpty()) {
        item(key = "played") {
            Text(tr("استمع إليها مجدداً", "Recently played"), color = primaryText, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                HomeTrackStrip(recentlyPlayed, current, th, cardAlpha, { play(it, if (it.quran) quranTracks else musicTracks) }, { onTrackMenu(it) }, gridCardColor)
        }
        }
        homeVideoShelves(videoSections, ar, th, homeCard, videoArtworkCircular, onVideoShelf, onVideoPlay)
    }
}
