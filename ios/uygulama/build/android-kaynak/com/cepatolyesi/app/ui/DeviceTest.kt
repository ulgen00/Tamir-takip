package com.cepatolyesi.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.ApiError
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.DeviceTest
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** QR kod (Compose ile çizilir; Android, Mac ve iPhone'da aynı) */
@Composable
fun QrImage(text: String, modifier: Modifier = Modifier) {
    val m = remember(text) { runCatching { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 0)) }.getOrNull() }
    Canvas(modifier.background(Color.White).padding(10.dp)) {
        m ?: return@Canvas
        val cell = minOf(size.width, size.height) / m.width
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
    }
}

/**
 * "Cihazı test et": sunucuda test oturumu açılır, QR gösterilir; test edilen telefon QR'ı okuyup
 * tarayıcıda testleri yapar. Sonuç gelince onResult ile kayda eklenir.
 */
@Composable
fun DeviceTestDialog(vm: AppViewModel, recordId: String, phone: String, kind: String = "repairs", model: String = "",
                     onResult: (DeviceTest) -> Unit, onClose: () -> Unit) {
    val c = LocalColors.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val a = vm.account
    var url by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<DeviceTest?>(null) }
    val done by rememberUpdatedState(onResult)
    LaunchedEffect(Unit) {
        if (a == null) { error = "Test için giriş yapın."; return@LaunchedEffect }
        try { withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.createTest(a.token, recordId, vm.branch, kind, model) }.let { (t, u) -> code = t; url = u } }
        catch (e: ApiError) { error = e.message ?: "Test başlatılamadı."; return@LaunchedEffect }
        // Sonucu bekle (2 saat geçerli; pencere açık kaldıkça birkaç saniyede bir bakılır)
        while (result == null) {
            delay(2500)
            val (st, r) = try { withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.getTest(a.token, code) } } catch (e: ApiError) { continue }
            if (st == "done" && r != null) { result = r; done(r) }
            if (st == "expired") { error = "Test bağlantısının süresi doldu. Pencereyi kapatıp yeniden açın."; break }
        }
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = wideDialogProps()) {
        Column(Modifier.padding(16.dp).widthIn(max = 440.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(18.dp)
            .heightIn(max = 680.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Cihaz testi", style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
            val r = result
            when {
                r != null -> {
                    Text("Test tamamlandı ve kayda eklendi ✓", color = c.inc, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    TestSummary(r, expanded = true)
                }
                error.isNotEmpty() -> Text(error, color = c.out, modifier = Modifier.padding(top = 8.dp))
                url == null -> CircularProgressIndicator(Modifier.padding(24.dp))
                else -> {
                    Text("Test edilecek telefonun kamerasıyla QR'ı okutun. Tarayıcıda test sayfası açılır; testler bitince sonuç buraya gelir.",
                        style = mutStyle, modifier = Modifier.padding(top = 6.dp))
                    QrImage(url!!, Modifier.padding(top = 12.dp).size(230.dp))
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("  Sonuç bekleniyor…", style = mutStyle)
                    }
                    Text("Bağlantı 2 saat geçerli. Kurulum gerekmez; iPhone ve Android'de çalışır.", style = mutStyle, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    if (com.cepatolyesi.app.WhatsApp.number(phone) != null) TextButton(onClick = {
                        com.cepatolyesi.app.WhatsApp.open(ctx, phone, "Cihazınızın testi için bu bağlantıyı test edilecek telefonda açın: $url")
                    }) { Text("Bağlantıyı WhatsApp'la gönder") }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) { TextButton(onClick = onClose) { Text(if (result != null) "Tamam" else "Kapat") } }
        }
    }
}

/** Bir testin özeti: geçen/kalan sayısı, kalanlar; açılınca bütün maddeler */
@Composable
fun TestSummary(t: DeviceTest, expanded: Boolean = false) {
    val c = LocalColors.current
    var open by remember { mutableStateOf(expanded) }
    val tr = java.util.Locale("tr", "TR")
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clickable(onClickLabel = if (open) "Daralt" else "Bütün maddeler") { open = !open }) {
        Text(listOf(java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", tr).format(java.util.Date(t.at)), t.device).filter { it.isNotBlank() }.joinToString(" · "), style = mutStyle, fontSize = 13.sp)
        Text(buildString {
            append("${t.passed} madde geçti")
            if (t.failed.isNotEmpty()) append(" · ${t.failed.size} sorunlu: ${t.failed.joinToString(", ") { it.t }}") else append(" · sorun yok")
        }, fontWeight = FontWeight.Bold, color = if (t.failed.isEmpty()) c.inc else c.out)
        if (t.note.isNotBlank()) Text("Not: ${t.note}", style = mutStyle)
        if (open) t.items.forEach { i ->
            Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                Text(i.t + if (i.n.isNotBlank()) " (${i.n})" else "", Modifier.weight(1f), fontSize = 14.sp)
                Text(when (i.r) { "ok" -> "Geçti"; "fail" -> "Sorunlu"; else -> "Bakılmadı" }, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    color = when (i.r) { "ok" -> c.inc; "fail" -> c.out; else -> c.mut })
            }
        } else Text("Bütün maddeler için dokunun", style = mutStyle, fontSize = 12.sp)
    }
}
