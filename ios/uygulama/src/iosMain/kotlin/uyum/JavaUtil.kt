// java.util ve java.text karşılıkları (iPhone)
@file:Suppress("unused", "PackageDirectoryMismatch", "UNUSED_PARAMETER")
package java.util

class Locale(val language: String, val country: String = "") {
    companion object { val ROOT = Locale(""); val US = Locale("en", "US") }
    internal val turkish get() = language == "tr"
}

/** Zaman damgası (ms) */
class Date(val time: Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds())
