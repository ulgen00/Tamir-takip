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

/** Masaüstünde kamera yok: USB barkod okuyucu ya da fotoğraftan okuma anlatılır */
@Composable
fun ScannerDialog(onImei: (String) -> Unit, onClose: () -> Unit) {
    val c = LocalColors.current
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Barkod okuma", style = MaterialTheme.typography.titleLarge)
            Text("Bilgisayarda kamerayla okuma yok. İki kolay yol:", style = mutStyle)
            Text("• USB ya da Bluetooth barkod okuyucu: IMEI kutusuna tıklayıp barkodu okutun; numara kendiliğinden yazılır.")
            Text("• Fotoğraf: kutunun ya da ekranın fotoğrafını bilgisayara alıp “Galeriden seç” ile açın; barkod fotoğraftan okunur.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = onClose) { Text("Tamam") } }
        }
    }
}
