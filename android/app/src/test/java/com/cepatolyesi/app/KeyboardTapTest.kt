package com.cepatolyesi.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.ui.tapHidesKeyboard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Boş yere dokunmak klavyeyi (odağı) kapatır; yazı alanı, düğme ve kaydırma kapatmaz */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyboardTapTest {
    @get:Rule val rule = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun emptyTapClearsFocus() {
        var clicks by mutableIntStateOf(0)
        rule.setContent {
            var t by remember { mutableStateOf("") }
            Column(Modifier.fillMaxSize().tapHidesKeyboard()) {
                OutlinedTextField(t, { t = it }, Modifier.testTag("alan"))
                Button(onClick = { clicks++ }) { Text("Düğme") }
                Spacer(Modifier.fillMaxWidth().height(300.dp).testTag("bos"))
            }
        }
        // Telefondaki gibi dokunmatik kip (test dokunuşları pencereyi bu kipe kendiliğinden almaz)
        rule.runOnUiThread {
            val root = android.view.View::class.java.getMethod("getViewRootImpl").invoke(rule.activity.window.decorView)
            val m = root.javaClass.getDeclaredMethod("ensureTouchModeLocally", Boolean::class.javaPrimitiveType); m.isAccessible = true; m.invoke(root, true)
        }
        val alan = rule.onNodeWithTag("alan")
        alan.performClick(); rule.waitForIdle(); alan.assertIsFocused()
        // Yazı alanına yeniden dokunmak odağı bırakmaz
        alan.performClick(); rule.waitForIdle(); alan.assertIsFocused()
        // Düğme çalışır, klavye açık kalır
        rule.onNodeWithText("Düğme").performClick(); rule.waitForIdle()
        assertEquals(1, clicks); alan.assertIsFocused()
        // Kaydırma hareketi kapatmaz
        rule.onNodeWithTag("bos").performTouchInput { swipeUp() }; rule.waitForIdle(); alan.assertIsFocused()
        // Boş yere dokununca kapanır
        rule.onNodeWithTag("bos").performClick(); rule.waitForIdle(); alan.assertIsNotFocused()
    }
}
