// java.net karşılığı (iPhone): HTTP NSURLSession ile (eşzamanlı; çağıran zaten arka planda), yazıcı bağlantısı POSIX soketle.
@file:Suppress("unused", "PackageDirectoryMismatch")
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package java.net

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.allocPointerTo
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSURL
import platform.Foundation.NSURLResponse
import platform.Foundation.NSURLSession
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataWithBytes
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.posix.AF_INET
import platform.posix.EINPROGRESS
import platform.posix.F_GETFL
import platform.posix.F_SETFL
import platform.posix.INET_ADDRSTRLEN
import platform.posix.IFF_LOOPBACK
import platform.posix.IFF_UP
import platform.posix.O_NONBLOCK
import platform.posix.POLLOUT
import platform.posix.SHUT_WR
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_ERROR
import platform.posix.SO_NOSIGPIPE
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.getsockopt
import platform.darwin.inet_ntop
import platform.darwin.inet_pton
import platform.posix.memcpy
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.shutdown
import platform.posix.sockaddr_in
import platform.posix.socklen_tVar
import platform.posix.socket

// ---- HTTP ----

class URL(val spec: String) {
    fun openConnection(): URLConnection = HttpURLConnection(this)
    override fun toString() = spec
}
open class URLConnection

class HttpURLConnection(private val url: URL) : URLConnection() {
    var requestMethod = "GET"
    var connectTimeout = 0
    var readTimeout = 0
    var doOutput = false
    private val headers = LinkedHashMap<String, String>()
    private val body = ByteArrayOutputStream()
    private var code = -1
    private var resp = ByteArray(0)
    fun setRequestProperty(k: String, v: String) { headers[k] = v }
    val outputStream: OutputStream get() = body
    val responseCode: Int get() { perform(); return code }
    val inputStream: InputStream get() { perform(); if (code >= 400) throw IOException("HTTP $code"); return ByteArrayInputStream(resp) }
    val errorStream: InputStream? get() { perform(); return if (code >= 400) ByteArrayInputStream(resp) else null }
    fun disconnect() {}

    private fun perform() {
        if (code != -1) return
        val nsurl = NSURL.URLWithString(url.spec) ?: throw IOException("Adres hatalı: ${url.spec}")
        val req = NSMutableURLRequest.requestWithURL(nsurl)
        req.setHTTPMethod(requestMethod)
        req.setTimeoutInterval(maxOf(connectTimeout, readTimeout, 10000) / 1000.0)
        headers.forEach { (k, v) -> req.setValue(v, forHTTPHeaderField = k) }
        if (doOutput || body.size() > 0) req.setHTTPBody(body.toByteArray().toNSData())
        val sem = dispatch_semaphore_create(0)
        var data: NSData? = null; var res: NSURLResponse? = null; var err: NSError? = null
        NSURLSession.sharedSession.dataTaskWithRequest(req) { d, r, e -> data = d; res = r; err = e; dispatch_semaphore_signal(sem) }.resume()
        dispatch_semaphore_wait(sem, DISPATCH_TIME_FOREVER)
        err?.let { throw IOException(it.localizedDescription) }
        code = (res as? NSHTTPURLResponse)?.statusCode?.toInt() ?: throw IOException("Sunucudan cevap gelmedi")
        resp = data?.toByteArray() ?: ByteArray(0)
    }
}

internal fun ByteArray.toNSData(): NSData = if (isEmpty()) NSData() else usePinned { NSData.dataWithBytes(it.addressOf(0), size.convert()) }
internal fun NSData.toByteArray(): ByteArray {
    val n = length.toInt(); val b = ByteArray(n)
    if (n > 0) b.usePinned { memcpy(it.addressOf(0), bytes, length) }
    return b
}

// ---- Soket (etiket yazıcısı, yazıcı arama) ----

class InetSocketAddress(val hostString: String, val port: Int)

class Socket : AutoCloseable {
    private var fd = -1
    var soTimeout = 0

