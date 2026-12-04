package com.cepatolyesi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.CARI_CUSTOMER
import com.cepatolyesi.app.CARI_DEBT
import com.cepatolyesi.app.CARI_PAY
import com.cepatolyesi.app.CARI_SUPPLIER
import com.cepatolyesi.app.Cari
import com.cepatolyesi.app.CariMove
import com.cepatolyesi.app.Perm
import com.cepatolyesi.app.WhatsApp
import com.cepatolyesi.app.dfmt
import com.cepatolyesi.app.fmtPhone
import com.cepatolyesi.app.money
import com.cepatolyesi.app.parseAmount
import com.cepatolyesi.app.today
import com.cepatolyesi.app.uid

/** Cari hesap: veresiye müşteriler (alacağımız) ve toptancılar (borcumuz) */
@Composable
fun CariScreen(vm: AppViewModel, padding: PaddingValues, onOpen: (String) -> Unit) {
    val c = LocalColors.current
    val st = vm.store
    val kind = vm.cariKind
    var q by remember { mutableStateOf("") }
    val all = st.cari.filter { it.kind == kind }.map { it to st.balance(it.id) }
    val list = all.filter { (a, _) -> q.isBlank() || a.name.contains(q.trim(), true) || a.phone.filter(Char::isDigit).contains(q.filter(Char::isDigit).ifEmpty { "-" }) }
        .sortedWith(compareByDescending<Pair<Cari, Double>> { it.second != 0.0 }.thenByDescending { it.second }.thenBy { it.first.name })
    val total = all.sumOf { it.second }
    val cust = kind == CARI_CUSTOMER
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 6.dp, bottom = padding.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Cari hesap", style = MaterialTheme.typography.titleLarge) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FChip("Müşteriler (veresiye)", cust) { vm.cariKind = CARI_CUSTOMER }
                FChip("Toptancılar", !cust) { vm.cariKind = CARI_SUPPLIER }
            }
        }
        item {
            AppCard {
                Text(if (cust) "Toplam alacak (müşterilerin borcu)" else "Toplam borç (toptancılara)", style = mutStyle)
                Text(money(total), color = if (cust) c.inc else c.out, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            }
        }
        if (all.size > 5) item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Ad ya da telefonla ara") }, colors = fieldColors())
        }
        if (all.isEmpty()) item {
            Text(if (cust) "Veresiye müşteri yok. + ile ekleyin ya da tamiri “Veresiye teslim et” ile teslim edin." else "Toptancı yok. + ile ekleyin.",
                style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = TextAlign.Center)
        }
        items(list, key = { it.first.id }) { (a, bal) ->
            AppCard(onClick = { onOpen(a.id) }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.name, fontWeight = FontWeight.Bold)
                        if (a.phone.isNotBlank()) Text(fmtPhone(a.phone), style = mutStyle)
                    }
                    Text(if (bal == 0.0) "Kapalı" else money(bal), fontWeight = FontWeight.Bold,
                        color = when { bal == 0.0 -> c.mut; cust -> c.inc; else -> c.out })
                }
            }
        }
    }
}

