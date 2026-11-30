// Compose ve androidx.activity tarafındaki Android'e özgü birkaç parçanın masaüstü karşılığı
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.compose.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** Uygulama boyunca tek bağlam (DesktopMain'de verilir) */
val LocalContext = staticCompositionLocalOf<android.content.Context> { com.cepatolyesi.app.DesktopApp }
