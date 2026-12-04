@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.core.content

object ContextCompat {
    /** iPhone kamera iznini kamera açılırken kendisi sorar */
    fun checkSelfPermission(ctx: android.content.Context, p: String): Int = android.content.pm.PackageManager.PERMISSION_GRANTED
}

/** Paylaşılacak dosyanın adresi (iPhone'da doğrudan dosya yolu) */
object FileProvider {
    fun getUriForFile(ctx: android.content.Context, authority: String, f: java.io.File): android.net.Uri = android.net.Uri.fromFile(f)
}
