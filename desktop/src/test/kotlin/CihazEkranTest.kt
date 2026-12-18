package com.cepatolyesi.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import com.cepatolyesi.app.cihaz.*
import com.cepatolyesi.app.ui.AppTheme
import com.cepatolyesi.app.ui.colorsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/** "Cihaz bağla" ekranı örnek cihazlarla: bilgi, uyarı, kayda ekleme, panic analizi */
@OptIn(ExperimentalTestApi::class)
class CihazEkranTest {
    private val iphone = Cihaz(Cihaz.Tur.IPHONE, "00008110-000A1B2C3D4E", marka = "Apple", model = "iPhone 13")
    private val okunan = iphone.copy(kod = "iPhone14,5", surum = "iOS 17.5.1 (21F90)", seri = "F2LXK0ABCD12", imei = "356789123456789", renk = "Mavi",
        depolama = "128 GB", bosAlan = "40.5 GB", pilSaglik = 85, pilDongu = 412, pilSeviye = 64, pilSicaklik = 30.5, aktivasyon = "Activated",
        kilit = true, kilitNot = "Bul (Find My) açık", ekstra = listOf("Model no" to "MLPF3TU/A", "Ekran kilidi" to "Var"))
    private val android = Cihaz(Cihaz.Tur.ANDROID, "R58N12ABC", marka = "Samsung", model = "Galaxy A52")

    @Test fun ekran() = runDesktopComposeUiTest(width = 1280, height = 900) {
        val dir = File("build/ekranlar").apply { mkdirs() }
        fun shot(n: String) { waitForIdle(); ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(dir, "$n.png")) }
        val vm = AppViewModel(DesktopApp)
        var acilan: Pair<Int, String?>? = null
        setContent {
            CompositionLocalProvider(LocalContext provides DesktopApp) {
                AppTheme(false, colorsFor(vm.palette, vm.customHue, false)) {
                    CihazEkrani(vm, PaddingValues(), { k: Int, id: String? -> acilan = Pair(k, id) }, liste = { listOf(iphone, android) }, okuyucu = { okunan }, araclarVar = false, surekli = false)
                }
            }
        }
        waitUntil(timeoutMillis = 5000) { onAllNodes(hasText("356789123456789")).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Dikkat: Bul (Find My) açık").assertExists()
        shot("cihaz-bilgi")
        onNodeWithText("Yeni tamir kaydı").performScrollTo().performClick(); waitForIdle()
        assertEquals(Pair<Int, String?>(0, null), acilan)
        assertEquals("356789123456789", vm.repairDraft?.imei)
        assertEquals("iPhone 13", vm.repairDraft?.model)
        assertTrue(vm.repairDraft!!.tests.single().items.any { it.k == "pil" })

        onNodeWithText("Panic analizi").performClick(); waitForIdle()
        onNodeWithText("Bağlı iPhone'dan al").assertExists()
        shot("cihaz-panic")
        onNodeWithText("Yazılım yükle").performClick(); waitForIdle()
        onNodeWithText("Kurtarma moduna al").assertExists()
        // Başlığa dokununca açılır (sürüm listesi alınamadıysa kendiliğinden açık gelir)
        if (onAllNodes(hasText("Dosya seç (.ipsw)")).fetchSemanticsNodes().isEmpty()) { onNodeWithText("Bilgisayardaki dosyadan yükle").performClick(); waitForIdle() }
        onNodeWithText("Dosya seç (.ipsw)").assertExists()
        shot("cihaz-yazilim")
    }
}
