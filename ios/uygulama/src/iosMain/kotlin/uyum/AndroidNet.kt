@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.net

import java.io.File
import java.net.InetAddress

class Uri private constructor(private val s: String) {
    companion object {
        fun parse(s: String) = Uri(s)
        fun fromFile(f: File) = Uri("file://" + f.path)
        /** Yüzde kodlama (RFC 3986 ayrılmamış karakterler hariç) */
        fun encode(s: String): String = buildString {
            for (b in s.encodeToByteArray()) {
                val c = b.toInt() and 0xFF
                if ((c in 'a'.code..'z'.code) || (c in 'A'.code..'Z'.code) || (c in '0'.code..'9'.code) || c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code) append(c.toChar())
                else { append('%'); append("0123456789ABCDEF"[c shr 4]); append("0123456789ABCDEF"[c and 15]) }
            }
        }
    }
    val path: String? get() = if (s.startsWith("file://")) s.removePrefix("file://") else s
    override fun toString() = s
    override fun equals(other: Any?) = other is Uri && other.s == s
    override fun hashCode() = s.hashCode()
}

class Network
class LinkAddress(val address: InetAddress, val prefixLength: Int)
class LinkProperties(val linkAddresses: List<LinkAddress>)
/** iPhone'da ağ bilgisi arayüzlerden okunur (PrinterScan'in yedek yolu) */
class ConnectivityManager {
    val activeNetwork: Network? get() = null
    fun getLinkProperties(n: Network?): LinkProperties? = null
}
