@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
package com.cepatolyesi.app

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.zlib.ZLIB_VERSION
import platform.zlib.Z_FINISH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2_
import platform.zlib.z_stream

/** Ham deflate'i açar (zlib, pencere -15: başlıksız); açık boyut ZIP'in merkez dizininden bilinir */
private fun inflateRaw(src: ByteArray, size: Int): ByteArray? {
    if (size == 0) return ByteArray(0)
    if (src.isEmpty()) return null
    val dst = ByteArray(size)
    return memScoped {
        val st = alloc<z_stream>()
        st.zalloc = null; st.zfree = null; st.opaque = null
        if (inflateInit2_(st.ptr, -15, ZLIB_VERSION, sizeOf<z_stream>().toInt()) != Z_OK) return@memScoped null
        val r = src.usePinned { s -> dst.usePinned { d ->
            st.next_in = s.addressOf(0).reinterpret(); st.avail_in = src.size.convert()
            st.next_out = d.addressOf(0).reinterpret(); st.avail_out = size.convert()
            inflate(st.ptr, Z_FINISH)
        } }
        inflateEnd(st.ptr)
        if (r == Z_STREAM_END) dst else null
    }
}

/** ZIP içindeki XML dosyaları (xlsx okumak için) */
fun unzipTexts(bytes: ByteArray): Map<String, String>? = runCatching {
    java.util.zip.ZipOku.entries(bytes, { it.endsWith(".xml") || it.endsWith(".rels") }, ::inflateRaw)?.mapValues { it.value.decodeToString() }
}.getOrNull()
