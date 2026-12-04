package com.cepatolyesi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.STOCK_PART
import com.cepatolyesi.app.StockItem
import com.cepatolyesi.app.UsedPart
import com.cepatolyesi.app.money

/** "Parça toptancıdan alındı" anahtarı: açıkken toptancı kutusu, kapalıyken stoktan parça seçimi */
@Composable
fun SupplierToggle(fromSup: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).toggleable(fromSup, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Parça toptancıdan alındı")
            Text(if (fromSup) "Kapatınca stoktaki parçalardan seçersiniz." else "Stoktaki parçalardan seçin; kaydedince stoktan düşer.", style = mutStyle)
        }
        Switch(fromSup, null)
    }
}

/**
 * Stoktan parça seçimi. old: kayıtlı haldeki parçalar (bu cihaza zaten takılı olanlar stokta düşülmüş olduğundan
 * seçilebilir adede geri eklenir). Değişince toplam alış maliyeti ile birlikte bildirilir.
 */
@Composable
fun PartsPicker(stock: List<StockItem>, old: List<UsedPart>, parts: List<UsedPart>, onChange: (List<UsedPart>) -> Unit) {
    val c = LocalColors.current
    val pool = stock.filter { it.kind == STOCK_PART }
    fun used(l: List<UsedPart>, id: String) = l.filter { it.stockId == id }.sumOf { it.qty }
    fun avail(id: String) = (pool.firstOrNull { it.id == id }?.qty ?: 0) + used(old, id) - used(parts, id)
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Label("Stoktan takılan parçalar")
        if (parts.isEmpty()) Text("Henüz parça seçilmedi.", style = mutStyle)
        parts.forEach { u ->
            AppCard(Modifier.padding(top = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(u.name, fontWeight = FontWeight.Bold)
                        Text("Birim ${money(u.cost)} · Stokta kalacak ${avail(u.stockId)}", style = mutStyle)
                    }
                    OutlinedIconButton(onClick = { onChange(parts.map { if (it.stockId == u.stockId) it.copy(qty = it.qty - 1) else it }.filter { it.qty > 0 }) },
                        Modifier.size(36.dp)) { Icon(Icons.Filled.Remove, "${u.name} bir azalt") }
                    Text("${u.qty}", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 36.dp))
                    OutlinedIconButton(onClick = { onChange(parts.map { if (it.stockId == u.stockId) it.copy(qty = it.qty + 1) else it }) },
                        Modifier.size(36.dp), enabled = avail(u.stockId) > 0) { Icon(Icons.Filled.Add, "${u.name} bir artır") }
                    IconButton(onClick = { onChange(parts.filterNot { it.stockId == u.stockId }) }) { Icon(Icons.Filled.Close, "${u.name} çıkar") }
                }
            }
        }
        val choices = pool.filter { p -> parts.none { it.stockId == p.id } && avail(p.id) > 0 }.sortedBy { it.name.lowercase() }
        Box(Modifier.padding(top = 8.dp)) {
            OutlinedButton(onClick = { menu = true }, enabled = choices.isNotEmpty()) {
                Icon(Icons.Filled.Add, null, Modifier.padding(end = 6.dp)); Text("Stoktan parça ekle")
            }
            DropdownMenu(menu, { menu = false }) {
                choices.forEach { p ->
                    DropdownMenuItem(text = { Text("${p.name} (${avail(p.id)} adet)") }, onClick = {
                        menu = false; onChange(parts + UsedPart(p.id, p.name, 1, p.cost))
                    })
                }
            }
        }
        if (pool.isEmpty()) Text("Stokta parça yok. Stok sekmesinden ekleyebilirsiniz.", style = mutStyle, modifier = Modifier.padding(top = 4.dp))
        else if (choices.isEmpty() && parts.isEmpty()) Text("Stoktaki parçaların hepsi tükenmiş.", color = c.out, modifier = Modifier.padding(top = 4.dp))
    }
}
