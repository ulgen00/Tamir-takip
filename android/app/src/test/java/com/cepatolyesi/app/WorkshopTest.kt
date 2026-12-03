package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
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

/** Dış servis (cihazı başka servise gönderme) ve teknisyenler (atama, süzme, yetkiler) */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class WorkshopTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun has(t: String, sub: Boolean = false) = rule.onAllNodes(hasText(t, substring = sub)).fetchSemanticsNodes().isNotEmpty()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun start(block: Store.() -> Unit = {}) {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.store.block() }
        rule.waitForIdle()
    }
    private fun go(t: String) { rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText(t).performClick(); rule.waitForIdle() }
    /** Açılır seçim alanı (yazı alanı olarak) */
    private fun field(t: String) = rule.onNode(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.EditableText) and hasText(t))
    private fun rep(id: String, model: String, st: Int = 1, tech: String = "") =
        Repair(id, today(), "Ali Veli", "05321112233", model, "Ekran", "", "", 3000.0, 400.0, st, null, tech = tech)

    @Test fun storeLogic() {
        val s = Store(null)
        val sv = s.serviceNamed("Usta Servis", "0212 555 44 33")
        assertEquals(sv, s.serviceNamed("usta  servis"))   // aynı ad ikinci kez eklenmez
        val r = rep("r1", "iPhone 13").copy(svc = sv.id, svcName = sv.name, svcOut = today(), svcCost = 700.0)
        s.upsertRepair(r)
        assertTrue(s.repairs[0].atService); assertEquals("Dış serviste", s.repairs[0].stName)
        assertEquals(1100.0, s.repairs[0].totalCost, 0.0)
        s.upsertService(sv.copy(name = "Usta Servis Kadıköy"))
        assertEquals("Usta Servis Kadıköy", s.repairs[0].svcName)
        // Teslimde servis ücreti kasaya gider; geri gelme günü yazılır
        s.deliver(s.repairs[0])
        assertTrue(s.tx.any { it.cat == CAT_SERVICE && it.amt == 700.0 && it.type == "out" })
        assertEquals(today(), s.repairs[0].svcBack); assertFalse(s.repairs[0].atService)
        // Teknisyen
        s.upsertTech(Tech("t1", "Mehmet Usta", uid = "u1"))
        s.upsertRepair(rep("r2", "Galaxy S21", tech = "t1"))
        assertEquals("Mehmet Usta", s.techName(s.repairs[1].tech))
        // JSON ve eşitleme
        val s2 = Store(null); s2.fromJson(s.toJson())
        assertEquals(s.repairs.toList(), s2.repairs.toList()); assertEquals(s.services.toList(), s2.services.toList()); assertEquals(s.techs.toList(), s2.techs.toList())
        val s3 = Store(null); s3.applyRemote(s.snapshot().flatMap { (k, m) -> m.map { Triple(k, it.key, it.value as String?) } })
        assertEquals(s.techs.toList(), s3.techs.toList()); assertEquals(s.services.toList(), s3.services.toList())
        // Teknisyen silinince kayıt "atanmadı" olur
        s.deleteTech("t1"); assertEquals("", s.repairs[1].tech)
        // Teknisyen yetkileri teknisyen yokken gösterilmez
        assertTrue(Perm.shown(false).none { it.group == TECH_GROUP }); assertTrue(Perm.TECH_ALL in Perm.shown(true))
    }

    @Test fun sendToService() {
        start { upsertRepair(rep("r1", "iPhone 13")); upsertRepair(rep("r2", "Galaxy S21")) }
        go("Tamir")
        rule.onNodeWithText("iPhone 13").performClick(); rule.waitForIdle()
        field("Tamirde").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Dış serviste…").performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Servis adı")).performScrollTo().performTextInput("Usta Servis")
        rule.onNode(hasSetTextAction() and hasText("Servisin telefonu (isteğe bağlı)")).performTextInput("02125554433")
        rule.onNodeWithText("“Usta Servis” ekle ve seç").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Dış servis: Usta Servis").performScrollTo().assertExists()
        rule.onNode(hasSetTextAction() and hasText("Dış servis ücreti (₺)")).performTextInput("650")
        shot("200-dis-servis-form")
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        val r = vm.store.repairs.first { it.id == "r1" }
        assertTrue(r.atService); assertEquals(650.0, r.svcCost, 0.0); assertEquals(1, vm.store.services.size)
        assertEquals("02125554433", vm.store.services[0].phone)
        // Listede: durum "Dış serviste", süzgeç
        assertTrue(has("Dış servis: Usta Servis")); assertTrue(has("Dış serviste 1"))
        // İkinci cihaz: kayıtlı servis listeden seçilir
        rule.onNodeWithText("Galaxy S21").performClick(); rule.waitForIdle()
        field("Tamirde").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Dış serviste…").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Usta Servis").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(vm.store.repairs.first { it.id == "r2" }.atService); assertEquals(1, vm.store.services.size)
        rule.onNodeWithText("Dış serviste 2").performClick(); rule.waitForIdle()
        shot("201-dis-serviste-liste")
        // Geri geldi
        rule.onNodeWithText("iPhone 13").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Geri geldi").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        val back = vm.store.repairs.first { it.id == "r1" }
        assertFalse(back.atService); assertEquals(today(), back.svcBack); assertEquals("Usta Servis", back.svcName)
    }

    @Test fun techniciansOffline() {
        start { upsertRepair(rep("r1", "iPhone 13")) }
        // Teknisyen yokken alan yok
        go("Tamir")
        rule.onNodeWithText("iPhone 13").performClick(); rule.waitForIdle()
        assertFalse(has("Teknisyen"))
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        go("Ayarlar")
        rule.onNodeWithText("Teknisyenler").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Teknisyen adı")).performScrollTo().performTextInput("Mehmet Usta")
        rule.onNodeWithText("Teknisyen ekle").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        rule.onNode(hasSetTextAction() and hasText("Teknisyen adı")).performScrollTo().performTextInput("Can")
        rule.onNodeWithText("Teknisyen ekle").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        assertEquals(listOf("Mehmet Usta", "Can"), vm.store.techs.map { it.name })
        shot("202-teknisyenler")
        go("Tamir")
        rule.onNodeWithText("iPhone 13").performClick(); rule.waitForIdle()
        field("Atanmadı").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Mehmet Usta").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(vm.store.techs.first { it.name == "Mehmet Usta" }.id, vm.store.repairs[0].tech)
        assertTrue(has("Teknisyen: Mehmet Usta")); assertTrue(has("Mehmet Usta 1")); assertTrue(has("Can 0"))
        rule.onNodeWithText("Can 0").performClick(); rule.waitForIdle()
        assertFalse(has("iPhone 13"))
        rule.onNodeWithText("Mehmet Usta 1").performClick(); rule.waitForIdle()
        assertTrue(has("iPhone 13"))
        shot("203-teknisyen-suzme")
    }

    @Test fun technicianPermissions() {
        val owner = TestServer.owner("Teknisyen İşletme")
        val staff = TestServer.staff(owner)
        rule.runOnUiThread {
            vm.apiBase = TestServer.base; vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH)
            vm.store.fromJson("{}"); vm.sync.reset(); vm.loginRequired = true
        }
        rule.runOnUiThread { vm.viewModelScope.launch { vm.login(owner.email, "gizli123") } }
        rule.waitUntil(30_000) { vm.account != null && !vm.syncBusy }
        rule.runOnUiThread {
            vm.store.upsertTech(Tech("t1", "Usta", uid = staff.userId))
            vm.store.upsertRepair(rep("r1", "iPhone 13", tech = "t1")); vm.store.upsertRepair(rep("r2", "Galaxy S21"))
            vm.scheduleSync(0)
        }
        rule.waitUntil(30_000) { vm.sync.pending().isEmpty() && !vm.syncBusy }
        go("Ayarlar")
        rule.onNodeWithText("Teknisyenler").performScrollTo().performClick(); rule.waitForIdle()
        rule.waitUntil(30_000) { has("Yetkiler") }
        rule.onNodeWithText("Yetkiler").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Bütün cihazları görme").performScrollTo().performClick()   // kapat
        shot("204-teknisyen-yetkileri")
        rule.onNodeWithText("Kaydet").performClick()
        rule.waitUntil(30_000) { has("için yetkiler kaydedildi", sub = true) }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        assertEquals(false, Api(TestServer.base).users(owner.token).first { it.id == staff.userId }.perms["tamir_hepsi"])
        rule.runOnUiThread { vm.viewModelScope.launch { vm.logout(force = true) } }; rule.waitUntil(30_000) { vm.account == null }

        // Teknisyen: yalnızca kendisine atanan cihaz
        rule.runOnUiThread { vm.viewModelScope.launch { vm.login(staff.email, "usta1234") } }
        rule.waitUntil(30_000) { vm.account != null && !vm.syncBusy && vm.store.repairs.size == 2 && vm.store.techs.isNotEmpty() }
        assertTrue(vm.onlyOwnRepairs); assertEquals(listOf("r1"), vm.visibleRepairs.map { it.id })
        go("Tamir")
        assertTrue(has("iPhone 13")); assertFalse(has("Galaxy S21")); assertTrue(has("Size atanan cihazlar gösteriliyor."))
        shot("205-teknisyen-kendi-isleri")
        rule.runOnUiThread { vm.viewModelScope.launch { vm.logout(force = true) } }; rule.waitUntil(30_000) { vm.account == null }
    }
}
