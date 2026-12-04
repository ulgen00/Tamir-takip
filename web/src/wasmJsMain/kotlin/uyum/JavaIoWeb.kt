// java.io karşılığı (tarayıcı): dosyalar bellekte (globalThis.cihazioFs), arka planda IndexedDB'ye yazılır; akışlar bellekte.
@file:Suppress("unused", "PackageDirectoryMismatch")
package java.io

import com.cepatolyesi.app.fromLatin1
import com.cepatolyesi.app.jsFsDel
import com.cepatolyesi.app.jsFsGet
import com.cepatolyesi.app.jsFsKeys
import com.cepatolyesi.app.jsFsPut
import com.cepatolyesi.app.toLatin1

open class IOException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

/** Klasörler kayıtlı değildir: içinde dosya varsa ya da bu oturumda oluşturulduysa vardır */
private val madeDirs = HashSet<String>()
private fun keys(): List<String> = jsFsKeys().split('\n').filter { it.isNotEmpty() }

class File(path: String) {
    val path: String = path.trimEnd('/').ifEmpty { "/" }
    constructor(parent: File?, child: String) : this(if (parent == null) child else parent.path.trimEnd('/') + "/" + child)
    constructor(parent: String?, child: String) : this(if (parent == null) child else parent.trimEnd('/') + "/" + child)
    val name: String get() = path.substringAfterLast('/')
    val absolutePath: String get() = path
    val parent: String? get() = path.substringBeforeLast('/', "").ifEmpty { null }
    val parentFile: File? get() = parent?.let { File(it) }
    private fun isFile() = jsFsGet(path) != null
    fun isDirectory(): Boolean = !isFile() && (path in madeDirs || keys().any { it.startsWith("$path/") })
    fun exists(): Boolean = isFile() || isDirectory()
    fun delete(): Boolean = if (isFile()) { jsFsDel(path); true } else { madeDirs.remove(path) }
    fun mkdirs(): Boolean = if (exists()) false else { var p: File? = this; while (p != null) { madeDirs.add(p.path); p = p.parentFile }; true }
    fun renameTo(dest: File): Boolean { val v = jsFsGet(path) ?: return false; jsFsPut(dest.path, v); jsFsDel(path); return true }
    fun listFiles(): Array<File>? {
        if (!isDirectory()) return null
        val pre = "$path/"
        return keys().filter { it.startsWith(pre) }.map { pre + it.removePrefix(pre).substringBefore('/') }.distinct().map { File(it) }.toTypedArray()
    }
    fun length(): Long = (jsFsGet(path)?.length ?: 0).toLong()
    fun readBytes(): ByteArray = (jsFsGet(path) ?: throw IOException("Dosya yok: $path")).fromLatin1()
    fun writeBytes(b: ByteArray) = jsFsPut(path, b.toLatin1())
    fun readText(): String = readBytes().decodeToString()
    fun writeText(s: String) = writeBytes(s.encodeToByteArray())
    fun inputStream(): InputStream = ByteArrayInputStream(readBytes())
    fun outputStream(): OutputStream = FileOutputStream(this)
    override fun toString() = path
    override fun equals(other: Any?) = other is File && other.path == path
    override fun hashCode() = path.hashCode()
}

abstract class InputStream : AutoCloseable {
    abstract fun read(): Int
    open fun read(b: ByteArray, off: Int, len: Int): Int {
        var n = 0
        while (n < len) { val c = read(); if (c < 0) break; b[off + n] = c.toByte(); n++ }
        return if (n == 0 && len > 0) -1 else n
    }
    open fun readBytes(): ByteArray { val out = ByteArrayOutputStream(); while (true) { val c = read(); if (c < 0) break; out.write(c) }; return out.toByteArray() }
    fun bufferedReader(): BufferedReader = BufferedReader(this)
    override fun close() {}
}

class ByteArrayInputStream(private val buf: ByteArray, private var pos: Int = 0, len: Int = buf.size - pos) : InputStream() {
    private val end = (pos + len).coerceAtMost(buf.size)
    override fun read(): Int = if (pos < end) buf[pos++].toInt() and 0xFF else -1
    override fun readBytes(): ByteArray = buf.copyOfRange(pos, end).also { pos = end }
}

class BufferedReader(private val s: InputStream) : AutoCloseable {
    fun readText(): String = s.readBytes().decodeToString()
    fun readLine(): String? {
        val sb = StringBuilder(); var any = false
        while (true) { val c = s.read(); if (c < 0) break; any = true; if (c == '\n'.code) return sb.toString(); sb.append(c.toChar()) }
        return if (any) sb.toString() else null
    }
    override fun close() = s.close()
}

abstract class OutputStream : AutoCloseable {
    abstract fun write(b: Int)
    open fun write(b: ByteArray) = write(b, 0, b.size)
    open fun write(b: ByteArray, off: Int, len: Int) { for (i in off until off + len) write(b[i].toInt()) }
    open fun flush() {}
    override fun close() {}
}

open class ByteArrayOutputStream(size: Int = 64) : OutputStream() {
    private var buf = ByteArray(size.coerceAtLeast(16)); private var count = 0
    private fun grow(n: Int) { if (count + n > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, count + n)) }
    override fun write(b: Int) { grow(1); buf[count++] = b.toByte() }
    override fun write(b: ByteArray, off: Int, len: Int) { grow(len); b.copyInto(buf, count, off, off + len); count += len }
    fun toByteArray(): ByteArray = buf.copyOf(count)
    fun size() = count
    fun reset() { count = 0 }
    override fun toString() = toByteArray().decodeToString()
}

/** Kapatılınca dosyaya yazar */
class FileOutputStream(private val f: File) : ByteArrayOutputStream() {
    private var closed = false
    override fun close() { if (!closed) { closed = true; f.writeBytes(toByteArray()) } }
}
