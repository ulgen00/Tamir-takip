package com.cepatolyesi.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Tamir cihazı ekran kilidi: PIN / şifre / desen (çizerek ve dokunarak), kart, etiket, JSON */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class LockTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun shot(n: String) { rule.waitForIdle(); captureScreenRoboImage("build/ekranlar/$n.png") }
    private fun field(i: Int) = rule.onAllNodes(hasSetTextAction())[i]
    private fun dot(d: Int, w: Float, h: Float) = Offset(w * ((d - 1) % 3 + .5f) / 3f, h * ((d - 1) / 3 + .5f) / 3f)

    @Test fun lockKinds() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateMode(ShopMode.BOTH); vm.store.fromJson("{}") }

        // Yeni cihaz, PIN
        rule.onNodeWithContentDescription("Yeni kayıt ekle").performClick()
        field(0).performTextInput("Ayşe Yılmaz"); field(1).performTextInput("5321234567"); field(2).performTextInput("Samsung A54")
        rule.onNodeWithText("PIN").performScrollTo().performClick()
        field(4).performTextInput("12a34")          // yalnızca rakam
        rule.onNode(hasText("1234")).assertExists()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        val r = vm.store.repairs.single()
        assertEquals("pin" to "1234", r.lockType to r.lock)
        rule.onNodeWithText("PIN 1234").assertExists()   // kartta

        // Desen: çizerek 1-2-3-6-9
        rule.onNodeWithText("Samsung A54").performClick()
        rule.onNodeWithText("Desen").performScrollTo().performClick()
        val pad = rule.onNodeWithContentDescription("Desen alanı").performScrollTo()
        pad.performTouchInput {
            down(dot(1, width.toFloat(), height.toFloat()))
            for (d in listOf(2, 3, 6, 9)) { moveTo(dot(d, width.toFloat(), height.toFloat())) }
            up()
        }
        rule.onNodeWithText("Desen: 1-2-3-6-9").assertExists()
        shot("90-desen")
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals("desen" to "12369", vm.store.repairs.single().let { it.lockType to it.lock })
        rule.onNodeWithText("Desen 1-2-3-6-9").assertExists()
        assertEquals("Desen 1-2-3-6-9", LabelTemplate.fill("{sifre}", vm.store.repairs.single()))
        shot("91-kart-desen")

        // Dokunarak: temizle, 7 sonra 5 sonra 3
        rule.onNodeWithText("Samsung A54").performClick()
        rule.onNodeWithText("Temizle").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Desen alanı").performScrollTo()
        for (d in listOf(7, 5, 3)) rule.onNodeWithContentDescription("Desen alanı").performTouchInput { click(dot(d, width.toFloat(), height.toFloat())) }
        rule.waitForIdle()
        rule.onNodeWithText("Desen: 7-5-3").assertExists()
        // Şifre seçilince desen kaydedilmez; boş şifre = kilit yok
        rule.onNodeWithText("Şifre").performScrollTo().performClick()
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals("" to "", vm.store.repairs.single().let { it.lockType to it.lock })

        rule.onNodeWithText("Samsung A54").performClick()
        rule.onNodeWithText("Şifre").performScrollTo().performClick()
        field(4).performTextInput("Abc.123")
        rule.onNodeWithText("Kaydet").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Şifre Abc.123").assertExists()

        val s2 = Store(null); s2.fromJson(vm.store.toJson()); assertEquals(vm.store.repairs.toList(), s2.repairs.toList())
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
