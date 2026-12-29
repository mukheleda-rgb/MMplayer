package com.mmplayer.music.streaming

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.InetAddress

internal fun lanAddress(context: Context): String? {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val networks = listOfNotNull(cm.activeNetwork) + cm.allNetworks.toList()
    return networks.distinct().firstNotNullOfOrNull { network ->
        val caps = cm.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return@firstNotNullOfOrNull null
        cm.getLinkProperties(network)?.linkAddresses?.map { it.address }
            ?.filterIsInstance<Inet4Address>()?.firstOrNull { it.isSiteLocalAddress || it.isLinkLocalAddress }?.hostAddress
    }
}
internal fun isLanIp(ip: String): Boolean {
    if (!ip.matches(Regex("""(?:\d{1,3}\.){3}\d{1,3}"""))) return false
    return runCatching { InetAddress.getByName(ip).let { it is Inet4Address && (it.isSiteLocalAddress || it.isLinkLocalAddress) } }.getOrDefault(false)
}
