// Masaüstü uyum katmanı: Android uygulamasının kullandığı birkaç Android sınıfının Mac/PC karşılığı.
// Böylece ekranlar ve iş mantığı Android'deki kaynak dosyalardan değiştirilmeden derlenir.
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.content

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream

open class Context {
    companion object {
        const val MODE_PRIVATE = 0
        const val CLIPBOARD_SERVICE = "clipboard"
        const val CONNECTIVITY_SERVICE = "connectivity"
        const val JOB_SCHEDULER_SERVICE = "jobscheduler"
    }
    /** Uygulama verisi: Mac'te ~/Library/Application Support/Cihazio, Windows'ta %APPDATA%\\Cihazio, Linux'ta ~/.cihazio */
    open val filesDir: File by lazy {
        val home = System.getProperty("user.home")
        val d = System.getProperty("cihazio.veri")?.let(::File)
            ?: System.getProperty("os.name").lowercase().let { os ->
                when {
                    os.contains("mac") -> File(home, "Library/Application Support/Cihazio")
                    os.contains("win") -> File(System.getenv("APPDATA") ?: home, "Cihazio")
                    else -> File(home, ".cihazio")
                }
            }
        d.apply { mkdirs() }
    }
    open val cacheDir: File get() = File(filesDir, "gecici").apply { mkdirs() }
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
    /** Bağlantılar varsayılan tarayıcıda/uygulamada açılır; telefon araması masaüstünde yok */
    fun startActivity(i: Intent) {
        if (i.action == Intent.ACTION_SEND) { send(i); return }
        val u = i.data?.toString() ?: return
        if (u.startsWith("tel:")) { android.widget.Toast.makeText(this, "Arama yalnızca telefonda yapılabilir: " + u.removePrefix("tel:"), 1).show(); return }
        runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(u)) }
            .onFailure { runCatching { Runtime.getRuntime().exec(arrayOf(if (System.getProperty("os.name").lowercase().contains("mac")) "open" else "xdg-open", u)) } }
    }
}

/**
 * Paylaşma (ACTION_SEND) masaüstünde: belge varsayılan programla açılır (yazdırma, e-posta, WhatsApp Masaüstü'ne sürükleme),
 * yazı panoya kopyalanır. Belirli bir uygulamaya (WhatsApp) doğrudan gönderim yok: hata verip genel yola düşer.
 */
private fun Context.send(i: Intent) {
    if (i.pkg != null) throw UnsupportedOperationException("Masaüstünde uygulamaya doğrudan gönderim yok")
    val text = i.extras[Intent.EXTRA_TEXT]?.toString().orEmpty()
    if (text.isNotEmpty()) runCatching {
        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
    }
    val f = (i.extras[Intent.EXTRA_STREAM] as? Uri)?.path?.let(::File)
    if (f != null) {
        val opened = runCatching { java.awt.Desktop.getDesktop().open(f) }.isSuccess ||
            runCatching { Runtime.getRuntime().exec(arrayOf(if (System.getProperty("os.name").lowercase().contains("mac")) "open" else "xdg-open", f.path)) }.isSuccess
        android.widget.Toast.makeText(this, if (opened) "Belge açıldı: ${f.name}" + (if (text.isNotEmpty()) " (mesaj panoya kopyalandı)" else "") else "Belge kaydedildi: ${f.path}", 1).show()
    } else if (text.isNotEmpty()) android.widget.Toast.makeText(this, "Metin panoya kopyalandı; istediğiniz yere yapıştırın.", 1).show()
}

class AssetManager { fun open(name: String): InputStream = Context::class.java.classLoader.getResourceAsStream(name) ?: error("Bulunamadı: $name") }

class ContentResolver {
    fun openInputStream(u: Uri): InputStream? = runCatching { File(u.path!!).inputStream() }.getOrNull()
    fun openOutputStream(u: Uri): OutputStream? = runCatching { File(u.path!!).outputStream() }.getOrNull()
}

class Intent(val action: String = "", val data: Uri? = null) {
    companion object {
        const val ACTION_VIEW = "view"; const val ACTION_DIAL = "dial"; const val ACTION_SEND = "send"; const val ACTION_PICK = "pick"
        const val EXTRA_TEXT = "text"; const val EXTRA_STREAM = "stream"
        const val FLAG_ACTIVITY_NEW_TASK = 1; const val FLAG_GRANT_READ_URI_PERMISSION = 2
        /** Masaüstünde seçim penceresi yok: gönderim doğrudan yapılır */
        fun createChooser(i: Intent, title: CharSequence?) = i
    }
    constructor(o: Intent) : this(o.action, o.data) { type = o.type; pkg = o.pkg; extras.putAll(o.extras) }
    var type: String? = null; private set
    var pkg: String? = null; private set
    val extras = LinkedHashMap<String, Any?>()
    fun addFlags(f: Int) = this
    fun setType(t: String) = apply { type = t }
    fun setPackage(p: String?) = apply { pkg = p }
    fun putExtra(k: String, v: Any?) = apply { extras[k] = v }
}

/** Ayarlar: tek bir JSON dosyası (Android'deki SharedPreferences gibi) */
class SharedPreferences(private val file: File) {
    private val map: MutableMap<String, Any?> = runCatching {
        val o = JSONObject(file.readText())
        o.keySet().associateWith { k -> o.get(k).let { v -> if (v is JSONArray) (0 until v.length()).map { v.getString(it) }.toSet() else v } }.toMutableMap()
    }.getOrElse { mutableMapOf() }
    @Synchronized private fun write() {
        val o = JSONObject(); map.forEach { (k, v) -> if (v is Set<*>) o.put(k, JSONArray(v.toList())) else o.put(k, v) }
        file.parentFile?.mkdirs(); val tmp = File(file.path + ".tmp"); tmp.writeText(o.toString()); tmp.renameTo(file).let { if (!it) file.writeText(o.toString()) }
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
        fun commit(): Boolean { synchronized(this@SharedPreferences) { rm.forEach { map.remove(it) }; ch.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }; write() }; return true }
    }
}

/** Pano: AWT sistem panosu */
class ClipboardManager {
    val primaryClip: ClipData? get() = runCatching {
        (java.awt.Toolkit.getDefaultToolkit().systemClipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor) as String).let { ClipData(it) }
    }.getOrNull()
}
class ClipData(private val text: String) {
    val itemCount get() = 1
    fun getItemAt(i: Int) = Item(text)
    class Item(private val text: String) { fun coerceToText(ctx: Context): CharSequence = text }
}
