package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

/** Müşteriler: arama ve müşteri geçmişi; büyük imza alanının belgeye sığdırılması */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class CustomersTest {
    companion object { init { kurOverride = { Kur(50.93, 50.99, "harem", "", 0.0) } } }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun rep(id: String, date: String, name: String, phone: String, model: String, st: Int = 0) =
        Repair(id, date, name, phone, model, "Ekran", "", "", 1500.0, 0.0, st, null)
    private fun phone(id: String, model: String, seller: String, sellerPhone: String) =
        Phone(id, model, "356789104512347", "128 GB", "İkinci el", "2026-11-20", 9000.0, seller, sellerPhone, "", "", null)

    private fun seed(s: Store) {
        s.upsertRepair(rep("r1", "2026-11-01", "Ayşe Yılmaz", "0532 123 45 67", "iPhone 11", ST_DELIVERED))
        s.upsertRepair(rep("r2", "2026-12-03", "Ayşe", "+90 532 123 4567", "iPhone 13"))       // aynı numara, farklı yazım
        s.upsertRepair(rep("r3", "2026-12-01", "Mehmet Kaya", "05427654321", "Galaxy A54"))
        s.upsertPhone(phone("p1", "iPhone 12", "Ayşe Yılmaz", "05321234567"))
        s.upsertPhone(phone("p2", "Redmi Note 12", "Can", ""))                                // telefonsuz: adla
    }

    @Test fun grouping() {
        val s = Store(null); seed(s)
        val cs = s.customers()
        assertEquals(3, cs.size)
        val a = cs.first()                                   // son işlem en üstte (03.12)
        assertEquals("5321234567", a.key); assertEquals("Ayşe Yılmaz", a.name)
        assertEquals(listOf("r2", "r1"), a.repairs.map { it.id }); assertEquals(listOf("p1"), a.soldUs.map { it.id })
        assertEquals("ad:can", cs.last().key)
        assertTrue(customerMatchesAny(cs, "532 123"))
        assertEquals(listOf("Mehmet Kaya"), cs.filter { com.cepatolyesi.app.ui.customerMatches(it, "galaxy") }.map { it.name })
        assertEquals(listOf("Ayşe Yılmaz"), cs.filter { com.cepatolyesi.app.ui.customerMatches(it, "4512347") && it.repairs.isNotEmpty() }.map { it.name })
    }
    private fun customerMatchesAny(cs: List<Customer>, q: String) = cs.any { com.cepatolyesi.app.ui.customerMatches(it, q) }

    @Test fun fitSign() {
        // Büyük alandaki imza 1000×333 kutuya oranı korunarak, ortalanarak sığar
        val f = Receipt.fitSign(listOf(listOf(100f to 500f, 700f to 800f)))[0]
        assertEquals(313f, f[1].second - f[0].second, 0.5f); assertEquals(500f, (f[0].first + f[1].first) / 2, 0.5f)
        val wide = Receipt.fitSign(listOf(listOf(0f to 0f, 900f to 30f)))[0]
        assertEquals(20f, wide[0].first, 0.5f); assertEquals(980f, wide[1].first, 0.5f)
        assertTrue(f.all { it.second in 0f..333f })
        val tall = Receipt.fitSign(listOf(listOf(0f to 0f, 10f to 900f)))[0]
        assertTrue(tall.all { it.first in 0f..1000f && it.second in 9f..324f })
    }

    @Test fun searchAndHistory() {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); seed(vm.store) }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Müşteriler").performClick(); rule.waitForIdle()
        rule.onNodeWithText("3 müşteri").assertExists()
        shot("200-musteriler")
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("ayşe"); rule.waitForIdle()
        rule.onNodeWithText("1 sonuç").assertExists()
        rule.onNodeWithText("2 tamir · 1 telefon sattı").assertExists()
        rule.onNodeWithText("Ayşe Yılmaz").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tamirler").assertExists()
        rule.onNodeWithText("Bize sattığı telefonlar").performScrollTo().assertExists()
        rule.onNodeWithText("Toplam harcama: ${money(1500.0)}").assertExists()   // yalnızca teslim edilen tamir
        shot("201-musteri-gecmisi")
        // Geçmişteki tamire dokununca tamir kaydı açılır
        rule.onNodeWithText("iPhone 13").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("Cihaz detayı").fetchSemanticsNodes().isNotEmpty())
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
