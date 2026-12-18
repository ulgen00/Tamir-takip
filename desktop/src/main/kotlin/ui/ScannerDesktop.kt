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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.cepatolyesi.app.imeiFromAll
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.client.j2se.BufferedImageLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.imageio.ImageIO

/** Fotoğraftaki (ya da ekran görüntüsündeki) bütün barkodların değerleri; dosya açılamazsa null */
suspend fun scanPhoto(ctx: Context, uri: Uri): List<String>? = withContext(Dispatchers.IO) {
    val img = runCatching { ImageIO.read(File(uri.path!!)) }.getOrNull() ?: return@withContext null
    val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(
        BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.EAN_13, BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX, BarcodeFormat.ITF))
    val found = LinkedHashSet<String>()
    // Büyük fotoğrafta küçük barkod için birkaç ölçekte dene
    for (scale in listOf(1.0, 0.5, 2.0)) {
        val im = if (scale == 1.0) img else java.awt.image.BufferedImage((img.width * scale).toInt().coerceAtLeast(1), (img.height * scale).toInt().coerceAtLeast(1), java.awt.image.BufferedImage.TYPE_INT_RGB)
            .also { it.createGraphics().apply { drawImage(img, 0, 0, it.width, it.height, null); dispose() } }
        runCatching {
            val bmp = BinaryBitmap(HybridBinarizer(BufferedImageLuminanceSource(im)))
            GenericMultipleBarcodeReader(MultiFormatReader()).decodeMultiple(bmp, hints).forEach { found.add(it.text) }
        }
        if (found.isNotEmpty()) break
    }
    found.toList()
}

/** Masaüstünde kamera yok: IMEI için USB/Bluetooth barkod okuyucu ya da fotoğraftan okuma */
@Composable
fun ScannerDialog(onImei: (String) -> Unit, onClose: () -> Unit) =
    BarcodeScanDialog("IMEI barkodunu okutun", "Okunan barkod IMEI değil. IMEI barkodunu okutun.", pick = { imeiFromAll(it) }, onCode = onImei, onClose = onClose)

/**
 * Masaüstünde barkod: USB ya da Bluetooth barkod okuyucu klavye gibi yazar ve Enter'a basar.
 * Pencere açılınca kutu odaklanır; okutulan her kod pick ile süzülür. continuous ise pencere açık kalır (stok sayımı).
 */
@Composable
fun BarcodeScanDialog(startHint: String, wrongHint: String = startHint, pick: (List<String>) -> String? = { it.firstOrNull() },
                      continuous: Boolean = false, status: String = "", onCode: (String) -> Unit, onClose: () -> Unit) {
    val c = LocalColors.current
    var text by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf(startHint) }
    val focus = remember { FocusRequester() }
    fun submit() {
        val raw = text.trim(); if (raw.isEmpty()) return
        val code = pick(listOf(raw)); text = ""
        if (code == null) { hint = wrongHint; return }
        hint = startHint; onCode(code); if (!continuous) onClose()
    }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Barkod okut", style = MaterialTheme.typography.titleLarge)
            Text(hint, color = if (hint == startHint) c.ink else c.out)
            OutlinedTextField(text, { v -> if (v.endsWith("\n")) { text = v.trimEnd(); submit() } else text = v }, Modifier.fillMaxWidth().focusRequester(focus)
                .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) { submit(); true } else false },
                singleLine = true, placeholder = { Text("Barkod okuyucuyla okutun ya da yazıp Enter'a basın") })
            if (status.isNotEmpty()) Text(status, style = mutStyle)
            Text("Bilgisayarda kamerayla okuma yok. Fotoğraftaki barkod için formdaki “Galeriden seç”i kullanın.", style = mutStyle)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = onClose) { Text(if (continuous) "Bitti" else "Kapat") } }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
