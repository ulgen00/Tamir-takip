// Kamera, kimlik ve rehber ekranlarının tarayıcı karşılıkları (Android'deki Scanner.kt, IdScan.kt, Contacts.kt)
package com.cepatolyesi.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.IdCard
import com.cepatolyesi.app.WebApp
import com.cepatolyesi.app.WebPickers
import com.cepatolyesi.app.imeiFromAll
import com.cepatolyesi.app.jsFsGet
import com.cepatolyesi.app.jsHasBarcode
import com.cepatolyesi.app.jsHasContacts
import com.cepatolyesi.app.jsPickContact
import com.cepatolyesi.app.jsScanClose
import com.cepatolyesi.app.jsScanHint
import com.cepatolyesi.app.jsScanImage
import com.cepatolyesi.app.jsScanOpen
import com.cepatolyesi.app.jsScanStatus
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Fotoğraftaki barkodlar (galeriden IMEI okuma); tarayıcı desteklemiyorsa null */
suspend fun scanPhoto(ctx: Context, uri: Uri): List<String>? {
    if (!jsHasBarcode()) return null
    val data = uri.path?.let { jsFsGet(it) } ?: return null
    return suspendCancellableCoroutine { cont -> jsScanImage(data) { r -> if (cont.isActive) cont.resume(r?.split('\n')?.filter { it.isNotEmpty() }) } }
}

/** Kamera: IMEI barkodu görülünce onImei çağrılır ve kapanır */
@Composable
fun ScannerDialog(onImei: (String) -> Unit, onClose: () -> Unit) =
    BarcodeScanDialog("IMEI barkodunu çerçeveye getirin", "Barkod görüldü ama IMEI değil. IMEI barkodunu çerçeveye getirin.",
        pick = { imeiFromAll(it) }, continuous = false, onCode = onImei, onClose = onClose)

/**
 * Genel barkod okuyucu: tarayıcının kamerası ve barkod okuyucusu, sayfanın üstünde tam ekran.
 * continuous: okudukça kapanmaz (stok sayımı); aynı barkod 1,5 sn içinde tekrar sayılmaz.
 */
@Composable
fun BarcodeScanDialog(startHint: String, wrongHint: String = startHint, pick: (List<String>) -> String? = { it.firstOrNull() },
                      continuous: Boolean = false, status: String = "", onCode: (String) -> Unit, onClose: () -> Unit) {
    val code by rememberUpdatedState(onCode)
    val close by rememberUpdatedState(onClose)
    val choose by rememberUpdatedState(pick)
    if (!jsHasBarcode()) {
        // Safari ve Firefox kamerayla barkod okuyamıyor
        Dialog(onDismissRequest = { close() }) {
            Column(Modifier.widthIn(max = 420.dp).background(LocalColors.current.surf, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Kamerayla okuma bu tarayıcıda yok", style = MaterialTheme.typography.titleLarge)
                Text("Bu tarayıcı barkod okumayı desteklemiyor. Numarayı elle yazın ya da Chrome veya Edge ile açın; telefonda Cihazio uygulaması da okur.", style = mutStyle)
                Button(onClick = { close() }, Modifier.fillMaxWidth()) { Text("Tamam") }
            }
        }
        return
    }
    DisposableEffect(Unit) {
        var last = ""; var lastAt = 0.0; var closed = false
        jsScanOpen(startHint, if (continuous) "Bitti" else "") { r ->
            if (closed) return@jsScanOpen
            if (r == null) { closed = true; close(); return@jsScanOpen }
            val c = choose(r.split('\n').filter { it.isNotEmpty() })
            if (c == null) { jsScanHint(wrongHint); return@jsScanOpen }
            jsScanHint(startHint)
            val now = com.cepatolyesi.app.jsNowMs()
            if (continuous) { if (c == last && now - lastAt < 1500) return@jsScanOpen; last = c; lastAt = now; code(c) }
            else { closed = true; jsScanClose(); code(c) }
        }
        onDispose { closed = true; jsScanClose() }
    }
    LaunchedEffect(status) { jsScanStatus(status) }
}

/** Kimlik kartı: ön ve arka yüzün fotoğrafı çekilir/seçilir (tarayıcıda kart yazısı okunmaz, TC ve ad elle yazılır) */
@Composable
fun IdScanDialog(vm: AppViewModel, onDone: (front: String, back: String, info: IdCard.Info) -> Unit, onClose: () -> Unit) {
    var front by remember { mutableStateOf("") }
    var back by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    fun shoot(set: (String) -> Unit) = WebPickers.takePhoto { u ->
        val id = u?.let { vm.photos.add(WebApp, it) }
        if (u != null && id == null) msg = "Fotoğraf kaydedilemedi, tekrar deneyin." else if (id != null) { msg = ""; set(id) }
    }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.widthIn(max = 420.dp).background(LocalColors.current.surf, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Kimlik fotoğrafı", style = MaterialTheme.typography.titleLarge)
            Text("Kartın önce ön, sonra arka yüzünü çekin ya da bilgisayardan seçin. TC kimlik no ve adı formda kendiniz yazın.", style = mutStyle)
            OutlinedButton(onClick = { shoot { front = it } }, Modifier.fillMaxWidth()) { Text(if (front.isEmpty()) "Ön yüz" else "Ön yüz ✓ (yeniden çek)") }
            OutlinedButton(onClick = { shoot { back = it } }, Modifier.fillMaxWidth(), enabled = front.isNotEmpty()) { Text(if (back.isEmpty()) "Arka yüz" else "Arka yüz ✓ (yeniden çek)") }
            if (msg.isNotEmpty()) Text(msg, color = LocalColors.current.out)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onDone(front, back, IdCard.Info()) }, enabled = front.isNotEmpty()) { Text("Bitti") }
                OutlinedButton(onClick = onClose) { Text("Vazgeç") }
            }
        }
    }
}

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

/** "Rehberden seç": yalnızca rehber seçmeyi destekleyen tarayıcıda (Android'de Chrome) görünür */
@Composable
fun ContactPickButton(onPicked: (name: String, phone: String) -> Unit) {
    if (!jsHasContacts()) return
    val cb by rememberUpdatedState(onPicked)
    IconButton(onClick = { jsPickContact { n, p -> if (n != null || p != null) cb(n.orEmpty().trim(), normalizePhone(p.orEmpty())) } }) {
        Icon(Icons.Filled.Contacts, "Rehberden seç")
    }
}
