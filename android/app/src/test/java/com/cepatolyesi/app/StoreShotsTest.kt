package com.cepatolyesi.app

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Google Play ekran görüntüleri (1080×1920, 9:16) örnek verilerle: ../play-store/ekranlar/ */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xxhdpi")
class StoreShotsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("../../play-store/ekranlar/$n.png") }
    private fun d(days: Long) = LocalDate.now().minusDays(days).toString()
    private fun tab(t: String) = rule.onAllNodes(hasText(t) and androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab))[0].performClick()

    @Test fun storeShots() {
        rule.runOnUiThread {
            vm.updateNav(NavMode.BOTTOM); vm.updateMode(ShopMode.BOTH); vm.updateShopName("Yıldız Telekom")
            val s = vm.store; s.fromJson("{}")
            listOf(
                Repair("a1", d(0), "Ayşe Yılmaz", "05321234567", "iPhone 13", "Ekran kırık, dokunmatik çalışmıyor", "356789104512347", "", 4500.0, 2600.0, 1, null, lockType = "pin", lock = "1234", deposit = 1000.0),
                Repair("a2", d(1), "Mehmet Kaya", "05427654321", "Samsung Galaxy A54", "Şarj soketi değişimi", "", "", 900.0, 250.0, 3, null),
                Repair("a3", d(2), "Zeynep Arslan", "05051112233", "Xiaomi Redmi Note 12", "Batarya şişmiş", "", "", 1200.0, 500.0, 2, null),
                Repair("a4", d(5), "Can Demir", "05369998877", "iPhone 11", "Kamera camı", "", "", 750.0, 150.0, 0, null),
                Repair("a5", d(9), "Elif Şahin", "05443332211", "Huawei P30 Lite", "Suya düştü, açılmıyor", "", "", 1500.0, 0.0, 4, null, warranty = 3, doneDate = d(8)),
            ).forEach { s.upsertRepair(it) }
            s.upsertPhone(Phone("p1", "iPhone 12 128 GB", "353912110254781", "128 GB · Mavi", "Temiz, pil %88", d(3), 18500.0, "Ali Yurt", "05330001122", "", "", null, askPrice = 22500.0))
            s.upsertPhone(Phone("p2", "Samsung Galaxy S21", "352531112334455", "256 GB · Gri", "Kasada ufak çizik", d(6), 11000.0, "Hakan Öz", "05440002233", "", "", null, askPrice = 13900.0))
            s.upsertPhone(Phone("p3", "Redmi Note 11", "861234051234567", "128 GB", "Kutulu", d(12), 4800.0, "Selin Ak", "05050003344", "", "", null,
                sold = true, saleDate = d(2), salePrice = 6250.0, buyer = "Okan Er", buyerPhone = "05320004455", warranty = 3))
            listOf(
                StockItem("s1", STOCK_PART, "iPhone 13 ekran (OLED)", 3, 2600.0, 0.0, 2),
                StockItem("s2", STOCK_PART, "Samsung A54 şarj soketi", 6, 250.0, 0.0, 2),
                StockItem("s3", STOCK_PART, "iPhone 11 batarya", 1, 650.0, 0.0, 2),
                StockItem("s4", STOCK_SALE, "Şeffaf kılıf iPhone 13", 14, 60.0, 200.0, 5),
                StockItem("s5", STOCK_SALE, "20W hızlı şarj adaptörü", 8, 180.0, 450.0, 3),
            ).forEach { s.upsertStock(it) }
            listOf(
                Tx("t1", "in", 900.0, "Tamir", d(0), "Samsung Galaxy A54 · Mehmet Kaya", null),
                Tx("t2", "in", 6250.0, "Telefon satışı", d(2), "Redmi Note 11", null),
                Tx("t3", "out", 1800.0, "Parça", d(3), "Toptancı ödemesi", null),
                Tx("t4", "in", 400.0, "Aksesuar", d(1), "2 kılıf", null),
                Tx("t5", "in", 2400.0, "Tamir", d(4), "iPhone XR ekran · Burak Tan", null),
                Tx("t7", "in", 3200.0, "Tamir", d(6), "Galaxy S20 kasa · Derya Ay", null),
                Tx("t8", "out", 950.0, "Kira/fatura", d(5), "Elektrik", null),
                Tx("t6", "in", 1500.0, "Tamir", d(8), "Huawei P30 Lite · Elif Şahin", null),
            ).forEach { s.upsertTx(it) }
            // Web panelini tarayıcıda örnek verilerle denemek için (web/README)
            java.io.File("build/web-ornek.json").writeText(s.toJson())
        }
        rule.waitForIdle()
        shot("1-tamir-listesi")
        rule.onNodeWithText("iPhone 13").performClick(); shot("2-tamir-kaydi")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        tab("Al-Sat"); shot("3-alim-satim")
        tab("Stok"); shot("4-stok")
        tab("Özet"); shot("5-ozet")
        tab("IMEI"); rule.onNode(hasSetTextAction()).performTextInput("356015063215477")
        rule.waitUntil(15_000) { rule.onAllNodes(hasText("Samsung Galaxy Alpha", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        shot("6-imei")
    }
}
