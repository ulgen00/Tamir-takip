package com.cepatolyesi.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Formun içeriği en üstteyken aşağı kaydırmak paneli kapatmaz; × kapatır */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class SheetTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun has(t: String) = rule.onAllNodes(hasText(t)).fetchSemanticsNodes().isNotEmpty()

    @Test fun swipeDoesNotClose() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH) }
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick(); rule.waitForIdle()
        assertTrue(has("Yeni cihaz"))
        // İçerikte (Müşteri adı yazısının üstünden) hızlı ve uzun aşağı çekme, birkaç kez
        repeat(3) {
            rule.onNodeWithText("Müşteri adı").performTouchInput { swipeDown(startY = centerY, endY = centerY + 1200f, durationMillis = 120) }
            rule.waitForIdle()
        }
        assertTrue("Form kapanmamalı", has("Yeni cihaz"))
        rule.onNodeWithContentDescription("Kapat").performClick()
        rule.waitUntil(5_000) { !has("Yeni cihaz") }
    }
}
