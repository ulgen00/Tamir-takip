package com.cepatolyesi.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import com.cepatolyesi.app.ui.AppRoot
import com.cepatolyesi.app.ui.AppTheme
import com.cepatolyesi.app.ui.LoginScreen
import com.cepatolyesi.app.ui.colorsFor
import com.cepatolyesi.app.ui.tapHidesKeyboard
import kotlinx.coroutines.delay
import platform.UIKit.UIViewController

/** iPhone uygulamasının tek bağlamı (veri klasörü, ayarlar) */
object IosApp : android.app.Application()

object BuildConfigInfo {
    fun versionName(ctx: android.content.Context): String = IOS_VERSION + " (iPhone)"
}
const val IOS_VERSION = "7.5"

private val vm by lazy { AppViewModel(IosApp) }

/** Uygulamanın ana ekranı; Xcode'daki Swift kodu bunu çerçevedeki MainViewController() ile açar (ios/src/iosMain) */
fun cihazioEkrani(): UIViewController = ComposeUIViewController {
    DisposableEffect(Unit) { KeyboardCloser.install(); onDispose { } }
    // Uygulama öndeyken düzenli eşitleme
    DisposableEffect(Unit) { vm.foreground(true); onDispose { vm.foreground(false) } }
    val dark = when (vm.theme) { ThemeMode.AUTO -> isSystemInDarkTheme(); ThemeMode.DARK -> true; ThemeMode.LIGHT -> false }
    CompositionLocalProvider(LocalContext provides IosApp) {
        AppTheme(dark, colorsFor(vm.palette, vm.customHue, dark)) {
            // Boş bir yere dokununca klavye kapanır (düğme ve yazı alanları hariç)
            Box(Modifier.fillMaxSize().tapHidesKeyboard()) {
                if (vm.loginRequired && vm.account == null) LoginScreen(vm) else AppRoot(vm, dark)
                ToastHost(Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

/** android.widget.Toast karşılığı: altta birkaç saniye görünen kısa mesaj */
@Composable
private fun ToastHost(modifier: Modifier) {
    val msg by android.widget.Toast.current
    LaunchedEffect(msg) { if (msg != null) { delay(3500); android.widget.Toast.current.value = null } }
    msg?.let {
        Text(it, color = Color.White, modifier = modifier.padding(bottom = 110.dp, start = 24.dp, end = 24.dp)
            .background(Color(0xE0303030), RoundedCornerShape(12.dp)).padding(horizontal = 16.dp, vertical = 10.dp))
    }
}
