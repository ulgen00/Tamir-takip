@file:Suppress("unused", "PackageDirectoryMismatch")
package com.google.zxing.qrcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix

/**
 * QR kodlayıcı (iPhone'da zxing yok): bayt kipi, hata düzeltme L (zxing'in varsayılanı), Türkçe karakter varsa UTF-8 ECI.
 * Çıktı boyutlandırması zxing QRCodeWriter ile aynı: modüller w×h içine tam katla büyütülür ve ortalanır.
 */
class QRCodeWriter {
    fun encode(contents: String, format: BarcodeFormat, width: Int, height: Int, hints: Map<EncodeHintType, *>? = null): BitMatrix {
        if (contents.isEmpty()) throw IllegalArgumentException("Boş içerik")
        val quiet = (hints?.get(EncodeHintType.MARGIN) as? Number)?.toInt() ?: 4
        val qr = QrEncoder.encode(contents)
        val inW = qr.size + quiet * 2
        val outW = maxOf(width, inW); val outH = maxOf(height, inW)
        val multiple = minOf(outW / inW, outH / inW)
        val left = (outW - qr.size * multiple) / 2; val top = (outH - qr.size * multiple) / 2
        val m = BitMatrix(outW, outH)
        for (y in 0 until qr.size) for (x in 0 until qr.size) if (qr.modules[y][x]) m.setRegion(left + x * multiple, top + y * multiple, multiple, multiple)
        return m
    }
}

internal class QrMatrix(val size: Int, val modules: Array<BooleanArray>)

internal object QrEncoder {
    // Hata düzeltme seviyesi L için tablolar (sürüm 1..40; 0. eleman kullanılmaz)
    private val ECC_PER_BLOCK = intArrayOf(-1, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28, 28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30)
    private val NUM_BLOCKS = intArrayOf(-1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9, 10, 12, 12, 12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21, 22, 24, 25)
    private const val FORMAT_BITS_L = 1

    private fun rawModules(ver: Int): Int {
        var r = (16 * ver + 128) * ver + 64
        if (ver >= 2) { val na = ver / 7 + 2; r -= (25 * na - 10) * na - 55; if (ver >= 7) r -= 36 }
        return r
    }
    private fun dataCodewords(ver: Int) = rawModules(ver) / 8 - ECC_PER_BLOCK[ver] * NUM_BLOCKS[ver]

