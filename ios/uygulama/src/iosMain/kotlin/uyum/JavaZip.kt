// java.util.zip karşılığı (iPhone): Excel dosyası için sıkıştırmasız (stored) ZIP yazıcı
@file:Suppress("unused", "PackageDirectoryMismatch")
package java.util.zip

import java.io.ByteArrayOutputStream
import java.io.OutputStream

class ZipEntry(val name: String)

object Crc32 {
    private val table = IntArray(256) { n -> var c = n; repeat(8) { c = if (c and 1 != 0) (0xEDB88320.toInt() xor (c ushr 1)) else c ushr 1 }; c }
    fun of(b: ByteArray): Int { var c = -1; for (x in b) c = table[(c xor x.toInt()) and 0xFF] xor (c ushr 8); return c.inv() }
}

class ZipOutputStream(private val out: OutputStream) : OutputStream() {
    private class Done(val name: ByteArray, val crc: Int, val size: Int, val offset: Int)
    private val done = mutableListOf<Done>()
    private var cur: ZipEntry? = null
    private val buf = ByteArrayOutputStream()
    private var pos = 0
    private fun raw(b: ByteArray) { out.write(b); pos += b.size }
    private fun le(v: Int, n: Int) = ByteArray(n) { ((v ushr (8 * it)) and 0xFF).toByte() }
    fun putNextEntry(e: ZipEntry) { closeEntry(); cur = e; buf.reset() }
    override fun write(b: Int) { buf.write(b) }
    override fun write(b: ByteArray, off: Int, len: Int) { buf.write(b, off, len) }
    fun closeEntry() {
        val e = cur ?: return; cur = null
        val data = buf.toByteArray(); val name = e.name.encodeToByteArray(); val crc = Crc32.of(data)
        val off = pos
        // yerel başlık: imza, sürüm 20, bayrak (UTF-8 adı), yöntem 0 (stored), saat/tarih 1980
        raw(le(0x04034b50, 4) + le(20, 2) + le(0x0800, 2) + le(0, 2) + le(0, 2) + le(0x21, 2) + le(crc, 4) + le(data.size, 4) + le(data.size, 4) + le(name.size, 2) + le(0, 2) + name)
        raw(data)
        done += Done(name, crc, data.size, off)
    }
    override fun close() {
        closeEntry()
        val cdStart = pos
        for (d in done) raw(le(0x02014b50, 4) + le(20, 2) + le(20, 2) + le(0x0800, 2) + le(0, 2) + le(0, 2) + le(0x21, 2) + le(d.crc, 4) + le(d.size, 4) + le(d.size, 4) +
            le(d.name.size, 2) + le(0, 2) + le(0, 2) + le(0, 2) + le(0, 2) + le(0, 4) + le(d.offset, 4) + d.name)
        val cdSize = pos - cdStart
        raw(le(0x06054b50, 4) + le(0, 2) + le(0, 2) + le(done.size, 2) + le(done.size, 2) + le(cdSize, 4) + le(cdStart, 4) + le(0, 2))
        out.close()
    }
}
