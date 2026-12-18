package com.cepatolyesi.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Silinen tamir ve telefon kayıtlarının kasa ve cari hareketleri de silinir; eskiden kalanlar Kasa'dan temizlenir */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class DeleteLinkedTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]

    @Test fun storeLogic() {
        val s = Store(null)
        // Ön ödemeli, dış servisli, veresiye teslim edilen tamir
        val r = Repair("r1", today(), "Ali Veli", "05321112233", "iPhone 13", "Ekran", "", "Toptancı", 3000.0, 800.0, 1, null, deposit = 500.0)
        s.upsertRepair(r); s.deliver(r, credit = true)
        // Nakit teslim edilen ikinci tamir
        val r2 = Repair("r2", today(), "Ayşe", "05330000000", "Galaxy", "Pil", "", "", 900.0, 300.0, 1, null)
        s.upsertRepair(r2); s.deliver(r2)
        // Alınıp satılan telefon, stoktan satılan aksesuar, elle kasa kaydı
        val p = Phone("p1", "iPhone 12", "353912110254781", "", "", today(), 10000.0, "Can", "", "", "", null)
        s.buyPhone(p, true); s.sellPhone(p, 12500.0, "Deniz", "", 0)
        s.addStock(StockItem("s1", STOCK_SALE, "Kılıf", 5, 50.0, 150.0), true); s.sellStock("s1", 1, 150.0)
        s.upsertTx(Tx("t1", "out", 400.0, "Kira", today(), "", null))
        val cust = s.cari.single()
        assertTrue(s.tx.any { it.rid == "r1" }); assertEquals(2500.0, s.balance(cust.id), 0.0)

        s.deleteRepair("r1")
        assertTrue(s.tx.none { it.rid == "r1" })                 // ön ödeme ve parça gideri
        assertEquals(0.0, s.balance(cust.id), 0.0)                // veresiye borcu
        assertTrue(s.tx.any { it.rid == "r2" })                   // diğer tamire dokunulmaz
        s.deletePhones(listOf("p1"))
        assertTrue(s.tx.none { it.rid == "p1" })                  // alış ve satış
        assertEquals(setOf("r2", "s1", null), s.tx.map { it.rid }.toSet())
        s.deleteStocks(listOf("s1"))
        assertTrue(s.tx.none { it.rid == "s1" })                  // ürün alışı ve satışı
        assertEquals(setOf("r2", null), s.tx.map { it.rid }.toSet())
        assertTrue(s.orphanTx().isEmpty() && s.orphanCari().isEmpty())

        // Bu sürümden önce silinmiş kayıtların kalıntıları: yalnızca tamir/telefon hareketleri temizlenir
        s.tx.add(Tx("o1", "in", 700.0, "Tamir", today(), "Eski - Mehmet", "eski-r"))
        s.tx.add(Tx("o2", "out", 200.0, CAT_PART, today(), "Eski", "eski-r"))
        s.tx.add(Tx("o3", "in", 9000.0, CAT_PHONE_SALE, today(), "Eski tel", "eski-p"))
        s.tx.add(Tx("k1", "out", 300.0, CAT_PART, today(), "3 × Ekran", "silinen-stok"))
        s.tx.add(Tx("k2", "in", 100.0, CAT_ACC_SALE, today(), "1 × Şarj", "silinen-stok"))
        s.cariLog.add(CariMove("om", cust.id, today(), CARI_DEBT, 1000.0, "Tamir: eski", "eski-r"))
        assertEquals(listOf("o1", "o2", "o3", "k1", "k2"), s.orphanTx().map { it.id }); assertEquals(1, s.orphanCari().size)
        s.cleanOrphans()
        assertTrue(s.orphanTx().isEmpty() && s.orphanCari().isEmpty())
        assertEquals(listOf("r2", null), s.tx.map { it.rid }.distinct())   // elle girilen kira ve canlı tamir kalır
        assertTrue(s.tx.any { it.id == "t1" })
        assertEquals(0.0, s.balance(cust.id), 0.0)
    }

    @Test fun cleanFromCashScreen() {
        rule.runOnUiThread {
            vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}")
            vm.store.upsertTx(Tx("o1", "in", 700.0, "Tamir", today(), "Eski - Mehmet", "eski-r"))
            vm.store.upsertTx(Tx("t1", "out", 400.0, "Kira", today(), "", null))
        }
        rule.waitForIdle()
        rule.onNodeWithTag("sekme:Kasa").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Silinmiş kayıtlardan kalan 1 hareket").assertExists()
        rule.onNodeWithText("Temizle").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Sil").performClick(); rule.waitForIdle()
        assertEquals(listOf("t1"), vm.store.tx.map { it.id })
        rule.onNodeWithText("Silinmiş kayıtlardan kalan 1 hareket").assertDoesNotExist()
    }
}
