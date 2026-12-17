package com.cepatolyesi.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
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

/** Geniş ekran (web paneli) düzeni: yan menü, üstte ekle düğmesi, ortada açılan form */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1440dp-h900dp-mdpi")
class WideTest {
    companion object { init { kurOverride = { Kur(50.93, 50.99, "harem", "", 50.80) } } }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/genis/$n.png") }
    private fun go(t: String) { rule.onNode(hasText(t, substring = false) and hasClickAction() and androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab)).performClick(); rule.waitForIdle() }

    @Test fun desktopLayout() {
        rule.runOnUiThread { storeSeed(vm) }
        rule.waitForIdle()
        // Telefon gezinmesi yok; yan menü ve üstte ekle düğmesi var
        assertEquals(0, rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Seçenekler")).fetchSemanticsNodes().size)
        rule.onNodeWithText("Yönetim paneli").assertIsDisplayed()
        shot("1-tamir")
        rule.onNodeWithText("Yeni cihaz").performClick(); rule.waitForIdle()
        rule.onNodeWithText("Temizle").assertIsDisplayed()
        shot("2-yeni-cihaz")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        go("Alım-Satım"); shot("3-alim-satim")
        go("Müşteriler"); shot("4-musteriler")
        go("Stok"); shot("5-stok")
        go("Özet"); shot("6-ozet")
        go("Kasa"); shot("7-kasa")
        rule.runOnUiThread { vm.updateTheme(ThemeMode.DARK) }; go("Tamir")
        shot("8-koyu")
        rule.runOnUiThread { vm.updateTheme(ThemeMode.AUTO) }
    }
}
