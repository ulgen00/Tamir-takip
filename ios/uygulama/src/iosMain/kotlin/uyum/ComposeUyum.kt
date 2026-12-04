@file:Suppress("unused", "PackageDirectoryMismatch")
package androidx.compose.ui.platform

import androidx.compose.runtime.staticCompositionLocalOf

/** Uygulama boyunca tek bağlam (IosMain verir) */
val LocalContext = staticCompositionLocalOf<android.content.Context> { com.cepatolyesi.app.IosApp }
