package com.cepatolyesi.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Özet: günlük özet kartı */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class DailyTest {
    companion object { init { kurOverride = { Kur(50.93, 50.99, "harem", "", 0.0) } } }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]

    @Test fun titles() {
        assertEquals("Bugün · 7 Aralık", com.cepatolyesi.app.ui.dayTitle("2026-12-07", "2026-12-07"))
        assertEquals("Dün · 6 Aralık", com.cepatolyesi.app.ui.dayTitle("2026-12-06", "2026-12-07"))
        assertEquals("31 Aralık 2025", com.cepatolyesi.app.ui.dayTitle("2025-12-31", "2026-01-02"))
    }

    @Test fun daily() {
        val d = today(); val y = LocalDate.now().minusDays(1).toString()
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}")
            val s = vm.store
            s.upsertRepair(Repair("r1", d, "Ali", "05321234567", "iPhone 13", "Ekran", "", "", 2000.0, 0.0, 0, null))
            s.upsertRepair(Repair("r2", y, "Can", "05421234567", "Galaxy A54", "Batarya", "", "", 1500.0, 0.0, ST_DELIVERED, null, doneDate = d))
            s.upsertPhone(Phone("p1", "iPhone 12", "", "", "", d, 9000.0, "Ayşe", "", "", "", null))
            s.upsertPhone(Phone("p2", "Redmi 12", "", "", "", y, 4000.0, "Mehmet", "", "", "", null, sold = true, saleDate = d, salePrice = 5500.0))
            s.tx.add(Tx("t1", "in", 1500.0, "Tamir", d, "", null)); s.tx.add(Tx("t2", "in", 5500.0, "Satış", d, "", null))
            s.tx.add(Tx("t3", "out", 9000.0, "Telefon alışı", d, "", null)); s.tx.add(Tx("t4", "out", 300.0, "Kira", y, "", null))
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Özet").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Günlük özet").assertExists()
        rule.onNodeWithText("Gelir ${money(7000.0)} − Gider ${money(9000.0)}").assertExists()
        rule.onNodeWithText("1 · ${money(1500.0)}").assertExists()                // teslim edilen
        rule.onNodeWithText("1 · kâr ${money(1500.0)}").assertExists()            // satılan
        rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/220-gunluk-ozet.png")
        rule.onNodeWithContentDescription("Önceki gün").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Gelir ${money(0.0)} − Gider ${money(300.0)}").assertExists()
        rule.onNodeWithText("Kira").assertExists()
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
