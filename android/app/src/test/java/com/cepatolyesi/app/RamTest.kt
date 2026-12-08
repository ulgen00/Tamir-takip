package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Telefonun RAM bilgisi: formda seçme, kayıt/eşitleme, satış etiketinde {ram} */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class RamTest {
    companion object { init { kurOverride = { Kur(50.93, 50.99, "harem", "", 0.0) } } }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]

    @Test fun dataAndLabel() {
        assertEquals("8 GB", ramText(" 8 ")); assertEquals("6 GB LPDDR5", ramText("6 GB LPDDR5")); assertEquals("", ramText(""))
        val p = Phone("p1", "Galaxy S23", "", "256 GB", "", "2026-12-01", 20000.0, "Ali", "", "", "", null, ram = "8 GB", askPrice = 25000.0)
        val s = Store(null); s.upsertPhone(p)
        val s2 = Store(null); s2.fromJson(s.toJson()); assertEquals("8 GB", s2.phones.single().ram)
        assertTrue(LabelTemplate.fields(LabelKind.SALE).contains("RAM" to "{ram}"))
        assertEquals("RAM 8 GB", LabelTemplate.phoneData(p).values["{ram}"])
        assertEquals("", LabelTemplate.phoneData(p.copy(ram = "")).values["{ram}"])
        // Etikette RAM öğesi basılır (boş etiketten daha çok siyah nokta)
        val tpl = LabelTemplate(listOf(LabelItem(kind = ItemKind.TEXT, text = "{ram}", x = 2f, y = 2f, w = 50f, size = 5f)))
        fun ink(b: android.graphics.Bitmap) = (0 until b.width).sumOf { x -> (0 until b.height).count { y -> b.getPixel(x, y) == android.graphics.Color.BLACK } }
        assertTrue(ink(LabelTemplate.render(tpl, LabelTemplate.phoneData(p), PrinterCfg())) > ink(LabelTemplate.render(tpl, LabelTemplate.phoneData(p.copy(ram = "")), PrinterCfg())))
        assertTrue(Receipt.phoneBuy("X", p, "").rows.any { it == ("RAM" to "8 GB") })
    }

    @Test fun formChip() {
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}"); vm.phoneDraft = null }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Alım-Satım").performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Telefon al").performClick(); rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction())[0].performTextInput("Galaxy S23")
        rule.onNodeWithText("8 GB").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        assertEquals("8 GB", vm.phoneDraft?.ram)
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save(); vm.phoneDraft = null }
    }
}
