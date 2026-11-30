@file:Suppress("unused", "PackageDirectoryMismatch")
package android.os

object Build {
    /** Oturum listesinde görünen cihaz adı */
    val MODEL: String = runCatching { java.net.InetAddress.getLocalHost().hostName.removeSuffix(".local") }.getOrNull()?.takeIf { it.isNotBlank() }
        ?: System.getProperty("os.name")
    object VERSION { const val SDK_INT = 0 }
}
