// android.content karşılığı (iPhone): ayarlar dosyası, uygulama klasörü, bağlantı açma, pano.
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.content

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

open class Context {
    companion object {
        const val MODE_PRIVATE = 0
        const val CLIPBOARD_SERVICE = "clipboard"
        const val CONNECTIVITY_SERVICE = "connectivity"
        const val JOB_SCHEDULER_SERVICE = "jobscheduler"
    }
    /** Uygulama verisi: Application Support/Cihazio (yedeklenir, kullanıcıya görünmez) */
    open val filesDir: File by lazy {
        val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).firstOrNull() as? String ?: NSTemporaryDirectory()
        File(base, "Cihazio").apply { if (!exists()) mkdirs() }
    }
    open val cacheDir: File get() = File(NSTemporaryDirectory())
    open val packageName: String get() = "com.cihazio.app"
    val assets = AssetManager()
    val contentResolver = ContentResolver()
    private val prefsCache = HashMap<String, SharedPreferences>()
    fun getSharedPreferences(name: String, mode: Int): SharedPreferences = prefsCache.getOrPut(name) { SharedPreferences(File(filesDir, "$name.json")) }
    fun deleteSharedPreferences(name: String): Boolean = File(filesDir, "$name.json").delete()
    fun deleteDatabase(name: String): Boolean = false
    fun getSystemService(name: String): Any? = when (name) {
        CLIPBOARD_SERVICE -> ClipboardManager()
        CONNECTIVITY_SERVICE -> android.net.ConnectivityManager()
        else -> null
    }
    /** Bağlantılar (web, WhatsApp, telefon araması) iPhone'un kendi uygulamalarında açılır */
    fun startActivity(i: Intent) {
        // Paylaşma: iPhone'un paylaşma penceresi (belirli bir uygulamaya doğrudan gönderme yok; o yüzden paket seçilmişse hata verir, çağıran paylaşma menüsüne geçer)
        if (i.action == Intent.ACTION_SEND || i.action == Intent.ACTION_CHOOSER) {
            val s = i.inner ?: i
            if (i.action == Intent.ACTION_SEND && s.pkg != null) throw UnsupportedOperationException("iPhone'da uygulamaya doğrudan gönderilmez")
            val items = listOfNotNull<Any>(
                (s.extras[Intent.EXTRA_STREAM] as? Uri)?.path?.let { NSURL.fileURLWithPath(it) },
                (s.extras[Intent.EXTRA_TEXT] as? CharSequence)?.toString(),
            )
            if (items.isNotEmpty()) com.cepatolyesi.app.IosUi.share(items)
            return
        }
        val u = i.data?.toString() ?: return
        val url = NSURL.URLWithString(u) ?: return
        dispatch_async(dispatch_get_main_queue()) { UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null) }
    }
}

/** Uygulama paketindeki dosyalar (ör. tac/ IMEI veritabanı) */
class AssetManager {
    fun open(name: String): InputStream {
        val base = NSBundle.mainBundle.resourcePath ?: error("Paket klasörü yok")
        return File(base, name).inputStream()
    }
}

class ContentResolver {
    fun openInputStream(u: Uri): InputStream? = runCatching { File(u.path!!).inputStream() }.getOrNull()
    fun openOutputStream(u: Uri): OutputStream? = runCatching {
        val path = u.path!!
        // "Dosya oluştur" ile verilen geçici dosya: yazma bitince kaydetme penceresi açılır (IosPickers.saveFile)
        if (path.startsWith(com.cepatolyesi.app.IosPickers.exportDir + "/")) object : ByteArrayOutputStream() {
            private var closed = false
            override fun close() {
                if (closed) return
                closed = true
                File(path).writeBytes(toByteArray())
                com.cepatolyesi.app.IosPickers.export(path)
            }
        } else File(path).outputStream()
    }.getOrNull()
}

