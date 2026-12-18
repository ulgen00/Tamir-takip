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

/** Masaüstü: sekmeler üstte baloncuk olarak, soldaki menü yok */
@OptIn(ExperimentalTestApi::class)
class UstSekmeTest {
    @Test fun ustSekmeler() = runDesktopComposeUiTest(width = 1280, height = 800) {
        TopTabs.on = true
        DeviceHook.screen = { vm, p, open -> com.cepatolyesi.app.cihaz.CihazEkrani(vm, p, open, liste = { emptyList() }, araclarVar = false, surekli = false) }
        val vm = AppViewModel(DesktopApp)
        setContent {
            CompositionLocalProvider(LocalContext provides DesktopApp) {
                AppTheme(false, colorsFor(vm.palette, vm.customHue, false)) { AppRoot(vm, false) }
            }
        }
        waitForIdle()
        onNodeWithText("Yönetim paneli").assertDoesNotExist()
        onNodeWithText("Stok").performClick(); waitForIdle()
        onNodeWithText("Cihaz bağla").performClick(); waitForIdle()
        onNodeWithText("Telefon bulunamadı").assertExists()
        onNodeWithText("Yazılım yükle").performClick(); waitForIdle()
        ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(File("build/ekranlar").apply { mkdirs() }, "cihaz-tam-ekran.png"))
        onNodeWithText("Tamir").performClick(); waitForIdle()
        ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(File("build/ekranlar").apply { mkdirs() }, "ust-sekmeler.png"))
        TopTabs.on = false; DeviceHook.screen = null
    }
}
