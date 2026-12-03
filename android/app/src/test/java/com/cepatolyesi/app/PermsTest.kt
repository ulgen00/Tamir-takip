package com.cepatolyesi.app

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Çalışan yetkileri: sahip açar/kapatır, çalışanın ekranında düğmeler ve alanlar buna göre */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class PermsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun menu(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
    private fun login(email: String, pass: String, ready: () -> Boolean = { true }) {
        rule.runOnUiThread { vm.viewModelScope.launch { vm.login(email, pass) } }
        rule.waitUntil(30_000) { vm.account != null && !vm.syncBusy && vm.sync.pending().isEmpty() && ready() }
    }
    private fun logout() { rule.runOnUiThread { vm.viewModelScope.launch { vm.logout(force = true) } }; rule.waitUntil(30_000) { vm.account == null } }

    @Test fun defaults() {
        val d = Perm.resolve(emptyMap())
        assertTrue(Perm.STOCK_ADD in d); assertFalse(Perm.CASH_VIEW in d); assertFalse(Perm.REPAIR_PRICE in d); assertFalse(Perm.REPAIR_DELETE in d)
        val c = Perm.resolve(mapOf("stok_ekle" to false, "kasa_gor" to true, "bilinmeyen" to true))
        assertFalse(Perm.STOCK_ADD in c); assertTrue(Perm.CASH_VIEW in c)
        assertEquals(Perm.entries.size, Perm.toMap(c).size)
    }

    @Test fun ownerSetsStaffUses() {
        val owner = TestServer.owner("Yetki İşletme")
        val staffEmail = TestServer.email("usta")
        TestServer.staff(owner, staffEmail)
        rule.runOnUiThread {
            vm.apiBase = TestServer.base; vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH)
            vm.store.fromJson("{}"); vm.sync.reset(); vm.loginRequired = true
        }
        // Sahip: kayıt girer, çalışanın yetkilerini değiştirir
        login(owner.email, "gizli123")
        assertTrue(vm.can(Perm.REPAIR_DELETE))   // sahip her şeyi yapar
        rule.runOnUiThread {
            vm.store.upsertRepair(Repair("r1", "2026-11-28", "Ali", "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null))
            vm.store.addStock(StockItem("s1", STOCK_PART, "iPhone 13 ekran", 4, 900.0, 0.0), toCash = false)
            vm.scheduleSync(0)
        }
        rule.waitUntil(30_000) { vm.sync.pending().isEmpty() && !vm.syncBusy }
        menu("Ayarlar")
        rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.waitUntil(30_000) { has("Yetkiler") }
        runCatching { rule.onNodeWithText("${Perm.shown(false).count { it.default }} / ${Perm.shown(false).size} yetki açık").assertExists() }.onFailure { shot("hata-yetki"); throw it }
        rule.onNodeWithText("Yetkiler").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Stoğa ekleme").performScrollTo().performClick()   // kapat
        rule.onNodeWithText("Stok fiyatını düzeltme").performScrollTo().performClick()   // aç
        shot("120-yetkiler")
        rule.onNodeWithText("Kaydet").performClick()
        rule.waitUntil(30_000) { rule.onAllNodes(hasText("için yetkiler kaydedildi", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        val saved = Api(TestServer.base).users(owner.token).first { it.email == staffEmail }.perms
        assertEquals(false, saved["stok_ekle"]); assertEquals(true, saved["stok_fiyat"]); assertEquals(false, saved["tamir_fiyat"])
        logout()

        // Çalışan: kasa/özet yok, stoğa ekleyemez, fiyatı düzeltebilir, silemez; kayıtlı cihazın ücretini değiştiremez
        login(staffEmail, "usta1234") { vm.store.repairs.isNotEmpty() && vm.store.stock.isNotEmpty() }
        assertFalse(vm.can(Perm.STOCK_ADD)); assertTrue(vm.can(Perm.STOCK_PRICE))
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.waitForIdle()
        assertFalse(has("Kasa")); assertFalse(has("Özet")); assertTrue(has("Stok"))
        rule.onNodeWithText("Stok").performClick(); rule.waitForIdle()
        assertFalse(has("Değer 3.600 ₺"))
        rule.onNodeWithContentDescription("Stoğa ekle").assertDoesNotExist()
        rule.onNodeWithContentDescription("iPhone 13 ekran bir artır").assertExists()
        rule.onNodeWithText("iPhone 13 ekran").performClick(); rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction())[4].assertIsEnabled()    // alış fiyatı (0 arama, 1 ad, 2 adet, 3 uyarı, 4 alış)
        assertFalse(has("Sil"))
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        menu("Tamir")
        rule.onNodeWithText("iPhone 13").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Kayıtlı cihazın ücretini değiştirme yetkiniz yok.").performScrollTo().assertExists()
        rule.onAllNodes(hasText("1500"))[0].assertIsNotEnabled()   // kilitli alan yazılamaz
        assertTrue(has("Teslim et ve tahsil et")); assertFalse(has("Sil"))
        shot("121-calisan-cihaz")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        menu("Ayarlar"); rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Yetkileriniz").performScrollTo().assertExists()
        rule.onNodeWithText("✗ Stoğa ekleme").assertExists(); rule.onNodeWithText("✓ Stok fiyatını düzeltme").assertExists()
        assertFalse(has("Yedekten yükle"))
        shot("122-yetkileriniz")

        // Sahip yetkiyi açınca çalışanın telefonunda bir sonraki eşitlemede geçerli olur
        Api(TestServer.base).setPerms(owner.token, vm.account!!.userId, mapOf("tamir_fiyat" to true, "kasa_gor" to true))
        rule.runOnUiThread { vm.viewModelScope.launch { vm.syncNow() } }
        rule.waitUntil(30_000) { vm.can(Perm.REPAIR_PRICE) }
        assertTrue(vm.can(Perm.CASH_VIEW)); assertTrue(vm.can(Perm.STOCK_ADD))   // listede olmayanlar varsayılana döner
        logout()
    }
}
