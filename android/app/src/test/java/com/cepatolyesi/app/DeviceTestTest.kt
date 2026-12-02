package com.cepatolyesi.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.viewModelScope
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Tamir kaydında "Cihazı test et": QR görünür, test sayfasından gelen sonuç kayda eklenir ve eşitlenir */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class DeviceTestTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun has(t: String) = rule.onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
    private fun ui(block: suspend () -> Unit) { rule.runOnUiThread { vm.viewModelScope.launch { block() } } }

    @Test fun qrTestFlow() {
        val owner = TestServer.owner("Test Telekom")
        rule.runOnUiThread {
            vm.apiBase = TestServer.base; vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.updateShopName(DEFAULT_SHOP)
            vm.store.fromJson("{}"); vm.sync.reset(); vm.loginRequired = true
        }
        if (vm.account != null) { ui { vm.logout(force = true) }; rule.waitUntil(30_000) { vm.account == null } }
        ui { vm.login(owner.email, "gizli123") }
        rule.waitUntil(30_000) { vm.account?.email == owner.email && !vm.syncBusy }
        rule.runOnUiThread { vm.store.upsertRepair(Repair("rq1", today(), "Ayşe Yılmaz", "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 1, null)); vm.scheduleSync(0) }
        rule.waitUntil(30_000) { vm.sync.pending().isEmpty() && !vm.syncBusy }

        rule.onNodeWithText("iPhone 13").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Cihazı test et").performScrollTo().performClick()
        runCatching { rule.waitUntil(60_000) { has("Sonuç bekleniyor") } }.onFailure {
            val roots = rule.onAllNodes(androidx.compose.ui.test.isRoot()); val n = roots.fetchSemanticsNodes().size
            java.io.File("build/hata-cihaz-testi.txt").writeText((0 until n).joinToString("\n=====\n") { roots[it].printToString(40) } +
                "\n#####\n" + Thread.getAllStackTraces().entries.joinToString("\n\n") { (t, st) -> t.name + " " + t.state + "\n" + st.take(25).joinToString("\n") { "   $it" } }); throw it
        }
        rule.onNodeWithText("Sonuç bekleniyor", substring = true).assertExists()   // QR'ın gösterildiği bölüm
        // Test edilen telefon testi bitirip sonucu gönderir (test sayfasının yaptığı)
        val code = java.net.URL(TestServer.base + "/__son-test").readText()
        val c = java.net.URL("${TestServer.base}/t/$code/sonuc").openConnection() as java.net.HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write("""{"items":[{"k":"dokunmatik","t":"Dokunmatik","r":"ok"},{"k":"hoparlor","t":"Hoparlör","r":"fail","n":"cızırtı"},{"k":"onkamera","t":"Ön kamera","r":"ok"}],"note":"Arka cam çatlak","device":"iPhone (iOS 18.1)"}""".toByteArray()) }
        assertEquals(200, c.responseCode)
        rule.waitUntil(30_000) { has("Test tamamlandı ve kayda eklendi") }
        rule.onNodeWithText("Hoparlör (cızırtı)").assertExists()                   // pencerede bütün maddeler
        // Sonuç kayıtlı cihaza hemen yazıldı ve sunucuya gider
        val r = vm.store.repairs.single()
        assertEquals(1, r.tests.size); assertEquals(2, r.tests[0].passed); assertEquals(listOf("Hoparlör"), r.tests[0].failed.map { it.t })
        assertEquals("Arka cam çatlak", r.tests[0].note)
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        rule.onNodeWithText("2 madde geçti · 1 sorunlu: Hoparlör", substring = true).performScrollTo().assertExists()
        shot("162-cihaz-testleri-kayitta")
        // Kayıt eşitlenince başka telefona da test sonucuyla iner
        rule.runOnUiThread { vm.scheduleSync(0) }
        rule.waitUntil(30_000) { vm.sync.pending().isEmpty() && !vm.syncBusy }
        val other = Store(null); val e = SyncEngine(other, java.io.File.createTempFile("esit", ".json").also { it.delete() }, kotlin.coroutines.EmptyCoroutineContext)
        kotlinx.coroutines.runBlocking { e.bind(owner.shopId); e.run(Api(TestServer.base), owner.token) }
        assertEquals("Hoparlör", other.repairs.single().tests.single().failed.single().t)
        // WhatsApp'ta "Test sonuçları" mesajı
        assertTrue(WhatsApp.messages(r, "Test Telekom").any { it.first == "Test sonuçları" && it.second.contains("sorunlu: Hoparlör") })
        assertEquals("Cihazınız hazır", WhatsApp.messages(r, "X").last().first)
        ui { vm.logout(force = true) }; rule.waitUntil(30_000) { vm.account == null }
    }

    /** Alım-satım: satın almadan önce test (kayıt yokken), sorunlu sonuçta alış uyarısı, sonuç telefon kaydında */
    @Test fun phoneBuyTest() {
        val owner = TestServer.owner("Alım Telekom")
        rule.runOnUiThread {
            vm.apiBase = TestServer.base; vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.updateShopName(DEFAULT_SHOP)
            vm.store.fromJson("{}"); vm.sync.reset(); vm.loginRequired = true
        }
        if (vm.account != null) { ui { vm.logout(force = true) }; rule.waitUntil(30_000) { vm.account == null } }
        ui { vm.login(owner.email, "gizli123") }
        rule.waitUntil(30_000) { vm.account?.email == owner.email && !vm.syncBusy }
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Alım-Satım").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Telefon al").performClick(); rule.waitForIdle()
        val field = { k: Int -> rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[k] }
        field(0).performTextInput("Samsung Galaxy S21")
        rule.onNodeWithText("Cihazı test et").performScrollTo().performClick()
        runCatching { rule.waitUntil(60_000) { has("Sonuç bekleniyor") } }.onFailure { shot("hata-telefon-testi"); throw it }
        val code = java.net.URL(TestServer.base + "/__son-test").readText()
        // Test sayfası, kaydedilmemiş telefonun modelini gösterir
        assertTrue(java.net.URL("${TestServer.base}/t/$code").readText().contains("Samsung Galaxy S21"))
        val c = java.net.URL("${TestServer.base}/t/$code/sonuc").openConnection() as java.net.HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write("""{"items":[{"k":"dokunmatik","t":"Dokunmatik","r":"ok"},{"k":"biyometrik","t":"Parmak izi / yüz tanıma","r":"fail"}],"device":"SM-G991B (Android 14)"}""".toByteArray()) }
        assertEquals(200, c.responseCode)
        rule.waitUntil(30_000) { has("Test tamamlandı ve kayda eklendi") }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        rule.onNodeWithText("1 madde geçti · 1 sorunlu: Parmak izi / yüz tanıma", substring = true).performScrollTo().assertExists()
        // Alışın geri kalanı
        field(3).performTextInput("9000"); field(5).performTextInput("Hakan Öz")
        shot("163-alis-cihaz-testi")
        rule.onNodeWithText("Alışı kaydet").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Cihaz testinde sorunlu çıkan maddeler var: Parmak izi / yüz tanıma", substring = true).assertExists()
        rule.onNodeWithText("Evet").performClick(); rule.waitForIdle()
        val p = vm.store.phones.single()
        assertEquals("Samsung Galaxy S21", p.model); assertEquals(1, p.tests.size); assertEquals("Parmak izi / yüz tanıma", p.tests[0].failed.single().t)
        ui { vm.logout(force = true) }; rule.waitUntil(30_000) { vm.account == null }
    }
}
