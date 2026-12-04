@file:Suppress("unused", "PackageDirectoryMismatch")
package android.os

import platform.UIKit.UIDevice

object Build {
    /** Oturum listesinde görünen cihaz adı */
    val MODEL: String = UIDevice.currentDevice.model
    object VERSION { const val SDK_INT = 0 }
}
