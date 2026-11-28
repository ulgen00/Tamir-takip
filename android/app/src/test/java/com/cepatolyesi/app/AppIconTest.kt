package com.cepatolyesi.app

import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.pm.ShortcutManager
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Uygulama simgesi seçimi (menüdeki simge değişir) ve istenen adla ana ekran kısayolu */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class AppIconTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private fun state(n: Int) = rule.activity.packageManager.getComponentEnabledSetting(ComponentName(rule.activity, "com.cepatolyesi.app.Simge$n"))

    @Test fun pickIconAndPin() {
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread { vm.updateNav(NavMode.DRAWER); vm.updateShopName("Ulgen Telekom") }
        assertEquals(0, AppIcons.current(rule.activity))
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Uygulama simgesi ve adı").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Tamirci")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tamam").performClick()
        assertEquals(4, AppIcons.current(rule.activity))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(4))
        for (k in listOf(0, 1, 2, 3, 5, 6, 7)) assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(k))
        rule.onNodeWithText("Uygulama simgesi ve adı").performScrollTo()
        captureScreenRoboImage("build/ekranlar/130-uygulama-simgesi.png")

        // Ana ekrana kısayol: yazılan ad ve seçili simge
        val sm = rule.activity.getSystemService(ShortcutManager::class.java)
        shadowOf(sm).setIsRequestPinShortcutSupported(true)
        rule.onAllNodes(hasText("Ulgen Telekom") and hasSetTextAction())[1].performScrollTo().performTextReplacement("Ulgen Servis")   // [0] dükkan adı
        rule.onNodeWithText("Ana ekrana ekle").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText("“Ulgen Servis” simgesi ana ekrana eklenir", substring = true)).fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithText("Tamam").performClick()
        assertEquals(listOf("Ulgen Servis"), sm.pinnedShortcuts.map { it.shortLabel.toString() })

        // Klasiğe geri dön
        rule.onNode(hasContentDescription("Klasik")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tamam").performClick()
        assertEquals(0, AppIcons.current(rule.activity))
        rule.runOnUiThread { vm.updateShopName(DEFAULT_SHOP) }
    }
}
