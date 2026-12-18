package com.cepatolyesi.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import com.cepatolyesi.app.AppViewModel

/**
 * Kabloyla bağlanan telefon ekranı (test, panic analizi, yazılım yükleme). Yalnızca masaüstü (Windows/Mac) programı doldurur;
 * telefonda, webde ve iPhone'da boş kalır ve "Cihaz bağla" sekmesi görünmez.
 * open(kind, id): kayıt formunu açar (0 tamir, 2 alım-satım; id null = yeni, taslaktan dolu gelir)
 */
object DeviceHook {
    var screen: (@Composable (vm: AppViewModel, padding: PaddingValues, open: (Int, String?) -> Unit) -> Unit)? = null
}
