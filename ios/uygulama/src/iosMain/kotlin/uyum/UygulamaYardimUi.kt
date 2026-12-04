@file:Suppress("unused")
package com.cepatolyesi.app.ui

/** Yalnızca uygulamadaki biçim: "%.1f" (Türkçe değil, nokta ile) */
fun String.format(vararg args: Any?): String {
    var i = 0
    return Regex("%\\.(\\d)f|%d|%s").replace(this) { m ->
        val a = args.getOrNull(i++)
        when {
            m.value == "%d" -> (a as Number).toLong().toString()
            m.value == "%s" -> a.toString()
            else -> {
                val d = (a as Number).toDouble(); val n = m.groupValues[1].toInt()
                var p = 1L; repeat(n) { p *= 10 }
                val r = kotlin.math.round(kotlin.math.abs(d) * p).toLong()
                val s = (r / p).toString() + if (n > 0) "." + (r % p).toString().padStart(n, '0') else ""
                if (d < 0 && r != 0L) "-$s" else s
            }
        }
    }
}

class Charset internal constructor(val name: String)
fun String.toByteArray(): ByteArray = encodeToByteArray()

/** Dile göre büyük/küçük harf (Türkçe: i↔İ, ı↔I); Locale.ROOT standart kurallar */
fun String.uppercase(l: java.util.Locale): String = if (l.language == "tr") replace('i', 'İ').replace('ı', 'I').uppercase() else uppercase()
fun String.lowercase(l: java.util.Locale): String = if (l.language == "tr") replace('I', 'ı').replace('İ', 'i').lowercase() else lowercase()
fun Char.titlecase(l: java.util.Locale): String = if (l.language == "tr" && this == 'i') "İ" else if (l.language == "tr" && this == 'ı') "I" else titlecase()
