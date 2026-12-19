package com.cepatolyesi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.rememberWindowState
import com.cepatolyesi.app.ui.AppRoot
import com.cepatolyesi.app.ui.AppTheme
import com.cepatolyesi.app.ui.LoginScreen
import com.cepatolyesi.app.ui.colorsFor
import kotlinx.coroutines.delay

/** Masaüstü uygulamasının tek bağlamı (veri klasörü, ayarlar) */
object DesktopApp : android.app.Application()

/** Masaüstü sürüm numarası (build.gradle.kts'teki packageVersion ile aynı tutulur) */
object BuildConfigInfo {
    fun versionName(ctx: android.content.Context): String = DESKTOP_VERSION + " (Mac/PC)"
}
const val DESKTOP_VERSION = "10.7"

fun main() = application {
    // Kablolu cihaz ekranı yalnızca masaüstünde
    com.cepatolyesi.app.ui.TopTabs.on = true
    com.cepatolyesi.app.ui.DeviceHook.screen = { vm, padding, open -> com.cepatolyesi.app.cihaz.CihazEkrani(vm, padding, open) }
    val vm = remember { AppViewModel(DesktopApp) }
    val state = rememberWindowState(size = DpSize(1280.dp, 820.dp), position = WindowPosition(Alignment.Center))
    val icon = remember { runCatching { BitmapPainter(DesktopApp::class.java.getResourceAsStream("/simge.png")!!.use { loadImageBitmap(it) }) }.getOrNull() }
    // Görev çubuğu bildirim alanı simgesi: iş bitince Windows bildirimi buradan gösterilir
    if (icon != null) Tray(icon, state = com.cepatolyesi.app.cihaz.Bildirim.tray, tooltip = "Cihazio")
    Window(onCloseRequest = ::exitApplication, state = state, title = "Cihazio", icon = icon) {
        window.minimumSize = java.awt.Dimension(380, 600)
        com.cepatolyesi.app.cihaz.Bildirim.pencere = window
        // Pencere açıkken düzenli eşitleme (telefondaki "uygulama önde" gibi)
        DisposableEffect(Unit) { vm.foreground(true); onDispose { vm.foreground(false) } }
        val dark = when (vm.theme) { ThemeMode.AUTO -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
        CompositionLocalProvider(LocalContext provides DesktopApp) {
            AppTheme(dark, colorsFor(vm.palette, vm.customHue, dark)) {
                Box(Modifier.fillMaxSize()) {
                    if (vm.loginRequired && vm.account == null) LoginScreen(vm) else AppRoot(vm, dark)
                    ToastHost(Modifier.align(Alignment.BottomCenter))
                    com.cepatolyesi.app.cihaz.BildirimPenceresi()
                }
            }
        }
    }
}

/** android.widget.Toast karşılığı: altta birkaç saniye görünen kısa mesaj */
@androidx.compose.runtime.Composable
private fun ToastHost(modifier: Modifier) {
    val msg by android.widget.Toast.current
    LaunchedEffect(msg) { if (msg != null) { delay(3500); android.widget.Toast.current.value = null } }
    msg?.let {
        Text(it, color = Color.White, modifier = modifier.padding(bottom = 90.dp, start = 24.dp, end = 24.dp)
            .background(Color(0xE0303030), RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 10.dp))
    }
}
