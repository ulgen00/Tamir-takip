package com.cepatolyesi.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/** WhatsApp, müşteri geçmişi, ön ödeme, garanti, bekleyen iş uyarıları, raporlar, fotoğraflar */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class FeaturesTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun field(i: Int) = rule.onAllNodes(hasSetTextAction())[i]
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun repair(id: String, name: String, phone: String = "05321234567", issue: String = "Ekran değişimi") =
        Repair(id, today(), name, phone, "iPhone 13", issue, "", "", 1500.0, 0.0, 0, null)
    private fun start(block: Store.() -> Unit = {}) {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.store.block() }
        rule.waitForIdle()
    }
    private fun lastIntent(): Intent? = shadowOf(rule.activity).nextStartedActivity

    @Test fun whatsappMessages() {
        assertEquals("905321234567", WhatsApp.number("0532 123 45 67"))
        assertEquals("905321234567", WhatsApp.number("+90 532 123 4567"))
        assertEquals("905321234567", WhatsApp.number("5321234567"))
        assertNull(WhatsApp.number("12345"))
        val r = repair("ab12cd34", "Ali Veli").copy(deposit = 500.0)
        val m = WhatsApp.messages(r, "Cihazio").toMap()
        assertEquals("Merhaba Ali, iPhone 13 cihazınız hazır. Ödenecek tutar: 1.000 ₺ (ön ödeme düşüldü). Teslim almak için bekliyoruz. Kayıt no: AB12CD34 – Cihazio".replace("AB12CD34", LabelPrinter.jobNo(r.id)), m["Cihazınız hazır"])
        assertTrue(m["Teslim alındı"]!!.contains("Alınan ön ödeme: 500 ₺"))
        assertTrue(m["Fiyat teklifi"]!!.contains("tamir ücreti 1.500 ₺"))
        // Değişen parçalar "Cihazınız hazır" mesajında ve etikette; özellik kapalıyken mesajda yazmaz
        val rc = r.copy(changed = listOf("Ekran", "Batarya"))
        assertTrue(WhatsApp.messages(rc, "Cihazio").last().second.startsWith("Merhaba Ali, iPhone 13 cihazınız hazır. Değişen parçalar: Ekran, Batarya. Ödenecek tutar"))
        assertTrue(!WhatsApp.messages(rc, "Cihazio", showChanged = false).last().second.contains("Değişen"))
        // Durum bağlantısı: "Teslim alındı" ve "Fiyat teklifi" mesajlarında, kod JSON'da korunur
        val pub = newPub()
        assertTrue(Regex("^[0-9a-f]{20}$").matches(pub))
        val withLink = WhatsApp.messages(rc.copy(pub = pub), "Cihazio", statusUrl = statusUrl(pub)).toMap()
        assertTrue(withLink["Teslim alındı"]!!.contains("https://cihazio.com/d/$pub"))
        assertTrue(withLink["Fiyat teklifi"]!!.contains("https://cihazio.com/d/$pub"))
        assertTrue(!m["Teslim alındı"]!!.contains("cihazio.com/d/"))
        with(Store.Companion) { assertEquals(pub, repairOf(rc.copy(pub = pub).toJson()).pub); assertEquals("", repairOf(rc.copy(pub = "<script>").toJson()).pub) }
        assertEquals("Değişen: Ekran, Batarya", LabelTemplate.fill("Değişen: {degisen}", rc))
    }

    @Test fun repairFlow() {
        start { upsertRepair(repair("h1", "Ayşe Yılmaz", issue = "Batarya")) }
        // Yeni kayıt: aynı numara → geçmiş ve ad kendiliğinden
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        field(1).performTextInput("5321234567")
        rule.waitForIdle()
        rule.onNodeWithText("Bu numarayla 1 önceki kayıt").assertExists()
        assertTrue(has("Ayşe Yılmaz"))
        field(2).performTextInput("iPhone 13")
        // Alanlar: 0 ad, 1 telefon, 2 model, 3 IMEI, 4 arıza, 5 ücret, 6 parça maliyeti, 7 ön ödeme, 8 garanti
        field(5).performTextInput("2000"); field(7).performTextInput("500"); field(8).performTextInput("3")
        rule.onNodeWithText("Ön ödeme kasaya hemen gelir olarak yazılır; teslimde kalan 1.500 ₺ tahsil edilir.").performScrollTo().assertExists()
        shot("150-on-odeme-gecmis")
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        val r = vm.store.repairs.first { it.id != "h1" }
        assertEquals(500.0, r.deposit, 0.0); assertEquals(3, r.warranty); assertEquals(today(), r.stDate)
        assertEquals(listOf(500.0), vm.store.tx.filter { it.id == depositTxId(r.id) }.map { it.amt })
        rule.onNodeWithText("Ön ödeme 500 ₺ · Kalan 1.500 ₺").assertExists()
        rule.runOnUiThread { vm.store.deleteRepair("h1") }; rule.waitForIdle()   // listede yalnızca yeni kayıt kalsın

        // Hazır yapınca WhatsApp sorusu
        rule.onNodeWithText("Ayşe Yılmaz · 0532 123 45 67").performClick()
        rule.onNode(hasText("Bekliyor") and androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.EditableText)).performScrollTo().performClick()
        rule.onNodeWithText("Hazır").performClick()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick()
        rule.onNodeWithText("Cihaz hazır. Müşteriye WhatsApp ile haber verilsin mi?").assertExists()
        rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        val wa = lastIntent()!!
        assertEquals(Intent.ACTION_VIEW, wa.action)
        assertTrue(wa.dataString!!.startsWith("https://wa.me/905321234567?text=Merhaba%20Ay%C5%9Fe"))

        // WhatsApp menüsü
        val id = vm.store.repairs.first { it.st == 2 }.id
        rule.onNodeWithText("2 gündür hazır").assertDoesNotExist()
        rule.onNodeWithText("Ayşe Yılmaz · 0532 123 45 67").performClick()
        rule.onNodeWithText("WhatsApp").performScrollTo().performClick(); rule.waitForIdle()
        shot("151-whatsapp-menu")
        rule.onNodeWithText("Fiyat teklifi").performClick(); rule.waitForIdle()
        assertTrue(lastIntent()!!.dataString!!.contains("tamir%20%C3%BCcreti%20"))

        // Teslim: ön ödeme düşülür, garanti başlar
        rule.onNodeWithText("Teslim et ve tahsil et").performScrollTo().performClick()
        rule.onNodeWithText("Ön ödeme (500 ₺) düşülerek 1.500 ₺ tahsil edilip kasaya gelir olarak eklensin mi?").assertExists()
        rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        val d = vm.store.repairs.first { it.id == id }
        assertEquals(today(), d.doneDate); assertEquals(LocalDate.now().plusMonths(3).toString(), d.warrantyUntil)
        assertTrue(vm.store.tx.any { it.amt == 1500.0 && it.note.endsWith("(kalan)") })
        // Teslimden sonra WhatsApp teslim mesajı: ücret ve garanti bitişi
        shot("153-teslim-whatsapp")
        rule.onNodeWithText("WhatsApp'tan gönder").performClick(); rule.waitForIdle()
        val msg = android.net.Uri.decode(lastIntent()!!.dataString!!)
        assertTrue(msg, msg.startsWith("https://wa.me/905321234567?text=Merhaba Ayşe") && msg.contains("teslim ettik") &&
            msg.contains("Tamir ücreti: 2.000 ₺") && msg.contains("Garanti ${dfmt(d.warrantyUntil!!)} tarihine kadar"))

        // Garantideki cihaz tekrar gelince uyarı
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        field(1).performTextInput("5321234567"); field(2).performTextInput("iPhone 13"); rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText("Garanti kapsamında olabilir:", substring = true)).fetchSemanticsNodes().isNotEmpty())
        shot("152-garanti-uyari")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()

        // Silinen tamirin ön ödemesi kasadan da silinir
        rule.runOnUiThread { vm.store.deleteRepair(id) }
        assertTrue(vm.store.tx.none { it.id == depositTxId(id) })
    }

    @Test fun alertsAndReports() {
        val old = LocalDate.now().minusDays(10).toString()
        start {
            repairs.add(repair("a1", "Uzun Hazır").copy(st = 2, stDate = old))
            repairs.add(repair("a2", "Parça Bekleyen").copy(st = 4, stDate = LocalDate.now().minusDays(4).toString()))
            repairs.add(repair("a3", "Yeni Hazır").copy(st = 2, stDate = today()))
            repairs.add(repair("a4", "Başka", issue = "Ekran değişimi").copy(by = "usta@ornek.com"))
            tx.add(Tx("x1", "in", 3000.0, "Tamir", today(), "", ""))
            tx.add(Tx("x2", "out", 1000.0, "Parça", today(), "", ""))
            tx.add(Tx("x3", "in", 2000.0, "Tamir", YearMonth.now().minusMonths(1).atDay(5).toString(), "", ""))
            save()
        }
        rule.onNodeWithText("1 cihaz hazır, 7 günden uzun süredir teslim alınmadı").assertExists()
        rule.onNodeWithText("1 cihaz 3 günden uzun süredir parça bekliyor").assertExists()
        rule.onNodeWithText("10 gündür hazır").assertExists()
        shot("153-uyarilar")
        rule.onNodeWithText("1 cihaz hazır, 7 günden uzun süredir teslim alınmadı").performClick(); rule.waitForIdle()
        assertTrue(has("Uzun Hazır · 0532 123 45 67")); assertTrue(!has("Yeni Hazır · 0532 123 45 67"))

        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Özet").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Son 6 ay").performScrollTo().assertExists()
        rule.onNodeWithText("Bu ay net: 2.000 ₺").assertExists()
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onLast().performScrollToNode(androidx.compose.ui.test.hasText("En çok gelen arızalar"))
        rule.onNodeWithText("Ekran değişimi").assertExists(); assert(rule.onAllNodes(androidx.compose.ui.test.hasText("4 kez")).fetchSemanticsNodes().isNotEmpty())
        shot("154-raporlar")
    }

    @Test fun photos() {
        val owner = TestServer.owner("Foto İşletme")
        val api = Api(TestServer.base)
        val ps = PhotoStore(File(rule.activity.filesDir, "a").apply { mkdirs() }, rule.activity.getSharedPreferences("foto-a", 0))
        val bmp = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(120, 80, 40)) }
        val id = ps.save(bmp)
        assertEquals(1, ps.pendingCount)
        val saved = android.graphics.BitmapFactory.decodeFile(ps.file(id).path)
        assertEquals(1280, saved.width)   // uzun kenar 1280'e küçüldü
        ps.upload(api, owner.token)
        assertEquals(0, ps.pendingCount)
        // Başka telefon: telefonda yok, sunucudan iner
        val other = PhotoStore(File(rule.activity.filesDir, "b").apply { mkdirs() }, rule.activity.getSharedPreferences("foto-b", 0))
        assertNotNull(other.load(id, api, owner.token)); assertTrue(other.file(id).exists())
        // Formda küçük resim
        start { upsertRepair(repair("p1", "Fotolu").copy(photos = listOf(id))) }
        ps.file(id).copyTo(vm.photos.file(id), overwrite = true)
        rule.onNodeWithText("Fotolu · 0532 123 45 67").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Galeriden").performScrollTo()   // küçük resimler bu düğmenin hemen üstünde
        rule.waitUntil(10_000) { rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Cihaz fotoğrafı")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Fotoğraf çek").assertExists(); rule.onNodeWithText("Galeriden").assertExists()
        shot("155-fotograflar")
        rule.onNodeWithContentDescription("Cihaz fotoğrafı").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Fotoğrafı sil").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(vm.store.repairs.single().photos.isEmpty())
    }

    @Test fun featureToggles() {
        start { upsertRepair(repair("f1", "Ali").copy(deposit = 500.0, warranty = 3, st = 3, doneDate = today())) }
        assertTrue(rule.onAllNodes(hasText("Garanti:", substring = true)).fetchSemanticsNodes().isNotEmpty())   // teslim edilmiş, garantili
        // Ayarlar › Uygulama ayarları › Açılıp kapanabilen özellikler: üçünü de kapat
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Uygulama ayarları").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Açılıp kapanabilen özellikler").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Fotoğraf, Ön ödeme, Garanti, Değişen parçalar, Durum sayfası, Kimlik, Cari hesap açık").assertExists()
        for (t in listOf("Cihaz fotoğrafları", "Ön ödeme", "Garanti", "Değişen parçalar", "Müşteri durum sayfası", "Kimlik fotoğrafı", "Cari hesap sekmesi")) rule.onNodeWithText(t).performScrollTo().performClick()
        rule.onNodeWithText("Hepsi kapalı").performScrollTo()
        shot("150-ozellikler")
        assertTrue(!vm.featPhotos && !vm.featDeposit && !vm.featWarranty && !vm.featIdPhoto && !vm.featChanged && !vm.featStatus && !vm.featCari)
        // Tamir formunda ve listede görünmez; kayıtlı bilgi silinmez
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Tamir").performClick(); rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText("Garanti:", substring = true)).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick(); rule.waitForIdle()
        for (t in listOf("Ön ödeme (₺)", "Garanti (ay)", "Fotoğraf çek", "Galeriden", "Değişen parçalar", "Batarya")) assertTrue(t, !has(t))
        shot("151-ozellikler-kapali-form")
        assertEquals(500.0, vm.store.repairs.single().deposit, 0.0)
        // Tekrar aç: form alanları geri gelir
        rule.runOnUiThread { vm.updateFeatPhotos(true); vm.updateFeatDeposit(true); vm.updateFeatWarranty(true); vm.updateFeatIdPhoto(true); vm.updateFeatChanged(true); vm.updateFeatStatus(true); vm.updateFeatCari(true) }
        rule.waitForIdle()
        assertTrue(has("Ön ödeme (₺)") && has("Garanti (ay)"))
    }

    @Test fun changedParts() {
        start { upsertRepair(repair("c1", "Ali").copy(changed = listOf("Ekran", "Flex kablo"))) }
        rule.onNodeWithText("Değişen: Ekran, Flex kablo").assertExists()   // listedeki kartta
        rule.onNodeWithText("Ali ·", substring = true).performClick(); rule.waitForIdle()
        // Kapalı başlar: başlıkta seçilenler yazar, dokununca açılır
        rule.onNodeWithText("Ekran, Flex kablo").performScrollTo().assertExists()
        assertTrue(!has("Batarya"))
        rule.onNodeWithText("Değişen parçalar").performScrollTo().performClick(); rule.waitForIdle()
        // Listede olmayan parça "Diğer" kutusunda gelir
        rule.onNodeWithText("Flex kablo").assertExists()
        rule.onNodeWithText("Batarya").performScrollTo().performClick()
        rule.onNodeWithText("Arka kapak").performScrollTo().performClick()
        rule.onNodeWithText("Ekran").performScrollTo().performClick()   // işareti kaldır
        rule.onNodeWithText("Flex kablo").performTextReplacement("Flex kablo, NFC anteni")
        shot("156-degisen-parcalar")
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(listOf("Batarya", "Arka kapak", "Flex kablo", "NFC anteni"), vm.store.repairs.single().changed)
        // "Diğer" kapatılınca elle yazılanlar çıkar
        rule.onNodeWithText("Ali ·", substring = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("Değişen parçalar").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Diğer").performScrollTo().performClick()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(listOf("Batarya", "Arka kapak"), vm.store.repairs.single().changed)
        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals(listOf("Batarya", "Arka kapak"), s2.repairs.single().changed)
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }

    /** Ayarlar'dan değişen parça seçenekleri eklenip çıkarılır; formda yeni liste çıkar */
    @Test fun changedPartOptions() {
        start { upsertRepair(repair("c1", "Ali")) }
        rule.runOnUiThread { vm.updateChangeParts(CHANGE_PARTS) }
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Değişen parça seçenekleri").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Yeni seçenek")).performScrollTo().performTextInput("Flex kablo")
        rule.onNodeWithText("Ekle").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Kasa çıkar").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Flex kablo yukarı").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(CHANGE_PARTS.filter { it != "Kasa" }.dropLast(1) + "Flex kablo" + CHANGE_PARTS.last(), vm.changeParts)
        shot("157-degisen-parca-secenekleri")
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Tamir").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Ali ·", substring = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("Değişen parçalar").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Flex kablo").performScrollTo().performClick()
        assertTrue(rule.onAllNodes(hasText("Kasa") and androidx.compose.ui.test.isToggleable()).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(listOf("Flex kablo"), vm.store.repairs.single().changed)
        rule.runOnUiThread { vm.updateChangeParts(CHANGE_PARTS); vm.store.fromJson("{}"); vm.store.save() }
    }
}
