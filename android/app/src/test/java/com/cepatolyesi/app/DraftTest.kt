package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Kapatılan yeni kayıt formu taslak olarak kalır, "Temizle" siler; müşteri ekleme */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class DraftTest {
    companion object { init { kurOverride = { Kur(50.93, 50.99, "harem", "", 0.0) } } }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun field(i: Int) = rule.onAllNodes(hasSetTextAction())[i]
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun start() {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.repairDraft = null; vm.phoneDraft = null }
        rule.waitForIdle()
    }
    private fun go(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }

    @Test fun repairDraftKeptAndCleared() {
        start()
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        field(0).performTextInput("Ali Veli"); field(2).performTextInput("iPhone 15"); rule.waitForIdle()
        shot("210-taslak-temizle")
        // Yanlışlıkla kapatıldı: yazılanlar kalır
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        assertEquals("Ali Veli", vm.repairDraft?.name)
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick(); rule.waitForIdle()
        assertTrue(has("Ali Veli") && has("iPhone 15"))
        // Temizle: form boşalır, taslak silinir
        rule.onNodeWithText("Temizle").performClick(); rule.waitForIdle()
        assertTrue(!has("Ali Veli") && !has("iPhone 15")); assertNull(vm.repairDraft)
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        assertNull(vm.repairDraft)                                         // boş form taslak bırakmaz
        // Kaydedilince taslak kalmaz
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        field(0).performTextInput("Ayşe"); field(1).performTextInput("5321234567"); field(2).performTextInput("iPhone 13")
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(1, vm.store.repairs.size); assertNull(vm.repairDraft)
        // Kayıtlı cihazın detayında "Temizle" yok
        rule.onNodeWithText("iPhone 13").performClick(); rule.waitForIdle()
        assertTrue(!has("Temizle"))
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        assertNull(vm.repairDraft)
    }

    @Test fun phoneDraftKeptAndCleared() {
        start(); go("Alım-Satım")
        rule.onNodeWithContentDescription("Telefon al").performClick()
        field(0).performTextInput("Galaxy S24"); rule.waitForIdle()
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        assertEquals("Galaxy S24", vm.phoneDraft?.model)
        rule.onNodeWithContentDescription("Telefon al").performClick(); rule.waitForIdle()
        assertTrue(has("Galaxy S24"))
        rule.onNodeWithText("Temizle").performClick(); rule.waitForIdle()
        assertTrue(!has("Galaxy S24")); assertNull(vm.phoneDraft)
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
    }

    @Test fun addCustomer() {
        start(); go("Müşteriler")
        rule.onNodeWithContentDescription("Müşteri ekle").performClick(); rule.waitForIdle()
        field(1).performTextInput("Zeynep Arslan"); field(2).performTextInput("5051112233"); field(3).performTextInput("Toptan alır")   // 0: arka plandaki arama
        shot("211-musteri-ekle")
        rule.onNodeWithText("Kaydet").performClick(); rule.waitForIdle()
        assertEquals(listOf("Zeynep Arslan"), vm.store.contacts.map { it.name })
        rule.onNodeWithText("1 müşteri").assertExists()
        rule.onNodeWithText("Zeynep Arslan").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Not: Toptan alır").assertExists()
        // Müşteriden yeni tamir: ad ve telefon dolu gelir
        rule.onNodeWithText("Yeni tamir").performClick(); rule.waitForIdle()
        assertTrue(has("Zeynep Arslan") && has("0505 111 22 33"))
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        // Eşitleme ve yedek: müşteriler de gider
        assertTrue(vm.store.snapshot()["contacts"]!!.isNotEmpty())
        val s2 = Store(null); s2.fromJson(vm.store.toJson())
        assertEquals("0505 111 22 33", s2.contacts.single().phone)
        // Tamir kaydı da aynı numarayla aynı müşteri sayılır, elle yazılan ad öne çıkar
        s2.upsertRepair(Repair("r1", "2026-12-01", "Zeynep", "05051112233", "iPhone 12", "", "", "", 0.0, 0.0, 0, null))
        assertEquals(1, s2.customers().size); assertEquals("Zeynep Arslan", s2.customers()[0].name)
        assertTrue(JSONObject(vm.store.toJson()).has("contacts"))
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save(); vm.repairDraft = null }
    }

    @Test fun pickCustomer() {
        start()
        rule.runOnUiThread {
            vm.store.upsertContact(Contact("c1", "Zeynep Arslan", "05051112233", ""))
            vm.store.upsertRepair(Repair("r1", "2026-12-01", "Mehmet Kaya", "05427654321", "Galaxy A54", "", "", "", 0.0, 0.0, 0, null))
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Müşteri seç").performClick(); rule.waitForIdle()
        field(rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size - 1).performTextInput("zeyn"); rule.waitForIdle()
        shot("212-musteri-sec")
        assertTrue(!has("Mehmet Kaya"))
        rule.onNodeWithText("Zeynep Arslan").performClick(); rule.waitForIdle()
        assertTrue("ad", has("Zeynep Arslan")); assertTrue("tel", has("0505 111 22 33")); assertTrue("kapandi", !has("Müşteri seç"))
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        assertEquals("05051112233".takeLast(10), vm.repairDraft?.phone?.filter(Char::isDigit)?.takeLast(10))
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save(); vm.repairDraft = null }
    }
}
