package com.cepatolyesi.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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

/** Toplu silme: tamir, alım-satım ve stok listelerinde uzun basma / “Seç”, tümünü seç, onay */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class BulkDeleteTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm by lazy { androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java] }
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun menu(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
    private fun repair(id: String, name: String) = Repair(id, today(), name, "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null)
    private fun phone(id: String, model: String) = Phone(id, model, "", "128 GB", "İkinci el (İyi)", "2026-11-20", 9000.0, "Ali", "", "", "", null)

    @Test fun repairs() {
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}")
            vm.store.addStock(StockItem("s1", STOCK_PART, "Ekran", 5, 100.0, 0.0, 0, ""), false)
            vm.store.upsertRepair(repair("r1", "Ayşe").copy(parts = listOf(UsedPart("s1", "Ekran", 2, 100.0))))
            vm.store.upsertRepair(repair("r2", "Mehmet")); vm.store.upsertRepair(repair("r3", "Zeynep"))
        }
        rule.waitForIdle()
        assertEquals(3, vm.store.stock.single().qty)
        // Uzun basınca seçim açılır, o kart seçili gelir; dokununca diğeri de seçilir (form açılmaz)
        rule.onNodeWithText("Ayşe", substring = true).performTouchInput { longClick() }; rule.waitForIdle()
        assertTrue(has("1 seçili"))
        rule.onNodeWithText("Mehmet", substring = true).performClick(); rule.waitForIdle()
        assertTrue(has("2 seçili")); assertTrue(!has("Yeni cihaz") && !has("Kaydet"))
        shot("95-toplu-secim")
        rule.onNodeWithText("Sil").performClick(); rule.waitForIdle()
        assertTrue(has("2 cihaz kaydı silinsin mi?"))
        rule.onNode(hasText("Sil") and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick(); rule.waitForIdle()
        assertEquals(listOf("r3"), vm.store.repairs.map { it.id })
        assertEquals(5, vm.store.stock.single().qty)   // takılı parçalar stoğa döndü
        assertTrue(!has("seçili"))
        // “Seç” düğmesi ve Vazgeç
        rule.onNodeWithText("Seç").performClick(); rule.onNodeWithText("Tümünü seç").performClick(); rule.waitForIdle()
        assertTrue(has("1 seçili"))
        rule.onNodeWithText("Sil").performClick(); rule.onNodeWithText("Vazgeç").performClick(); rule.waitForIdle()
        assertEquals(1, vm.store.repairs.size)
        rule.onNodeWithContentDescription("Seçimi kapat").performClick(); rule.waitForIdle()
        assertTrue(!has("seçili"))
    }

    @Test fun phonesAndStock() {
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}")
            vm.store.upsertPhone(phone("t1", "iPhone 11")); vm.store.upsertPhone(phone("t2", "iPhone 12")); vm.store.upsertPhone(phone("t3", "Galaxy S21"))
            vm.store.addStock(StockItem("s1", STOCK_SALE, "Kılıf", 5, 50.0, 100.0, 0, ""), false)
            vm.store.addStock(StockItem("s2", STOCK_PART, "Batarya", 5, 50.0, 0.0, 0, ""), false)
        }
        menu("Alım-Satım")
        rule.onNodeWithText("Seç").performClick(); rule.onNodeWithText("Tümünü seç").performClick(); rule.waitForIdle()
        assertTrue(has("3 seçili"))
        rule.onNodeWithText("Galaxy S21").performClick(); rule.waitForIdle()   // seçimden çıkar
        rule.onNodeWithText("Sil").performClick()
        rule.onNode(hasText("Sil") and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick(); rule.waitForIdle()
        assertEquals(listOf("t3"), vm.store.phones.map { it.id })
        // Stok: ürün ve telefon birlikte
        menu("Stok")
        rule.onNodeWithText("Kılıf").performTouchInput { longClick() }; rule.waitForIdle()
        rule.onNodeWithText("Galaxy S21").performClick(); rule.waitForIdle()
        shot("96-stok-toplu-secim")
        rule.onNodeWithText("Sil").performClick()
        assertTrue(has("2 kayıt silinsin mi?"))
        rule.onNode(hasText("Sil") and androidx.compose.ui.test.hasAnyAncestor(androidx.compose.ui.test.isDialog())).performClick(); rule.waitForIdle()
        assertEquals(listOf("s2"), vm.store.stock.map { it.id }); assertTrue(vm.store.phones.isEmpty())
    }
}
