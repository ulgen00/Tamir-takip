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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.PersonSearch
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
fun CustomersScreen(vm: AppViewModel, padding: PaddingValues, onSheet: (kind: Int, id: String?) -> Unit, onCari: (String) -> Unit) {
    val st = vm.store
    var q by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val all = remember(st.repairs.toList(), st.phones.toList(), st.cari.toList(), st.contacts.toList()) { st.customers() }
    val shown = all.filter { (vm.showTech && it.repairs.isNotEmpty()) || (vm.showSales && (it.soldUs.isNotEmpty() || it.bought.isNotEmpty())) || it.cari != null || it.contact != null }
    val list = shown.filter { customerMatches(it, q) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 6.dp, bottom = padding.calculateBottomPadding() + 96.dp),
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
            Text(if (shown.isEmpty()) "Henüz müşteri yok. + ile müşteri ekleyin; tamir ve alım-satım kayıtlarındaki müşteriler de burada listelenir." else "Aramaya uyan müşteri yok.",
                style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = TextAlign.Center)
        }
        items(list, key = { it.key }) { cu -> CustomerCard(vm, cu) { open = cu.key } }
    }
    open?.let { k -> all.firstOrNull { it.key == k } }?.let { cu ->
        CustomerSheet(vm, cu, onClose = { open = null },
            onRepair = { open = null; onSheet(0, it) }, onPhone = { open = null; onSheet(2, it) }, onCari = { open = null; onCari(it) },
            onEdit = { open = null; onSheet(5, it) },
            onNewRepair = {
                // Yeni tamir formu müşterinin adı ve telefonuyla açılır
                open = null
                vm.repairDraft = com.cepatolyesi.app.Repair(com.cepatolyesi.app.uid(), com.cepatolyesi.app.today(), cu.name, cu.phone, "", "", "", "", 0.0, 0.0, 0, null)
                onSheet(0, null)
            },
            onNewPhone = {
                open = null
                vm.phoneDraft = com.cepatolyesi.app.Phone(com.cepatolyesi.app.uid(), "", "", "", "", com.cepatolyesi.app.today(), 0.0, cu.name, cu.phone, "", "", null)
                onSheet(2, null)
            })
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
private fun CustomerSheet(vm: AppViewModel, cu: Customer, onClose: () -> Unit, onRepair: (String) -> Unit, onPhone: (String) -> Unit, onCari: (String) -> Unit,
    onEdit: (String?) -> Unit, onNewRepair: () -> Unit, onNewPhone: () -> Unit) {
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
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (vm.showTech && vm.can(Perm.REPAIR_EDIT)) androidx.compose.material3.Button(onClick = onNewRepair) { Text("Yeni tamir") }
                    if (vm.showSales && vm.can(Perm.PHONE_BUY)) OutlinedButton(onClick = onNewPhone) { Text("Telefon al") }
                    if (WhatsApp.number(cu.phone) != null) {
                        OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + cu.phone.filter { it.isDigit() || it == '+' }))) } }) { Text("Ara") }
                        OutlinedButton(onClick = { WhatsApp.open(ctx, cu.phone, "Merhaba ${cu.name.split(" ").first()}, ") }) { Text("WhatsApp") }
                    }
                    OutlinedButton(onClick = { onEdit(cu.contact?.id ?: "yeni:" + cu.name + "\n" + cu.phone) }) { Text("Düzenle") }
                }
                cu.contact?.note?.takeIf { it.isNotBlank() }?.let { Text("Not: $it", style = mutStyle) }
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

/** Müşteri ekle / düzenle. id: kayıtlı müşteri kimliği; "yeni:ad\ntelefon" kayıtlardan gelen müşteriyi listeye ekler; null boş form */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactSheet(vm: AppViewModel, id: String?, onClose: () -> Unit) {
    val c = LocalColors.current
    val st = vm.store
    val old = remember(id) { st.contacts.firstOrNull { it.id == id } }
    val seed = remember(id) { id?.takeIf { it.startsWith("yeni:") }?.removePrefix("yeni:")?.split("\n") }
    var name by remember { mutableStateOf(old?.name ?: seed?.getOrNull(0) ?: "") }
    var phone by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue((old?.phone ?: seed?.getOrNull(1))?.takeIf { it.isNotBlank() }?.let { fmtPhone(it) } ?: "")) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().tapHidesKeyboard().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (old == null) "Müşteri ekle" else "Müşteriyi düzenle", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().nestedScroll(KeepSheetOpen).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 16.dp)) {
                Label("Ad soyad", true)
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words),
                    trailingIcon = { ContactPickButton { n, p -> if (n.isNotBlank()) name = n; if (p.isNotBlank()) phone = androidx.compose.ui.text.input.TextFieldValue(p, androidx.compose.ui.text.TextRange(p.length)) } })
                Label("Telefon numarası")
                PhoneField(phone) { phone = it }
                Label("Not")
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), colors = fieldColors(), minLines = 2)
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.Button(onClick = {
                        val p = phone.text.trim().takeIf { it != "0" } ?: ""
                        when {
                            name.isBlank() -> ask = Triple("Müşterinin adını yazın.", { ask = null }, null)
                            p.isNotEmpty() && com.cepatolyesi.app.phoneDigits(p) < 10 -> ask = Triple("Telefon numarası eksik (ör. 0532 123 45 67).", { ask = null }, null)
                            else -> { st.upsertContact(com.cepatolyesi.app.Contact(old?.id ?: com.cepatolyesi.app.uid(), name.trim(), p, note.trim())); onClose() }
                        }
                    }) { Text("Kaydet") }
                    if (old != null) OutlinedButton(onClick = {
                        ask = Triple("Müşteri listeden silinsin mi? Tamir ve alım-satım kayıtları silinmez.", { ask = null; st.deleteContact(old.id); onClose() }, { ask = null })
                    }) { Text("Sil", color = c.out) }
                }
            }
        }
    }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

/** Kayıt formlarında ad alanının yanındaki "Müşteri seç": kayıtlı müşterilerden ad ve telefonu doldurur */
@Composable
fun CustomerPickButton(vm: AppViewModel, onPicked: (name: String, phone: String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) { Icon(Icons.Filled.PersonSearch, "Müşteri seç") }
    if (open) CustomerPickSheet(vm, onClose = { open = false }) { onPicked(it.name, if (it.phone.isBlank()) "" else fmtPhone(it.phone)); open = false }
}

/** Rehber ve müşteri seç düğmeleri yan yana (ad alanının sağında) */
@Composable
fun NamePickButtons(vm: AppViewModel, onPicked: (name: String, phone: String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CustomerPickButton(vm, onPicked)
        ContactPickButton(onPicked)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerPickSheet(vm: AppViewModel, onClose: () -> Unit, onPick: (Customer) -> Unit) {
    val st = vm.store
    var q by remember { mutableStateOf("") }
    val all = remember(st.repairs.toList(), st.phones.toList(), st.cari.toList(), st.contacts.toList()) { st.customers() }
    val list = all.filter { customerMatches(it, q) }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = LocalColors.current.bg) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Müşteri seç", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Ad, telefon, model ya da IMEI ile ara") })
            if (list.isEmpty()) Text(if (all.isEmpty()) "Henüz kayıtlı müşteri yok." else "Aramaya uyan müşteri yok.",
                style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = TextAlign.Center)
            LazyColumn(Modifier.fillMaxWidth().padding(top = 8.dp), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.key }) { cu -> CustomerCard(vm, cu) { onPick(cu) } }
            }
        }
    }
}
