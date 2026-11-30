// JVM'in her yerde hazır sunduğu birkaç yardımcının iPhone karşılığı (uygulama paketinde, içe aktarmaya gerek kalmasın)
@file:Suppress("unused", "NOTHING_TO_INLINE")
package com.cepatolyesi.app

typealias Volatile = kotlin.concurrent.Volatile

object System {
    fun currentTimeMillis(): Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
    fun getProperty(k: String): String? = null
}
object Math { fun random(): Double = kotlin.random.Random.nextDouble() }
object Thread { fun sleep(ms: Long) { platform.posix.usleep((ms * 1000).toUInt()) } }

class Charset internal constructor(val name: String)
object Charsets { val UTF_8 = Charset("UTF-8"); val US_ASCII = Charset("US-ASCII"); val ISO_8859_1 = Charset("ISO-8859-1") }
/** US-ASCII ve ISO-8859-1'de her karakter tek bayt (yazıcı komutları) */
fun String.toByteArray(cs: Charset = Charsets.UTF_8): ByteArray =
    if (cs === Charsets.UTF_8) encodeToByteArray() else ByteArray(length) { (this[it].code.coerceAtMost(255)).toByte() }

/** Dile göre büyük/küçük harf (Türkçe: i↔İ, ı↔I); Locale.ROOT standart kurallar */
fun String.uppercase(l: java.util.Locale): String = if (l.language == "tr") replace('i', 'İ').replace('ı', 'I').uppercase() else uppercase()
fun String.lowercase(l: java.util.Locale): String = if (l.language == "tr") replace('I', 'ı').replace('İ', 'i').lowercase() else lowercase()
fun Char.titlecase(l: java.util.Locale): String = if (l.language == "tr" && this == 'i') "İ" else if (l.language == "tr" && this == 'ı') "I" else titlecase()
