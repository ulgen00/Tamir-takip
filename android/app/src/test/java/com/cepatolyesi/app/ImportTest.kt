package com.cepatolyesi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ImportTest {
    /** Vanta'nın "Cihaz Envanteri" raporu biçiminde küçük bir xlsx */
    private fun vantaXlsx(): ByteArray {
        val strings = listOf("Merkez Şube Cihaz Envanteri Listesi", "Tarih: 3.12.2026 19:17:15", "Cihaz Adı", "QR/Barkod", "IMEI", "Durum",
            "Apple iPhone 11 (İkinci El, Green)", "-", "EKSİK", "Nokia 206 (Sıfır, Aaa)", "-Diğer Marka -Diğer Model (İkinci El, Beyaz)", "Samsung &amp; Co S21 (İkinci El, Mavi)")
        val sst = "<sst xmlns=\"x\">" + strings.joinToString("") { "<si><t>$it</t></si>" } + "</sst>"
        fun s(r: String, i: Int) = "<c r=\"$r\" t=\"s\"><v>$i</v></c>"
        val rows = listOf(
            "<row r=\"1\">${s("A1", 0)}</row>", "<row r=\"2\">${s("A2", 1)}</row>",
            "<row r=\"4\">${s("A4", 2)}${s("B4", 3)}${s("C4", 4)}${s("D4", 5)}</row>",
            "<row r=\"5\">${s("A5", 6)}${s("B5", 7)}<c r=\"C5\" t=\"inlineStr\"><is><t>352918112175705</t></is></c>${s("D5", 8)}</row>",
            "<row r=\"6\">${s("A6", 9)}${s("B6", 7)}<c r=\"C6\"><v>3.56702055115050E14</v></c>${s("D6", 8)}</row>",
            "<row r=\"7\">${s("A7", 10)}${s("B7", 7)}<c r=\"C7\" t=\"str\"><v>356015060194519</v></c>${s("D7", 8)}</row>",
            "<row r=\"8\">${s("A8", 6)}${s("B8", 7)}<c r=\"C8\" t=\"str\"><v>352918112175705</v></c>${s("D8", 8)}</row>",
            "<row r=\"9\">${s("A9", 11)}<c r=\"B9\" t=\"str\"><v>8690000</v></c><c r=\"C9\" t=\"str\"><v>359000000000001</v></c>${s("D9", 8)}</row>",
        )
        val files = mapOf(
            "xl/workbook.xml" to "<workbook><sheets><sheet name=\"Report\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>",
            "xl/_rels/workbook.xml.rels" to "<Relationships><Relationship Id=\"rId1\" Type=\"ws\" Target=\"worksheets/sheet1.xml\"/></Relationships>",
            "xl/sharedStrings.xml" to sst,
            "xl/worksheets/sheet1.xml" to "<worksheet><sheetData>${rows.joinToString("")}</sheetData></worksheet>",
        )
        val bo = ByteArrayOutputStream()
        ZipOutputStream(bo).use { z -> files.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return bo.toByteArray()
    }

    @Test fun vantaInventory() {
        val store = Store(null)
        store.upsertPhone(Phone("x", "iPhone 13", "359000000000001", "", "", "2026-11-01", 1.0, "", "", "", "", null))
        val p = PhoneImport.preview(PhoneImport.table(vantaXlsx())!!, store)!!
        assertEquals(3, p.phones.size); assertEquals(1, p.existing); assertEquals(1, p.repeated)
        val a = p.phones[0]
        assertEquals("Apple iPhone 11", a.model); assertEquals("352918112175705", a.imei); assertEquals("Green", a.specs)
        assertEquals("İkinci el", a.condition); assertEquals(0.0, a.buyPrice, 0.0)
        assertTrue(a.note, a.note.contains("Önceki programdaki adı: Apple iPhone 11 (İkinci El, Green)"))
        assertTrue("sayım durumu nota yazılmaz", !a.note.contains("EKSİK"))
        val b = p.phones[1]
        assertEquals("Nokia 206", b.model); assertEquals("356702055115050", b.imei); assertEquals("Sıfır", b.condition); assertEquals("Aaa", b.specs)
        assertEquals("", p.phones[2].model)   // "Diğer marka" -> IMEI'den bulunur
        assertTrue(p.columns.contains("Durum → alınmadı (sayım durumu)"))
        // Stoğa eklenir, kasaya bir şey yazılmaz
        store.importPhones(p.phones)
        assertEquals(4, store.phones.size); assertEquals(0, store.tx.size)
        // İkinci kez aktarınca hepsi zaten kayıtlı
        assertEquals(0, PhoneImport.preview(PhoneImport.table(vantaXlsx())!!, store)!!.phones.size)
    }

    @Test fun csvWithPricesAndDates() {
        val csv = "﻿Marka;Model;IMEI;Renk;Hafıza;Kondisyon;Alış Fiyatı;Alış Tarihi;Satıcı;Telefon;Raf\n" +
            "Samsung;Galaxy S21;356015060194519;Siyah;128 GB;2. El (Çok İyi);\"12.500,00\";05.11.2026;Ali Veli;0532 111 22 33;A3\n"
        val p = PhoneImport.preview(PhoneImport.table(csv.toByteArray())!!, Store(null))!!
        val x = p.phones.single()
        assertEquals("Samsung Galaxy S21", x.model); assertEquals("Siyah, 128 GB", x.specs); assertEquals("İkinci el (Çok iyi)", x.condition)
        assertEquals(12500.0, x.buyPrice, 0.0); assertEquals("2026-11-05", x.buyDate); assertEquals("Ali Veli", x.seller)
        assertEquals("05321112233", x.sellerPhone); assertEquals("Raf: A3", x.note)
    }

    @Test fun conditions() {
        assertEquals("İkinci el (İyi)", normCond("İyi"))          // eski kayıtlar
        assertEquals("İkinci el", normCond("İkinci El"))
        assertEquals("Sıfır", normCond("Sıfır"))
        assertEquals("İkinci el (Arızalı)", normCond("ikinci el (arızalı)"))
        assertEquals("Kutulu", normCond("Kutulu"))
        assertEquals("2026-12-03", PhoneImport.date("46359"))
        // Eski kayıt okunurken yeni biçime çevrilir
        val s = Store(null); s.upsertPhone(Phone("p", "A", "", "", "Çok iyi", "2026-11-01", 0.0, "", "", "", "", null))
        val t = Store(null); t.fromJson(s.toJson())
        assertEquals("İkinci el (Çok iyi)", t.phones.single().condition)
    }

    /** Gerçek bir dışa aktarma dosyasıyla elle deneme: VANTA_XLSX=/yol/dosya.xlsx */
    @Test fun realFileIfGiven() {
        val path = System.getenv("VANTA_XLSX") ?: return
        val p = PhoneImport.preview(PhoneImport.table(File(path).readBytes())!!, Store(null))
        assertNotNull(p)
        println("AKTARMA: ${p!!.phones.size} telefon, kayıtlı ${p.existing}, tekrar ${p.repeated}, boş ${p.empty}")
        p.columns.forEach { println("  $it") }
        p.phones.forEach { println("  ${it.model} | ${it.condition} | ${it.specs} | ${it.imei}") }
    }
}
