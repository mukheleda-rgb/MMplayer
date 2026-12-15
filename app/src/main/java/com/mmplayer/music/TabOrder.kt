package com.mmplayer.music

internal val defaultTabOrder = listOf("home", "music", "quran", "lists", "video", "settings")

internal fun readTabOrder(saved: String?): List<String> {
    val known = saved.orEmpty().split(',').map(String::trim).filter { it in defaultTabOrder }.distinct()
    return known + defaultTabOrder.filterNot(known::contains)
}

internal fun moveTab(order: List<String>, from: Int, to: Int): List<String> =
    if (from !in order.indices || to !in order.indices || from == to) order
    else order.toMutableList().apply { add(to, removeAt(from)) }.toList()
