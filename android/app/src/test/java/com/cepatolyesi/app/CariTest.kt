package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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

/** Cari hesap: veresiye müşteri, toptancı borcu, kasaya işleme, veresiye teslim */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class CariTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun start(block: Store.() -> Unit = {}) {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.store.block() }
        rule.waitForIdle()
    }
    private fun go(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }

    @Test fun storeLogic() {
        val s = Store(null)
        val c = Cari("c1", CARI_SUPPLIER, "Ahmet Telekom")
        s.upsertCari(c)
        s.addCariMove(CariMove("m1", "c1", today(), CARI_DEBT, 5000.0, "Ekranlar"), true)
        assertTrue(s.tx.isEmpty())   // borç kasaya yazılmaz
        s.addCariMove(CariMove("m2", "c1", today(), CARI_PAY, 2000.0), true)
        assertEquals(3000.0, s.balance("c1"), 0.0)
        assertEquals("out", s.tx.single().type); assertEquals(cariTxId("m2"), s.tx.single().id)
        s.deleteCariMove("m2"); assertTrue(s.tx.isEmpty()); assertEquals(5000.0, s.balance("c1"), 0.0)
        // Veresiye teslim: kalan tutar müşterinin hesabına borç, kasaya gelir yazılmaz
        val r = Repair("r1", today(), "Ali Veli", "0532 111 22 33", "iPhone 13", "Ekran", "", "", 3000.0, 0.0, 2, null, deposit = 500.0)
        s.upsertRepair(r); s.deliver(r, credit = true)
        val cust = s.cari.single { it.kind == CARI_CUSTOMER }
        assertEquals("Ali Veli", cust.name); assertEquals(2500.0, s.balance(cust.id), 0.0)
        assertTrue(s.tx.none { it.rid == "r1" && it.type == "in" && it.amt == 2500.0 })
        // Aynı numarayla ikinci veresiye aynı hesaba
        val r2 = r.copy(id = "r2", deposit = 0.0, price = 1000.0, phone = "+90 532 111 2233"); s.upsertRepair(r2); s.deliver(r2, credit = true)
        assertEquals(1, s.cari.count { it.kind == CARI_CUSTOMER }); assertEquals(3500.0, s.balance(cust.id), 0.0)
        // JSON ve eşitleme
        val s2 = Store(null); s2.fromJson(s.toJson())
        assertEquals(s.cari.toList(), s2.cari.toList()); assertEquals(s.cariLog.toList(), s2.cariLog.toList())
        assertEquals(setOf("c1", cust.id), s.snapshot()["cari"]!!.keys)
        val s3 = Store(null); s3.applyRemote(s.snapshot().filterKeys { it.startsWith("cari") }.flatMap { (k, m) -> m.map { Triple(k, it.key, it.value as String?) } })
        assertEquals(3500.0, s3.balance(cust.id), 0.0)
    }

    @Test fun cariScreen() {
        start()
        go("Cari hesap")
        rule.onNodeWithText("Müşteriler (veresiye)").assertExists()
        rule.onNodeWithContentDescription("Cari hesap ekle").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Toptancı").performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Ahmet Telekom")
        rule.onNodeWithText("Kaydet").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Mal alındı (borç)").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Tutar (₺)")).performTextInput("4500")
        rule.onNodeWithText("Ekle").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Ödeme yap").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Tutar (₺)")).performTextInput("1500")
        rule.onNodeWithText("Kasaya gider olarak işle").assertExists()
        rule.onNodeWithText("Ekle").performClick(); rule.waitForIdle()
        shot("180-cari-hesap-detay")
        val c = vm.store.cari.single()
        assertEquals(CARI_SUPPLIER, c.kind); assertEquals(3000.0, vm.store.balance(c.id), 0.0)
        assertEquals("Toptancı ödemesi", vm.store.tx.single().cat)
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Toptancılar").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Ahmet Telekom").assertExists()
        assertTrue(rule.onAllNodes(hasText(money(3000.0))).fetchSemanticsNodes().size >= 2)   // toplam ve satır
        shot("181-cari-hesap")
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }

    @Test fun creditDelivery() {
        start { upsertRepair(Repair("r1", today(), "Ali", "05321234567", "iPhone 13", "Ekran", "", "", 2000.0, 0.0, 2, null)) }
        rule.onNodeWithText("Ali ·", substring = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("Veresiye teslim et").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        assertEquals(ST_DELIVERED, vm.store.repairs.single().st)
        assertEquals(2000.0, vm.store.balance(vm.store.cari.single().id), 0.0)
        rule.onNodeWithText("2.000 ₺ hesabınıza borç olarak yazıldı", substring = true).assertExists()
        rule.onNodeWithText("Gönderme").performClick(); rule.waitForIdle()
        go("Cari hesap")
        rule.onNodeWithText("Ali").performClick(); rule.waitForIdle()
        rule.onNodeWithText("WhatsApp ile hatırlat").performScrollTo().assertExists()
        rule.onNodeWithText("Tamir: iPhone 13", substring = true).assertExists()
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
