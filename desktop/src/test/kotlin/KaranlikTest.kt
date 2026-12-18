package com.cepatolyesi.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import com.cepatolyesi.app.ui.AppRoot
import com.cepatolyesi.app.ui.AppTheme
import com.cepatolyesi.app.ui.DeviceHook
import com.cepatolyesi.app.ui.TopTabs
import com.cepatolyesi.app.ui.colorsFor
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/** Karanlık modda masaüstü ekranları (okunabilirlik için görüntü) */
@OptIn(ExperimentalTestApi::class)
class KaranlikTest {
    @Test fun karanlik() = runDesktopComposeUiTest(width = 1280, height = 800) {
        TopTabs.on = true
        DeviceHook.screen = { vm, p, open -> com.cepatolyesi.app.cihaz.CihazEkrani(vm, p, open, liste = { emptyList() }, araclarVar = false, surekli = false) }
        val vm = AppViewModel(DesktopApp)
        val palet = System.getProperty("palet") ?: "bordo"
        setContent {
            CompositionLocalProvider(LocalContext provides DesktopApp) {
                AppTheme(true, colorsFor(palet, vm.customHue, true)) { AppRoot(vm, true) }
            }
        }
        waitForIdle()
        val dir = File("build/ekranlar").apply { mkdirs() }
        fun cek(ad: String) = ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(dir, "karanlik-$ad.png"))
        cek("tamir")
        onNodeWithText("Ayarlar").performClick(); waitForIdle(); cek("ayarlar")
        onNodeWithText("Cihaz bağla").performClick(); waitForIdle(); cek("cihaz")
        onNodeWithText("Yazılım yükle").performClick(); waitForIdle(); cek("yazilim")
        onNodeWithText("Özet").performClick(); waitForIdle(); cek("ozet")
        TopTabs.on = false; DeviceHook.screen = null
    }
}
