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
}
