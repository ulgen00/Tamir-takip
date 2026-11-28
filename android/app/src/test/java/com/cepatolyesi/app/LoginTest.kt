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
import androidx.lifecycle.viewModelScope
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext

/** Giriş ekranı, hesap oluşturma, çalışan ekleme, çıkış, çalışanla giriş, telefondaki kayıtlar sorusu */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class LoginTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun fields() = rule.onAllNodes(hasSetTextAction())
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private fun repair(id: String, name: String) = Repair(id, "2026-11-28", name, "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null)
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]

    private fun start(local: List<Repair>) {
        rule.runOnUiThread {
            vm.apiBase = TestServer.base; vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.updateShopName(DEFAULT_SHOP)
            vm.store.fromJson("{}"); vm.sync.reset(); local.forEach { vm.store.upsertRepair(it) }
            vm.loginRequired = true
        }
        rule.waitForIdle()
    }
    private fun logoutForce() {
        rule.runOnUiThread { vm.viewModelScope.launch { vm.logout(force = true) } }
        rule.waitUntil(15_000) { vm.account == null }
    }
    private fun login(user: String, pass: String) {
        fields()[0].performTextReplacement(user); fields()[1].performTextReplacement(pass)
        rule.onNodeWithText("Giriş yap").performClick()
    }

    @Test fun registerStaffLogout() {
        start(listOf(repair("r0", "Eski Müşteri")))
        rule.onNodeWithText("Kullanıcı adınız ve şifrenizle giriş yapın.").assertExists()
        shot("110-giris")
        // Hatalı giriş
        login("yokboyle", "123456")
        rule.waitUntil(15_000) { has("Kullanıcı adı ya da şifre hatalı.") }

        // Hesap oluştur: telefondaki kayıt dükkana yüklenir
        val owner = TestServer.user("sahip"); val staff = TestServer.user("usta")
        rule.onNodeWithText("Hesap oluştur").performClick(); rule.waitForIdle()
        // Alanlar: 0 dükkan, 1 ad, 2 kullanıcı adı, 3 şifre, 4 şifre tekrar
        fields()[0].performTextInput("Deneme Telekom"); fields()[1].performTextInput("Ahmet")
        fields()[2].performTextReplacement(owner); fields()[3].performTextReplacement("gizli123"); fields()[4].performTextInput("gizli12")
        rule.onNodeWithText("Hesabı oluştur").performScrollTo().performClick()
        rule.onNodeWithText("Şifreler aynı değil.").assertExists()
        fields()[4].performTextInput("3")
        shot("111-hesap-olustur")
        rule.onNodeWithText("Hesabı oluştur").performScrollTo().performClick()
        runCatching { rule.waitUntil(15_000) { vm.account != null && !vm.syncBusy && vm.sync.since > 0 && vm.sync.pending().isEmpty() } }.onFailure {
            shot("hata-kayit"); throw AssertionError("hesap=${vm.account} son=${vm.syncLast} mesgul=${vm.syncBusy} hata=${vm.syncError}", it)
        }
        assertEquals("Deneme Telekom", vm.shopTitle)
        rule.onNodeWithText("Eski Müşteri · 0532 123 45 67").assertExists()
        assertEquals(0, vm.sync.pending().size)
        rule.onNodeWithContentDescription("Eşitlendi").assertExists()
        shot("112-girildi")
        // Sunucuda var: başka telefon indirir
        val other = Store(null); val e = SyncEngine(other, File.createTempFile("esit", ".json").also { it.delete() }, EmptyCoroutineContext)
        runBlocking { val a = Api(TestServer.base).login(owner, "gizli123", "B"); e.bind(a.shopId); e.run(Api(TestServer.base), a.token) }
        assertEquals("Eski Müşteri", other.repairs.single().name)

        // Yeni kayıt kendiliğinden gider
        rule.runOnUiThread { vm.store.upsertRepair(repair("r1", "Yeni Müşteri")) }
        assertEquals(1, vm.syncPending)
        // Testte saat kendiliğinden ilerlemez; 1,5 sn beklemeyi atlayıp hemen eşitlet
        rule.runOnUiThread { vm.scheduleSync(0) }
        rule.waitUntil(15_000) { vm.sync.pending().isEmpty() && !vm.syncBusy }

        // Ayarlar > Hesap: çalışan ekle
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.waitUntil(15_000) { has("$owner · Dükkan sahibi (siz)") }
        rule.onNodeWithText("Çalışan ekle").performScrollTo().performClick(); rule.waitForIdle()
        val n = fields().fetchSemanticsNodes().size
        fields()[n - 3].performTextInput("Usta Mehmet"); fields()[n - 2].performTextInput(staff); fields()[n - 1].performTextInput("usta1234")
        rule.onNodeWithText("Ekle").performClick()
        rule.waitUntil(15_000) { has("$staff eklendi. Kullanıcı adı ve şifreyi kendisine verin.") }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Usta Mehmet").assertExists()
        rule.onNodeWithText("Hesap").performScrollTo()
        shot("113-hesap-ayarlari")

        // Çıkış: telefondaki kayıtlar silinir
        rule.onNodeWithText("Çıkış yap").performScrollTo().performClick()
        rule.onNodeWithText("Evet").performClick()
        rule.waitUntil(15_000) { vm.account == null }
        assertTrue(vm.store.repairs.isEmpty())
        rule.onNodeWithText("Kullanıcı adınız ve şifrenizle giriş yapın.").assertExists()

        // Çalışanla giriş: kayıtlar sunucudan iner, çalışan Çalışanlar bölümünü görmez
        login(staff, "usta1234")
        rule.waitUntil(15_000) { vm.account != null && vm.store.repairs.size == 2 }
        assertEquals("staff", vm.account!!.role)
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Usta Mehmet · $staff — Çalışan").assertExists()
        assertTrue(!has("Çalışan ekle"))
        logoutForce()
    }

    @Test fun localDataChoice() {
        // Sunucuda bir dükkan ve bir kaydı var
        val owner = TestServer.user("secim")
        runBlocking {
            val api = Api(TestServer.base); val a = api.register("Seçim Dükkan", owner, "gizli123", "", "B")
            val s = Store(null); val e = SyncEngine(s, File.createTempFile("esit", ".json").also { it.delete() }, EmptyCoroutineContext)
            e.bind(a.shopId); s.upsertRepair(repair("srv", "Sunucudaki")); e.run(api, a.token)
        }
        // Telefonda başka kayıt var: "Telefondan sil"
        start(listOf(repair("loc", "Telefondaki")))
        login(owner, "gizli123")
        rule.waitUntil(15_000) { has("Telefondaki kayıtlar") }
        shot("114-telefondaki-kayitlar")
        rule.onNodeWithText("Telefondan sil").performClick()
        rule.waitUntil(15_000) { vm.account != null && vm.store.repairs.map { it.name } == listOf("Sunucudaki") }
        logoutForce()

        // Tekrar: bu sefer "Dükkana ekle"
        start(listOf(repair("loc", "Telefondaki")))
        login(owner, "gizli123")
        rule.waitUntil(15_000) { has("Telefondaki kayıtlar") }
        rule.onNodeWithText("Dükkana ekle").performClick()
        rule.waitUntil(15_000) { vm.account != null && vm.store.repairs.size == 2 && vm.sync.pending().isEmpty() && !vm.syncBusy }
        logoutForce()
    }
}
