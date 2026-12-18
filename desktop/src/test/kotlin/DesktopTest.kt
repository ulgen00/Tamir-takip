package com.cepatolyesi.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.unit.Density
import com.cepatolyesi.app.ui.AppRoot
import com.cepatolyesi.app.ui.AppTheme
import com.cepatolyesi.app.ui.LoginScreen
import com.cepatolyesi.app.ui.colorsFor
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import javax.imageio.ImageIO
import kotlin.concurrent.thread

/** Masaüstü uygulaması: giriş, tamir kaydı, sekmeler, etiket yazdırma (yerel sunucu ve sahte yazıcıyla) */
@OptIn(ExperimentalTestApi::class)
class DesktopTest {
    companion object {
        private var server: Process? = null
        var base = ""
        @BeforeClass @JvmStatic fun start() {
            File(System.getProperty("cihazio.veri")).deleteRecursively()
            val port = ServerSocket(0).use { it.localPort }
            server = ProcessBuilder("node", "--no-warnings", "../worker/api/dev-server.mjs", "$port").redirectErrorStream(true).start()
            base = "http://127.0.0.1:$port"
            repeat(100) { if (runCatching { java.net.URL("$base/api/health").readText() }.isSuccess) return; Thread.sleep(100) }
            error("sunucu açılmadı")
        }
        @AfterClass @JvmStatic fun stop() { server?.destroy() }
        fun code(email: String, purpose: String) = java.net.URL("$base/__kod?email=$email&purpose=$purpose").readText()
    }

    @Test fun fullFlow() = runDesktopComposeUiTest(width = 460, height = 900) {
        val dir = File("build/ekranlar").apply { mkdirs() }
        fun shot(n: String) { waitForIdle(); ImageIO.write(onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage(), "png", File(dir, "$n.png")) }
        fun has(t: String) = onAllNodes(hasText(t, substring = true)).fetchSemanticsNodes().isNotEmpty()
        val fields = { onAllNodes(hasSetTextAction()) }
        val vm = AppViewModel(DesktopApp).apply { apiBase = base }
        setContent {
            CompositionLocalProvider(LocalContext provides DesktopApp) {
                AppTheme(false, colorsFor(vm.palette, vm.customHue, false)) {
                    if (vm.loginRequired && vm.account == null) LoginScreen(vm) else AppRoot(vm, false)
                }
            }
        }
        // Kayıt + e-posta kodu
        shot("01-giris")
        onNodeWithText("Hesap oluştur").performClick(); waitForIdle()
        fields()[0].performTextInput("Mac Telekom"); fields()[1].performTextInput("Ayşe")
        fields()[2].performTextReplacement("mac@ornek.com"); fields()[3].performTextReplacement("gizli123"); fields()[4].performTextInput("gizli123")
        onNodeWithText("Hesabı oluştur").performScrollTo().performClick()
        waitUntil(timeoutMillis = 20_000) { has("E-postanızı doğrulayın") }
        fields()[0].performTextInput(code("mac@ornek.com", "verify"))
        onNodeWithText("Doğrula ve gir").performClick()
        waitUntil(timeoutMillis = 20_000) { vm.account != null && !vm.syncBusy }
        assertEquals("Mac Telekom", vm.shopTitle)
        shot("02-tamir-bos")

        // Tamir kaydı
        onNodeWithContentDescription("Yeni kayıt ekle").performClick(); waitForIdle()
        fields()[0].performTextInput("Mehmet Kaya"); fields()[1].performTextInput("5321234567")
        fields()[3].performTextInput("35601506")
        waitUntil(timeoutMillis = 10_000) { has("Samsung Galaxy Alpha") }
        shot("03-yeni-kayit")
        onNodeWithText("Kaydet").performScrollTo().performClick()
        waitUntil(timeoutMillis = 10_000) { has("Mehmet Kaya · 0532 123 45 67") }
        shot("04-liste")
        waitUntil(timeoutMillis = 20_000) { vm.syncPending == 0 && !vm.syncBusy }
        vm.scheduleSync(0); waitUntil(timeoutMillis = 20_000) { vm.sync.pending().isEmpty() && !vm.syncBusy }
        assertTrue(vm.sync.since > 0)

        // Etiket: sahte yazıcıya gönder (TSPL), resim çizimi Java 2D ile
        val got = java.io.ByteArrayOutputStream()
        val ps = ServerSocket(0)
        thread { ps.accept().use { it.getInputStream().copyTo(got) } }
        vm.updatePrinter(vm.printer.copy(ip = "127.0.0.1", port = ps.localPort))
        val r = vm.store.repairs.single()
        val bmp = LabelPrinter.render(r, vm.printer, vm.labelTemplate, vm.labelShop)
        ImageIO.write(bmp.image, "png", File(dir, "05-etiket.png"))
        val err = kotlinx.coroutines.runBlocking { LabelPrinter.print(r, vm.printer, vm.labelTemplate, vm.labelShop) }
        assertEquals(null, err)
        Thread.sleep(800); ps.close()
        val text = String(got.toByteArray(), Charsets.ISO_8859_1)
        assertTrue(text, text.startsWith("SIZE 60 mm,30 mm") && text.contains("BITMAP 0,0,") && text.contains("PRINT 1,1"))

        // Sekmeler (dar pencerede alt çubuk)
        for ((t, n) in listOf("Al-Sat" to "06-alim-satim", "Stok" to "07-stok", "Kasa" to "08-kasa", "Özet" to "09-ozet", "IMEI" to "10-imei", "Ayarlar" to "11-ayarlar")) {
            // Üst sekmeli düzende menü düğmesi yok; sekme doğrudan tıklanır
            if (onAllNodes(hasContentDescription("Seçenekler")).fetchSemanticsNodes().isNotEmpty()) { onNodeWithContentDescription("Seçenekler").performClick(); waitForIdle() }
            onAllNodes(hasText(t)).fetchSemanticsNodes().let { onAllNodes(hasText(t))[it.size - 1].performClick() }
            waitForIdle(); shot(n)
        }
        assertTrue(!has("Uygulama simgesi"))   // masaüstünde simge bölümü yok
    }

    /** Cihaz testi QR'ı (Compose ile çizilen, Android/Mac/iPhone ortak) okuyucuyla okunur */
    @Test fun qrImageScans() = runDesktopComposeUiTest(width = 300, height = 300) {
        val url = "https://cep-atolyesi-api.hvt8b9y5zt.workers.dev/t/0123456789abcdef0123"
        setContent { com.cepatolyesi.app.ui.QrImage(url, androidx.compose.ui.Modifier.size(260.dp)) }
        val img = onAllNodes(androidx.compose.ui.test.isRoot()).onLast().captureToImage().toAwtImage()
        ImageIO.write(img, "png", File("build/ekranlar/12-qr.png").apply { parentFile.mkdirs() })
        val bmp = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(com.google.zxing.client.j2se.BufferedImageLuminanceSource(img)))
        assertEquals(url, com.google.zxing.qrcode.QRCodeReader().decode(bmp).text)
    }
}
