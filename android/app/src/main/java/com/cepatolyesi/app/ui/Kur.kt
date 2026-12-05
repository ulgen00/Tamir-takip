package com.cepatolyesi.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.Kur
import com.cepatolyesi.app.parseAmount
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val TR4 = NumberFormat.getNumberInstance(Locale("tr", "TR")).apply { minimumFractionDigits = 2; maximumFractionDigits = 4 }
private val TR2 = NumberFormat.getNumberInstance(Locale("tr", "TR")).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }
/** 50.99 -> "50,99"; dört haneye kadar */
fun kurText(d: Double): String = TR4.format(d)
private fun amt(d: Double): String = TR2.format(d)

/** Üst çubukta anlık dolar kuru (satış). Dokununca TL ⇄ Dolar çevirici açılır. Kur dakikada bir yenilenir. */
@Composable
fun KurButton(vm: AppViewModel) {
    val c = LocalColors.current
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.startKurLoop() }
    val k = vm.kur
    val label = k?.let { "$ ${TR2.format(it.sell)}" } ?: "$ …"
    Row(Modifier.padding(end = 6.dp).border(1.dp, c.line, RoundedCornerShape(99.dp)).background(c.surf, RoundedCornerShape(99.dp))
        .clickable(onClickLabel = "TL dolar çevirici") { open = true }
        .semantics { contentDescription = "Dolar kuru" + (k?.let { " ${kurText(it.sell)} TL" } ?: "") }
        .padding(start = 10.dp, end = if (k?.change != null) 4.dp else 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (k == null) c.mut else c.ink, maxLines = 1)
        k?.change?.let { ch ->
            // ▲/▼ yazı tipi her yerde yok (web); simge kullanılır
            Icon(if (ch >= 0) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown, null, tint = if (ch >= 0) c.inc else c.out, modifier = Modifier.size(20.dp))
        }
    }
    if (open) KurDialog(vm) { open = false }
}

/** TL ⇄ Dolar çevirici (alttan açılan panel): birine yazınca öteki hesaplanır; satış ya da alış kuruyla */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun KurDialog(vm: AppViewModel, onClose: () -> Unit) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val k: Kur? = vm.kur
    var useBuy by remember { mutableStateOf(false) }
    var usd by remember { mutableStateOf("1") }
    var tl by remember { mutableStateOf(k?.let { amt(it.sell) } ?: "") }
    val rate = k?.let { if (useBuy) it.buy else it.sell } ?: 0.0
    fun fromUsd(v: String) { usd = v; tl = if (rate > 0 && v.isNotBlank()) amt(parseAmount(v) * rate) else "" }
    fun fromTl(v: String) { tl = v; usd = if (rate > 0 && v.isNotBlank()) amt(parseAmount(v) / rate) else "" }
    LaunchedEffect(rate) { if (rate > 0) fromUsd(usd) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().tapHidesKeyboard().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("TL ⇄ Dolar çevirici", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (k == null) Text(if (vm.kurError) "Kur alınamadı. İnternet bağlantısını kontrol edin." else "Kur alınıyor…", color = c.mut)
                else {
                    Row(Modifier.fillMaxWidth().border(1.dp, c.line, RoundedCornerShape(14.dp)).background(c.surf, RoundedCornerShape(14.dp)).padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("Alış", fontSize = 13.sp, color = c.mut); Text(kurText(k.buy) + " ₺", fontWeight = FontWeight.Bold, fontSize = 20.sp) }
                        Column(horizontalAlignment = Alignment.End) { Text("Satış", fontSize = 13.sp, color = c.mut); Text(kurText(k.sell) + " ₺", fontWeight = FontWeight.Bold, fontSize = 20.sp) }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Kaynak: ${k.sourceName}" + (if (k.time.isNotBlank()) " · ${k.time}" else ""), fontSize = 12.sp, color = c.mut, modifier = Modifier.weight(1f))
                        k.change?.let { ch ->
                            Icon(if (ch >= 0) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown, null, tint = if (ch >= 0) c.inc else c.out, modifier = Modifier.size(20.dp))
                            Text("%" + TR2.format(kotlin.math.abs(ch)), fontSize = 13.sp, color = if (ch >= 0) c.inc else c.out)
                        }
                    }
                }
                Label("Dolar ($)")
                OutlinedTextField(usd, { fromUsd(it) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), enabled = k != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                Label("Türk lirası (₺)")
                OutlinedTextField(tl, { fromTl(it) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), enabled = k != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (k != null) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FChip("Satış kuruyla", !useBuy) { useBuy = false }
                    FChip("Alış kuruyla", useBuy) { useBuy = true }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { scope.launch { vm.refreshKur() } }) { Text("Yenile") }
                }
            }
        }
    }
}
