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

/** Telefon alım-satım: al (kasaya gider), sat (kasaya gelir, kâr), satışı geri al, Özet, uyarılar */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class PhoneTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun field(i: Int) = rule.onAllNodes(hasSetTextAction())[i]
    private fun ok() { rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle() }

    @Test fun buySellUndo() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.store.fromJson("{}"); vm.store.save() }
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Alım-Satım").performClick()
        rule.onNodeWithText("Henüz telefon yok. Sağ alttaki + ile ilk alışı kaydedin.").assertExists()
        shot("70-alim-satim-bos")

        // Telefon al: zorunlu alanlar
        rule.onNodeWithContentDescription("Telefon al").performClick()
        rule.onNodeWithText("Alışı kaydet").performScrollTo().performClick()
        rule.onNodeWithText("Telefonun marka/modelini yazın.").assertExists(); ok()
        // Alanlar: 0 model, 1 IMEI, 2 özellikler, 3 alış fiyatı, 4 etiket fiyatı, 5 satan, 6 satanın telefonu, 7 TC, 8 not
        field(1).performTextInput("35601506")
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Samsung Galaxy Alpha")).fetchSemanticsNodes().isNotEmpty() }
        field(2).performTextInput("32 GB, beyaz")
        rule.onNodeWithText("İkinci el").performScrollTo().performClick()
        rule.onNodeWithText("İyi").performScrollTo().performClick()
        rule.onNodeWithText("Alışı kaydet").performScrollTo().performClick()
        rule.onNodeWithText("Alış fiyatını yazın.").assertExists(); ok()
        field(3).performTextInput("2000")
        rule.onNodeWithText("Alışı kaydet").performScrollTo().performClick()
        rule.onNodeWithText("Telefonu satan kişinin adını yazın.").assertExists(); ok()
        field(5).performTextInput("Mehmet Kaya")
        field(6).performTextInput("5551112233")
        rule.onNode(hasText("0555 111 22 33")).assertExists()
        field(7).performTextInput("123")
        rule.onNodeWithText("Alışı kaydet").performScrollTo().performClick()
        rule.onNodeWithText("TC kimlik numarası 11 haneli olmalı.").assertExists(); ok()
        field(7).performTextReplacement("12345678901")
        shot("71-telefon-al-formu")
        rule.onNodeWithText("Alışı kaydet").performScrollTo().performClick(); rule.waitForIdle()

        val p = vm.store.phones.single()
        assertEquals("Samsung Galaxy Alpha", p.model); assertEquals(2000.0, p.buyPrice, 0.0); assertEquals("İkinci el (İyi)", p.condition)
        assertEquals("12345678901", p.sellerId); assertTrue(!p.sold)
        assertEquals(listOf(Triple("out", 2000.0, CAT_PHONE_BUY)), vm.store.tx.map { Triple(it.type, it.amt, it.cat) })
        rule.onNodeWithText("Stokta 1").assertExists()
        shot("72-stokta")

        // Sat
        rule.onNodeWithText("Samsung Galaxy Alpha").performClick()
        rule.onNodeWithText("Sat").performScrollTo().performClick()
        // Satış alanları formun sonunda: satış fiyatı, alan kişi, alanın telefonu, garanti
        val n = rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
        field(n - 4).performTextInput("2750")
        rule.onNodeWithText("Kâr: 750 ₺").performScrollTo().assertExists()
        field(n - 3).performTextInput("Ayşe Demir")
        field(n - 1).performTextInput("3")
        shot("73-satis-formu")
        rule.onNodeWithText("Satışı kaydet").performScrollTo().performClick()
        rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        val s = vm.store.phones.single()
        assertTrue(s.sold); assertEquals(2750.0, s.salePrice, 0.0); assertEquals(750.0, s.profit, 0.0); assertEquals(3, s.warranty); assertEquals("Ayşe Demir", s.buyer)
        assertTrue(vm.store.tx.any { it.type == "in" && it.amt == 2750.0 && it.cat == CAT_PHONE_SALE && it.rid == s.id })
        rule.onNodeWithText("Stokta 0").assertExists()
        rule.onNodeWithText("Satıldı 1").performClick(); rule.waitForIdle()
        assertEquals(2, rule.onAllNodes(hasText("Kâr 750 ₺")).fetchSemanticsNodes().size)   // üstteki "Bu ay satış" + telefon kartı
        shot("74-satildi")

        // Özet
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Özet").performClick()
        rule.onNodeWithText("1 telefon satıldı").performScrollTo().assertExists()
        rule.onNodeWithText("Satış kârı 750 ₺").assertExists()
        shot("75-ozet-alim-satim")

        // Satışı geri al
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Alım-Satım").performClick()
        rule.onNodeWithText("Hepsi 1").performClick(); rule.onNodeWithText("Samsung Galaxy Alpha").performClick()
        rule.onNodeWithText("Satışı geri al").performScrollTo().performClick()
        rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        assertTrue(!vm.store.phones.single().sold)
        assertTrue(vm.store.tx.none { it.cat == CAT_PHONE_SALE })
        assertEquals(1, vm.store.tx.count { it.cat == CAT_PHONE_BUY })   // alış gideri kalır

        // Kayıt dosyası / yedek: telefonlar da yazılır ve geri okunur
        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals(vm.store.phones.toList(), s2.phones.toList())
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }

    @Test fun badEdvWarning() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.store.fromJson("{}")
            vm.store.upsertPhone(Phone("x1", "iPhone 11", "356015060194519", "", "", "2026-11-28", 5000.0, "Ali", "", "", "",
                Edv("356015060194519", "Kayıp/çalıntı bildirimi var", "kapali", "", "28/11/2026", "")))
        }
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Alım-Satım").performClick()
        rule.onNodeWithText("Kapalı").assertExists()          // kartta e-Devlet etiketi
        rule.onNodeWithText("iPhone 11").performClick()
        rule.onNodeWithText("• Çalıntı / kayıp bildirimi var").performScrollTo().assertExists()
        rule.onNodeWithText("Bu telefonu satmadan önce kontrol edin.").assertExists()
        shot("76-edevlet-uyari")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()

        // Kayıtlı görünen ama yenilenmiş / yurt dışı kaydı olan telefon: listede "Dikkat", satışta uyarı
        rule.runOnUiThread {
            vm.store.fromJson("{}")
            vm.store.upsertPhone(Phone("x2", "iPhone 12", "356015060194519", "", "", "2026-11-28", 9000.0, "Ali", "", "", "",
                Edv("356015060194519", "IMEI numarası Yurt Dışı (yolcu beraberi) kaydıyla kayıtlıdır", "kayitli", "Yenilenmiş Cihaz", "28/11/2026", ""), askPrice = 12000.0))
        }
        rule.waitForIdle()
        rule.onNodeWithText("Dikkat").assertExists()
        rule.onNodeWithText("iPhone 12").performClick()
        rule.onNodeWithText("• Yenilenmiş cihaz").performScrollTo().assertExists()
        rule.onNodeWithText("Sat").performScrollTo().performClick()
        rule.onNodeWithText("Dikkat: Yurt dışı kaydı (süresi dolunca kapanabilir), Yenilenmiş cihaz").performScrollTo().assertExists()
        shot("77-edevlet-satis-uyari")
        rule.onNodeWithText("Satışı kaydet").performScrollTo().performClick()
        rule.onNodeWithText("Dikkat, e-Devlet kaydında", substring = true).assertExists()
        rule.onNodeWithText("Vazgeç").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }

    @Test fun idPhotos() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        // Kimlik kartı fotoğrafına benzer resim (ön yüz)
        val bmp = android.graphics.Bitmap.createBitmap(856, 540, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(0xFFB3D4F5.toInt()) }
        val f = vm.photos.save(bmp)
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.store.fromJson("{}"); vm.updateFeatIdPhoto(true)
            vm.store.upsertPhone(Phone("k1", "iPhone 13", "", "", "", "2026-11-28", 15000.0, "Ayşe Öztürk", "", "10000000146", "", null, idFront = f))
        }
        // Kayıt dosyasında kimlik fotoğrafı da saklanır
        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals(f, s2.phones.single().idFront); assertEquals("", s2.phones.single().idBack)
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Alım-Satım").performClick()
        rule.onNodeWithText("iPhone 13").performClick()
        rule.onNodeWithText("Satanın kimliği").performScrollTo().assertExists()
        rule.onNodeWithText("Ön yüz").assertExists(); rule.onNodeWithText("Arka yüz").assertExists()
        rule.onNodeWithText("Kimliği yeniden çek").performScrollTo().assertExists()
        shot("78-kimlik-fotografi")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()

        // Ayarlardan kapatılınca alış formunda görünmez
        rule.runOnUiThread { vm.updateFeatIdPhoto(false) }
        rule.onNodeWithText("iPhone 13").performClick()
        rule.onNodeWithText("Satanın kimliği").assertDoesNotExist()
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        rule.runOnUiThread { vm.updateFeatIdPhoto(true); vm.store.fromJson("{}"); vm.store.save() }
    }

    /** Ayarlar > Bölümler: yalnızca teknik / yalnızca alım-satım / ikisi */
    /** Soldan menüdeki sekme sayısı */
    private fun tabs(t: String) = rule.onAllNodes(hasText(t) and androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab))
        .fetchSemanticsNodes().size

    private fun menu(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }

    @Test fun sectionModes() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}") }
        assertEquals(1, tabs("Alım-Satım")); assertEquals(1, tabs("Tamir"))
        menu("Ayarlar")
        // Bölümler satırı kapalı gelir, özette seçili bölüm yazar; dokununca seçenekler açılır
        rule.onNodeWithText("Yalnızca alım-satım").assertDoesNotExist()
        rule.onNodeWithText("Bölümler").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Yalnızca alım-satım").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodes(androidx.compose.ui.test.hasText("Yalnızca alım-satım")).fetchSemanticsNodes().size.let { assertEquals(2, it) }   // satırın özeti + seçenek
        assertEquals(ShopMode.SALES, vm.mode)
        shot("77-bolumler-ayar")
        assertEquals(0, tabs("Tamir"))
        // Ana sekme artık Alım-Satım: geri tuşu oraya döner
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle()
        rule.onNodeWithText("Telefon alım-satım").assertExists()
        rule.onNodeWithContentDescription("Telefon al").assertExists()
        shot("78-yalniz-alim-satim")
        // Kasa'da "Tamir" kategorisi çıkmaz, Özet'te açık işler kartı yok
        menu("Kasa"); rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Telefon satışı").assertExists(); rule.onNodeWithText("Tamir").assertDoesNotExist()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; rule.waitForIdle()
        menu("Özet"); rule.waitForIdle()
        rule.onNodeWithText("Açık işler").assertDoesNotExist(); rule.onNodeWithText("Telefon alım-satım").assertExists()

        rule.runOnUiThread { vm.updateMode(ShopMode.TECH) }; rule.waitForIdle()
        assertEquals(0, tabs("Alım-Satım")); assertEquals(1, tabs("Tamir"))
        rule.onNodeWithText("Açık işler").assertExists(); rule.onNodeWithText("Telefon alım-satım").assertDoesNotExist()
        rule.runOnUiThread { vm.updateMode(ShopMode.BOTH); vm.updateNav(NavMode.DRAWER) }; rule.waitForIdle()
        assertEquals(1, tabs("Alım-Satım"))
    }
}
