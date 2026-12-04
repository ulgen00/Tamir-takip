@file:Suppress("unused", "PackageDirectoryMismatch")
package android.os

object Build {
    /** Oturum listesinde görünen cihaz adı */
    val MODEL: String = com.cepatolyesi.app.jsUserAgent().let { ua ->
        val os = when { "Windows" in ua -> "Windows"; "Mac OS" in ua && "iPhone" !in ua && "iPad" !in ua -> "Mac"; "Android" in ua -> "Android"; "iPhone" in ua -> "iPhone"; "iPad" in ua -> "iPad"; "Linux" in ua -> "Linux"; else -> "" }
        val br = when { "Edg/" in ua -> "Edge"; "OPR/" in ua -> "Opera"; "Firefox/" in ua -> "Firefox"; "Chrome/" in ua -> "Chrome"; "Safari/" in ua -> "Safari"; else -> "Tarayıcı" }
        "Web ($br${if (os.isNotEmpty()) ", $os" else ""})"
    }
    object VERSION { const val SDK_INT = 0 }
}
