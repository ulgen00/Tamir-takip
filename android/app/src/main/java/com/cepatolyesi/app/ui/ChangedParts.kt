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

/**
 * Değişen parçalar: ana parçalar iki sütunda tikle seçilir; en alttaki "Diğer" işaretlenince
 * listede olmayan parçalar elle yazılır (virgülle birden fazla).
 */
@Composable
fun ChangedParts(changed: List<String>, onChange: (List<String>) -> Unit) {
    val picked = changed.filter { it in CHANGE_PARTS }
    var otherOn by remember { mutableStateOf(changed.any { it !in CHANGE_PARTS }) }
    var other by remember { mutableStateOf(changed.filter { it !in CHANGE_PARTS }.joinToString(", ")) }
    fun emit(sel: List<String>, on: Boolean, txt: String) {
        val extra = if (on) txt.split(',').map { it.trim() }.filter { it.isNotEmpty() } else emptyList()
        onChange(CHANGE_PARTS.filter { it in sel } + extra.distinct())
    }
    Column(Modifier.fillMaxWidth()) {
        Label("Değişen parçalar")
        CHANGE_PARTS.chunked(2).forEach { pair ->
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
