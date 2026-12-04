package com.cepatolyesi.app

/** ZIP içindeki XML dosyaları (xlsx okumak için); deflate saf Kotlin ile açılır */
fun unzipTexts(bytes: ByteArray): Map<String, String>? = runCatching {
    java.util.zip.ZipOku.entries(bytes, { it.endsWith(".xml") || it.endsWith(".rels") }, java.util.zip.Inflate::raw)?.mapValues { it.value.decodeToString() }
}.getOrNull()
