package com.cepatolyesi.app

import java.util.zip.ZipInputStream

/** ZIP içindeki XML dosyaları (xlsx okumak için); iPhone karşılığı ios/src/iosMain */
fun unzipTexts(bytes: ByteArray): Map<String, String>? = runCatching {
    val out = HashMap<String, String>()
    ZipInputStream(bytes.inputStream()).use { z ->
        while (true) {
            val e = z.nextEntry ?: break
            if (!e.isDirectory && (e.name.endsWith(".xml") || e.name.endsWith(".rels"))) out[e.name] = z.readBytes().decodeToString()
        }
    }
    out
}.getOrNull()
