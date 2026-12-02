package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Stok: parça ve satış ürünü ekleme, adet +/−, az kaldı uyarısı, ürün satışı (kasa), bölüm moduna göre görünüm */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class StockTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun ok() { rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle() }
    private fun menu(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
    /** Alttan açılan formdaki yazı alanları (ekrandaki arama kutusu hariç): 0 ad, 1 adet, 2 uyarı adedi, 3 alış, 4 satış, 5 not, (6 satılan adet, 7 birim fiyat) */
    private fun sf(i: Int) = rule.onAllNodes(hasSetTextAction())[i + 1]
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()

    @Test fun stockFlow() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}")
            vm.store.upsertPhone(Phone("t1", "iPhone 12", "", "128 GB", "İyi", "2026-11-20", 9000.0, "Ali", "", "", "", null))
        }
        menu("Stok")
        rule.onNodeWithText("iPhone 12").assertExists()   // stoktaki telefon satış ürünlerinde
        shot("80-stok-bos")

        // Tamir parçası ekle (kasaya gider)
        rule.onNodeWithContentDescription("Stoğa ekle").performClick()
        rule.onNode(hasText("Stoğa ekle") and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick()
        rule.onNodeWithText("Ürün adını yazın.").assertExists(); ok()
        sf(0).performTextInput("iPhone 11 ekran")
        sf(1).performTextReplacement("3"); sf(2).performTextInput("2"); sf(3).performTextReplacement("800")
        shot("81-stoga-ekle")
        rule.onNode(hasText("Stoğa ekle") and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick(); rule.waitForIdle()
        val part = vm.store.stock.single()
        assertEquals(StockItem(part.id, STOCK_PART, "iPhone 11 ekran", 3, 800.0, 0.0, 2, ""), part)
        assertEquals(listOf(Triple("out", 2400.0, CAT_PART)), vm.store.tx.map { Triple(it.type, it.amt, it.cat) })
        assertTrue(!has("Az kaldı"))
        rule.onNodeWithContentDescription("iPhone 11 ekran bir azalt").performClick(); rule.waitForIdle()
        assertEquals(2, vm.store.stock.single().qty); assertTrue(has("Az kaldı"))

        // Satış ürünü ekle (kasaya yazmadan), sonra 2 adet sat
        rule.onNodeWithContentDescription("Stoğa ekle").performClick()
        rule.onNodeWithText("Satış ürünü").performClick()
        sf(0).performTextInput("Şarj adaptörü 20W"); sf(1).performTextReplacement("5"); sf(3).performTextReplacement("100"); sf(4).performTextReplacement("250")
        rule.onNode(androidx.compose.ui.test.isToggleable()).performScrollTo().performClick()
        rule.onNode(hasText("Stoğa ekle") and androidx.compose.ui.test.hasClickAction()).performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(1, vm.store.tx.size)
        rule.onNodeWithText("Şarj adaptörü 20W").performClick()
        rule.onNodeWithText("Sat").performScrollTo().performClick()
        sf(7).performTextReplacement("2")   // 6: barkod
        rule.onNodeWithText("Toplam 500 ₺").performScrollTo().assertExists()
        shot("82-urun-sat")
        rule.onNodeWithText("Satışı kaydet").performScrollTo().performClick(); rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        assertEquals(3, vm.store.stock.first { it.kind == STOCK_SALE }.qty)
        assertTrue(vm.store.tx.any { it.type == "in" && it.amt == 500.0 && it.cat == CAT_ACC_SALE })
        // üst kart + süzgeç + bölüm başlığı
        assertEquals(3, rule.onAllNodes(hasText("Tamir parçaları")).fetchSemanticsNodes().size); assertEquals(3, rule.onAllNodes(hasText("Satış ürünleri")).fetchSemanticsNodes().size)
        shot("83-stok-ikisi")

        // Azalanlar süzgeci
        rule.onNodeWithText("Azalanlar 1").performClick(); rule.waitForIdle()
        assertTrue(has("iPhone 11 ekran")); assertTrue(!has("Şarj adaptörü 20W")); assertTrue(!has("iPhone 12"))
        rule.onNodeWithText("Hepsi").performClick(); rule.waitForIdle()

        // Yalnızca teknik servis: sadece parçalar
        rule.runOnUiThread { vm.updateMode(ShopMode.TECH) }; rule.waitForIdle()
        assertTrue(has("iPhone 11 ekran")); assertTrue(!has("Şarj adaptörü 20W")); assertTrue(!has("iPhone 12")); assertTrue(!has("Satış ürünleri"))
        shot("84-stok-teknik")
        // Yalnızca alım-satım: sadece satış ürünleri ve telefonlar
        rule.runOnUiThread { vm.updateMode(ShopMode.SALES) }; rule.waitForIdle()
        assertTrue(!has("iPhone 11 ekran")); assertTrue(has("Şarj adaptörü 20W")); assertTrue(has("iPhone 12"))
        shot("85-stok-satis")

        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals(vm.store.stock.toList(), s2.stock.toList())
        rule.runOnUiThread { vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.store.save() }
    }
}
