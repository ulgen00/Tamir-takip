// android.content karşılığı (iPhone): ayarlar dosyası, uygulama klasörü, bağlantı açma, pano.
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.content

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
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
    /** Uygulama verisi: Application Support/Tamirix (yedeklenir, kullanıcıya görünmez) */
    open val filesDir: File by lazy {
        val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).firstOrNull() as? String ?: NSTemporaryDirectory()
        File(base, "Tamirix").apply { if (!exists()) mkdirs() }
    }
    open val cacheDir: File get() = File(NSTemporaryDirectory())
    open val packageName: String get() = "com.tamirix.app"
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
    fun openOutputStream(u: Uri): OutputStream? = runCatching { File(u.path!!).outputStream() }.getOrNull()
}

class Intent(val action: String = "", val data: Uri? = null) {
    companion object { const val ACTION_VIEW = "view"; const val ACTION_DIAL = "dial"; const val FLAG_ACTIVITY_NEW_TASK = 1 }
    fun addFlags(f: Int) = this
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