    fun encode(text: String): QrMatrix {
        val bytes = text.encodeToByteArray()
        val eci = text.any { it.code > 127 }
        var ver = 1
        while (true) {
            val ccBits = if (ver <= 9) 8 else 16
            val used = (if (eci) 12 else 0) + 4 + ccBits + bytes.size * 8
            if (used <= dataCodewords(ver) * 8) break
            if (++ver > 40) throw WriterException("Veri QR koda sığmıyor")
        }
        // Bit dizisi
        val bits = ArrayList<Boolean>()
        fun put(v: Int, n: Int) { for (i in n - 1 downTo 0) bits.add((v ushr i) and 1 != 0) }
        if (eci) { put(0b0111, 4); put(26, 8) }        // ECI: UTF-8
        put(0b0100, 4); put(bytes.size, if (ver <= 9) 8 else 16)
        for (b in bytes) put(b.toInt() and 0xFF, 8)
        val cap = dataCodewords(ver) * 8
        put(0, minOf(4, cap - bits.size))
        while (bits.size % 8 != 0) bits.add(false)
        var pad = 0xEC
        while (bits.size < cap) { put(pad, 8); pad = pad xor 0xEC xor 0x11 }
        val data = IntArray(bits.size / 8) { i -> var v = 0; for (j in 0 until 8) v = (v shl 1) or (if (bits[i * 8 + j]) 1 else 0); v }
        val all = addEcc(data, ver)

        val size = ver * 4 + 17
        val mod = Array(size) { BooleanArray(size) }
        val fn = Array(size) { BooleanArray(size) }
        fun setF(x: Int, y: Int, dark: Boolean) { mod[y][x] = dark; fn[y][x] = true }
        // Zamanlama, bulucu, hizalama, biçim (geçici), sürüm desenleri
        for (i in 0 until size) { setF(6, i, i % 2 == 0); setF(i, 6, i % 2 == 0) }
        fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val d = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)); val x = cx + dx; val y = cy + dy
                if (x in 0 until size && y in 0 until size) setF(x, y, d != 2 && d != 4)
            }
        }
        finder(3, 3); finder(size - 4, 3); finder(3, size - 4)
        val align = alignPositions(ver)
        for (i in align.indices) for (j in align.indices) {
            if ((i == 0 && j == 0) || (i == 0 && j == align.lastIndex) || (i == align.lastIndex && j == 0)) continue
            for (dy in -2..2) for (dx in -2..2) setF(align[i] + dx, align[j] + dy, maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1)
        }
        drawFormat(0, size, ::setF)
        if (ver >= 7) {
            var rem = ver; repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
            val vb = (ver shl 12) or rem
            for (i in 0 until 18) { val bit = (vb ushr i) and 1 != 0; val a = size - 11 + i % 3; val b = i / 3; setF(a, b, bit); setF(b, a, bit) }
        }
        // Veri modülleri (zikzak)
        var k = 0
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) for (j in 0..1) {
                val x = right - j; val up = ((right + 1) and 2) == 0; val y = if (up) size - 1 - vert else vert
                if (!fn[y][x] && k < all.size * 8) { mod[y][x] = ((all[k ushr 3] ushr (7 - (k and 7))) and 1) != 0; k++ }
            }
            right -= 2
        }
        // En düşük cezalı maske
        var best = 0; var bestPen = Int.MAX_VALUE
        for (m in 0 until 8) {
            applyMask(m, mod, fn); drawFormat(m, size, ::setF)
            val p = penalty(mod, size)
            if (p < bestPen) { bestPen = p; best = m }
            applyMask(m, mod, fn)
        }
        applyMask(best, mod, fn); drawFormat(best, size, ::setF)
        return QrMatrix(size, mod)
    }

    private fun alignPositions(ver: Int): IntArray {
        if (ver == 1) return IntArray(0)
        val na = ver / 7 + 2
        val step = (ver * 8 + na * 3 + 5) / (na * 4 - 4) * 2
        val r = IntArray(na); r[0] = 6
        var pos = ver * 4 + 17 - 7
        for (i in na - 1 downTo 1) { r[i] = pos; pos -= step }
        return r
    }

    private fun drawFormat(mask: Int, size: Int, setF: (Int, Int, Boolean) -> Unit) {
        val data = (FORMAT_BITS_L shl 3) or mask
        var rem = data; repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val b = ((data shl 10) or rem) xor 0x5412
        fun bit(i: Int) = (b ushr i) and 1 != 0
        for (i in 0..5) setF(8, i, bit(i))
        setF(8, 7, bit(6)); setF(8, 8, bit(7)); setF(7, 8, bit(8))
        for (i in 9 until 15) setF(14 - i, 8, bit(i))
        for (i in 0 until 8) setF(size - 1 - i, 8, bit(i))
        for (i in 8 until 15) setF(8, size - 15 + i, bit(i))
        setF(8, size - 8, true)
    }

    private fun applyMask(m: Int, mod: Array<BooleanArray>, fn: Array<BooleanArray>) {
        for (y in mod.indices) for (x in mod.indices) {
            if (fn[y][x]) continue
            val inv = when (m) {
                0 -> (x + y) % 2 == 0; 1 -> y % 2 == 0; 2 -> x % 3 == 0; 3 -> (x + y) % 3 == 0
                4 -> (x / 3 + y / 2) % 2 == 0; 5 -> x * y % 2 + x * y % 3 == 0
                6 -> (x * y % 2 + x * y % 3) % 2 == 0; else -> ((x + y) % 2 + x * y % 3) % 2 == 0
            }
            if (inv) mod[y][x] = !mod[y][x]
        }
    }

    /** Standart ceza puanı (art arda aynı renk, 2×2 bloklar, bulucuya benzeyen desen, koyu oranı) */
    private fun penalty(m: Array<BooleanArray>, n: Int): Int {
        var p = 0
        for (horiz in listOf(true, false)) for (a in 0 until n) {
            var run = 1
            for (b in 1 until n) {
                val cur = if (horiz) m[a][b] else m[b][a]; val prev = if (horiz) m[a][b - 1] else m[b - 1][a]
                if (cur == prev) { run++; if (run == 5) p += 3 else if (run > 5) p++ } else run = 1
            }
            for (b in 0..n - 7) {
                fun g(i: Int) = if (horiz) m[a][i] else m[i][a]
                if (g(b) && !g(b + 1) && g(b + 2) && g(b + 3) && g(b + 4) && !g(b + 5) && g(b + 6)) {
                    val before = (b - 4 until b).all { it < 0 || !g(it) }; val after = (b + 7 until b + 11).all { it >= n || !g(it) }
                    if (before || after) p += 40
                }
            }
        }
        for (y in 0 until n - 1) for (x in 0 until n - 1) { val c = m[y][x]; if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) p += 3 }
        val dark = m.sumOf { r -> r.count { it } }; val total = n * n
        val k = (kotlin.math.abs(dark * 20 - total * 10) + total - 1) / total - 1
        return p + maxOf(0, k) * 10
    }

    // ---- Reed–Solomon (GF(256), 0x11D) ----
    private fun mul(x: Int, y: Int): Int { var z = 0; for (i in 7 downTo 0) { z = (z shl 1) xor ((z ushr 7) * 0x11D); z = z xor (((y ushr i) and 1) * x) }; return z and 0xFF }
    private fun divisor(deg: Int): IntArray {
        val r = IntArray(deg); r[deg - 1] = 1; var root = 1
        for (i in 0 until deg) { for (j in 0 until deg) { r[j] = mul(r[j], root); if (j + 1 < deg) r[j] = r[j] xor r[j + 1] }; root = mul(root, 0x02) }
        return r
    }
    private fun remainder(data: IntArray, div: IntArray): IntArray {
        val r = IntArray(div.size)
        for (b in data) { val f = b xor r[0]; for (i in 0 until r.size - 1) r[i] = r[i + 1]; r[r.size - 1] = 0; for (i in r.indices) r[i] = r[i] xor mul(div[i], f) }
        return r
    }
    private fun addEcc(data: IntArray, ver: Int): IntArray {
        val nb = NUM_BLOCKS[ver]; val ecl = ECC_PER_BLOCK[ver]; val raw = rawModules(ver) / 8
        val numShort = nb - raw % nb; val shortLen = raw / nb
        val div = divisor(ecl)
        val blocks = ArrayList<IntArray>(); var k = 0
        for (i in 0 until nb) {
            val len = shortLen - ecl + (if (i < numShort) 0 else 1)
            val dat = data.copyOfRange(k, k + len); k += len
            val ecc = remainder(dat, div)
            blocks.add(if (i < numShort) dat + intArrayOf(0) + ecc else dat + ecc)
        }
        val out = ArrayList<Int>()
        for (i in blocks[0].indices) for (j in blocks.indices) if (i != shortLen - ecl || j >= numShort) out.add(blocks[j][i])
        return out.toIntArray()
    }
}
