package com.cepatolyesi.app

import android.content.Intent
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.cepatolyesi.app.ui.stockForCode
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipInputStream

/** Fiyat listesi, hatırlatmalar, raporlar, Excel, stok sayımı */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ExtrasTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    /** FileProvider kökleri JVM boyunca önbellekte; her testin önbellek klasörü farklı olduğundan temizlenir */
    @org.junit.Before fun resetFileProvider() {
        runCatching { androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.let { (it.get(null) as MutableMap<*, *>).clear() } }
    }
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun start(block: Store.() -> Unit = {}) {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.store.block() }
        rule.waitForIdle()
    }
    private fun go(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
    private fun rep(id: String, name: String, st: Int = 0) = Repair(id, today(), name, "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, st, null)
    private fun clean() = rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }

    @Test fun priceList() {
        val l = listOf(PriceItem("1", "iPhone 13", "Ekran değişimi", 4500.0), PriceItem("2", "", "Ekran değişimi", 2000.0),
            PriceItem("3", "", "Yazılım", 500.0), PriceItem("4", "iPhone 13 Pro", "Batarya", 2500.0), PriceItem("5", "Samsung", "Batarya", 1500.0))
        val p = pricesFor(l, "iphone 13")
        assertEquals(listOf("1", "3"), p.map { it.id })   // modele özel ekran fiyatı genelin yerine geçer
        assertEquals(listOf("4", "1", "3").toSet(), pricesFor(l, "iPhone 13 Pro").map { it.id }.toSet())
        assertTrue(pricesFor(l, "").isEmpty())
        // Ayarlardan ekle, formda öneri olarak çık
        start()
        go("Ayarlar")
        rule.onNodeWithText("Fiyat listesi").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Model (ör. iPhone 13)")).performScrollTo().performTextInput("iPhone 13")
        rule.onNode(hasSetTextAction() and hasText("İş (ör. Ekran değişimi)")).performTextInput("Ekran değişimi")
        rule.onNode(hasSetTextAction() and hasText("Ücret (₺)")).performTextInput("4500")
        rule.onNodeWithText("Listeye ekle").performClick(); rule.waitForIdle()
        assertEquals(PriceItem(vm.store.prices.single().id, "iPhone 13", "Ekran değişimi", 4500.0), vm.store.prices.single())
        shot("190-fiyat-listesi")
        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals(vm.store.prices.toList(), s2.prices.toList())
        assertTrue(vm.store.snapshot()["prices"]!!.isNotEmpty())
        go("Tamir")
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Örn. Samsung A54")).performTextInput("iPhone 13")
        rule.onNodeWithText("Ekran değişimi · ${money(4500.0)}").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText("4500")).fetchSemanticsNodes().isNotEmpty())
        shot("191-fiyat-onerisi")
        clean()
    }

    @Test fun reminders() {
        val old = LocalDate.now().minusDays(9).toString()
        val done = LocalDate.now().minusMonths(3).plusDays(3).toString()   // 3 aylık garanti 3 gün sonra biter
        start {
            repairs.add(rep("r1", "Ali Yılmaz", 2).copy(stDate = old))
            repairs.add(rep("r2", "Veli", 3).copy(doneDate = done, warranty = 3, stDate = done))
            repairs.add(rep("r3", "Ayşe", 3).copy(doneDate = LocalDate.now().minusMonths(1).toString(), warranty = 6))
        }
        rule.onNodeWithText("1 cihazın garantisi 7 gün içinde bitiyor").assertExists()
        rule.onNodeWithText("1 cihaz hazır, 7 günden uzun süredir teslim alınmadı").performClick(); rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText("9 gündür hazır")).fetchSemanticsNodes().isNotEmpty())
        shot("192-hatirlatma")
        rule.onNodeWithText("Hatırlat").performClick(); rule.waitForIdle()
        val i = shadowOf(rule.activity).nextStartedActivity
        assertTrue(i.data.toString().contains("wa.me/905321234567"))
        assertTrue(Intent.ACTION_VIEW == i.action && android.net.Uri.decode(i.data.toString()).contains("iPhone 13 cihazınız 9 gündür hazır"))
        rule.onNodeWithText("1 cihazın garantisi 7 gün içinde bitiyor").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Hatırlat").performClick(); rule.waitForIdle()
        assertTrue(android.net.Uri.decode(shadowOf(rule.activity).nextStartedActivity.data.toString()).contains("garantisi ${dfmt(LocalDate.now().plusDays(3).toString())} tarihinde bitiyor"))
        clean()
    }

    @Test fun reportsAndExcel() {
        val prev = java.time.YearMonth.now().minusMonths(1).atDay(5).toString()
        start {
            repairs.add(rep("r1", "Ali", 3).copy(changed = listOf("Ekran", "Batarya"), doneDate = today(), cost = 500.0, by = "Mehmet"))
            repairs.add(rep("r2", "Can", 3).copy(changed = listOf("Ekran"), doneDate = today(), by = "Mehmet"))
            tx.add(Tx("t1", "in", 3000.0, "Tamir", today(), "", null)); tx.add(Tx("t2", "in", 1000.0, "Tamir", prev, "", null))
            stock.add(StockItem("s1", STOCK_PART, "iPhone 13 ekran", 3, 1200.0, barcode = "8691234567890"))
            cari.add(Cari("c1", CARI_SUPPLIER, "Ahmet Telekom")); cariLog.add(CariMove("m1", "c1", today(), CARI_DEBT, 900.0))
        }
        go("Özet")
        val list = rule.onNode(androidx.compose.ui.test.hasScrollToNodeAction())
        list.performScrollToNode(hasText("En çok değişen parçalar"))
        rule.onNodeWithText("2 adet").assertExists()   // Ekran
        list.performScrollToNode(hasText("Geçen aya göre"))
        assertEquals(2, rule.onAllNodes(hasText("+%200")).fetchSemanticsNodes().size)   // gelir ve net kâr
        shot("193-raporlar")
        // Excel dosyası: sayfalar ve hücreler
        val bytes = Xlsx.export(vm.store)
        val files = mutableMapOf<String, String>()
        ZipInputStream(bytes.inputStream()).use { z -> generateSequence { z.nextEntry }.forEach { e -> files[e.name] = z.readBytes().decodeToString() } }
        assertTrue(files.keys.containsAll(listOf("[Content_Types].xml", "xl/workbook.xml", "xl/styles.xml", "xl/worksheets/sheet1.xml")))
        listOf("Tamirler", "Kasa", "Stok", "Telefonlar", "Cari hesap").forEach { assertTrue(it, files["xl/workbook.xml"]!!.contains("name=\"$it\"")) }
        assertTrue(files["xl/worksheets/sheet1.xml"]!!.contains("Ekran, Batarya"))
        assertTrue(files["xl/worksheets/sheet3.xml"]!!.contains("8691234567890") && files["xl/worksheets/sheet3.xml"]!!.contains("<v>3600.0</v>"))
        assertTrue(files["xl/worksheets/sheet5.xml"]!!.contains("<v>900.0</v>"))
        assertEquals("AA", Xlsx.col(26)); assertEquals("Z", Xlsx.col(25))
        File("build/ekranlar").mkdirs(); File("build/ekranlar/cihazio.xlsx").writeBytes(bytes)
        // Ayarlardan paylaşılır
        go("Ayarlar")
        rule.onNodeWithText("Excel dosyası oluştur").performScrollTo().performClick(); rule.waitForIdle()
        val inner = shadowOf(rule.activity).nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", inner.type)
        clean()
    }

    @Test fun stockCount() {
        val items = listOf(StockItem("s1", STOCK_PART, "Ekran", 3, 1000.0, barcode = "869111"), StockItem("s2", STOCK_PART, "Batarya", 5, 400.0))
        assertEquals("s1", stockForCode(items, " 869111 ")?.id); assertEquals("s2", stockForCode(items, "s2")?.id); assertNull(stockForCode(items, "x"))
        start { stock.addAll(items); stock.add(StockItem("s3", STOCK_SALE, "Kılıf", 10, 50.0)) }
        go("Stok")
        rule.onNodeWithText("Stok sayımı").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Ekran azalt").performClick()                       // sayılmamış: 0
        rule.onNodeWithContentDescription("Ekran artır").performClick()                       // 1
        repeat(6) { rule.onNodeWithContentDescription("Batarya artır").performClick() }     // 6
        rule.onAllNodesWithText("Tamam")[0].performClick()                                     // Kılıf: sistemdeki kadar (10)
        shot("194-stok-sayimi")
        rule.onNodeWithText("Sayımı bitir").performClick(); rule.waitForIdle()
        rule.onNodeWithText("3 kalem sayıldı, 2 kalemde fark var").assertExists()
        rule.onNodeWithText("Değer farkı: ${money(-1600.0)}").assertExists()
        shot("195-sayim-farklari")
        rule.onNodeWithText("Farkları stoğa işle").performClick(); rule.waitForIdle()
        rule.onNodeWithText("2 kalemin adedi sayıma göre düzeltildi.").assertExists()
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        assertEquals(listOf(1, 6, 10), listOf("s1", "s2", "s3").map { id -> vm.store.stock.single { it.id == id }.qty })
        assertEquals(listOf(-2, 1), vm.store.stockLog.filter { it.kind == "sayim" }.sortedBy { it.stockId }.map { it.delta })
        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals("869111", s2.stock.single { it.id == "s1" }.barcode)
        assertNotNull(vm.store.stock.single { it.id == "s1" })
        clean()
    }
}
