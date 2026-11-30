@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.net

import java.io.File
import java.net.InetAddress

class Uri private constructor(private val s: String) {
    companion object {
        fun parse(s: String) = Uri(s)
        fun fromFile(f: File) = Uri("file://" + f.absolutePath)
        fun encode(s: String): String = java.net.URLEncoder.encode(s, Charsets.UTF_8).replace("+", "%20")
    }
    val path: String? get() = if (s.startsWith("file://")) s.removePrefix("file://") else s
    override fun toString() = s
    override fun equals(other: Any?) = other is Uri && other.s == s
    override fun hashCode() = s.hashCode()
}

class Network
class LinkAddress(val address: InetAddress, val prefixLength: Int)
class LinkProperties(val linkAddresses: List<LinkAddress>)
/** Masaüstünde ağ bilgisi Java'nın ağ arayüzlerinden okunur (PrinterScan bunu yedek yol olarak zaten yapıyor) */
class ConnectivityManager {
    val activeNetwork: Network? get() = null
    fun getLinkProperties(n: Network?): LinkProperties? = null
}
