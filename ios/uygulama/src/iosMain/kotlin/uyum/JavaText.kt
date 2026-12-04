@file:Suppress("unused", "PackageDirectoryMismatch", "UNUSED_PARAMETER")
package java.text

import java.util.Date
import java.util.Locale
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Yalnızca uygulamadaki biçim: "dd.MM.yyyy HH:mm" (yerel saat) */
class SimpleDateFormat(private val pattern: String, private val locale: Locale) {
    fun format(d: Date): String {
        val t = Instant.fromEpochMilliseconds(d.time).toLocalDateTime(TimeZone.currentSystemDefault())
        fun p(n: Int, w: Int = 2) = n.toString().padStart(w, '0')
        return pattern.replace("yyyy", p(t.year, 4)).replace("MM", p(t.monthNumber)).replace("dd", p(t.dayOfMonth))
            .replace("HH", p(t.hour)).replace("mm", p(t.minute)).replace("ss", p(t.second))
    }
}

/** Sayı biçimi: Türkçede binlik ayracı nokta, ondalık virgül (1.500 / 12,5); yuvarlama Java'daki gibi HALF_EVEN */
class NumberFormat private constructor(private val locale: Locale) {
    var maximumFractionDigits = 3
    var minimumFractionDigits = 0
    var isGroupingUsed = true
    companion object { fun getNumberInstance(l: Locale) = NumberFormat(l) }
    fun format(v: Double): String {
        val group = if (locale.language == "tr") '.' else ','
        val dec = if (locale.language == "tr") ',' else '.'
        val neg = v < 0 || (v == 0.0 && 1.0 / v < 0)
        val scaled = halfEven(kotlin.math.abs(v), maximumFractionDigits)
        val intPart = scaled.first; var frac = scaled.second.trimEnd('0')
        while (frac.length < minimumFractionDigits) frac += "0"
        val ip = intPart.toString().let { s -> if (!isGroupingUsed) s else s.reversed().chunked(3).joinToString(group.toString()).reversed() }
        val out = if (frac.isEmpty()) ip else "$ip$dec$frac"
        return if (neg) "-$out" else out   // Java gibi: -0,004 → "-0"
    }
    fun format(v: Long): String = format(v.toDouble())
    /** Java DecimalFormat gibi: sayının ikilik değerinin TAM ondalık açılımı üzerinden HALF_EVEN yuvarlama */
    private fun halfEven(x: Double, digits: Int): Pair<Long, String> {
        val (ip, fp) = exactDecimal(x)
        if (fp.length <= digits) return ip.toLong() to fp
        val keep = fp.take(digits); val rest = fp.drop(digits)
        val first = rest[0]; val tailNonZero = rest.drop(1).any { it != '0' }
        val lastDigit = (if (digits > 0) keep.last() else ip.last()).digitToInt()
        val up = first > '5' || (first == '5' && (tailNonZero || lastDigit % 2 == 1))
        if (!up) return ip.toLong() to keep
        val n = (ip + keep).toLong() + 1
        val str = n.toString().padStart(digits + 1, '0')
        return str.dropLast(digits).toLong() to (if (digits == 0) "" else str.takeLast(digits))
    }

    /** Sonlu, negatif olmayan double'ın tam ondalık değeri: (tam kısım, kesir basamakları) */
    private fun exactDecimal(x: Double): Pair<String, String> {
        if (x == 0.0) return "0" to ""
        val bits = x.toRawBits()
        val be = ((bits ushr 52) and 0x7FF).toInt()
        var m = bits and 0xFFFFFFFFFFFFFL
        var e: Int
        if (be == 0) e = -1074 else { m = m or (1L shl 52); e = be - 1075 }
        // ondalık basamak dizisi (en anlamlı başta)
        var digits = m.toString().map { it - '0' }.toMutableList()
        fun mul(k: Int) { var carry = 0; for (i in digits.indices.reversed()) { val v = digits[i] * k + carry; digits[i] = v % 10; carry = v / 10 }; while (carry > 0) { digits.add(0, carry % 10); carry /= 10 } }
        return if (e >= 0) { repeat(e) { mul(2) }; digits.joinToString("") to "" }
        else {
            val k = -e; repeat(k) { mul(5) }          // m * 5^k / 10^k
            val str = digits.joinToString("").padStart(k + 1, '0')
            str.dropLast(k).trimStart('0').ifEmpty { "0" } to str.takeLast(k).trimEnd('0')
        }
    }
}
