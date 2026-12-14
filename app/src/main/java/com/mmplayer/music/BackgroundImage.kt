package com.mmplayer.music

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.request.ImageRequest
import coil.size.Scale

@Composable
internal fun rememberBackgroundRequest(uri: String, width: Dp, height: Dp, pages: Int): ImageRequest {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val (w, h) = with(density) {
        backgroundDecodeSize(width.roundToPx(), height.roundToPx(), pages)
    }
    return remember(ctx, uri, w, h) {
        ImageRequest.Builder(ctx)
            .data(Uri.parse(uri))
            .size(w, h)
            .scale(Scale.FIT)
            .allowHardware(true)
            .build()
    }
}

internal fun Modifier.backgroundBlur(radius:Float):Modifier = if (radius > 0f) blur(radius.dp) else this
