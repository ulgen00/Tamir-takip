// java.net karşılığı (tarayıcı): HTTP eşzamanlı XMLHttpRequest ile (yalnızca metin gövde: sunucuyla JSON konuşulur).
// Tarayıcı ağdaki yazıcıya soketle bağlanamaz: Socket hata verir, yazıcı arama boş döner.
@file:Suppress("unused", "PackageDirectoryMismatch", "UNUSED_PARAMETER")
package java.net

import com.cepatolyesi.app.jsHttp
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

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
        // Tarayıcının kendisinin koyduğu başlıklar gönderilmez
        val h = headers.filterKeys { it.lowercase() !in setOf("user-agent", "content-length", "connection", "host", "accept-encoding") }
            .entries.joinToString("\n") { "${it.key}:${it.value}" }
        val r = jsHttp(requestMethod, url.spec, h, if (doOutput || body.size() > 0) body.toByteArray().decodeToString() else null)
        val st = r.substringBefore('\n').toIntOrNull() ?: 0
        if (st == 0) throw IOException("Sunucuya bağlanılamadı. İnternet bağlantınızı kontrol edin.")
        code = st
        resp = r.substringAfter('\n').encodeToByteArray()
    }
}

// ---- Soket: tarayıcıda yok ----
class InetSocketAddress(val hostString: String, val port: Int)
class Socket : AutoCloseable {
    var soTimeout = 0
    fun connect(a: InetSocketAddress, timeoutMs: Int): Unit = throw IOException("Web tarayıcısından etiket yazıcısına bağlanılamaz. Etiketi telefondaki Cihazio uygulamasından yazdırın.")
    fun getOutputStream(): OutputStream = throw IOException("Bağlı değil")
    fun shutdownOutput() {}
    override fun close() {}
}

open class InetAddress internal constructor(val hostAddress: String?) {
    open val isLoopbackAddress: Boolean get() = hostAddress?.startsWith("127.") == true
}
class Inet4Address internal constructor(h: String) : InetAddress(h)
class InterfaceAddress(val address: InetAddress, val networkPrefixLength: Short)
class NetworkInterface(val name: String, val isUp: Boolean, val isLoopback: Boolean, val interfaceAddresses: List<InterfaceAddress>) {
    companion object { fun getNetworkInterfaces(): List<NetworkInterface> = emptyList() }
}
