package com.cepatolyesi.app

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.json.JSONObject
import com.cepatolyesi.app.ui.kurText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Üst çubuktaki dolar kuru ve TL ⇄ Dolar çevirici */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class KurTest {
    companion object { init { kurOverride = { Kur(50.93, 50.99, "harem", "05-12-2026 13:35:47", 50.798) } } }
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }

    @Test fun parse() {
        val k = kurOf(JSONObject("""{"source":"tcmb","buy":50.1,"sell":50.2,"prevClose":0,"time":"05.12.2026"}"""))
        assertEquals(50.2, k.sell, 0.0); assertEquals("TCMB", k.sourceName); assertEquals(null, k.change)
        assertEquals("50,99", kurText(50.99)); assertEquals("50,9312", kurText(50.93123))
    }

    @Test fun chipAndConverter() {
        rule.waitUntil(5_000) { rule.onAllNodesWithText("$ 50,99").fetchSemanticsNodes().isNotEmpty() }
        shot("190-dolar-kuru")
        rule.onNodeWithText("$ 50,99").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TL ⇄ Dolar çevirici").assertExists()
        rule.onNodeWithText("Kaynak: Harem Altın · 05-12-2026 13:35:47").assertExists()
        rule.onNodeWithText("50,93 ₺").assertExists(); rule.onNodeWithText("▲ %0,38").assertExists()
        fun usd() = rule.onAllNodes(hasSetTextAction())[0]
        fun tl() = rule.onAllNodes(hasSetTextAction())[1]
        fun text(n: androidx.compose.ui.test.SemanticsNodeInteraction) = n.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
        // 1 $ -> 50,99 ₺ (satış)
        assertEquals("50,99", text(tl()))
        usd().performTextReplacement("100"); rule.waitForIdle()
        assertEquals("5.099,00", text(tl()))
        // TL yazınca dolar
        tl().performTextReplacement("1019,8"); rule.waitForIdle()
        assertEquals("20,00", text(usd()))
        // Alış kuruyla: dolar tutarı kalır, TL yeniden hesaplanır
        rule.onNodeWithText("Alış kuruyla").performClick(); rule.waitForIdle()
        assertEquals("20,00", text(usd())); assertEquals("1.018,60", text(tl()))
        shot("191-dolar-cevirici")
        rule.onNodeWithContentDescription("Kapat").performClick(); rule.waitForIdle()
        rule.onNodeWithText("TL ⇄ Dolar çevirici").assertDoesNotExist()
        rule.onNodeWithContentDescription("Dolar kuru 50,99 TL").assertExists()
    }
}
