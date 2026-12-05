package com.cepatolyesi.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.Customer
import com.cepatolyesi.app.Perm
import com.cepatolyesi.app.ST_DELIVERED
import com.cepatolyesi.app.WhatsApp
import com.cepatolyesi.app.dfmt
import com.cepatolyesi.app.fmtPhone
import com.cepatolyesi.app.money

/** Ad, telefon, cihaz modeli ya da IMEI ile eşleşiyor mu (Türkçe büyük/küçük harf farkı gözetilmez) */
fun customerMatches(c: Customer, q: String): Boolean {
    val t = q.trim()
    if (t.isEmpty()) return true
    val digits = t.filter(Char::isDigit)
    if (c.name.contains(t, ignoreCase = true)) return true
    if (digits.length >= 3 && (c.phone.filter(Char::isDigit).contains(digits) || c.repairs.any { it.imei.contains(digits) } || (c.soldUs + c.bought).any { it.imei.contains(digits) })) return true
    return c.repairs.any { it.model.contains(t, true) } || (c.soldUs + c.bought).any { it.model.contains(t, true) }
}

/** Müşteriler: arama ve müşterinin geçmişi (tamirler, alım-satım, veresiye) */
@Composable
fun CustomersScreen(vm: AppViewModel, padding: PaddingValues, onRepair: (String) -> Unit, onPhone: (String) -> Unit, onCari: (String) -> Unit) {
    val st = vm.store
    var q by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val all = remember(st.repairs.toList(), st.phones.toList(), st.cari.toList()) { st.customers() }
    val shown = all.filter { (vm.showTech && it.repairs.isNotEmpty()) || (vm.showSales && (it.soldUs.isNotEmpty() || it.bought.isNotEmpty())) || it.cari != null }
    val list = shown.filter { customerMatches(it, q) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 6.dp, bottom = padding.calculateBottomPadding() + 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Müşteriler", style = MaterialTheme.typography.titleLarge) }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Filled.Close, "Aramayı temizle") } },
                placeholder = { Text("Ad, telefon, model ya da IMEI ile ara") })
        }
        item { Text(if (q.isBlank()) "${shown.size} müşteri" else "${list.size} sonuç", style = mutStyle) }
        if (list.isEmpty()) item {
            Text(if (shown.isEmpty()) "Henüz müşteri yok. Tamir ya da alım-satım kaydı ekledikçe müşteriler burada listelenir." else "Aramaya uyan müşteri yok.",
                style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = TextAlign.Center)
        }
        items(list, key = { it.key }) { cu -> CustomerCard(vm, cu) { open = cu.key } }
    }
    open?.let { k -> all.firstOrNull { it.key == k } }?.let { cu ->
        CustomerSheet(vm, cu, onClose = { open = null },
            onRepair = { open = null; onRepair(it) }, onPhone = { open = null; onPhone(it) }, onCari = { open = null; onCari(it) })
    }
}

private fun summary(vm: AppViewModel, cu: Customer): String = buildList {
    if (vm.showTech && cu.repairs.isNotEmpty()) add("${cu.repairs.size} tamir")
    if (vm.showSales && cu.soldUs.isNotEmpty()) add("${cu.soldUs.size} telefon sattı")
    if (vm.showSales && cu.bought.isNotEmpty()) add("${cu.bought.size} telefon aldı")
}.joinToString(" · ")

@Composable
private fun CustomerCard(vm: AppViewModel, cu: Customer, onClick: () -> Unit) {
    val c = LocalColors.current
    val bal = cu.cari?.let { vm.store.balance(it.id) } ?: 0.0
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(cu.name, fontWeight = FontWeight.Bold)
                if (cu.phone.isNotBlank()) Text(fmtPhone(cu.phone), style = mutStyle)
                summary(vm, cu).takeIf { it.isNotEmpty() }?.let { Text(it, style = mutStyle) }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (cu.last.isNotEmpty()) Text(dfmt(cu.last), style = mutStyle)
                if (bal > 0 && vm.can(Perm.CASH_VIEW)) Text("Borç ${money(bal)}", color = c.out, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Müşterinin geçmişi: kayda dokununca o kayıt açılır */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CustomerSheet(vm: AppViewModel, cu: Customer, onClose: () -> Unit, onRepair: (String) -> Unit, onPhone: (String) -> Unit, onCari: (String) -> Unit) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val showMoney = vm.can(Perm.CASH_VIEW)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(cu.name, style = MaterialTheme.typography.titleLarge)
                    if (cu.phone.isNotBlank()) Text(fmtPhone(cu.phone), style = mutStyle)
                }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().nestedScroll(KeepSheetOpen).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (WhatsApp.number(cu.phone) != null) androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + cu.phone.filter { it.isDigit() || it == '+' }))) } }) { Text("Ara") }
                    OutlinedButton(onClick = { WhatsApp.open(ctx, cu.phone, "Merhaba ${cu.name.split(" ").first()}, ") }) { Text("WhatsApp") }
                }
                // Özet
                val spent = cu.repairs.filter { it.st == ST_DELIVERED }.sumOf { it.price } + cu.bought.sumOf { it.salePrice }
                AppCard {
                    Text(summary(vm, cu).ifEmpty { "Kayıt yok" }, fontWeight = FontWeight.Bold)
                    if (showMoney && spent > 0) Text("Toplam harcama: ${money(spent)}", style = mutStyle)
                    if (cu.last.isNotEmpty()) Text("Son işlem: ${dfmt(cu.last)}", style = mutStyle)
                }
                cu.cari?.takeIf { showMoney && vm.featCari }?.let { a ->
                    val bal = vm.store.balance(a.id)
                    AppCard(onClick = { onCari(a.id) }) {
                        Text("Veresiye hesabı", fontWeight = FontWeight.Bold)
                        Text(if (bal > 0) "Borcu: ${money(bal)}" else "Borcu yok", color = if (bal > 0) c.out else c.mut)
                    }
                }
                if (vm.showTech && cu.repairs.isNotEmpty()) {
                    Text("Tamirler", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    cu.repairs.forEach { r ->
                        AppCard(onClick = { onRepair(r.id) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.model.ifBlank { "Cihaz" }, fontWeight = FontWeight.Bold)
                                    if (r.issue.isNotBlank()) Text(r.issue.replace('\n', ' '), style = mutStyle, maxLines = 2)
                                    Text(dfmt(r.date) + (if (showMoney && r.price > 0) " · " + money(r.price) else ""), style = mutStyle)
                                }
                                StatusPill(r)
                            }
                        }
                    }
                }
                if (vm.showSales && cu.soldUs.isNotEmpty()) {
                    Text("Bize sattığı telefonlar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    cu.soldUs.forEach { p ->
                        AppCard(onClick = { onPhone(p.id) }) {
                            Text(p.model, fontWeight = FontWeight.Bold)
                            Text("Alış ${dfmt(p.buyDate)}" + (if (showMoney) " · " + money(p.buyPrice) else "") + (if (p.imei.isNotBlank()) " · IMEI ${p.imei}" else ""), style = mutStyle)
                        }
                    }
                }
                if (vm.showSales && cu.bought.isNotEmpty()) {
                    Text("Bizden aldığı telefonlar", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    cu.bought.forEach { p ->
                        AppCard(onClick = { onPhone(p.id) }) {
                            Text(p.model, fontWeight = FontWeight.Bold)
                            Text("Satış ${dfmt(p.saleDate)} · ${money(p.salePrice)}" + (if (p.warranty > 0) " · ${p.warranty} ay garanti" else ""), style = mutStyle)
                        }
                    }
                }
            }
        }
    }
}
