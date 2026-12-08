package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** App Store ekran görüntüleri: 6,9 inç iPhone (1320×2868), örnek verilerle: ../app-store/ekranlar/ */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w440dp-h956dp-xxhdpi")
class AppStoreShotsTest {
    companion object { init { kurOverride = { Kur(50.93, 50.99, "harem", "", 50.80) } } }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("../../app-store/ekranlar/$n.png") }
    private fun go(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }

    @Test fun appStoreShots() {
        rule.runOnUiThread {
            storeSeed(vm); vm.updateNav(NavMode.DRAWER)
            // Müşteri geçmişi dolu görünsün: Ayşe Yılmaz'ın eski işleri
            val d = { n: Long -> LocalDate.now().minusDays(n).toString() }
            vm.store.upsertRepair(Repair("a6", d(40), "Ayşe Yılmaz", "05321234567", "iPhone 11", "Batarya değişimi", "", "", 1300.0, 600.0, ST_DELIVERED, null, warranty = 6, doneDate = d(39)))
            vm.store.upsertPhone(Phone("p4", "Samsung Galaxy A52", "352222111234567", "128 GB", "Temiz", d(70), 7200.0, "Ayşe Yılmaz", "05321234567", "", "", null, sold = true, saleDate = d(60), salePrice = 8600.0, buyer = "Kerem Öz"))
            // Günlük özet dolu görünsün: bugün teslim edilen tamir ve satılan telefon
            vm.store.upsertRepair(Repair("a7", d(3), "Burak Tan", "05331234567", "iPhone XR", "Ekran değişimi", "", "", 2400.0, 1100.0, ST_DELIVERED, null, warranty = 6, doneDate = d(0)))
            vm.store.upsertTx(Tx("t9", "in", 2400.0, "Tamir", d(0), "iPhone XR · Burak Tan", "a7"))
            vm.store.upsertPhone(Phone("p5", "iPhone 11 64 GB", "353333221234567", "64 GB · Siyah", "Pil %84", d(15), 9800.0, "Deniz Ak", "05341112233", "", "", null, sold = true, saleDate = d(0), salePrice = 12500.0, buyer = "Murat Can"))
            vm.store.upsertTx(Tx("t10", "in", 12500.0, "Telefon satışı", d(0), "iPhone 11 64 GB", null))
            vm.store.upsertTx(Tx("t11", "out", 350.0, "Parça", d(0), "Toptancı", null))
            // Apple inceleme (demo) hesabına yüklenecek aynı örnek kayıtlar: eşitleme biçiminde
            val ch = org.json.JSONArray()
            vm.store.snapshot().forEach { (c, m) -> m.forEach { (i, d) -> ch.put(org.json.JSONObject().put("c", c).put("i", i).put("d", d)) } }
            java.io.File("build/demo-kayitlar.json").writeText(ch.toString())
        }
        rule.waitForIdle()
        shot("1-tamir-listesi")
        rule.onNodeWithText("iPhone 13").performClick(); shot("2-tamir-kaydi")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        go("Alım-Satım"); shot("3-alim-satim")
        go("Müşteriler"); rule.onNodeWithText("Ayşe Yılmaz").performClick(); shot("4-musteri-gecmisi")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        go("Özet"); shot("5-ozet")
        go("Stok"); shot("6-stok")
        rule.runOnUiThread { vm.updateTheme(ThemeMode.DARK) }; go("Tamir")
        shot("7-koyu-tema")
        rule.runOnUiThread { vm.updateTheme(ThemeMode.AUTO) }
    }
}
