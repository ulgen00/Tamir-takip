package com.cepatolyesi.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Listede toplu seçim: karta uzun basınca ya da “Seç” ile açılır */
class Picker {
    var on by mutableStateOf(false)
    val ids = mutableStateListOf<String>()
    fun start(id: String? = null) { on = true; if (id != null && id !in ids) ids.add(id) }
    fun toggle(id: String) { if (id in ids) ids.remove(id) else ids.add(id) }
    fun end() { on = false; ids.clear() }
    /** Seçim açıksa kartın durumu (işaretli mi), kapalıysa null */
    fun state(id: String): Boolean? = if (on) id in ids else null
    /** Karta dokunma: seçimdeyse işaretle, değilse aç */
    fun tap(id: String, open: () -> Unit) { if (on) toggle(id) else open() }
}

@Composable fun rememberPicker() = remember { Picker() }

/**
 * Seçim çubuğu: kaç kayıt seçili, tümünü seç, sil, vazgeç.
 * visible: listede görünen (süzgece uyan) kayıtlar; “Tümünü seç” bunları seçer.
 * what: “cihaz kaydı”, “telefon kaydı” gibi; note: onay sorusuna eklenen açıklama.
 */
@Composable
fun SelectBar(p: Picker, visible: List<String>, what: String, note: String = "", onDelete: (List<String>) -> Unit) {
    val c = LocalColors.current
    var asking by remember { mutableStateOf(false) }
    BackHandler(enabled = p.on) { p.end() }
    // Süzgeç değişince görünmeyen kayıtlar seçimden çıkmaz; silinecek sayı her zaman yazılır
    val n = p.ids.size
    val allOn = visible.isNotEmpty() && visible.all { it in p.ids }
    Row(Modifier.fillMaxWidth().background(c.bg).padding(vertical = 4.dp).background(c.surf, RoundedCornerShape(12.dp)).padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        IconButton(onClick = { p.end() }) { Icon(Icons.Filled.Close, "Seçimi kapat") }
        Text("$n seçili", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = { if (allOn) p.ids.removeAll(visible) else visible.forEach { if (it !in p.ids) p.ids.add(it) } }) {
            Text(if (allOn) "Seçimi kaldır" else "Tümünü seç")
        }
        Button(onClick = { asking = true }, enabled = n > 0, colors = ButtonDefaults.buttonColors(containerColor = c.out)) { Text("Sil") }
    }
    if (asking) AlertDialog(onDismissRequest = { asking = false },
        title = { Text("$n $what silinsin mi?") },
        text = { Text(listOf(note, "Bu işlem geri alınamaz.").filter { it.isNotEmpty() }.joinToString(" ")) },
        confirmButton = { TextButton(onClick = { asking = false; val l = p.ids.toList(); p.end(); onDelete(l) }) { Text("Sil", color = c.out) } },
        dismissButton = { TextButton(onClick = { asking = false }) { Text("Vazgeç") } })
}

/** Başlık satırına “Seç” düğmesi (seçim kapalıyken) */
@Composable
fun SelectButton(p: Picker, show: Boolean) {
    if (show && !p.on) TextButton(onClick = { p.start() }) { Text("Seç") }
}
