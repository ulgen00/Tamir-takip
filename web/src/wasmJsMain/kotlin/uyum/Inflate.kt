@file:Suppress("PackageDirectoryMismatch")
package java.util.zip

/** Ham deflate (RFC 1951) açıcı, saf Kotlin (tarayıcıda zlib yok). xlsx içindeki XML dosyaları için yeterli hızda. */
object Inflate {
    private class Bits(val src: ByteArray) {
        var pos = 0; var bit = 0; var cnt = 0
        fun need(n: Int): Int {
            while (cnt < n) { if (pos >= src.size) throw IllegalStateException("Veri bitti"); bit = bit or ((src[pos++].toInt() and 0xff) shl cnt); cnt += 8 }
            val v = bit and ((1 shl n) - 1); bit = bit ushr n; cnt -= n; return v
        }
    }
    /** Huffman tablosu: uzunluk başına sayı ve sıralı semboller */
    private class Huff(lengths: IntArray, n: Int) {
        val count = IntArray(16); val sym = IntArray(n)
        init {
            for (i in 0 until n) count[lengths[i]]++
            count[0] = 0
            val offs = IntArray(16)
            for (i in 1 until 16) offs[i] = offs[i - 1] + count[i - 1]
            for (i in 0 until n) if (lengths[i] != 0) sym[offs[lengths[i]]++] = i
        }
    }
    private fun decode(b: Bits, h: Huff): Int {
        var code = 0; var first = 0; var index = 0
        for (len in 1 until 16) {
            code = code or b.need(1)
            val c = h.count[len]
            if (code - c < first) return h.sym[index + (code - first)]
            index += c; first += c; first = first shl 1; code = code shl 1
        }
        throw IllegalStateException("Geçersiz kod")
    }
    private val LBASE = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258)
    private val LEXT = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0)
    private val DBASE = intArrayOf(1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577)
    private val DEXT = intArrayOf(0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13)
    private val ORDER = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)
    private val fixedL by lazy { Huff(IntArray(288) { when { it < 144 -> 8; it < 256 -> 9; it < 280 -> 7; else -> 8 } }, 288) }
    private val fixedD by lazy { Huff(IntArray(30) { 5 }, 30) }

    /** size: açık boyut (biliniyorsa, yer ayırmak için) */
    fun raw(src: ByteArray, size: Int): ByteArray? = runCatching {
        var out = ByteArray(maxOf(size, 64)); var n = 0
        fun put(v: Int) { if (n == out.size) out = out.copyOf(out.size * 2); out[n++] = v.toByte() }
        val b = Bits(src)
        do {
            val last = b.need(1)
            val type = b.need(2)
            when (type) {
                0 -> {
                    b.bit = 0; b.cnt = 0
                    val len = (src[b.pos].toInt() and 0xff) or ((src[b.pos + 1].toInt() and 0xff) shl 8); b.pos += 4
                    repeat(len) { put(src[b.pos++].toInt()) }
                }
                1, 2 -> {
                    val (lh, dh) = if (type == 1) fixedL to fixedD else dynamic(b)
                    while (true) {
                        val s = decode(b, lh)
                        if (s < 256) put(s)
                        else if (s == 256) break
                        else {
                            val li = s - 257
                            val len = LBASE[li] + b.need(LEXT[li])
                            val di = decode(b, dh)
                            val dist = DBASE[di] + b.need(DEXT[di])
                            var from = n - dist
                            repeat(len) { put(out[from++].toInt()) }
                        }
                    }
                }
                else -> error("Geçersiz blok")
            }
        } while (last == 0)
        out.copyOf(n)
    }.getOrNull()

    private fun dynamic(b: Bits): Pair<Huff, Huff> {
        val hl = b.need(5) + 257; val hd = b.need(5) + 1; val hc = b.need(4) + 4
        val cl = IntArray(19); for (i in 0 until hc) cl[ORDER[i]] = b.need(3)
        val ch = Huff(cl, 19)
        val lens = IntArray(hl + hd); var i = 0
        while (i < hl + hd) {
            when (val s = decode(b, ch)) {
                in 0..15 -> lens[i++] = s
                16 -> { val p = lens[i - 1]; repeat(3 + b.need(2)) { lens[i++] = p } }
                17 -> repeat(3 + b.need(3)) { lens[i++] = 0 }
                else -> repeat(11 + b.need(7)) { lens[i++] = 0 }
            }
        }
        return Huff(lens.copyOfRange(0, hl), hl) to Huff(lens.copyOfRange(hl, hl + hd), hd)
    }
}
