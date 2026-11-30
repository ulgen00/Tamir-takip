@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.core.content

object ContextCompat {
    /** Masaüstünde izin yok; kamera düğmesi masaüstündeki barkod penceresini açar */
    fun checkSelfPermission(ctx: android.content.Context, p: String): Int = android.content.pm.PackageManager.PERMISSION_GRANTED
}
