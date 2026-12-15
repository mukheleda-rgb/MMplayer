package com.mmplayer.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/** Collapses the header before scrolling rows and reveals it on reverse scroll from any row. */
@Composable
internal fun CollapsingLibraryLayout(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    stateKey: Any? = Unit,
    header: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    var headerHeightPx by remember(stateKey) { mutableIntStateOf(0) }
    var collapsedPx by remember(stateKey) { mutableFloatStateOf(0f) }
    val scroll = remember(stateKey, enabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabled || headerHeightPx <= 0) return Offset.Zero
                val old = collapsedPx
                val next = (old - available.y).coerceIn(0f, headerHeightPx.toFloat())
                if (next != old) collapsedPx = next
                return Offset(0f, old - next)
            }
        }
    }
    Column(modifier.nestedScroll(scroll)) {
        Box(
            Modifier.fillMaxWidth()
                .layout { child, constraints ->
                    val visibleHeight = (headerHeightPx - collapsedPx).roundToInt()
                        .coerceIn(constraints.minHeight, constraints.maxHeight)
                    val placeable = child.measure(constraints.copy(minHeight = visibleHeight, maxHeight = visibleHeight))
                    layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
                }
                .clipToBounds()
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .wrapContentHeight(unbounded = true)
                    .onSizeChanged { size ->
                        headerHeightPx = size.height
                        if (collapsedPx > size.height) collapsedPx = size.height.toFloat()
                    }
                    .offset { IntOffset(0, -collapsedPx.roundToInt()) },
                content = header,
            )
        }
        content()
    }
}
