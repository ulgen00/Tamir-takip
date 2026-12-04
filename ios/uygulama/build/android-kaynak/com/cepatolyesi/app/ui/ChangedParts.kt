package com.cepatolyesi.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.CHANGE_PARTS
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

/**
 * Değişen parçalar: kapalı başlar (başlıkta seçilenler yazar), dokununca açılır. Seçenekler Ayarlar'dan eklenip çıkarılır;
 * ana parçalar iki sütunda tikle seçilir; en alttaki "Diğer" işaretlenince listede olmayan parçalar elle yazılır (virgülle birden fazla).
 */
@Composable
fun ChangedParts(options: List<String>, changed: List<String>, onChange: (List<String>) -> Unit) {
    val c = LocalColors.current
    val picked = changed.filter { it in options }
    var open by remember { mutableStateOf(false) }
    var otherOn by remember { mutableStateOf(changed.any { it !in options }) }
    var other by remember { mutableStateOf(changed.filter { it !in options }.joinToString(", ")) }
    fun emit(sel: List<String>, on: Boolean, txt: String) {
        val extra = if (on) txt.split(',').map { it.trim() }.filter { it.isNotEmpty() } else emptyList()
        onChange(options.filter { it in sel } + extra.distinct())
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.surf).border(1.dp, c.line, RoundedCornerShape(12.dp))
            .clickable { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Değişen parçalar", fontWeight = FontWeight.Bold)
                Text(if (changed.isEmpty()) "Seçilmedi" else changed.joinToString(", "), style = mutStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, if (open) "Değişen parçaları kapat" else "Değişen parçaları aç", tint = c.mut)
        }
        if (open) {
            options.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth()) {
                    pair.forEach { name ->
                        val on = name in picked
                        Row(Modifier.weight(1f).toggleable(on, role = Role.Checkbox) { v -> emit(if (v) picked + name else picked - name, otherOn, other) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(on, null, Modifier.padding(end = 6.dp)); Text(name)
                        }
                    }
                    if (pair.size == 1) Row(Modifier.weight(1f)) {}
                }
            }
            // En altta "Diğer": işaretlenince elle yazma kutusu açılır
            Row(Modifier.fillMaxWidth().toggleable(otherOn, role = Role.Checkbox) { v -> otherOn = v; emit(picked, v, other) }.padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically) { Checkbox(otherOn, null, Modifier.padding(end = 6.dp)); Text("Diğer") }
            if (otherOn) OutlinedTextField(other, { other = it; emit(picked, true, it) }, Modifier.fillMaxWidth().padding(top = 4.dp), singleLine = true,
                colors = fieldColors(), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                label = { Text("Değişen parça") }, placeholder = { Text("Örn. Flex kablo, NFC anteni") })
        }
    }
}

/** Ayarlar: değişen parça seçenekleri (ekle, çıkar, sırala, varsayılana dön) */
@Composable
fun ChangePartsSection(vm: com.cepatolyesi.app.AppViewModel) {
    val c = LocalColors.current
    val list = vm.changeParts
    ExpandRow("Değişen parça seçenekleri", "${list.size} seçenek", Icons.Filled.Checklist, "degisen") {
        Text("Tamir formundaki “Değişen parçalar” listesinde çıkan seçenekler. Listede olmayanlar formda “Diğer”e elle yazılabilir.", style = mutStyle)
        var name by remember { mutableStateOf("") }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(name, { name = it }, Modifier.weight(1f), singleLine = true, colors = fieldColors(), label = { Text("Yeni seçenek") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Button(enabled = name.isNotBlank() && list.none { it.equals(name.trim(), true) }, onClick = { vm.updateChangeParts(list + name.trim()); name = "" },
                modifier = Modifier.padding(start = 8.dp)) { Text("Ekle") }
        }
        list.forEachIndexed { i, p ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(p, Modifier.weight(1f))
                IconButton(enabled = i > 0, onClick = { vm.updateChangeParts(list.toMutableList().apply { add(i - 1, removeAt(i)) }) }) { Icon(Icons.Filled.KeyboardArrowUp, "$p yukarı", tint = c.mut) }
                IconButton(onClick = { vm.updateChangeParts(list - p) }) { Icon(Icons.Filled.Delete, "$p çıkar", tint = c.mut) }
            }
        }
        if (list != CHANGE_PARTS) TextButton(onClick = { vm.updateChangeParts(CHANGE_PARTS) }) { Text("Varsayılan listeye dön") }
    }
}