/** Cari hesap formu: bilgiler, bakiye, hareketler, borç / ödeme ekleme */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CariSheet(vm: AppViewModel, id: String?, onClose: () -> Unit) {
    val c = LocalColors.current
    val ctx = LocalContext.current
    val st = vm.store
    val old = remember(id) { st.cari.firstOrNull { it.id == id } }
    val recId = remember { old?.id ?: uid() }
    var kind by remember { mutableStateOf(old?.kind ?: vm.cariKind) }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var phone by remember { mutableStateOf(old?.phone ?: "") }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var adding by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    val canEdit = vm.can(Perm.CASH_EDIT)
    val saved = st.cari.firstOrNull { it.id == recId }
    val cust = kind == CARI_CUSTOMER
    fun save(): Boolean {
        if (name.isBlank()) { ask = Triple("Adını yazın.", { ask = null }, null); return false }
        st.upsertCari(Cari(recId, kind, name.trim(), phone.trim(), note.trim())); return true
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().tapHidesKeyboard().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (saved == null) (if (cust) "Yeni veresiye müşteri" else "Yeni toptancı") else name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().nestedScroll(KeepSheetOpen).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                if (saved == null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FChip("Müşteri", cust) { kind = CARI_CUSTOMER }; FChip("Toptancı", !cust) { kind = CARI_SUPPLIER }
                }
                Label("Ad", true)
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), enabled = canEdit)
                Label("Telefon")
                OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), enabled = canEdit,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                Label("Not")
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), colors = fieldColors(), enabled = canEdit)
                if (saved != null) {
                    val bal = st.balance(recId)
                    AppCard(Modifier.padding(top = 12.dp)) {
                        Text(if (cust) "Müşterinin borcu" else "Toptancıya borcumuz", style = mutStyle)
                        Text(money(bal), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge, color = if (bal == 0.0) c.mut else if (cust) c.inc else c.out)
                    }
                    if (canEdit) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { adding = CARI_DEBT }) { Text(if (cust) "Borç yaz" else "Mal alındı (borç)") }
                        OutlinedButton(onClick = { adding = CARI_PAY }) { Text(if (cust) "Ödeme al" else "Ödeme yap") }
                    }
                    adding?.let { k ->
                        var amt by remember(k) { mutableStateOf("") }
                        var mnote by remember(k) { mutableStateOf("") }
                        var toCash by remember(k) { mutableStateOf(true) }
                        AppCard(Modifier.padding(top = 8.dp)) {
                            Text(if (k == CARI_DEBT) (if (cust) "Borç yaz" else "Mal alındı") else (if (cust) "Ödeme al" else "Ödeme yap"), fontWeight = FontWeight.Bold)
                            OutlinedTextField(amt, { amt = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Tutar (₺)") }, colors = fieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                            OutlinedTextField(mnote, { mnote = it }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, label = { Text("Açıklama") }, colors = fieldColors())
                            if (k == CARI_PAY) Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(toCash, { toCash = it })
                                Text(if (cust) "Kasaya gelir olarak işle" else "Kasaya gider olarak işle")
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = parseAmount(amt) > 0, onClick = {
                                    st.addCariMove(CariMove(uid(), recId, today(), k, parseAmount(amt), mnote.trim()), toCash); adding = null
                                }) { Text("Ekle") }
                                TextButton(onClick = { adding = null }) { Text("Vazgeç") }
                            }
                        }
                    }
                    if (cust && bal > 0 && WhatsApp.number(phone) != null) OutlinedButton(onClick = {
                        WhatsApp.open(ctx, phone, "Merhaba ${name.trim().split(" ").first()}, ${vm.shopTitle} hesabınızda ${money(bal)} ödenmemiş bakiye bulunmaktadır. Bilginize. – ${vm.shopTitle}")
                    }, Modifier.padding(top = 4.dp)) { Text("WhatsApp ile hatırlat") }
                    val moves = st.cariLog.filter { it.cid == recId }.sortedByDescending { it.date }
                    Label("Hareketler")
                    if (moves.isEmpty()) Text("Henüz hareket yok.", style = mutStyle)
                    moves.forEach { m ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (m.kind == CARI_DEBT) "Borç" else "Ödeme", fontWeight = FontWeight.Bold)
                                Text(dfmt(m.date) + if (m.note.isNotBlank()) " · " + m.note else "", style = mutStyle)
                            }
                            Text((if (m.kind == CARI_DEBT) "+" else "−") + money(m.amt), fontWeight = FontWeight.Bold)
                            if (canEdit) IconButton(onClick = {
                                ask = Triple("Bu hareket silinsin mi?" + if (st.tx.any { it.id == com.cepatolyesi.app.cariTxId(m.id) }) " Kasadaki kaydı da silinir." else "",
                                    { ask = null; st.deleteCariMove(m.id) }, { ask = null })
                            }) { Icon(Icons.Filled.Delete, "Hareketi sil", tint = c.mut) }
                        }
                    }
                }
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canEdit) Button(onClick = { if (save()) { if (old != null) onClose() } }) { Text(if (saved == null) "Kaydet" else "Bilgileri kaydet") }
                    if (saved != null && canEdit) OutlinedButton(onClick = {
                        ask = Triple("${saved.name} hesabı ve bütün hareketleri silinsin mi? Kasaya işlenmiş ödemeler kasada kalır.", { ask = null; st.deleteCari(recId); onClose() }, { ask = null })
                    }) { Text("Sil", color = c.out) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}
