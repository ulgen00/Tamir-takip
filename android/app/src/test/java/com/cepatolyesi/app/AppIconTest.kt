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
        rule.onNodeWithText("Uygulama ayarları").performScrollTo().performClick(); rule.waitForIdle()
        rule.onNode(hasContentDescription("Cımbız")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tamam").performClick()
        assertEquals(4, AppIcons.current(rule.activity))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(4))
        for (k in listOf(0, 1, 2, 3, 5, 6, 7)) assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(k))
        rule.onNodeWithText("Uygulama simgesi ve adı").performScrollTo()
        captureScreenRoboImage("build/ekranlar/130-uygulama-simgesi.png")

        // Ana ekrana kısayol: yazılan ad ve seçili simge
        val sm = rule.activity.getSystemService(ShortcutManager::class.java)
        shadowOf(sm).setIsRequestPinShortcutSupported(true)
        rule.onAllNodes(hasText("Ulgen Telekom") and hasSetTextAction())[1].performScrollTo().performTextReplacement("Ulgen Servis")   // [0] işletme adı
        rule.onNodeWithText("Ana ekrana ekle").performScrollTo().performClick(); rule.waitForIdle()
        assertTrue(rule.onAllNodes(hasText("“Ulgen Servis” simgesi ana ekrana eklenir", substring = true)).fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithText("Tamam").performClick()
        assertEquals(listOf("Ulgen Servis"), sm.pinnedShortcuts.map { it.shortLabel.toString() })

        // Klasiğe geri dön
        rule.onNode(hasContentDescription("Cihazio")).performScrollTo().performClick(); rule.waitForIdle()
        rule.onNodeWithText("Tamam").performClick()
        assertEquals(0, AppIcons.current(rule.activity))
        rule.runOnUiThread { vm.updateShopName(DEFAULT_SHOP) }
    }

    /** Uygulama simgesi: yuvarlak, yuvarlatılmış kare ve temalı (tek renk) maskelerde nasıl göründüğü */
    @Test fun launcherIconShapes() {
        val ctx = rule.activity
        val d = ctx.getDrawable(R.mipmap.ic_launcher) as android.graphics.drawable.AdaptiveIconDrawable
        assertTrue(d.monochrome != null)
        val px = 432; val out = android.graphics.Bitmap.createBitmap(px * 4 + 60, px, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(out); cv.drawColor(android.graphics.Color.rgb(239, 230, 214))
        fun layer(dr: android.graphics.drawable.Drawable): android.graphics.Bitmap {
            val b = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888)
            // Uyarlanabilir simgenin katmanları 108dp; görünen alan ortadaki 72dp (kenarlardan 1/6 kırpılır)
            val m = px / 4; dr.setBounds(-m, -m, px + m, px + m); dr.draw(android.graphics.Canvas(b)); return b
        }
        val bg = layer(d.background); val fg = layer(d.foreground)
        val mono = layer(d.monochrome!!.mutate().apply { setTint(android.graphics.Color.rgb(60, 45, 35)) })
        fun put(i: Int, path: android.graphics.Path, layers: List<android.graphics.Bitmap>, fill: Int? = null) {
            cv.save(); cv.translate(i * (px + 20f), 0f); cv.clipPath(path)
            fill?.let { cv.drawColor(it) }; layers.forEach { cv.drawBitmap(it, 0f, 0f, null) }; cv.restore()
        }
        val r = px.toFloat()
        put(0, android.graphics.Path().apply { addCircle(r / 2, r / 2, r / 2, android.graphics.Path.Direction.CW) }, listOf(bg, fg))
        put(1, android.graphics.Path().apply { addRoundRect(0f, 0f, r, r, r * .22f, r * .22f, android.graphics.Path.Direction.CW) }, listOf(bg, fg))
        put(2, android.graphics.Path().apply { addRoundRect(0f, 0f, r, r, r * .08f, r * .08f, android.graphics.Path.Direction.CW) }, listOf(bg, fg))
        put(3, android.graphics.Path().apply { addCircle(r / 2, r / 2, r / 2, android.graphics.Path.Direction.CW) }, listOf(mono), android.graphics.Color.rgb(226, 214, 196))
        java.io.File("build/ekranlar").mkdirs()
        java.io.File("build/ekranlar/131-simge-sekilleri.png").outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
