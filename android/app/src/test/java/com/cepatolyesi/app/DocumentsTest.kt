package com.cepatolyesi.app

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Teslim alma / teslim fişi, alış / satış belgesi ve imza */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class DocumentsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    /** FileProvider kökleri JVM boyunca önbellekte; her testin önbellek klasörü farklı olduğundan temizlenir */
    @org.junit.Before fun resetFileProvider() {
        runCatching { androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }.let { (it.get(null) as MutableMap<*, *>).clear() } }
    }
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun start(block: Store.() -> Unit = {}) {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.store.block() }
        rule.waitForIdle()
    }
    private val sig = "50,250 200,80 350,260 500,90 650,240;700,200 950,120"

    private fun render(d: Receipt.Doc, name: String) {
        val b = Bitmap.createBitmap(Receipt.W * 2, Receipt.H * 2, Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(b); cv.scale(2f, 2f); Receipt.draw(cv, d)
        File("build/ekranlar").mkdirs(); File("build/ekranlar/$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun documentContents() {
        val s = Receipt.strokes(sig)
        assertEquals(2, s.size); assertEquals(50f to 250f, s[0][0])
        assertEquals(sig, Receipt.encode(s))
        assertEquals("0,999", Receipt.encode(listOf(listOf(-5f to 1400f))))
        val r = Repair("abc123def456", "2026-11-20", "Ali Yılmaz", "05321234567", "iPhone 13", "Ekran kırık, dokunmatik çalışmıyor", "356789012345678", "", 3500.0, 0.0, 3, null,
            deposit = 1000.0, warranty = 6, doneDate = "2026-11-25", changed = listOf("Ekran", "Batarya"), signIn = sig, signOut = sig)
        val a = Receipt.repairIntake("Cihazio Teknik", r, Receipt.DEFAULT_TERMS, online = true)
        assertTrue(a.rows.any { it.first == "Durum sorgulama" && it.second.startsWith("cihazio.com/takip") })
        assertTrue(Receipt.repairIntake("X", r, Receipt.DEFAULT_TERMS).rows.none { it.first == "Durum sorgulama" })
        assertEquals("DEF456", a.no); assertEquals("20.11.2026", a.date)
        assertTrue(a.rows.contains("Ön ödeme" to money(1000.0)))
        val d = Receipt.repairDelivery("Cihazio Teknik", r)
        assertTrue(d.rows.contains("Değişen parçalar" to "Ekran, Batarya"))
        assertTrue(d.rows.contains("Teslimde alınan" to money(2500.0)))
        assertTrue(d.rows.contains("Garanti" to "6 ay (25.05.2027 tarihine kadar)"))
        assertTrue(Receipt.repairDelivery("X", r, showChanged = false).rows.none { it.first == "Değişen parçalar" })
        render(a, "170-teslim-alma-fisi"); render(d, "171-teslim-fisi")
        val p = Phone("ph0001aa", "Samsung Galaxy S23", "356789012345678", "256 GB, siyah", "Temiz, kutulu", "2026-11-10", 18000.0,
            "Veli Demir", "05551112233", "10000000146", "", null, sold = true, saleDate = "2026-11-28", salePrice = 21500.0, buyer = "Ayşe Kaya",
            buyerPhone = "05334445566", warranty = 3, sellerSign = sig, buyerSign = sig)
        val b = Receipt.phoneBuy("Cihazio Teknik", p, Receipt.DEFAULT_PHONE_TERMS)
        assertTrue(b.rows.contains("T.C. kimlik no" to "10000000146")); assertEquals("Satan", b.signs.single().first)
        render(b, "172-alis-belgesi"); render(Receipt.phoneSale("Cihazio Teknik", p), "173-satis-belgesi")
        // İmzalar JSON'da korunur
        val s2 = Store(null); s2.fromJson(Store(null).apply { upsertRepair(r); upsertPhone(p) }.toJson())
        assertEquals(sig, s2.repairs.single().signOut); assertEquals(sig, s2.phones.single().buyerSign)
    }

    @Test fun signAndShareRepairReceipt() {
        start { upsertRepair(Repair("r1", today(), "Ali", "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 2, null)) }
        rule.onNodeWithText("Ali ·", substring = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("Fiş").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Teslim alma fişi").assertExists(); rule.onNodeWithText("Teslim fişi").assertExists()
        rule.onAllNodesWithText("İmza al")[0].performClick(); rule.waitForIdle()
        rule.onNodeWithTag("imza").performTouchInput { swipe(Offset(width * 0.1f, height * 0.7f), Offset(width * 0.8f, height * 0.3f), 300) }
        rule.waitForIdle()
        // İmza alanı büyük: ekranın genişliği ve yüksekliğinin çoğu (eskiden 3:1 küçük bir kutuydu)
        rule.onNodeWithTag("imza").fetchSemanticsNode().size.let { sz -> println("imza alanı: $sz"); assertTrue("imza alanı küçük: $sz", sz.width > 1000 && sz.height > 1300) }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        assertTrue(vm.store.repairs.single().signIn.isNotEmpty())
        rule.onNodeWithText("Müşteri imzası alındı").assertExists()
        shot("175-fis-ekrani")
        rule.onAllNodesWithText("Paylaş")[0].performClick(); rule.waitForIdle()
        val i = shadowOf(rule.activity).nextStartedActivity
        val inner = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("application/pdf", inner.type)
        val pdf = File(rule.activity.cacheDir, "belgeler").listFiles()!!.single { it.name.endsWith(".pdf") }
        assertTrue(pdf.length() > 5000 && pdf.readBytes().decodeToString(0, 8).startsWith("%PDF"))
        pdf.copyTo(File("build/ekranlar/teslim-alma.pdf"), overwrite = true)
        rule.onNodeWithText("Kapat").performClick(); rule.waitForIdle()
        // Form kaydedilince imza silinmez
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(vm.store.repairs.single().signIn.isNotEmpty())
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }

    @Test fun phoneDocuments() {
        start { upsertPhone(Phone("p1", "Samsung S23", "356789012345678", "", "", today(), 18000.0, "Veli", "05551112233", "", "", null,
            sold = true, saleDate = today(), salePrice = 21000.0, buyer = "Ayşe", buyerPhone = "05334445566")) }
        rule.onNodeWithText("Alım-Satım").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Satıldı 1").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Samsung S23", substring = true).performClick(); rule.waitForIdle()
        rule.onNodeWithText("Belgeler").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Alış belgesi").assertExists(); rule.onNodeWithText("Satış belgesi").assertExists()
        rule.onAllNodesWithText("İmza al")[1].performClick(); rule.waitForIdle()
        rule.onNodeWithText("Alan imzası").assertExists()
        rule.onNodeWithTag("imza").performTouchInput { swipe(Offset(width * 0.2f, height * 0.5f), Offset(width * 0.7f, height * 0.6f), 300) }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        assertTrue(vm.store.phones.single().buyerSign.isNotEmpty()); assertTrue(vm.store.phones.single().sellerSign.isEmpty())
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
