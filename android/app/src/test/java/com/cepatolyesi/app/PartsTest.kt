package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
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

/** Tamirde stoktan parça: toptancı anahtarı, stoktan düşme, geri koyma, stok geçmişinde cihaz, teslimde çift gider yok */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class PartsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun field(i: Int) = rule.onAllNodes(hasSetTextAction())[i]
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()

    @Test fun partsFromStock() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}")
            vm.store.addStock(StockItem("e1", STOCK_PART, "iPhone 11 ekran", 3, 800.0), toCash = false)
            vm.store.addStock(StockItem("b1", STOCK_PART, "iPhone 11 batarya", 0, 300.0), toCash = false)
        }
        val ekran = { vm.store.stock.first { it.id == "e1" }.qty }

        // Yeni cihaz: önce toptancı açık
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        field(0).performTextInput("Ali Veli"); field(1).performTextInput("5321234567"); field(2).performTextInput("iPhone 11")
        field(5).performTextInput("2500")   // ücret
        rule.onNodeWithText("Parçanın alındığı toptancı").performScrollTo().assertExists()
        // Anahtarı kapat: stoktan seçim
        rule.onNodeWithText("Parça toptancıdan alındı").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(!has("Parçanın alındığı toptancı"))
        rule.onNodeWithText("Stoktan parça ekle").performScrollTo().performClick()
        assertTrue(!has("iPhone 11 batarya (0 adet)"))          // tükenmiş parça listede yok
        rule.onNodeWithText("iPhone 11 ekran (3 adet)").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("iPhone 11 ekran bir artır").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasText("1600") and hasSetTextAction()).assertExists()   // parça maliyeti kendiliğinden
        shot("101-stoktan-parca")
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        val r = vm.store.repairs.single()
        assertEquals(listOf(UsedPart("e1", "iPhone 11 ekran", 2, 800.0)), r.parts); assertEquals("", r.sup); assertEquals(1600.0, r.cost, 0.0)
        assertEquals(1, ekran())
        rule.onNodeWithText("Parça: iPhone 11 ekran ×2").assertExists()
        shot("102-kartta-parca")

        // Düzenle: 1 tane geri çıkar → stoğa döner
        rule.onNodeWithText("iPhone 11").performClick()
        rule.onNodeWithContentDescription("iPhone 11 ekran bir azalt").performScrollTo().performClick()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(2, ekran()); assertEquals(1, vm.store.repairs.single().parts.single().qty)

        // Teslim: gelir yazılır, stoktan parçanın gideri tekrar yazılmaz
        rule.onNodeWithText("iPhone 11").performClick()
        rule.onNodeWithText("Teslim et ve tahsil et").performScrollTo().performClick(); rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Gönderme").performClick(); rule.waitForIdle()
        assertEquals(listOf("in" to 2500.0), vm.store.tx.map { it.type to it.amt })
        assertEquals(2, ekran())

        // Stok geçmişi: hangi cihaza takıldığı
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Stok").performClick()
        rule.onNodeWithText("iPhone 11 ekran").performClick()
        rule.onNodeWithText("Takıldı: iPhone 11 · Ali Veli").performScrollTo().assertExists()
        assertEquals(listOf("ekle" to 3, "tak" to -2, "iade" to 1), vm.store.stockLog.filter { it.stockId == "e1" }.map { it.kind to it.delta })
        assertTrue(vm.store.stockLog.filter { it.kind == "tak" }.all { it.rid == r.id })
        shot("103-stok-gecmisi")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()

        // Kayıt dosyası/yedek
        val s2 = Store(null); s2.fromJson(vm.store.toJson())
        assertEquals(vm.store.repairs.toList(), s2.repairs.toList()); assertEquals(vm.store.stockLog.toList(), s2.stockLog.toList())

        // Cihaz silinince parça stoğa döner
        rule.runOnUiThread { vm.store.deleteRepair(r.id) }
        assertEquals(3, ekran()); assertEquals("iade", vm.store.stockLog.last().kind)
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
