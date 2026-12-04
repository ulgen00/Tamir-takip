// JVM'in her yerde hazır sunduğu birkaç yardımcının tarayıcı karşılığı
@file:Suppress("unused", "NOTHING_TO_INLINE")
package com.cepatolyesi.app

/** Tek iş parçacığı: işaret yeter */
@Target(AnnotationTarget.PROPERTY, AnnotationTarget.FIELD) annotation class Volatile

object System {
    fun currentTimeMillis(): Long = jsNowMs().toLong()
    /** Deneme için sayfadan verilebilir (globalThis.cihazioOzellik); normalde boş */
    fun getProperty(k: String): String? = jsProperty(k)
}
object Math { fun random(): Double = kotlin.random.Random.nextDouble() }
/** Tarayıcıda beklemek sayfayı dondurur; kısa bekleme yerine hemen döner */
object Thread { fun sleep(ms: Long) {} }

/** Tek iş parçacığı: kilit gerekmez */
class WebLock { fun lock() {}; fun unlock() {} }

class Charset internal constructor(val name: String)
object Charsets { val UTF_8 = Charset("UTF-8"); val US_ASCII = Charset("US-ASCII"); val ISO_8859_1 = Charset("ISO-8859-1") }
fun String.toByteArray(cs: Charset = Charsets.UTF_8): ByteArray =
    if (cs === Charsets.UTF_8) encodeToByteArray() else ByteArray(length) { (this[it].code.coerceAtMost(255)).toByte() }

fun String.uppercase(l: java.util.Locale): String = if (l.language == "tr") replace('i', 'İ').replace('ı', 'I').uppercase() else uppercase()
fun String.lowercase(l: java.util.Locale): String = if (l.language == "tr") replace('I', 'ı').replace('İ', 'i').lowercase() else lowercase()
fun Char.titlecase(l: java.util.Locale): String = if (l.language == "tr" && this == 'i') "İ" else if (l.language == "tr" && this == 'ı') "I" else titlecase()
