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

/** Fotoğraftaki barkodlar (iPhone'da Vision ile ayrıca eklenecek) */
suspend fun scanPhoto(ctx: Context, uri: Uri): List<String>? = emptyList()

/** Kamera ile barkod okuma iPhone sürümüne ayrıca eklenecek */
@Composable
fun ScannerDialog(onImei: (String) -> Unit, onClose: () -> Unit) = BarcodeScanDialog("", onCode = onImei, onClose = onClose)

/** Stok barkodu ve sayım için okuyucu (Android'deki BarcodeScanDialog); iPhone'da henüz kamera yok */
@Suppress("UNUSED_PARAMETER")
@Composable
fun BarcodeScanDialog(startHint: String, wrongHint: String = startHint, pick: (List<String>) -> String? = { it.firstOrNull() },
                      continuous: Boolean = false, status: String = "", onCode: (String) -> Unit, onClose: () -> Unit) {
    val c = LocalColors.current
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Barkod okuma", style = MaterialTheme.typography.titleLarge)
            Text("Kamerayla okuma iPhone sürümüne yakında eklenecek. Şimdilik IMEI'yi ya da barkodu elle yazın (IMEI'yi kopyalayıp “Yapıştır”a da basabilirsiniz).", style = mutStyle)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = onClose) { Text("Tamam") } }
        }
    }
}
