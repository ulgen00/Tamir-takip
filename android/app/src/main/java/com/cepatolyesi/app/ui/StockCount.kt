package com.cepatolyesi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.StockItem
import com.cepatolyesi.app.money

/** Okunan barkoda uyan stok kalemi: ürünün kendi barkodu ya da kalemin kodu (etiketten) */
fun stockForCode(items: List<StockItem>, code: String): StockItem? {
    val c = code.trim()
    return items.firstOrNull { it.barcode.isNotBlank() && it.barcode.equals(c, true) } ?: items.firstOrNull { it.id.equals(c, true) }
}

/**
 * Stok sayımı: barkod okutarak ya da −/+ ile sayılır. Sayılmayan kalemler değişmez.
 * Sonunda fark raporu; "Farkları stoğa işle" ile sayılan adetler stoğa yazılır.
 */
@Composable
fun StockCountDialog(vm: AppViewModel, items: List<StockItem>, onClose: () -> Unit) {
    val c = LocalColors.current
    val counted = remember { mutableStateMapOf<String, Int>() }
    var scanning by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var report by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    val sorted = remember(items) { items.sortedBy { it.name.lowercase() } }
    val diffs = sorted.filter { counted[it.id] != null && counted[it.id] != it.qty }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.tapHidesKeyboard().fillMaxSize().background(c.bg).safeDrawingPadding().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (report) "Sayım farkları" else "Stok sayımı", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            if (!report) {
                Text("Ürünleri okutun ya da −/+ ile sayın. Sayılmayan kalemler değişmez. Sayılan: ${counted.size} / ${sorted.size}", style = mutStyle)
                OutlinedButton(onClick = { scanning = true }, Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Icon(Icons.Filled.QrCodeScanner, null, Modifier.padding(end = 6.dp)); Text("Barkod okutarak say")
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sorted, key = { it.id }) { s ->
                        val n = counted[s.id]
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, fontWeight = FontWeight.Bold)
                                    Text("Sistemde ${s.qty}" + if (n != null && n != s.qty) " · fark ${if (n > s.qty) "+" else ""}${n - s.qty}" else "", style = mutStyle,
                                        color = if (n != null && n != s.qty) c.out else c.mut)
                                }
                                IconButton(onClick = { counted[s.id] = ((n ?: 0) - 1).coerceAtLeast(0) }) { Icon(Icons.Filled.Remove, "${s.name} azalt") }
                                Text(n?.toString() ?: "–", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                                IconButton(onClick = { counted[s.id] = (n ?: 0) + 1 }) { Icon(Icons.Filled.Add, "${s.name} artır") }
                                if (n == null) TextButton(onClick = { counted[s.id] = s.qty }) { Text("Tamam") }
                            }
                        }
                    }
                }
                Button(onClick = { report = true }, enabled = counted.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Sayımı bitir") }
            } else {
                val plus = diffs.filter { counted[it.id]!! > it.qty }; val minus = diffs.filter { counted[it.id]!! < it.qty }
                val value = diffs.sumOf { (counted[it.id]!! - it.qty) * it.cost }
                AppCard {
                    Text("${counted.size} kalem sayıldı, ${diffs.size} kalemde fark var", fontWeight = FontWeight.Bold)
                    Text("Eksik: ${minus.sumOf { it.qty - counted[it.id]!! }} adet · Fazla: ${plus.sumOf { counted[it.id]!! - it.qty }} adet", style = mutStyle)
                    if (vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)) Text("Değer farkı: ${money(value)}", color = if (value < 0) c.out else c.inc, fontWeight = FontWeight.Bold)
                }
                LazyColumn(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (diffs.isEmpty()) item { Text("Sayılan bütün kalemler sistemle aynı.", style = mutStyle, modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center) }
                    items(diffs, key = { it.id }) { s ->
                        val n = counted[s.id]!!
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(s.name, fontWeight = FontWeight.Bold); Text("Sistemde ${s.qty}, sayılan $n", style = mutStyle) }
                                Text((if (n > s.qty) "+" else "") + (n - s.qty), fontWeight = FontWeight.Bold, color = if (n < s.qty) c.out else c.inc)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { report = false }) { Text("Saymaya dön") }
                    Button(onClick = {
                        val n = vm.store.applyCount(counted.toMap())
                        ask = Triple(if (n == 0) "Fark yok, stok değişmedi." else "$n kalemin adedi sayıma göre düzeltildi.", { ask = null; onClose() }, null)
                    }, enabled = diffs.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Farkları stoğa işle") }
                }
            }
        }
        if (scanning) BarcodeScanDialog("Ürünün barkodunu ya da Cihazio etiketini okutun", continuous = true, status = status, onCode = { code ->
            val s = stockForCode(sorted, code)
            status = if (s == null) "Bu barkod stokta yok: $code" else { counted[s.id] = (counted[s.id] ?: 0) + 1; "${s.name}: ${counted[s.id]}" }
        }) { scanning = false }
        ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
    }
}
