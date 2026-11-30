package com.cepatolyesi.app.ui

import androidx.compose.runtime.Composable

/** Telefon numarasını forma uygun yapar: +90 532…, 0090…, 532… → 0532 123 45 67; yabancı numara olduğu gibi kalır */
fun normalizePhone(raw: String): String {
    val d = raw.filter(Char::isDigit)
    val local = when {
        d.startsWith("0090") && d.length == 14 -> d.drop(4)
        d.startsWith("90") && d.length == 12 -> d.drop(2)
        d.startsWith("0") && d.length == 11 -> d.drop(1)
        d.length == 10 && !raw.trim().startsWith("+") -> d
        else -> null
    }
    return if (local != null) com.cepatolyesi.app.fmtPhone("0$local") else raw.trim()
}

/** Rehberden kişi seçme yalnızca telefonda; masaüstünde düğme yok */
@Composable
fun ContactPickButton(onPicked: (name: String, phone: String) -> Unit) {}
