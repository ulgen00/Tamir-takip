@file:Suppress("unused", "PackageDirectoryMismatch")
package com.google.zxing.oned

import com.google.zxing.BarcodeFormat
import com.google.zxing.common.BitMatrix

/** zxing Code128Writer'ın (varsayılan, hızlı kipi) aynısı: kod seti seçimi, sağlama, 10 modül kenar boşluğu */
class Code128Writer {
    fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int, hints: Map<*, *>? = null): BitMatrix {
        val code = encodeBits(contents)
        val full = code.size + 10
        val outW = maxOf(width, full); val outH = maxOf(1, height)
        val multiple = outW / full
        val left = (outW - code.size * multiple) / 2
        val m = BitMatrix(outW, outH)
        var x = left
        for (b in code) { if (b) m.setRegion(x, 0, multiple, outH); x += multiple }
        return m
    }

    private enum class CType { UNCODABLE, ONE_DIGIT, TWO_DIGITS }
    private fun ctype(v: String, start: Int): CType {
        if (start >= v.length) return CType.UNCODABLE
        if (!v[start].isAsciiDigit()) return CType.UNCODABLE
        if (start + 1 >= v.length) return CType.ONE_DIGIT
        return if (v[start + 1].isAsciiDigit()) CType.TWO_DIGITS else CType.ONE_DIGIT
    }
    private fun Char.isAsciiDigit() = this in '0'..'9'
    private fun choose(v: String, start: Int, old: Int): Int {
        var look = ctype(v, start)
        if (look == CType.ONE_DIGIT) return if (old == A) A else B
        if (look == CType.UNCODABLE) {
            if (start < v.length) { val c = v[start]; if (c < ' ' || (old == A && c < '`')) return A }
            return B
        }
        if (old == C) return C
        if (old == B) {
            look = ctype(v, start + 2)
            if (look == CType.UNCODABLE || look == CType.ONE_DIGIT) return B
            var i = start + 4
            while (ctype(v, i).also { look = it } == CType.TWO_DIGITS) i += 2
            return if (look == CType.ONE_DIGIT) B else C
        }
        return if (look == CType.TWO_DIGITS) C else B
    }
    private fun encodeBits(v: String): BooleanArray {
        require(v.isNotEmpty() && v.all { it.code in 0..127 }) { "Code 128'e uygun olmayan karakter" }
        val pats = ArrayList<IntArray>()
        var sum = 0; var weight = 1; var set = 0; var pos = 0
        while (pos < v.length) {
            val ns = choose(v, pos, set)
            val idx: Int
            if (ns == set) {
                val c = v[pos]
                idx = when (set) {
                    A -> (c - ' ').let { if (it < 0) it + 96 else it }   // kontrol karakterleri A setinin sonunda
                    B -> c - ' '
                    else -> { require(pos + 1 < v.length); v.substring(pos, pos + 2).toInt().also { pos++ } }
                }
                pos++
            } else {
                idx = if (set == 0) when (ns) { A -> 103; B -> 104; else -> 105 } else ns
                set = ns
            }
            pats.add(PATTERNS[idx]); sum += idx * weight
            if (pos != 0) weight++
        }
        pats.add(PATTERNS[sum % 103]); pats.add(PATTERNS[106])
        val out = ArrayList<Boolean>()
        for (p in pats) { var bar = true; for (w in p) { repeat(w) { out.add(bar) }; bar = !bar } }
        return out.toBooleanArray()
    }
    private companion object {
        const val A = 101; const val B = 100; const val C = 99
        val PATTERNS: Array<IntArray> = arrayOf(
            "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212", "221213",
            "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221", "223211", "221132",
            "221231", "213212", "223112", "312131", "311222", "321122", "321221", "312212", "322112", "322211",
            "212123", "212321", "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
            "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121", "313121", "211331",
            "231131", "213113", "213311", "213131", "311123", "311321", "331121", "312113", "312311", "332111",
            "314111", "221411", "431111", "111224", "111422", "121124", "121421", "141122", "141221", "112214",
            "112412", "122114", "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
            "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141",
            "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311", "113141",
            "114131", "311141", "411131", "211412", "211214", "211232", "2331112",
        ).map { s -> IntArray(s.length) { s[it] - '0' } }.toTypedArray()
    }
}
