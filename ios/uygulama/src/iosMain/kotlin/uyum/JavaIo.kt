// java.io karşılığı (iPhone): dosyalar POSIX ile, akışlar bellekte. Uygulamanın kullandığı kadarı.
@file:Suppress("unused", "PackageDirectoryMismatch")
@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
package java.io

import kotlinx.cinterop.BooleanVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.NSFileManager
import platform.posix.SEEK_END
import platform.posix.SEEK_SET
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fread
import platform.posix.fseek
import platform.posix.ftell
import platform.posix.fwrite

open class IOException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

class File(val path: String) {
    constructor(parent: File?, child: String) : this(if (parent == null) child else parent.path.trimEnd('/') + "/" + child)
    constructor(parent: String?, child: String) : this(if (parent == null) child else parent.trimEnd('/') + "/" + child)
    val name: String get() = path.substringAfterLast('/')
    val absolutePath: String get() = path
    val parent: String? get() = path.substringBeforeLast('/', "").ifEmpty { null }
    val parentFile: File? get() = parent?.let { File(it) }
    private val fm get() = NSFileManager.defaultManager
    fun exists(): Boolean = fm.fileExistsAtPath(path)
    fun isDirectory(): Boolean = memScoped { val d = alloc<BooleanVar>(); fm.fileExistsAtPath(path, d.ptr) && d.value }
    fun delete(): Boolean = exists() && fm.removeItemAtPath(path, null)
    fun mkdirs(): Boolean = !exists() && fm.createDirectoryAtPath(path, true, null, null)
    /** Unix'teki gibi hedef varsa üzerine yazar */
    fun renameTo(dest: File): Boolean { if (dest.exists()) dest.delete(); return fm.moveItemAtPath(path, dest.path, null) }
    fun listFiles(): Array<File>? = fm.contentsOfDirectoryAtPath(path, null)?.map { File(this, it as String) }?.toTypedArray()
    fun length(): Long = runCatching { readBytes().size.toLong() }.getOrDefault(0L)

    fun readBytes(): ByteArray {
        val fp = fopen(path, "rb") ?: throw IOException("Dosya açılamadı: $path")
        try {
            fseek(fp, 0, SEEK_END); val n = ftell(fp).toInt(); fseek(fp, 0, SEEK_SET)
            val b = ByteArray(n)
            if (n > 0) b.usePinned { fread(it.addressOf(0), 1u, n.toULong(), fp) }
            return b
        } finally { fclose(fp) }
    }
    fun writeBytes(b: ByteArray) {
        parentFile?.let { if (!it.exists()) it.mkdirs() }
        val fp = fopen(path, "wb") ?: throw IOException("Dosya yazılamadı: $path")
        try { if (b.isNotEmpty()) b.usePinned { fwrite(it.addressOf(0), 1u, b.size.toULong(), fp) } } finally { fclose(fp) }
    }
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
