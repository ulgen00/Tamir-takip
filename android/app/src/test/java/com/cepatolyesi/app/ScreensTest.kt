package com.cepatolyesi.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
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

/**
 * Uygulamayı bilgisayarda Android taklidiyle açıp gerçek bir kullanım akışını dener ve
 * her adımın ekran görüntüsünü app/build/ekranlar/ klasörüne kaydeder.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$name.png") }
    private fun field(i: Int) = rule.onAllNodes(hasSetTextAction())[i]

    @Test fun repairFlow() {
        // Önceki testlerden kalan kayıtları temizle
        androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java].let { v -> rule.runOnUiThread { v.store.fromJson("{}"); v.store.save() } }
        shot("01-tamir-bos")
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        shot("02-yeni-cihaz")

        // Zorunlu alanlar boşken kaydetme
        rule.onNodeWithText("Kaydet").performScrollTo().performClick()
        rule.onNodeWithText("Müşteri adını yazın.").assertExists()
        shot("03-zorunlu-alan-uyarisi")
        rule.onNodeWithText("Tamam").performClick()

        field(0).performTextInput("Ayşe Yılmaz")
        field(1).performTextInput("5321234567")
        rule.onNode(hasText("0532 123 45 67")).assertExists()   // başa 0 + boşluklu biçim
        field(3).performTextInput("35601506")                    // IMEI ilk 8 hane -> model
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Samsung Galaxy Alpha")).fetchSemanticsNodes().isNotEmpty() }
        shot("04-imei-model-doldu")

        rule.onNodeWithText("Kaydet").performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Ayşe Yılmaz · 0532 123 45 67").fetchSemanticsNodes().isNotEmpty() }
        shot("05-liste")
        val vm = rule.activity.let { androidx.lifecycle.ViewModelProvider(it)[AppViewModel::class.java] }
        assertEquals(1, vm.store.repairs.size)
        assertEquals("Samsung Galaxy Alpha", vm.store.repairs[0].model)

        // Teslim: kasaya gelir yazılır
        rule.onNodeWithText("Samsung Galaxy Alpha").performClick()
        shot("06-cihaz-detayi")
        rule.onNodeWithText("Teslim et ve tahsil et").performScrollTo().performClick()
        shot("07-teslim-onayi")
        rule.onNodeWithText("Evet").performClick()
        rule.waitForIdle()
        assertEquals(3, vm.store.repairs[0].st)
        rule.onNodeWithText("Cihaz teslim edildi").assertExists()   // WhatsApp teslim mesajı sorulur
        rule.onNodeWithText("Gönderme").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Cihaz teslim edildi").assertDoesNotExist()
    }

    @Test fun closeButtonClosesSheet() {
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        rule.onNodeWithText("Yeni cihaz").assertExists()
        rule.onNodeWithContentDescription("Kapat").performClick()
        rule.waitUntil(5_000) { rule.onAllNodes(hasText("Yeni cihaz")).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun newStatuses() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.store.fromJson("{}")
            vm.store.upsertRepair(Repair("p1", "2026-11-28", "Ali", "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null))
        }
        // Sıra: Hepsi, Bekliyor, Tamirde, Parça bekliyor, Hazır, Teslim edildi, İade
        rule.onNodeWithText("Parça bekliyor 0").assertExists()
        rule.onNodeWithText("iPhone 13").performClick()
        // Formdaki Durum kutusu (listedeki kartta da "Bekliyor" yazıyor)
        val statusBox = androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.EditableText)
        rule.onNode(hasText("Bekliyor") and statusBox).performScrollTo().performClick()
        shot("21-durum-listesi")
        rule.onNodeWithText("Teslim edildi").assertDoesNotExist()   // teslim yalnız "Teslim et" düğmeleriyle
        rule.onNodeWithText("Parça bekliyor").performClick()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(4, vm.store.repairs[0].st)
        rule.onNodeWithText("Parça bekliyor 1").assertExists()
        shot("22-parca-bekliyor")
        assertTrue(isOpen(4)); assertEquals("Parça bekliyor", LabelTemplate.fill("{durum}", vm.store.repairs[0]))

        // İade: kapanmış iş, teslim düğmesi yok
        rule.onNodeWithText("iPhone 13").performClick()
        rule.onNodeWithText("Teslim et ve tahsil et").assertExists()
        rule.onNode(hasText("Parça bekliyor") and statusBox).performScrollTo().performClick()
        rule.onNodeWithText("İade").performClick()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(5, vm.store.repairs[0].st); assertTrue(!isOpen(5))
        rule.onNodeWithText("iPhone 13").performClick()
        rule.onNodeWithText("Teslim et ve tahsil et").assertDoesNotExist()
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        // Özet: iade açık işlere sayılmaz
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Özet").performClick()
        rule.onNodeWithText("0 cihaz").assertExists()
        shot("23-ozet-durumlar")
        // Kayıt dosyasında sayı olarak saklanır, geri okunur
        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals(5, s2.repairs[0].st)
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }

    @Test fun backButton() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER) }
        fun back() { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle() }
        for (t in listOf("Alım-Satım", "Kasa", "Özet", "IMEI Sorgula", "Ayarlar")) {
            rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle()
            back()
            rule.onNodeWithText("Tamire gelen cihazlar").assertExists()   // Tamir'e döndü
            assertTrue("$t: uygulama kapanmamalı", !rule.activity.isFinishing)
        }
        // Menü açıkken geri: önce menü kapanır
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.waitForIdle()
        back(); assertTrue(!rule.activity.isFinishing)
        // Alt çubukta da aynı
        rule.runOnUiThread { vm.updateNav(NavMode.BOTTOM) }
        // Alt çubuktaki Kasa (kapalı menüde de bir Kasa var): ekranın altındaki
        val kasa = rule.onAllNodes(hasText("Kasa")).fetchSemanticsNodes().indexOfFirst { it.boundsInRoot.top > 1500f }
        rule.onAllNodes(hasText("Kasa"))[kasa].performClick(); rule.waitForIdle(); back()
        rule.onNodeWithText("Tamire gelen cihazlar").assertExists()
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER) }
        // Tamir'deyken geri: uygulamadan çıkar (ana ekran)
        back()
        assertTrue("Tamir'de geri uygulamayı kapatmalı", rule.activity.isFinishing)
    }

    @Test fun shopName() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateShopName("") }
        rule.onNodeWithText("Cihazio").assertExists()                  // varsayılan
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        field(0).performTextInput("Yıldız Telekom")
        rule.waitForIdle()
        assertEquals("Yıldız Telekom", vm.shopTitle)
        assertEquals(2, rule.onAllNodes(hasText("Yıldız Telekom")).fetchSemanticsNodes().size)   // sol üst + kutu
        shot("19-dukkan-adi")
        // Etikette de yeni ad
        assertEquals("Yıldız Telekom", com.cepatolyesi.app.LabelTemplate.fill("{dukkan}", com.cepatolyesi.app.ui.SAMPLE_REPAIR, vm.shopTitle))
        // Silinince varsayılana döner
        field(0).performTextReplacement("")
        rule.waitForIdle()
        assertEquals("Cihazio", vm.shopTitle)
    }

    @Test fun tabsAndSettings() {
        rule.onNodeWithContentDescription("Seçenekler").performClick()
        shot("10-menu")
        rule.onNodeWithText("Kasa").performClick(); shot("11-kasa")
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick(); shot("12-kasa-yeni-kayit")
        field(0).performTextInput("1500")
        rule.onNodeWithText("Kaydet").performClick(); rule.waitForIdle(); shot("13-kasa-kayitli")

        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Özet").performClick(); shot("14-ozet")
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("IMEI Sorgula").performClick(); shot("15-imei-sorgula")
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick(); shot("16-ayarlar")

        rule.onNodeWithText("Uygulama ayarları").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Alt çubuk").performScrollTo().performClick(); shot("17-alt-cubuk")
        rule.onNodeWithContentDescription("Koyu tema").performClick(); shot("18-koyu-tema")
    }

    @Test fun imeiEdevlet() {
        // Ayarlar testler arasında kalabildiği için soldan menüye al
        rule.runOnUiThread { androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java].updateNav(NavMode.DRAWER) }
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("IMEI Sorgula").performClick()
        field(0).performTextInput("356015060194519")
        // Gerçek e-Devlet sorgusu (Worker üzerinden). Olası sonuçlar: kayıt kartı, doğrulama kodu ekranı ya da anlık hata
        fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
        fun done() = has("e-Devlet IMEI kaydı") || has("e-Devlet doğrulama kodu istiyor") || has("Tekrar dene")
        rule.waitUntil(60_000) { done() }
        if (has("Tekrar dene")) { rule.onNodeWithText("Tekrar dene").performClick(); rule.waitUntil(60_000) { has("e-Devlet IMEI kaydı") || has("e-Devlet doğrulama kodu istiyor") } }
        shot("20-imei-edevlet")
        if (has("e-Devlet IMEI kaydı")) rule.onNodeWithText("Kapalı").assertExists()
        else rule.onNodeWithText("Gönder").assertExists()   // doğrulama kodu kutusu ve resmi
    }

    /** Alt çubukta basılı tutup sürükleyince sekmenin yeri değişir ve kaydedilir; menü de aynı sırayı kullanır */
    @Test fun reorderBottomTabs() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.BOTTOM); vm.updateMode(ShopMode.BOTH); vm.updateTabOrder(emptyList()); vm.store.fromJson("{}"); vm.updateFeatCari(false) }
        rule.waitForIdle()
        // Yalnızca alt çubuktaki sekmeler (menü satırları da sekme sayılır)
        fun tabsInBar() = rule.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab))
            .fetchSemanticsNodes().filter { it.boundsInRoot.top > 1800f }.sortedBy { it.boundsInRoot.left }.map { n -> n.config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString() }
        assertEquals(listOf("Tamir", "Al-Sat", "Müşteri", "Stok", "Kasa", "Özet", "IMEI", "Ayarlar"), tabsInBar())
        // "Stok"u basılı tut, iki sekme sağa sürükle
        val stok = rule.onAllNodes(hasText("Stok") and androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)).let { all ->
            all[all.fetchSemanticsNodes().indexOfFirst { it.boundsInRoot.top > 1800f }] }
        val w = stok.fetchSemanticsNode().size.width.toFloat()
        stok.performTouchInput {
            down(center); advanceEventTime(1000)          // basılı tut
            repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(w * 0.22f, 0f)); advanceEventTime(30) }
        }
        rule.waitForIdle(); shot("17-sekme-surukleniyor")
        stok.performTouchInput { up() }
        rule.waitForIdle()
        assertEquals(listOf("Tamir", "Al-Sat", "Müşteri", "Kasa", "Özet", "Stok", "IMEI", "Ayarlar"), tabsInBar())
        assertEquals(listOf("REPAIRS", "PHONES", "CUSTOMERS", "CASH", "SUM", "STOCK", "IMEI", "SETTINGS"), vm.tabOrder)
        shot("18-sekme-sirasi")
        // Varsayılan sıraya dön
        rule.runOnUiThread { vm.updateTabOrder(emptyList()) }; rule.waitForIdle()
        assertEquals(listOf("Tamir", "Al-Sat", "Müşteri", "Stok", "Kasa", "Özet", "IMEI", "Ayarlar"), tabsInBar())
        rule.runOnUiThread { vm.updateFeatCari(true); vm.updateTabOrder(emptyList()) }; rule.waitForIdle()
        assertEquals(listOf("Tamir", "Al-Sat", "Müşteri", "Stok", "Kasa", "Cari", "Özet", "IMEI", "Ayarlar"), tabsInBar())   // 9 sekme de sığar
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER) }   // sonraki testler soldan menüyle başlasın
    }
}
