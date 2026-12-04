@file:Suppress("unused", "PackageDirectoryMismatch")
@file:OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
package android.util

object Base64 {
    const val DEFAULT = 0; const val NO_WRAP = 2
    fun decode(s: String, flags: Int): ByteArray = kotlin.io.encoding.Base64.Default.decode(s.filterNot { it.isWhitespace() })
    fun encodeToString(b: ByteArray, flags: Int): String = kotlin.io.encoding.Base64.Default.encode(b)
}
