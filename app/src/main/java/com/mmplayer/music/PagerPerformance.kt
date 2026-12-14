package com.mmplayer.music

internal fun tabPageFor(route:String):String = when(route) {
    "playlist" -> "lists"
    "most", "recent" -> "home"
    else -> route
}

internal fun firstRanks(ids:List<Long>):Map<Long,Int> = buildMap(ids.size) {
    ids.forEachIndexed { i,id -> if(id !in this) put(id,i) }
}

internal fun panoramaSlide(pageWidth:Float,pageCount:Int,position:Float,rtl:Boolean):Float {
    val last=(pageCount-1).coerceAtLeast(0)
    val offset=(last*.5f-position.coerceIn(0f,last.toFloat()))*pageWidth
    return if(rtl)-offset else offset
}
