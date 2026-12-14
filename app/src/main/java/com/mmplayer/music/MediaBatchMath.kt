package com.mmplayer.music

internal fun reorderTarget(from:Int,target:Int,after:Boolean,count:Int):Int {
    val insertion=target+if(after)1 else 0
    return (insertion-if(from in 0 until insertion)1 else 0).coerceIn(0,(count-1).coerceAtLeast(0))
}

internal fun edgeScroll(y:Float,top:Int,bottom:Int,edge:Float,limit:Float):Float {
    if(edge<=0||bottom<=top)return 0f
    val width=minOf(edge,(bottom-top)*.5f)
    return when {
        y<top+width -> -limit*((top+width-y)/width).coerceIn(0f,1f)
        y>bottom-width -> limit*((y-bottom+width)/width).coerceIn(0f,1f)
        else -> 0f
    }
}

internal fun <T> widgetQueue(ids:List<Long>,byId:Map<Long,T>,selected:Long):List<T> {
    val raw=if(selected>0L&&selected !in ids)listOf(selected)+ids else ids
    return raw.asSequence().filter{it>0}.distinct().mapNotNull{byId[it]}.toList()
}
