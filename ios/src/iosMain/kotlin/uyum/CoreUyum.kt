@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.core.content

object ContextCompat {
    /** iPhone kamera iznini kamera açılırken kendisi sorar */
    fun checkSelfPermission(ctx: android.content.Context, p: String): Int = android.content.pm.PackageManager.PERMISSION_GRANTED
}
