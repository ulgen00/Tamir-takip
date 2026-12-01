package com.cepatolyesi.app.ui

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
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.IdCard

/** Kimliği kamerayla otomatik çekme iPhone sürümüne ayrıca eklenecek */
@Composable
fun IdScanDialog(vm: AppViewModel, onDone: (front: String, back: String, info: IdCard.Info) -> Unit, onClose: () -> Unit) {
    val c = LocalColors.current
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Kimlik fotoğrafı", style = MaterialTheme.typography.titleLarge)
            Text("Kimliği kamerayla otomatik çekme iPhone sürümüne yakında eklenecek.", style = mutStyle)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = onClose) { Text("Tamam") } }
        }
    }
}
