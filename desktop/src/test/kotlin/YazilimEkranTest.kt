package com.cepatolyesi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.cihaz.*
import com.cepatolyesi.app.ui.AppTheme
import com.cepatolyesi.app.ui.LocalColors
import com.cepatolyesi.app.ui.colorsFor
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO

/** Yazılım yükle: solda seçim, sağda Türkçe anlık işlem kaydı */
@OptIn(ExperimentalTestApi::class)
class YazilimEkranTest {
    @Test fun ekran() = runDesktopComposeUiTest(width = 1280, height = 820) {
        val vm = AppViewModel(DesktopApp)
        val st = YazilimDurum().apply {
            kod = "iPhone15,2"; calisiyor = true; adim = "Sistem dosyaları telefona gönderiliyor (en uzun adım)"; ilerleme = 0.38f; adimYuzde = 0.47f
            listOf("idevicerestore 1.0.0", "Found device in Normal mode", "ECID: 6786452103610398", "Identified device as d73ap, iPhone15,2", "Device Product Version: 27.3",
                "IPSW Product Version: 27.3", "Variant: Customer Erase Install (IPSW)", "This restore will erase all device data.", "Checking IPSW for required components...",
                "All required components found in IPSW", "Getting ApNonce in normal mode... f6 b3", "Trying to fetch new SHSH blob", "Received SHSH blobs",
                "Entering recovery mode...", "Device entered recovery mode", "Sending iBEC (1234 bytes)...", "Waiting for NAND (28)", "Sending filesystem now...")
                .forEach { l -> Ceviri.cevir(l)?.let { ekle(it.metin, it.tur) } }
        }
        val d = Cihaz(Cihaz.Tur.IPHONE, "00008120-001", marka = "Apple", model = "iPhone 14 Pro", kod = "iPhone15,2")
        setContent {
            CompositionLocalProvider(LocalContext provides DesktopApp) {
                AppTheme(false, colorsFor(vm.palette, vm.customHue, false)) {
                    Row(Modifier.fillMaxSize().background(LocalColors.current.bg).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.width(430.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { YazilimSol(st, d) { it } }
                        Box(Modifier.weight(1f)) { YazilimSag(st) }
                        BildirimPenceresi()
                    }
                }
            }
        }
        waitForIdle()
        onNodeWithText("Apple kurulum iznini verdi").assertExists()
        ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(File("build/ekranlar").apply { mkdirs() }, "yazilim-kayit.png"))
        // Bitince program içi bildirim penceresi
        Bildirim.goster(true, "Yazılım yükleme tamamlandı", "iPhone 14 Pro: Telefon aktive edildi")
        waitForIdle()
        onNodeWithText("Yazılım yükleme tamamlandı").assertExists()
        ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File("build/ekranlar", "bildirim.png"))
        onNodeWithText("Tamam").performClick(); waitForIdle()
        org.junit.Assert.assertNull(Bildirim.acik)
        // Aktivasyon Kilidi: Apple hesabı formu
        val istek = IcloudIstek(listOf(Kurulum.Alan("login", "Apple ID", false), Kurulum.Alan("password", "Password", true)), null, kotlinx.coroutines.CompletableDeferred())
        st.icloud = istek; waitForIdle()
        onNodeWithText("Aktivasyon Kilidi (iCloud)").assertExists()
        ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File("build/ekranlar", "icloud.png"))
        onAllNodes(hasSetTextAction())[0].performTextInput("sahip@icloud.com"); onAllNodes(hasSetTextAction())[1].performTextInput("gizli")
        onNodeWithText("Kilidi aç ve aktive et").performClick(); waitForIdle()
        org.junit.Assert.assertEquals(mapOf("login" to "sahip@icloud.com", "password" to "gizli"), istek.cevap.getCompleted())
    }
}
