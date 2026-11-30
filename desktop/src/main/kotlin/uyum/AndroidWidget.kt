@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.widget

import androidx.compose.runtime.mutableStateOf

/** Kısa bildirim: pencerenin altında birkaç saniye görünür (DesktopMain gösterir) */
class Toast private constructor(private val text: String) {
    companion object {
        const val LENGTH_SHORT = 0; const val LENGTH_LONG = 1
        val current = mutableStateOf<String?>(null)
        fun makeText(ctx: android.content.Context, text: CharSequence, d: Int) = Toast(text.toString())
    }
    fun show() { current.value = text }
}
