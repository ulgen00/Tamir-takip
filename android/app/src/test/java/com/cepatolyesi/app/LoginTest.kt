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
import androidx.compose.ui.test.performSemanticsAction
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

/** Giriş ekranı, e-postayla kayıt ve doğrulama, çalışan daveti, şifremi unuttum, çıkış, telefondaki kayıtlar sorusu */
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
            vm.store.fromJson("{}"); vm.sync.reset(); vm.pendingVerify = null; local.forEach { vm.store.upsertRepair(it) }
            vm.loginRequired = true
        }
        rule.waitForIdle()
    }
    private fun logoutForce() {
        rule.runOnUiThread { vm.viewModelScope.launch { vm.logout(force = true) } }
        rule.waitUntil(30_000) { vm.account == null }
    }
    private fun login(email: String, pass: String) {
        fields()[0].performTextReplacement(email); fields()[1].performTextReplacement(pass)
        rule.onNodeWithText("Giriş yap").performClick()
    }

    @Test fun registerVerifyInvite() {
        start(listOf(repair("r0", "Eski Müşteri")))
        rule.onNodeWithText("E-posta adresiniz ve şifrenizle giriş yapın.").assertExists()
        shot("110-giris")
        login("yok@ornek.com", "123456")
        rule.waitUntil(30_000) { has("E-posta ya da şifre hatalı.") }

        // Hesap oluştur → e-postaya kod → doğrula
        val owner = TestServer.email("sahip"); val staff = TestServer.email("usta")
        rule.onNodeWithText("Hesap oluştur").performClick(); rule.waitForIdle()
        // Alanlar: 0 işletme, 1 ad, 2 e-posta, 3 şifre, 4 şifre tekrar
        fields()[0].performTextInput("Deneme Telekom"); fields()[1].performTextInput("Ahmet")
        fields()[2].performTextReplacement("ahmet@"); fields()[3].performTextReplacement("gizli123"); fields()[4].performTextInput("gizli123")
        rule.onNodeWithText("Hesabı oluştur").performScrollTo().performClick()
        rule.onNodeWithText("Geçerli bir e-posta adresi yazın.").assertExists()
        fields()[2].performTextReplacement(owner)
        shot("111-hesap-olustur")
        rule.onNodeWithText("Hesabı oluştur").performScrollTo().performClick()
        rule.waitUntil(30_000) { has("E-postanızı doğrulayın") }
        assertEquals(owner, vm.pendingVerify)
        fields()[0].performTextInput("000000"); rule.onNodeWithText("Doğrula ve gir").performClick()
        rule.waitUntil(30_000) { has("Kod hatalı.") }
        fields()[0].performTextReplacement(TestServer.code(owner, "verify"))
        shot("112-dogrulama-kodu")
        rule.onNodeWithText("Doğrula ve gir").performClick()
        rule.waitUntil(30_000) { vm.account != null && !vm.syncBusy && vm.sync.since > 0 && vm.sync.pending().isEmpty() }
        assertEquals("Deneme Telekom", vm.shopTitle); assertEquals(owner, vm.account!!.email)
        rule.onNodeWithText("Eski Müşteri · 0532 123 45 67").assertExists()
        rule.onNodeWithContentDescription("Eşitlendi").assertExists()
        shot("113-girildi")
        // Sunucuda var: başka telefon indirir
        val other = Store(null); val e = SyncEngine(other, File.createTempFile("esit", ".json").also { it.delete() }, EmptyCoroutineContext)
        runBlocking { val a = Api(TestServer.base).login(owner, "gizli123", "B"); e.bind(a.shopId); e.run(Api(TestServer.base), a.token) }
        assertEquals("Eski Müşteri", other.repairs.single().name)
        // Yeni kayıt gönderilir
        rule.runOnUiThread { vm.store.upsertRepair(repair("r1", "Yeni Müşteri")) }
        assertEquals(1, vm.syncPending)
        rule.runOnUiThread { vm.scheduleSync(0) }   // testte saat ilerlemediği için beklemeyi atla
        rule.waitUntil(30_000) { vm.sync.pending().isEmpty() && !vm.syncBusy }

        // Ayarlar > Hesap: çalışan davet et
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.waitUntil(30_000) { has("$owner · İşletme sahibi (siz)") }
        rule.onNodeWithText("Çalışan davet et").performScrollTo().performClick(); rule.waitForIdle()
        val n = fields().fetchSemanticsNodes().size
        fields()[n - 2].performTextInput("Usta Mehmet"); fields()[n - 1].performTextInput(staff)
        // Davette yetki: kasayı görsün, silme yetkisi olmasın (varsayılan zaten kapalı)
        rule.onNodeWithText("Kasa, Özet ve kârı görme").performScrollTo().performClick()
        shot("117-davet-yetkiler")
        rule.onNodeWithText("Davet et").performClick()
        runCatching { rule.waitUntil(30_000) { rule.onAllNodes(hasText("$staff adresine davet gönderildi.", substring = true)).fetchSemanticsNodes().isNotEmpty() } }
            .onFailure { shot("hata-davet"); throw it }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        rule.onNodeWithText("$staff · Davet bekliyor").assertExists()
        rule.onNodeWithText("Hesap").performScrollTo()
        shot("114-hesap-ayarlari")

        // Çıkış
        rule.onNodeWithText("Çıkış yap").performScrollTo().performClick()
        rule.onNodeWithText("Evet").performClick()
        rule.waitUntil(30_000) { vm.account == null && vm.store.repairs.isEmpty() }   // hesap kapandı, telefondaki kayıtlar temizlendi

        // Çalışan davet koduyla şifresini belirler ve girer; kayıtlar iner
        rule.onNodeWithText("Şifremi unuttum / Davet kodum var").performClick(); rule.waitForIdle()
        // Alanlar: 0 e-posta, 1 kod, 2 yeni şifre, 3 tekrar
        fields()[0].performTextReplacement(staff); fields()[1].performTextInput(TestServer.code(staff, "invite"))
        fields()[2].performTextReplacement("usta1234"); fields()[3].performTextReplacement("usta1234")
        shot("115-davet-kodu")
        rule.onNodeWithText("Şifreyi kaydet ve gir").performScrollTo().performClick()
        rule.waitUntil(30_000) { vm.account != null && vm.store.repairs.size == 2 }
        assertEquals("staff", vm.account!!.role)
        assertTrue(vm.can(Perm.CASH_VIEW)); assertTrue(!vm.can(Perm.REPAIR_DELETE))   // davette verilen yetkilerle başladı
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Usta Mehmet · $staff — Çalışan").assertExists()
        assertTrue(!has("Çalışan davet et"))
        logoutForce()
    }

    @Test fun unverifiedLoginAndForgot() {
        // Kaydolup doğrulamadan çıkmış kişi giriş yapınca kod ekranı gelir
        val email = TestServer.email("yarim")
        Api(TestServer.base).register("Yarım İşletme", email, "gizli123", "")
        start(emptyList())
        login(email, "gizli123")
        rule.waitUntil(30_000) { has("E-postanızı doğrulayın") }
        fields()[0].performTextInput(TestServer.code(email, "verify"))
        rule.onNodeWithText("Doğrula ve gir").performClick()
        rule.waitUntil(30_000) { vm.account != null }
        logoutForce()

        // Şifremi unuttum
        java.net.URL(TestServer.base + "/__bekleme").readText()
        rule.onNodeWithText("Şifremi unuttum / Davet kodum var").performClick(); rule.waitForIdle()
        fields()[0].performTextReplacement(email)
        rule.onNodeWithText("Kod gönder").performClick()
        rule.waitUntil(30_000) { has("Bu e-postayla bir hesap varsa kod gönderildi. Gelmediyse gereksiz (spam) klasörüne bakın.") }
        fields()[1].performTextInput(TestServer.code(email, "reset"))
        fields()[2].performTextReplacement("yeni1234"); fields()[3].performTextReplacement("yeni4321")
        rule.onNodeWithText("Şifreyi kaydet ve gir").performScrollTo().performClick()
        rule.onNodeWithText("Şifreler aynı değil.").assertExists()
        fields()[3].performTextReplacement("yeni1234")
        rule.onNodeWithText("Şifreyi kaydet ve gir").performScrollTo().performClick()
        rule.waitUntil(30_000) { vm.account != null }
        logoutForce()
        login(email, "yeni1234")
        rule.waitUntil(30_000) { vm.account != null }
        logoutForce()
    }

    @Test fun localDataChoice() {
        // Sunucuda bir işletme ve bir kaydı var
        val owner = TestServer.owner("Seçim İşletme")
        runBlocking {
            val s = Store(null); val e = SyncEngine(s, File.createTempFile("esit", ".json").also { it.delete() }, EmptyCoroutineContext)
            e.bind(owner.shopId); s.upsertRepair(repair("srv", "Sunucudaki")); e.run(Api(TestServer.base), owner.token)
        }
        // Telefonda başka kayıt var: "Telefondan sil"
        start(listOf(repair("loc", "Telefondaki")))
        login(owner.email, "gizli123")
        rule.waitUntil(30_000) { has("Telefondaki kayıtlar") }
        shot("116-telefondaki-kayitlar")
        rule.onNodeWithText("Telefondan sil").performClick()
        rule.waitUntil(30_000) { vm.account != null && vm.store.repairs.map { it.name } == listOf("Sunucudaki") }
        logoutForce()

        // Tekrar: bu sefer "İşletmeye ekle"
        start(listOf(repair("loc", "Telefondaki")))
        login(owner.email, "gizli123")
        rule.waitUntil(30_000) { has("Telefondaki kayıtlar") }
        rule.onNodeWithText("İşletmeye ekle").performClick()
        rule.waitUntil(30_000) { vm.account != null && vm.store.repairs.size == 2 && vm.sync.pending().isEmpty() && !vm.syncBusy }
        logoutForce()
    }

    @Test fun deleteAccount() {
        val owner = TestServer.owner("Silinecek İşletme")
        runBlocking {
            val st = Store(null); val e = SyncEngine(st, File.createTempFile("esit", ".json").also { it.delete() }, EmptyCoroutineContext)
            e.bind(owner.shopId); st.upsertRepair(repair("d1", "Silinecek Müşteri")); e.run(Api(TestServer.base), owner.token)
        }
        start(emptyList())
        login(owner.email, "gizli123")
        rule.waitUntil(30_000) { vm.account != null && vm.store.repairs.size == 1 }
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Gizlilik politikası").performScrollTo().assertExists()
        rule.onNodeWithText("Hesabı sil").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); rule.waitForIdle()
        rule.onNodeWithText("işletmenin bütün kayıtları", substring = true).assertExists()
        val n = fields().fetchSemanticsNodes().size
        fields()[n - 1].performTextInput("yanlis1")
        rule.onNodeWithText("Kalıcı olarak sil").performClick()
        rule.waitUntil(30_000) { has("Şifre hatalı.") }
        fields()[n - 1].performTextReplacement("gizli123")
        shot("118-hesap-sil")
        rule.onNodeWithText("Kalıcı olarak sil").performClick()
        rule.waitUntil(30_000) { vm.account == null && vm.store.repairs.isEmpty() }   // hesap kapandı, telefondaki kayıtlar temizlendi
        rule.waitUntil(30_000) { has("Hesabınız ve işletmenin bütün kayıtları silindi.") }
        // Sunucuda da yok: aynı bilgilerle girilemez
        assertTrue(runCatching { Api(TestServer.base).login(owner.email, "gizli123", "B") }.isFailure)
    }
}
