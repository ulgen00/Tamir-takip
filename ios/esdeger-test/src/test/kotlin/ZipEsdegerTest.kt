package esdeger

import org.junit.Assert.assertEquals
import org.junit.Test

/** iPhone'daki ZIP yazıcının çıktısı (Excel dosyası) Java'nın ZIP okuyucusuyla açılabilmeli */
class ZipEsdegerTest {
    @Test fun javaReadsIt() {
        val files = linkedMapOf("[Content_Types].xml" to "<Types/>", "xl/worksheets/sheet1.xml" to "<c>Müşteri ğüşıöç ₺</c>".repeat(500), "bos.txt" to "")
        val out = java.io.ByteArrayOutputStream()
        esdeger.zip.ZipOutputStream(out).use { z -> files.forEach { (n, t) -> z.putNextEntry(esdeger.zip.ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        val read = linkedMapOf<String, String>()
        java.util.zip.ZipInputStream(out.toByteArray().inputStream()).use { z ->
            while (true) { val e = z.nextEntry ?: break; read[e.name] = z.readBytes().decodeToString() }
        }
        assertEquals(files, read)
        // Merkez dizini de doğru (ZipFile onu okur, CRC'yi denetler)
        val f = java.io.File.createTempFile("esdeger", ".zip").apply { writeBytes(out.toByteArray()); deleteOnExit() }
        java.util.zip.ZipFile(f).use { zf -> assertEquals(files.keys.toList(), zf.entries().toList().map { it.name })
            zf.entries().toList().forEach { e -> assertEquals(files[e.name], zf.getInputStream(e).readBytes().decodeToString()); assertEquals(java.util.zip.CRC32().apply { update(files[e.name]!!.toByteArray()) }.value, e.crc) } }
    }

    /** iPhone'daki ZIP okuyucu, Java'nın sıkıştırarak (deflate) yazdığı xlsx'i aynen okumalı (açma işini burada Java'nın Inflater'ı yapar) */
    @Test fun readsJavaDeflate() {
        val files = linkedMapOf("[Content_Types].xml" to "<Types/>", "xl/sharedStrings.xml" to "<si><t>Apple iPhone 11 (İkinci El, Green)</t></si>".repeat(300),
            "xl/worksheets/sheet1.xml" to "<row><c r=\"A1\"><v>352918112175705</v></c></row>".repeat(400), "bos.xml" to "", "xl/media/a.png" to "png")
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { z ->
            files.forEach { (n, t) -> z.putNextEntry(java.util.zip.ZipEntry(n).apply { if (n == "bos.xml") { method = java.util.zip.ZipEntry.STORED; size = 0; crc = 0 } }); z.write(t.toByteArray()); z.closeEntry() }
            z.setComment("yorum")
        }
        val inflate = { src: ByteArray, size: Int -> java.util.zip.Inflater(true).run { setInput(src); val d = ByteArray(size); val n = inflate(d); end(); if (n == size) d else null } }
        val read = esdeger.zip.ZipOku.entries(out.toByteArray(), { it.endsWith(".xml") }, inflate)!!.mapValues { it.value.decodeToString() }
        assertEquals(files.filterKeys { it.endsWith(".xml") }, read)
        // Bozuk dosya: null (uygulama "okunamadı" der)
        assertEquals(null, esdeger.zip.ZipOku.entries(out.toByteArray().copyOf(100), { true }, inflate))
    }
}
