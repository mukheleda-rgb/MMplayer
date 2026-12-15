package com.mmplayer.music

import kotlin.math.floor

internal val defaultTabOrder = listOf("home", "music", "quran", "lists", "video", "settings")

internal fun readTabOrder(saved: String?): List<String> {
    val known = saved.orEmpty().split(',').map(String::trim).filter { it in defaultTabOrder }.distinct()
    return known + defaultTabOrder.filterNot(known::contains)
}

internal fun moveTab(order: List<String>, from: Int, to: Int): List<String> =
    if (from !in order.indices || to !in order.indices || from == to) order
    else order.toMutableList().apply { add(to, removeAt(from)) }.toList()


// Cross half of a neighboring row before previewing that slot; commit only on release.
internal fun dragTabTarget(from: Int, distance: Float, rowSize: Float, count: Int): Int {
    if (from !in 0 until count || !distance.isFinite() || !rowSize.isFinite() || rowSize <= 0f) return from
    val rows = (distance / rowSize).coerceIn(-(count - 1).toFloat(), (count - 1).toFloat())
    val steps = floor(kotlin.math.abs(rows) + 0.5f).toInt()
    return (from + if (rows < 0f) -steps else steps).coerceIn(0, count - 1)
}