class Intent(val action: String = "", val data: Uri? = null) {
    companion object {
        const val ACTION_VIEW = "view"; const val ACTION_DIAL = "dial"; const val ACTION_SEND = "send"; const val ACTION_CHOOSER = "chooser"
        const val EXTRA_TEXT = "text"; const val EXTRA_STREAM = "stream"
        const val FLAG_ACTIVITY_NEW_TASK = 1; const val FLAG_GRANT_READ_URI_PERMISSION = 2
        fun createChooser(i: Intent, title: CharSequence?) = Intent(ACTION_CHOOSER).also { it.inner = i }
    }
    constructor(o: Intent) : this(o.action, o.data) { extras.putAll(o.extras); type = o.type; pkg = o.pkg }
    internal val extras = LinkedHashMap<String, Any?>()
    internal var type: String? = null
    internal var pkg: String? = null
    internal var inner: Intent? = null
    fun addFlags(f: Int) = this
    fun setType(t: String) = apply { type = t }
    fun setPackage(p: String?) = apply { pkg = p }
    fun putExtra(k: String, v: Any?) = apply { extras[k] = v }
}

/** Ayarlar: tek bir JSON dosyası (Android'deki SharedPreferences gibi) */
class SharedPreferences(private val file: File) {
    private val map: MutableMap<String, Any?> = runCatching {
        val o = JSONObject(file.readText())
        o.keySet().associateWith<String, Any?> { k -> o.get(k).let { v -> if (v is JSONArray) (0 until v.length()).map { v.getString(it) }.toSet() else v } }.toMutableMap()
    }.getOrElse { mutableMapOf<String, Any?>() }
    private fun write() {
        val o = JSONObject(); map.forEach { (k, v) -> if (v is Set<*>) o.put(k, JSONArray(v.toList())) else o.put(k, v) }
        val tmp = File(file.path + ".tmp"); tmp.writeText(o.toString()); if (!tmp.renameTo(file)) file.writeText(o.toString())
    }
    fun getString(k: String, d: String?): String? = (map[k] as? String) ?: d
    fun getInt(k: String, d: Int): Int = (map[k] as? Number)?.toInt() ?: d
    fun getLong(k: String, d: Long): Long = (map[k] as? Number)?.toLong() ?: d
    fun getFloat(k: String, d: Float): Float = (map[k] as? Number)?.toFloat() ?: d
    fun getBoolean(k: String, d: Boolean): Boolean = (map[k] as? Boolean) ?: d
    @Suppress("UNCHECKED_CAST") fun getStringSet(k: String, d: Set<String>?): Set<String>? = (map[k] as? Set<String>) ?: d
    fun contains(k: String) = map.containsKey(k)
    fun edit() = Editor()
    inner class Editor {
        private val ch = LinkedHashMap<String, Any?>(); private val rm = HashSet<String>()
        fun putString(k: String, v: String?) = apply { ch[k] = v }
        fun putInt(k: String, v: Int) = apply { ch[k] = v }
        fun putLong(k: String, v: Long) = apply { ch[k] = v }
        fun putFloat(k: String, v: Float) = apply { ch[k] = v.toDouble() }
        fun putBoolean(k: String, v: Boolean) = apply { ch[k] = v }
        fun putStringSet(k: String, v: Set<String>?) = apply { ch[k] = v?.toSet() }
        fun remove(k: String) = apply { rm.add(k) }
        fun clear() = apply { rm.addAll(map.keys) }
        fun apply() { commit() }
        fun commit(): Boolean { rm.forEach { map.remove(it) }; ch.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }; write(); return true }
    }
}

class ClipboardManager {
    val primaryClip: ClipData? get() = UIPasteboard.generalPasteboard.string?.let { ClipData(it) }
}
class ClipData(private val text: String) {
    val itemCount get() = 1
    fun getItemAt(i: Int) = Item(text)
    class Item(private val text: String) { fun coerceToText(ctx: Context): CharSequence = text }
}