    fun connect(a: InetSocketAddress, timeoutMs: Int) {
        fd = socket(AF_INET, SOCK_STREAM, 0)
        if (fd < 0) throw IOException("Soket açılamadı")
        memScoped {
            val one = alloc<IntVar>(); one.value = 1
            setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, one.ptr, sizeOf<IntVar>().convert())   // kopan bağlantıda uygulama kapanmasın
            val sa = alloc<sockaddr_in>()
            sa.sin_len = sizeOf<sockaddr_in>().convert()
            sa.sin_family = AF_INET.convert()
            sa.sin_port = (((a.port and 0xFF) shl 8) or ((a.port shr 8) and 0xFF)).convert()   // ağ bayt sırası
            if (inet_pton(AF_INET, a.hostString, sa.sin_addr.ptr) != 1) { close(); throw IOException("Geçersiz IP: ${a.hostString}") }
            val flags = fcntl(fd, F_GETFL, 0)
            fcntl(fd, F_SETFL, flags or O_NONBLOCK)
            val r = platform.posix.connect(fd, sa.ptr.reinterpret(), sizeOf<sockaddr_in>().convert())
            if (r != 0) {
                if (errno != EINPROGRESS) { close(); throw IOException("Bağlanılamadı") }
                val p = alloc<pollfd>(); p.fd = fd; p.events = POLLOUT.convert()
                if (poll(p.ptr, 1u, if (timeoutMs > 0) timeoutMs else 5000) <= 0) { close(); throw IOException("Zaman aşımı") }
                val e = alloc<IntVar>(); val l = alloc<socklen_tVar>(); l.value = sizeOf<IntVar>().convert()
                getsockopt(fd, SOL_SOCKET, SO_ERROR, e.ptr, l.ptr)
                if (e.value != 0) { close(); throw IOException("Bağlanılamadı") }
            }
            fcntl(fd, F_SETFL, flags)
        }
    }
    fun getOutputStream(): OutputStream = object : OutputStream() {
        override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
        override fun write(b: ByteArray, off: Int, len: Int) {
            var sent = 0
            b.usePinned { pin -> while (sent < len) { val n = send(fd, pin.addressOf(off + sent), (len - sent).convert(), 0); if (n <= 0) throw IOException("Gönderilemedi"); sent += n.toInt() } }
        }
    }
    fun shutdownOutput() { if (fd >= 0) shutdown(fd, SHUT_WR) }
    override fun close() { if (fd >= 0) { platform.posix.close(fd); fd = -1 } }
}

// ---- Ağ arayüzleri (yazıcı aramada telefonun kendi IP'si) ----

open class InetAddress internal constructor(val hostAddress: String?) {
    open val isLoopbackAddress: Boolean get() = hostAddress?.startsWith("127.") == true
}
class Inet4Address internal constructor(h: String) : InetAddress(h)
class InterfaceAddress(val address: InetAddress, val networkPrefixLength: Short)

class NetworkInterface(val name: String, val isUp: Boolean, val isLoopback: Boolean, val interfaceAddresses: List<InterfaceAddress>) {
    companion object {
        /** IPv4 arayüzleri; Wi-Fi (en0) önce */
        fun getNetworkInterfaces(): List<NetworkInterface> = memScoped {
            val head = allocPointerTo<ifaddrs>()
            if (getifaddrs(head.ptr) != 0) return@memScoped emptyList()
            val map = LinkedHashMap<String, Triple<Boolean, Boolean, MutableList<InterfaceAddress>>>()
            var p = head.value
            while (p != null) {
                val ifa = p.pointed
                val name = ifa.ifa_name?.toKString() ?: ""
                val flags = ifa.ifa_flags.toInt()
                val e = map.getOrPut(name) { Triple(flags and IFF_UP != 0, flags and IFF_LOOPBACK != 0, mutableListOf()) }
                val addr = ifa.ifa_addr
                if (addr != null && addr.pointed.sa_family.toInt() == AF_INET) {
                    val sin = addr.reinterpret<sockaddr_in>().pointed
                    val buf = allocArray<ByteVar>(INET_ADDRSTRLEN)
                    inet_ntop(AF_INET, sin.sin_addr.ptr, buf, INET_ADDRSTRLEN.convert())
                    val mask = ifa.ifa_netmask?.reinterpret<sockaddr_in>()?.pointed?.sin_addr?.s_addr ?: 0u
                    e.third.add(InterfaceAddress(Inet4Address(buf.toKString()), mask.countOneBits().toShort()))
                }
                p = ifa.ifa_next
            }
            freeifaddrs(head.value)
            map.entries.sortedBy { if (it.key == "en0") 0 else 1 }.map { (n, t) -> NetworkInterface(n, t.first, t.second, t.third) }
        }
    }
}
