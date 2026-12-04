package java.util.zip

/**
 * ZIP okuyucu (xlsx dosyalarını açmak için): merkez dizinden dosya adları, boyutlar ve yerleri okunur.
 * Sıkıştırılmış (deflate) veriyi açma işi dışarıdan verilir: iPhone'da Apple'ın Compression kütüphanesi,
 * eşdeğerlik testinde Java'nın Inflater'ı. Desteklenen: sıkıştırmasız (0) ve deflate (8); ZIP64 yok.
 */
object ZipOku {
    private fun u16(b: ByteArray, i: Int) = (b[i].toInt() and 0xff) or ((b[i + 1].toInt() and 0xff) shl 8)
    private fun u32(b: ByteArray, i: Int) = u16(b, i).toLong() or (u16(b, i + 2).toLong() shl 16)

    /** ad -> içerik; okunamazsa null. inflate(sıkıştırılmış, açık boyut) ham deflate açar */
    fun entries(b: ByteArray, want: (String) -> Boolean, inflate: (ByteArray, Int) -> ByteArray?): Map<String, ByteArray>? {
        // Merkez dizinin sonu (PK\u0005\u0006): sondan geriye, yorum en çok 64 KB
        var eocd = -1
        var i = b.size - 22
        while (i >= 0 && i >= b.size - 22 - 65535) {
            if (b[i] == 0x50.toByte() && b[i + 1] == 0x4b.toByte() && b[i + 2] == 5.toByte() && b[i + 3] == 6.toByte()) { eocd = i; break }
            i--
        }
        if (eocd < 0) return null
        val count = u16(b, eocd + 10)
        var p = u32(b, eocd + 16).toInt()
        val out = LinkedHashMap<String, ByteArray>()
        repeat(count) {
            if (p + 46 > b.size || u32(b, p) != 0x02014b50L) return null
            val method = u16(b, p + 10)
            val csize = u32(b, p + 20).toInt(); val usize = u32(b, p + 24).toInt()
            val nlen = u16(b, p + 28); val elen = u16(b, p + 30); val clen = u16(b, p + 32)
            val local = u32(b, p + 42).toInt()
            val name = b.copyOfRange(p + 46, p + 46 + nlen).decodeToString()
            p += 46 + nlen + elen + clen
            if (!want(name) || name.endsWith("/")) return@repeat
            if (local + 30 > b.size || u32(b, local) != 0x04034b50L) return null
            val start = local + 30 + u16(b, local + 26) + u16(b, local + 28)
            if (start + csize > b.size) return null
            val data = b.copyOfRange(start, start + csize)
            out[name] = when (method) {
                0 -> data
                8 -> inflate(data, usize) ?: return null
                else -> return null
            }
        }
        return out
    }
}
