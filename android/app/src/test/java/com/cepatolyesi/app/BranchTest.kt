package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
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

/** Mağazalar: ayrı kayıtlar, mağaza değiştirme, etiket adı, toplu özet, stok transferi, çalışanın tek mağazası */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class BranchTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun menu(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
    /** Uzun listede (LazyColumn) metne kaydırır; ekran dışındaki satırlar çizilmediği için performScrollTo yetmez */
    private fun lazyTo(t: String, substring: Boolean = false) {
        runCatching { rule.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onLast().performScrollToNode(hasText(t, substring = substring)) }
            .onFailure { shot("hata-kaydir"); throw it }
    }
    private fun idle() = rule.waitUntil(30_000) { !vm.syncBusy && vm.sync.pending().isEmpty() }
    private fun ui(block: suspend () -> Unit) { rule.runOnUiThread { vm.viewModelScope.launch { block() } } }
    private fun repair(id: String, name: String) = Repair(id, today(), name, "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null)

    @Test fun branches() {
        val owner = TestServer.owner("Zincir Telekom")
        val api = Api(TestServer.base)
        val kd = api.addBranch(owner.token, "Kadıköy")
        val staffEmail = TestServer.email("kd")
        val staff = TestServer.staff(owner, staffEmail)
        api.setUserBranches(owner.token, staff.userId, listOf(kd.id))
        rule.runOnUiThread {
            vm.apiBase = TestServer.base; vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.updateShopName(DEFAULT_SHOP)
            vm.store.fromJson("{}"); vm.sync.reset(); vm.loginRequired = true
        }
        ui { vm.login(owner.email, "gizli123") }
        rule.waitUntil(30_000) { vm.account != null }; idle()
        assertEquals("ana", vm.branch); assertTrue(vm.multiBranch); assertEquals("Merkez", vm.branchName)
        assertEquals("Zincir Telekom - Merkez", vm.labelShop)

        // Merkez'e kayıt, stok ve gelir
        rule.runOnUiThread {
            vm.store.upsertRepair(repair("m1", "Merkez Müşteri"))
            vm.store.addStock(StockItem("s1", STOCK_PART, "iPhone 13 ekran", 5, 900.0), toCash = false)
            vm.store.upsertTx(Tx("t1", "in", 1000.0, "Tamir", today(), "", ""))
            vm.scheduleSync(0)
        }
        idle()
        rule.onNodeWithText("Merkez Müşteri · 0532 123 45 67").assertExists()
        shot("140-sube-merkez")

        // Üst çubuktan Kadıköy'e geç: kayıtlar ayrı
        rule.onNodeWithText("Merkez").performClick(); rule.waitForIdle()
        shot("141-sube-secici")
        rule.onNodeWithText("Kadıköy").performClick()
        runCatching { rule.waitUntil(30_000) { vm.branch == kd.id } }.onFailure { throw AssertionError("mağaza=${vm.branch} meşgul=${vm.syncBusy} hata=${vm.syncError} bekleyen=${vm.sync.pending().size} menüde=${has("Mağaza açılıyor…")}", it) }
        idle()
        assertTrue(vm.store.repairs.isEmpty()); assertEquals("Zincir Telekom - Kadıköy", vm.labelShop)
        rule.runOnUiThread {
            vm.store.upsertRepair(repair("k1", "Kadıköy Müşteri"))
            vm.store.upsertTx(Tx("t2", "in", 500.0, "Tamir", today(), "", ""))
            vm.store.upsertTx(Tx("t3", "out", 200.0, "Parça", today(), "", ""))
            vm.scheduleSync(0)
        }
        idle()
        ui { vm.switchBranch("ana") }
        runCatching { rule.waitUntil(30_000) { vm.branch == "ana" }; idle() }.onFailure { throw AssertionError("mağaza=${vm.branch} meşgul=${vm.syncBusy} hata=${vm.syncError} bekleyen=${vm.sync.pending()}", it) }
        assertEquals(listOf("Merkez Müşteri"), vm.store.repairs.map { it.name })

        // Toplu özet
        menu("Özet")
        runCatching { rule.waitUntil(30_000) { has("Toplam") } }.onFailure { shot("hata-ozet"); throw it }
        rule.onNodeWithText("Gelir 1.000 ₺ · Gider 0 ₺ · 1 açık iş").assertExists()
        rule.onNodeWithText("Gelir 500 ₺ · Gider 200 ₺ · 1 açık iş").assertExists()
        rule.onNodeWithText("1.300 ₺").assertExists()
        shot("142-tum-subeler")

        // Stok transferi: Merkez'den Kadıköy'e 2
        menu("Stok")
        rule.onNodeWithText("iPhone 13 ekran").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Mağazaya gönder").performScrollTo().performClick(); rule.waitForIdle()
        rule.onAllNodes(hasText("1") and hasSetTextAction()).fetchSemanticsNodes().size.let { n -> rule.onAllNodes(hasText("1") and hasSetTextAction())[n - 1].performTextReplacement("2") }
        shot("143-subeye-gonder")
        rule.onNodeWithText("Gönder").performClick()
        rule.waitUntil(30_000) { rule.onAllNodes(hasText("mağazasına gönderildi", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        rule.waitUntil(30_000) { vm.store.stock.firstOrNull()?.qty == 3 }
        ui { vm.switchBranch(kd.id) }
        rule.waitUntil(30_000) { vm.branch == kd.id && vm.store.stock.isNotEmpty() }; idle()
        assertEquals(2, vm.store.stock.single().qty); assertEquals("iPhone 13 ekran", vm.store.stock.single().name)
        assertTrue(vm.store.stockLog.any { it.note == "Merkez mağazasından geldi" && it.delta == 2 })

        // Mağaza seçici › Tüm mağazalar: bütün işletmenin özeti
        rule.onNodeWithText("Kadıköy").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tüm mağazalar").performClick()
        runCatching { rule.waitUntil(30_000) { has("Net kâr") } }.onFailure { shot("hata-isletme"); throw it }
        rule.onNodeWithText("Bütün işletme").assertExists()
        rule.onNodeWithText("Gelir 1.500 ₺ − Gider 200 ₺").assertExists()
        lazyTo("Kasa hareketleri 3")
        shot("145-butun-isletme")
        rule.onNodeWithText("Stok 1").performClick(); rule.waitForIdle()
        lazyTo("Merkez 3 · Kadıköy 2")
        rule.onNodeWithText("5 adet").assertExists()
        shot("146-butun-isletme-stok")
        lazyTo("Stok giriş-çıkış", substring = true); rule.onNodeWithText("Stok giriş-çıkış", substring = true).performClick(); rule.waitForIdle()
        lazyTo("Merkez mağazasından geldi", substring = true)
        shot("147-butun-isletme-hareketler")
        rule.onNodeWithContentDescription("Geri").performClick(); rule.waitForIdle()
        assertTrue(!vm.showOverview && vm.branch == kd.id)

        // Ayarlar > Hesap: mağaza listesi ve çalışanın mağazası
        menu("Ayarlar"); rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Mağaza ekle").performScrollTo().assertExists()
        rule.waitUntil(30_000) { rule.onAllNodes(hasText("yetki açık · Kadıköy", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(hasText("Mağazalar"))[0].performScrollTo()   // başlık (çalışan satırında da "Mağazalar" düğmesi var)
        shot("144-subeler-ayar")
        rule.runOnUiThread { vm.viewModelScope.launch { vm.logout(force = true) } }
        rule.waitUntil(30_000) { vm.account == null }
        assertEquals("ana", vm.branch); assertTrue(vm.store.repairs.isEmpty())

        // Çalışan yalnızca Kadıköy'ü görür; mağaza seçici yok
        ui { vm.login(staffEmail, "usta1234") }
        rule.waitUntil(30_000) { vm.account != null && vm.branch == kd.id && vm.store.repairs.isNotEmpty() }; idle()
        assertFalse(vm.multiBranch)
        assertEquals(listOf("Kadıköy Müşteri"), vm.store.repairs.map { it.name })
        rule.runOnUiThread { vm.viewModelScope.launch { vm.logout(force = true) } }
        rule.waitUntil(30_000) { vm.account == null }
    }

    /** Ayarlar › Hesap › Mağaza ekle: yeni mağaza listede ve üst çubuktaki seçicide görünür */
    @Test fun addBranchFromSettings() {
        val owner = TestServer.owner("Tek Mağaza")
        rule.runOnUiThread {
            vm.apiBase = TestServer.base; vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.updateShopName(DEFAULT_SHOP)
            vm.store.fromJson("{}"); vm.sync.reset(); vm.loginRequired = true
        }
        // Önceki testten açık hesap kaldıysa çık
        if (vm.account != null) { ui { vm.logout(force = true) }; rule.waitUntil(30_000) { vm.account == null } }
        ui { vm.login(owner.email, "gizli123") }
        rule.waitUntil(30_000) { vm.account?.email == owner.email }; idle()
        assertTrue(!vm.multiBranch)
        menu("Ayarlar"); rule.onNodeWithText("Hesap").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Mağaza ekle").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); rule.waitForIdle()
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction()).onLast().performTextInput("Beşiktaş")
        shot("148-magaza-ekle")
        // Yavaş internette de (cevaplar 1,5 sn gecikir) liste yenilenmeli; önceden pencere kapanınca yenileme yarıda kalıyordu
        java.net.URL(TestServer.base + "/__yavas?ms=1500").readText()
        try {
            rule.onNodeWithText("Ekle").performClick()
            runCatching { rule.waitUntil(30_000) { has("“Beşiktaş” mağazası eklendi. Üst çubuktaki mağaza adından geçebilirsiniz; çalışanlara “Mağazalar” ile açın.") } }
                .onFailure { shot("hata-magaza-ekle"); throw it }
        } finally { java.net.URL(TestServer.base + "/__yavas?ms=0").readText() }   // diğer testler yavaşlamasın
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        assertEquals(listOf("Merkez", "Beşiktaş"), vm.account!!.branches.map { it.name })
        assertTrue(vm.multiBranch)
        rule.onNodeWithText("Beşiktaş").performScrollTo().assertExists()
        shot("149-magaza-eklendi")
        ui { vm.logout(force = true) }
        rule.waitUntil(30_000) { vm.account == null }   // sonraki testler çıkış yapılmış uygulamayla başlasın
    }
}
