package com.mmplayer.music.streaming

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Network
import java.net.Inet4Address
import java.net.InetAddress

internal data class LanCandidate(val address: String, val prefix: Int)

/** Prefer the local interface whose prefix actually contains the selected receiver. */
internal fun selectLanAddress(candidates: List<LanCandidate>, receiverIp: String?): String? {
    val valid = candidates.filter { isLanIp(it.address) && it.prefix in 0..32 }
    if (receiverIp != null && isLanIp(receiverIp)) {
        val receiver = ipv4Number(receiverIp) ?: return null
        valid.filter {
            val address = ipv4Number(it.address) ?: return@filter false
            val shift = 32 - it.prefix
            (address ushr shift) == (receiver ushr shift)
        }.maxByOrNull { it.prefix }?.let { return it.address }
    }
    // Some networks route between private subnets. The list is in active
    // network order, so retain that route instead of guessing a random interface.
    return valid.firstOrNull()?.address
}

private fun ipv4Number(ip: String): Long? {
    val pieces = ip.split('.')
    if (pieces.size != 4) return null
    var address = 0L
    for (piece in pieces) {
        val octet = piece.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
        address = (address shl 8) or octet.toLong()
    }
    return address
}

internal data class LanRoute(val network: Network, val candidate: LanCandidate, val wifi: Boolean)

internal fun lanRoute(context: Context, receiverIp: String? = null): LanRoute? {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val networks = listOfNotNull(cm.activeNetwork) + cm.allNetworks.toList()
    val candidates = networks.distinct().flatMap { network ->
        val caps = cm.getNetworkCapabilities(network) ?: return@flatMap emptyList()
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return@flatMap emptyList()
        cm.getLinkProperties(network)?.linkAddresses.orEmpty().mapNotNull { link ->
            val address = link.address as? Inet4Address ?: return@mapNotNull null
            val host = address.hostAddress ?: return@mapNotNull null
            LanRoute(network, LanCandidate(host, link.prefixLength), caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
        }
    }
    val address = selectLanAddress(candidates.map { it.candidate }, receiverIp)
    return candidates.firstOrNull { it.candidate.address == address }
}

internal fun isLanIp(ip: String): Boolean {
    if (!ip.matches(Regex("""(?:\d{1,3}\.){3}\d{1,3}"""))) return false
    return runCatching {
        InetAddress.getByName(ip).let { it is Inet4Address && (it.isSiteLocalAddress || it.isLinkLocalAddress) }
    }.getOrDefault(false)
}
