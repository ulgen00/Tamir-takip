package com.cepatolyesi.app.ui

import androidx.compose.ui.input.nestedscroll.nestedScroll

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.hasInput
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import com.cepatolyesi.app.statusName
import androidx.compose.runtime.LaunchedEffect
import com.cepatolyesi.app.lockText
import com.cepatolyesi.app.ImeiState
import com.cepatolyesi.app.Repair
import com.cepatolyesi.app.STATUSES
import com.cepatolyesi.app.amountText
import com.cepatolyesi.app.dfmt
import com.cepatolyesi.app.fmtPhone
import com.cepatolyesi.app.money
import com.cepatolyesi.app.parseAmount
import com.cepatolyesi.app.phoneDigits
import com.cepatolyesi.app.phoneEdit
import com.cepatolyesi.app.today
import com.cepatolyesi.app.uid

@Composable
fun RepairsScreen(vm: AppViewModel, padding: PaddingValues, onOpen: (String?) -> Unit) {
    val st = vm.store
    var flt by rememberSaveable { mutableStateOf(-1) }   // -1 hepsi, 0..5 durum, -2 uzun süredir hazır, -3 uzun süredir parça bekliyor, -4 garantisi bitiyor, -5 dış serviste
    var techFlt by rememberSaveable { mutableStateOf("*") }   // * hepsi, "" atanmamış, yoksa teknisyen kimliği
    // Teknisyen yalnızca kendi cihazlarını görüyorsa liste ona göre; teknisyen süzgeci seçiliyse ona göre
    val all = vm.visibleRepairs.let { l -> if (techFlt == "*" || st.techs.isEmpty() || vm.onlyOwnRepairs) l else l.filter { it.tech == techFlt } }
    val atService = all.filter { it.atService }
    val readyLong = all.filter { it.st == 2 && daysSince(it.stSince) >= READY_DAYS }
    val partsLong = all.filter { it.st == 4 && daysSince(it.stSince) >= PARTS_DAYS }
    // Garantisi önümüzdeki WARRANTY_SOON_DAYS gün içinde bitecek teslim edilmiş tamirler
    val soon = java.time.LocalDate.now().plusDays(WARRANTY_SOON_DAYS).toString()
    val warrantyEnding = if (vm.featWarranty) all.filter { it.st == com.cepatolyesi.app.ST_DELIVERED && (it.warrantyUntil ?: "") in today()..soon } else emptyList()
    val list = when (flt) { -1 -> all; -2 -> readyLong; -3 -> partsLong; -4 -> warrantyEnding; -5 -> atService; else -> all.filter { it.st == flt && !it.atService } }.sortedByDescending { it.date }
    val ctx = LocalContext.current
    // Toplu silme: silme yetkisi olan, karta uzun basarak ya da “Seç” ile seçer
    val canDel = vm.can(com.cepatolyesi.app.Perm.REPAIR_DELETE)
    val pick = rememberPicker()
    val cols = LocalGridCols.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 6.dp, bottom = padding.calculateBottomPadding() + 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Tamire gelen cihazlar", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                SelectButton(pick, canDel && list.isNotEmpty())
            }
        }
        if (pick.on) @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class) stickyHeader(key = "secim") {
            SelectBar(pick, list.map { it.id }, "cihaz kaydı", "Takılı parçalar stoğa döner; kasa ve cari hesaptaki kayıtları da silinir.") { st.deleteRepairs(it) }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FChip("Hepsi ${all.size}", flt == -1) { flt = -1 } }
                items(com.cepatolyesi.app.STATUS_ORDER) { i ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FChip("${STATUSES[i]} ${all.count { it.st == i && !it.atService }}", flt == i) { flt = i }
                        // Dış serviste olanlar "Tamirde"nin hemen arkasında
                        if (i == 1 && (atService.isNotEmpty() || flt == -5)) FChip("Dış serviste ${atService.size}", flt == -5) { flt = -5 }
                    }
                }
            }
        }
        // Teknisyene göre süzme: yalnızca teknisyen eklenmişse
        if (st.techs.isNotEmpty() && !vm.onlyOwnRepairs) item {
            val base = vm.visibleRepairs.filter { com.cepatolyesi.app.isOpen(it.st) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FChip("Bütün teknisyenler", techFlt == "*") { techFlt = "*" } }
                items(st.techs.sortedBy { it.name }, key = { it.id }) { t -> FChip("${t.name} ${base.count { it.tech == t.id }}", techFlt == t.id) { techFlt = t.id } }
                item { FChip("Atanmamış ${base.count { it.tech.isEmpty() || st.techs.none { t -> t.id == it.tech } }}", techFlt == "") { techFlt = "" } }
            }
        }
        if (vm.onlyOwnRepairs) item { Text("Size atanan cihazlar gösteriliyor.", style = mutStyle) }
        // Bekleyen iş uyarıları: dokununca yalnızca o cihazlar listelenir
        if (readyLong.isNotEmpty()) item { AlertCard("${readyLong.size} cihaz hazır, $READY_DAYS günden uzun süredir teslim alınmadı", flt == -2) { flt = if (flt == -2) -1 else -2 } }
        if (partsLong.isNotEmpty()) item { AlertCard("${partsLong.size} cihaz $PARTS_DAYS günden uzun süredir parça bekliyor", flt == -3) { flt = if (flt == -3) -1 else -3 } }
        if (warrantyEnding.isNotEmpty()) item { AlertCard("${warrantyEnding.size} cihazın garantisi $WARRANTY_SOON_DAYS gün içinde bitiyor", flt == -4) { flt = if (flt == -4) -1 else -4 } }
        // Hatırlatma: müşteriye hazır WhatsApp mesajı
        if (flt == -2 || flt == -4) items(list.filter { com.cepatolyesi.app.WhatsApp.number(it.phone) != null }, key = { "h" + it.id }) { r ->
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.name} · ${r.model}", fontWeight = FontWeight.Bold)
                        Text(if (flt == -2) "${daysSince(r.stSince)} gündür hazır" else "Garanti ${dfmt(r.warrantyUntil ?: "")} tarihinde bitiyor", style = mutStyle)
                    }
                    OutlinedButton(onClick = {
                        com.cepatolyesi.app.WhatsApp.open(ctx, r.phone, if (flt == -2) com.cepatolyesi.app.WhatsApp.reminderReady(r, daysSince(r.stSince), vm.shopTitle)
                            else com.cepatolyesi.app.WhatsApp.reminderWarranty(r, vm.shopTitle))
                    }) { Text("Hatırlat") }
                }
            }
        }
        if (flt == -2 || flt == -4) item { Text("Kayıtlar", style = mutStyle, modifier = Modifier.padding(top = 6.dp)) }
        if (list.isEmpty()) item {
            Text("Henüz cihaz yok. Sağ alttaki + ile ilk cihazı kaydedin.", style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        gridItems(list, cols, { it.id }) { r ->
            RepairCard(r, vm.featDeposit, vm.featWarranty, vm.featChanged, st.techName(r.tech), pick.state(r.id), if (canDel) ({ pick.start(r.id) }) else null) { pick.tap(r.id) { onOpen(r.id) } }
        }
    }
}

@Composable
fun FChip(text: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    FilterChip(selected = on, onClick = onClick, label = { Text(text) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = c.acc, selectedLabelColor = c.onAcc, containerColor = c.surf),
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = on, borderColor = c.line, selectedBorderColor = c.acc))
}

/** Hazır olup teslim alınmayan / parça bekleyen cihaz için uyarı eşiği (gün) */
const val READY_DAYS = 7
const val PARTS_DAYS = 3
const val WARRANTY_SOON_DAYS = 7L
fun daysSince(day: String): Long = runCatching { java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(day), java.time.LocalDate.now()) }.getOrDefault(0)

@Composable
private fun AlertCard(text: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    Row(Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        .background(c.st[4].second).border(if (on) 2.dp else 0.dp, if (on) c.st[4].first else c.st[4].second, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        .clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Warning, null, tint = c.st[4].first, modifier = Modifier.padding(end = 10.dp))
        Text(text, color = c.st[4].first, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(if (on) "Hepsini göster" else "Göster", color = c.st[4].first, fontSize = 13.sp)
    }
}

@Composable
private fun RepairCard(r: Repair, showDeposit: Boolean, showWarranty: Boolean, showChanged: Boolean, techName: String = "", selected: Boolean? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    AppCard(onClick = onClick, onLongClick = onLongClick, selected = selected) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(r.model, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); StatusPill(r)
        }
        Text(r.name + if (r.phone.isNotBlank()) " · " + fmtPhone(r.phone) else "", style = mutStyle)
        if (r.issue.isNotBlank()) Text(r.issue, style = mutStyle)
        if (r.lock.isNotEmpty()) Text(lockText(r.lockType, r.lock), style = mutStyle)
        if (r.atService) Text("Dış servis: ${r.svcName}" + daysSince(r.svcOut).takeIf { it >= 1 }?.let { " · $it gündür orada" }.orEmpty(), style = mutStyle, color = LocalColors.current.st[4].first)
        if (techName.isNotEmpty()) Text("Teknisyen: $techName", style = mutStyle)
        if (r.st == 2 || r.st == 4) daysSince(r.stSince).takeIf { it >= 1 }?.let { d ->
            val late = (r.st == 2 && d >= READY_DAYS) || (r.st == 4 && d >= PARTS_DAYS)
            Text(if (r.st == 2) "$d gündür hazır" else "$d gündür parça bekliyor", style = mutStyle, color = if (late) LocalColors.current.st[4].first else LocalColors.current.mut)
        }
        if (showDeposit && r.deposit > 0 && com.cepatolyesi.app.isOpen(r.st)) Text("Ön ödeme ${money(r.deposit)} · Kalan ${money(r.left)}", style = mutStyle)
        if (showWarranty) r.warrantyUntil?.let { u -> if (r.st == 3) Text("Garanti: ${dfmt(u)} tarihine kadar", style = mutStyle) }
        if (showChanged && r.changed.isNotEmpty()) Text("Değişen: " + r.changed.joinToString(", "), style = mutStyle)
        if (r.parts.isNotEmpty()) Text("Parça: " + r.parts.joinToString(", ") { if (it.qty > 1) "${it.name} ×${it.qty}" else it.name }, style = mutStyle)
        if (r.imei.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("IMEI ${r.imei}", style = mutStyle); r.edv?.let { Spacer(Modifier.padding(start = 6.dp)); EdvPill(it) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(dfmt(r.date), style = mutStyle); Text(money(r.price), fontWeight = FontWeight.Bold)
        }
    }
}

/** Yeni cihaz / cihaz detayı: alttan açılır, aşağı çekince ya da × ile kapanır. id == null: yeni kayıt */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RepairSheet(vm: AppViewModel, id: String?, onClose: () -> Unit) {
    val st = vm.store
    val ctx = LocalContext.current
    val old = remember(id) { st.repairs.firstOrNull { it.id == id } }
    // Yeni kayıtta: önceki kapatılan formun taslağı (yazılanlar kaybolmasın)
    val src = remember(id) { old ?: vm.repairDraft }
    var name by remember { mutableStateOf(src?.name ?: "") }
    var phone by remember { mutableStateOf(TextFieldValue(src?.phone?.let { fmtPhone(it) } ?: "")) }
    var model by remember { mutableStateOf(src?.model ?: "") }
    var autoModel by remember { mutableStateOf("") }
    var issue by remember { mutableStateOf(src?.issue ?: "") }
    var price by remember { mutableStateOf(amountText(src?.price ?: 0.0)) }
    var cost by remember { mutableStateOf(amountText(src?.cost ?: 0.0)) }
    var sup by remember { mutableStateOf(src?.sup ?: "") }
    var fromSup by remember { mutableStateOf(src?.parts.isNullOrEmpty()) }
    var parts by remember { mutableStateOf(src?.parts ?: emptyList()) }
    var changed by remember { mutableStateOf(src?.changed ?: emptyList()) }
    val pub = remember { src?.pub?.ifEmpty { null } ?: com.cepatolyesi.app.newPub() }
    var showLink by remember { mutableStateOf(false) }
    var showDocs by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(src?.st ?: 0) }
    var deposit by remember { mutableStateOf(amountText(src?.deposit ?: 0.0)) }
    var warranty by remember { mutableStateOf(src?.warranty?.takeIf { it > 0 }?.toString() ?: "") }
    var photos by remember { mutableStateOf(src?.photos ?: emptyList()) }
    var tests by remember { mutableStateOf(src?.tests ?: emptyList()) }
    var testing by remember { mutableStateOf(false) }
    var waMenu by remember { mutableStateOf(false) }
    // Dış servis ve teknisyen
    var svc by remember { mutableStateOf(src?.svc ?: "") }
    var svcName by remember { mutableStateOf(src?.svcName ?: "") }
    var svcOut by remember { mutableStateOf(src?.svcOut ?: "") }
    var svcBack by remember { mutableStateOf(src?.svcBack ?: "") }
    var svcCost by remember { mutableStateOf(amountText(src?.svcCost ?: 0.0)) }
    var picking by remember { mutableStateOf(false) }
    var tech by remember { mutableStateOf(src?.tech ?: (vm.myTech?.id ?: "")) }
    // Yetkiler: yeni kayıtta ücret yazmak serbest; kayıtlı cihazın ücretini değiştirmek ayrı yetki
    val canEdit = vm.can(com.cepatolyesi.app.Perm.REPAIR_EDIT)
    val canPrice = canEdit && (old == null || vm.can(com.cepatolyesi.app.Perm.REPAIR_PRICE))
    var lockType by remember { mutableStateOf(src?.lockType ?: "") }
    var lockPin by remember { mutableStateOf(if (src?.lockType == "pin") src.lock else "") }
    var lockPass by remember { mutableStateOf(if (src?.lockType == "sifre") src.lock else "") }
    var lockPat by remember { mutableStateOf(if (src?.lockType == "desen") src.lock else "") }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    // Teslim edilen kayıt (ve veresiye mi): WhatsApp mesajı sorulur; numara yoksa form hemen kapanır
    var delivered by remember { mutableStateOf<Pair<Repair, Boolean>?>(null) }
    fun afterDeliver(id: String, credit: Boolean) {
        val d = st.repairs.firstOrNull { it.id == id }
        if (d != null && com.cepatolyesi.app.WhatsApp.number(d.phone) != null) delivered = d to credit else onClose()
    }
    val scope = rememberCoroutineScope()
    val imei = remember {
        ImeiState(st, vm.tacDb, scope, solo = false, initImei = src?.imei ?: "", initEdv = src?.edv) { m ->
            if (model.isBlank() || model == autoModel) { model = m; autoModel = m; true } else false
        }
    }
    val fName = remember { FocusRequester() }; val fPhone = remember { FocusRequester() }; val fModel = remember { FocusRequester() }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val recId = remember { old?.id ?: src?.id ?: uid() }  // etiketteki kayıt no kaydetmeden önce de sabit kalsın
    var printing by remember { mutableStateOf(false) }

    fun build(): Repair = Repair(
        id = recId, date = old?.date ?: today(), name = name.trim(), phone = phone.text.trim(), model = model.trim(),
        issue = issue.trim(), imei = imei.imei, sup = if (fromSup) sup.trim() else "", price = parseAmount(price), cost = parseAmount(cost),
        st = status, edv = imei.edvFor(imei.imei) ?: old?.edv?.takeIf { it.imei == imei.imei },
        parts = if (fromSup) emptyList() else parts,
        lockType = lockType, lock = when (lockType) { "pin" -> lockPin.trim(); "sifre" -> lockPass; "desen" -> lockPat; else -> "" },
        stDate = old?.stDate ?: "", changed = changed, pub = pub,
        signIn = st.repairs.firstOrNull { it.id == recId }?.signIn ?: "", signOut = st.repairs.firstOrNull { it.id == recId }?.signOut ?: "", deposit = parseAmount(deposit), warranty = warranty.toIntOrNull() ?: 0, doneDate = old?.doneDate ?: "",
        by = old?.by ?: (vm.account?.let { it.name.ifBlank { it.email } } ?: ""), photos = photos, tests = tests,
        svc = svc, svcName = if (svc.isEmpty()) "" else svcName, svcOut = if (svc.isEmpty()) "" else svcOut, svcBack = if (svc.isEmpty()) "" else svcBack,
        svcCost = if (svc.isEmpty()) 0.0 else parseAmount(svcCost), tech = tech,
    ).let { if (it.lock.isEmpty()) it.copy(lockType = "") else it }
    fun validate(): Boolean {
        val bad = when {
            name.isBlank() -> "Müşteri adını yazın." to fName
            phoneDigits(phone.text) < 10 -> "Müşterinin telefon numarasını yazın (ör. 0532 123 45 67)." to fPhone
            model.isBlank() -> "Cihaz modelini yazın." to fModel
            else -> null
        } ?: return true
        ask = Triple(bad.first, { ask = null; runCatching { bad.second.requestFocus() } }, null)
        return false
    }

    // Yeni kayıt kaydedilmeden kapanırsa (×, geri, aşağı çekme) yazılanlar taslak olarak saklanır
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { if (old == null) vm.repairDraft = if (st.repairs.any { it.id == recId }) null else build().takeIf { it.hasInput() } }
    }
    fun clearForm() {
        vm.repairDraft = null
        name = ""; phone = TextFieldValue(""); model = ""; autoModel = ""; issue = ""; price = ""; cost = ""; sup = ""; fromSup = true; parts = emptyList()
        changed = emptyList(); status = 0; deposit = ""; warranty = ""; photos = emptyList(); tests = emptyList()
        svc = ""; svcName = ""; svcOut = ""; svcBack = ""; svcCost = ""; tech = vm.myTech?.id ?: ""
        lockType = ""; lockPin = ""; lockPass = ""; lockPat = ""; imei.input("")
    }
    AppSheet(onDismissRequest = onClose, sheetState = sheet, containerColor = LocalColors.current.bg) {
        // Başlık ve × sabit; form altında kayar
        Column(Modifier.fillMaxWidth().tapHidesKeyboard().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (old == null) "Yeni cihaz" else "Cihaz detayı", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (old == null) TextButton(onClick = { clearForm() }) { Text("Temizle") }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().nestedScroll(KeepSheetOpen).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            Label("Müşteri adı", true)
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().focusRequester(fName), singleLine = true, colors = fieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                trailingIcon = { NamePickButtons(vm) { n, p -> if (n.isNotBlank()) name = n; if (p.isNotBlank()) phone = TextFieldValue(p, TextRange(p.length)) } })
            Label("Telefon numarası", true)
            OutlinedTextField(
                value = phone,
                onValueChange = { v -> val (t, c) = phoneEdit(phone.text, v.text, v.selection.end); phone = TextFieldValue(t, TextRange(c)) },
                modifier = Modifier.fillMaxWidth().focusRequester(fPhone).onFocusChanged { f ->
                    if (f.isFocused && phone.text.isEmpty()) phone = TextFieldValue("0", TextRange(1))
                    if (!f.isFocused && phone.text.trim() == "0") phone = TextFieldValue("")
                },
                singleLine = true, colors = fieldColors(), placeholder = { Text("0532 123 45 67") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            // Aynı numarayla önceki kayıtlar; ad boşsa kendiliğinden dolar
            val history = remember(phone.text, st.repairs.size) { st.historyFor(phone.text, old?.id) }
            LaunchedEffect(history.firstOrNull()?.id) { if (name.isBlank()) history.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let { name = it } }
            if (history.isNotEmpty()) AppCard(Modifier.padding(top = 6.dp)) {
                Text("Bu numarayla ${history.size} önceki kayıt", fontWeight = FontWeight.Bold)
                history.take(3).forEach { h ->
                    Text("${dfmt(h.date)} · ${h.model}" + (if (h.issue.isNotBlank()) " · ${h.issue.lineSequence().first()}" else "") + " · ${statusName(h.st)}", style = mutStyle)
                }
                if (history.size > 3) Text("ve ${history.size - 3} kayıt daha", style = mutStyle)
            }
            Label("Cihaz (marka / model)", true)
            OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth().focusRequester(fModel), singleLine = true, colors = fieldColors(), placeholder = { Text("Örn. Samsung A54") })
            Label("IMEI")
            ImeiBlock(imei)
            // Aynı cihazın garantisi süren önceki tamiri
            val wr = st.warrantyFor(Repair(recId, today(), name, phone.text, model, "", imei.imei, "", 0.0, 0.0, 0, null))
            if (wr != null && vm.featWarranty) Text("Garanti kapsamında olabilir: ${dfmt(wr.doneDate)} tarihinde teslim edilen “${wr.issue.lineSequence().firstOrNull().orEmpty().ifBlank { wr.model }}” (${wr.warranty} ay garanti, ${dfmt(wr.warrantyUntil!!)} tarihine kadar).",
                color = LocalColors.current.out, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            Label("Ekran kilidi")
            LockField(lockType, { lockType = it }, lockPin, { lockPin = it }, lockPass, { lockPass = it }, lockPat, { lockPat = it })
            Label("Arıza / yapılacak iş")
            OutlinedTextField(issue, { issue = it }, Modifier.fillMaxWidth(), minLines = 2, colors = fieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            // Fiyat listesinden bu modele uyan işler: dokununca ücret (arıza boşsa iş de) yazılır
            val sugg = if (canPrice) com.cepatolyesi.app.pricesFor(st.prices, model) else emptyList()
            if (sugg.isNotEmpty()) {
                Label("Fiyat listesi")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sugg, key = { it.id }) { p ->
                        FChip("${p.job} · ${money(p.price)}", parseAmount(price) == p.price && issue.contains(p.job, true)) {
                            price = amountText(p.price)
                            if (issue.isBlank()) issue = p.job else if (!issue.contains(p.job, true)) issue = issue.trimEnd() + ", " + p.job
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Label("Ücret (₺)")
                    OutlinedTextField(price, { price = it }, enabled = canPrice, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                Column(Modifier.weight(1f)) {
                    Label("Parça maliyeti (₺)")
                    OutlinedTextField(cost, { cost = it }, enabled = canPrice, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
            }
            if (vm.featDeposit || vm.featWarranty) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.featDeposit) Column(Modifier.weight(1f)) {
                    Label("Ön ödeme (₺)")
                    OutlinedTextField(deposit, { deposit = it }, enabled = canPrice, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                }
                if (vm.featWarranty) Column(Modifier.weight(1f)) {
                    Label("Garanti (ay)")
                    OutlinedTextField(warranty, { warranty = it.filter(Char::isDigit).take(2) }, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
            if (vm.featDeposit) parseAmount(deposit).takeIf { it > 0 }?.let { d ->
                Text("Ön ödeme kasaya hemen gelir olarak yazılır; teslimde kalan ${money((parseAmount(price) - d).coerceAtLeast(0.0))} tahsil edilir.", style = mutStyle)
            }
            if (!canPrice) Text("Kayıtlı cihazın ücretini değiştirme yetkiniz yok.", style = mutStyle)
            SupplierToggle(fromSup) { fromSup = it; if (!it && parts.isNotEmpty()) cost = amountText(parts.sumOf { p -> p.qty * p.cost }) }
            if (fromSup) {
                Label("Parçanın alındığı toptancı")
                SupplierField(sup, st.repairs.map { it.sup }.filter { it.isNotBlank() }.distinct()) { sup = it }
            } else PartsPicker(st.stock, old?.parts ?: emptyList(), parts) { l ->
                parts = l; cost = amountText(l.sumOf { it.qty * it.cost })   // parça maliyeti seçilen parçalardan
            }
            if (vm.featChanged) ChangedParts(vm.changeParts, changed) { changed = it }
            Label("Durum")
            val outNow = svc.isNotEmpty() && svcBack.isEmpty()
            StatusField(status, outNow, onService = if (canEdit) ({ picking = true }) else null) {
                status = it
                if (outNow) svcBack = today()   // başka duruma geçti: servisten geri geldi
            }
            if (picking) ServicePicker(vm, onPick = { s ->
                svc = s.id; svcName = s.name; svcOut = today(); svcBack = ""; picking = false
                if (!com.cepatolyesi.app.isOpen(status) || status == 2) status = 1
            }) { picking = false }
            else if (svc.isNotEmpty()) ServiceInfo(svcName, st.services.firstOrNull { it.id == svc }?.phone.orEmpty(), svcOut, svcBack, svcCost, canPrice, canEdit,
                onCost = { svcCost = it }, onBack = { svcBack = today(); status = 1 }, onChange = { picking = true },
                onRemove = { svc = ""; svcName = ""; svcOut = ""; svcBack = ""; svcCost = "" })
            if (st.techs.isNotEmpty()) {
                Label("Teknisyen")
                TechField(st.techs, tech, canEdit && (old == null || vm.can(com.cepatolyesi.app.Perm.TECH_ASSIGN))) { tech = it }
            }
            if (vm.featPhotos) PhotoStrip(vm, photos, canEdit) { photos = it }
            // Cihaz testleri (QR ile test edilen telefondan gelen sonuçlar)
            if (tests.isNotEmpty()) {
                Label("Cihaz testleri")
                tests.asReversed().forEach { TestSummary(it) }
            }

            if (!canEdit) Text("Cihaz kaydı değiştirme yetkiniz yok; yalnızca görüntüleyebilirsiniz.", color = LocalColors.current.out, modifier = Modifier.padding(top = 12.dp))
            FlowRow(Modifier.padding(top = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canEdit) Button(onClick = {
                    if (validate()) {
                        val r = build(); st.upsertRepair(r)
                        // Yeni kayıtta otomatik etiket (Ayarlar'dan açılır); form kapansa da arka planda gönderilir
                        if (old == null && vm.printer.autoPrint) vm.printLabel(r) { msg -> Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show() }
                        // "Hazır"a geçti: müşteriye WhatsApp ile haber verilsin mi?
                        if (r.st == 2 && old?.st != 2 && com.cepatolyesi.app.WhatsApp.number(r.phone) != null) {
                            ask = Triple("Cihaz hazır. Müşteriye WhatsApp ile haber verilsin mi?", {
                                ask = null; com.cepatolyesi.app.WhatsApp.open(ctx, r.phone, com.cepatolyesi.app.WhatsApp.messages(r, vm.shopTitle, vm.featChanged, vm.statusLink(r)).last().second); onClose()
                            }, { ask = null; onClose() })
                        } else onClose()
                    }
                }) { Text("Kaydet", fontWeight = FontWeight.Bold) }
                OutlinedButton(enabled = !printing, onClick = {
                    if (name.isBlank() && model.isBlank()) { ask = Triple("Etiket için en azından müşteri adını ve cihaz modelini yazın.", { ask = null }, null); return@OutlinedButton }
                    printing = true
                    vm.printLabel(build()) { msg -> printing = false; ask = Triple(msg, { ask = null }, null) }
                }) {
                    Icon(Icons.Filled.Print, null, Modifier.padding(end = 6.dp)); Text(if (printing) "Gönderiliyor…" else "Etiket yazdır")
                }
                if (canEdit && vm.account != null) OutlinedButton(onClick = { testing = true }) {
                    Icon(Icons.Filled.QrCode2, null, Modifier.padding(end = 6.dp)); Text("Cihazı test et")
                }
                if (old != null) OutlinedButton(onClick = { showDocs = true }) {
                    Icon(Icons.Filled.Description, null, Modifier.padding(end = 6.dp)); Text("Fiş")
                }
                if (old != null && vm.featStatus && vm.account != null) OutlinedButton(onClick = {
                    // Eski kayıtlarda kod yoksa şimdi eklenir; bir sonraki eşitlemede bağlantı açılır
                    st.repairs.firstOrNull { it.id == old.id }?.let { cur -> if (cur.pub.isEmpty()) st.upsertRepair(cur.copy(pub = pub)) }
                    showLink = true
                }) {
                    Icon(Icons.Filled.QrCode2, null, Modifier.padding(end = 6.dp)); Text("Durum bağlantısı")
                }
                if (old != null && com.cepatolyesi.app.isOpen(old.st) && vm.can(com.cepatolyesi.app.Perm.REPAIR_DELIVER)) OutlinedButton(onClick = {
                    val r = build()
                    ask = Triple(if (r.deposit > 0) "Ön ödeme (${money(r.deposit)}) düşülerek ${money(r.left)} tahsil edilip kasaya gelir olarak eklensin mi?"
                        else "${money(r.price)} tahsil edilip kasaya gelir olarak eklensin mi?", {
                        ask = null; st.deliver(r); afterDeliver(r.id, false)
                    }, { ask = null })
                }) { Text("Teslim et ve tahsil et") }
                if (old != null && com.cepatolyesi.app.isOpen(old.st) && vm.featCari && vm.can(com.cepatolyesi.app.Perm.REPAIR_DELIVER)) OutlinedButton(onClick = {
                    val r = build()
                    if (r.left <= 0) { ask = Triple("Ödenecek tutar yok; “Teslim et ve tahsil et” ile teslim edin.", { ask = null }, null); return@OutlinedButton }
                    ask = Triple("Cihaz teslim edilsin, ${money(r.left)} ${r.name.ifBlank { "müşteri" }} adına veresiye (cari hesaba borç) yazılsın mı? Kasaya gelir yazılmaz.", {
                        ask = null; st.deliver(r, credit = true); afterDeliver(r.id, true)
                    }, { ask = null })
                }) { Text("Veresiye teslim et") }
                if (old != null && phone.text.isNotBlank()) OutlinedButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.text.filter { it.isDigit() || it == '+' }))) }
                }) { Text("Ara") }
                if (com.cepatolyesi.app.WhatsApp.number(phone.text) != null) Box {
                    OutlinedButton(onClick = { waMenu = true }) { Text("WhatsApp") }
                    androidx.compose.material3.DropdownMenu(waMenu, { waMenu = false }) {
                        com.cepatolyesi.app.WhatsApp.messages(build(), vm.shopTitle, vm.featChanged, vm.statusLink(build())).forEach { (title, text) ->
                            androidx.compose.material3.DropdownMenuItem(text = { Text(title) }, onClick = {
                                waMenu = false
                                if (!com.cepatolyesi.app.WhatsApp.open(ctx, phone.text, text)) ask = Triple("WhatsApp açılamadı.", { ask = null }, null)
                            })
                        }
                    }
                }
                if (old != null && vm.can(com.cepatolyesi.app.Perm.REPAIR_DELETE)) OutlinedButton(onClick = {
                    ask = Triple("Bu cihaz kaydı silinsin mi? Kasadaki gelir-giderleri ve cari hesaba yazılan borcu da silinir.", { ask = null; st.deleteRepair(old.id); onClose() }, { ask = null })
                }) { Text("Sil", color = LocalColors.current.out) }
            }
            Spacer(Modifier.height(8.dp))
            }
        }
    }
    if (testing) DeviceTestDialog(vm, recId, phone.text, model = model.trim(), onResult = { t ->
        tests = tests + t
        // Kayıtlı cihazsa sonuç hemen kayda yazılır (form kaydedilmese de kaybolmaz)
        st.repairs.firstOrNull { it.id == recId }?.let { cur -> st.upsertRepair(cur.copy(tests = cur.tests + t)) }
    }) { testing = false }
    if (showDocs) {
        val shop = vm.labelShop
        // İmzalar kayda hemen yazılır (form kaydedilmese de); fiş formdaki son bilgilerle hazırlanır
        fun signTo(f: (com.cepatolyesi.app.Repair, String) -> com.cepatolyesi.app.Repair) = { s: String -> st.repairs.firstOrNull { it.id == recId }?.let { st.upsertRepair(f(it, s)) }; Unit }
        val r0 = build()
        val cur = st.repairs.firstOrNull { it.id == recId }
        DocumentsDialog(listOfNotNull(
            DocChoice("Teslim alma fişi", "Müşteri", cur?.signIn ?: "", r0.phone, "teslim-alma-${recId.takeLast(6)}.pdf", signTo { r, s -> r.copy(signIn = s) }) {
                com.cepatolyesi.app.Receipt.repairIntake(shop, r0.copy(signIn = it), vm.receiptTerms, online = vm.account != null) },
            if (r0.st == 2 || r0.st == 3) DocChoice("Teslim fişi", "Müşteri", cur?.signOut ?: "", r0.phone, "teslim-${recId.takeLast(6)}.pdf", signTo { r, s -> r.copy(signOut = s) }) {
                com.cepatolyesi.app.Receipt.repairDelivery(shop, r0.copy(signOut = it), vm.featChanged) } else null,
        )) { showDocs = false }
    }
    if (showLink) StatusLinkDialog(com.cepatolyesi.app.statusUrl(pub), phone.text, name.trim().split(" ").firstOrNull().orEmpty(), vm.shopTitle) { showLink = false }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
    // Teslimden sonra: müşteriye WhatsApp'tan teslim mesajı
    delivered?.let { (d, credit) ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { delivered = null; onClose() },
            title = { Text("Cihaz teslim edildi") },
            text = { Text("Müşteriye WhatsApp'tan teslim mesajı gönderilsin mi?\n\n" + com.cepatolyesi.app.WhatsApp.delivered(d, vm.shopTitle, vm.featChanged, credit)) },
            confirmButton = { Button(onClick = {
                delivered = null
                if (!com.cepatolyesi.app.WhatsApp.open(ctx, d.phone, com.cepatolyesi.app.WhatsApp.delivered(d, vm.shopTitle, vm.featChanged, credit))) ask = Triple("WhatsApp açılamadı.", { ask = null; onClose() }, null)
                else onClose()
            }) { Text("WhatsApp'tan gönder") } },
            dismissButton = { TextButton(onClick = { delivered = null; onClose() }) { Text("Gönderme") } },
            containerColor = LocalColors.current.bg)
    }
}

/** Müşterinin cihaz durumu bağlantısı: QR (müşteri okutur) + WhatsApp ile gönder / paylaş */
@Composable
fun StatusLinkDialog(url: String, phone: String, firstName: String, shop: String, onClose: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val text = "Merhaba${if (firstName.isNotEmpty()) " $firstName" else ""}, cihazınızın durumunu buradan takip edebilirsiniz: $url – $shop"
    AlertDialog(onDismissRequest = onClose, title = { Text("Durum bağlantısı") }, text = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            QrImage(url, Modifier.size(220.dp))
            Text("Müşteri QR'ı okutarak cihazın durumunu, ücretini ve garantisini görür. Telefon, IMEI ve kilit bilgisi gösterilmez.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp))
            Text(url, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
    }, confirmButton = {
        TextButton(onClick = { com.cepatolyesi.app.WhatsApp.open(ctx, phone, text) }, enabled = phone.isNotBlank()) { Text("WhatsApp") }
    }, dismissButton = {
        Row {
            TextButton(onClick = {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                runCatching { ctx.startActivity(android.content.Intent.createChooser(i, "Paylaş")) }
            }) { Text("Paylaş") }
            TextButton(onClick = onClose) { Text("Kapat") }
        }
    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SupplierField(value: String, all: List<String>, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val matches = all.filter { it.contains(value, ignoreCase = true) && it != value }
    ExposedDropdownMenuBox(expanded = open && matches.isNotEmpty(), onExpandedChange = { open = it }) {
        OutlinedTextField(value, { onChange(it); open = true }, Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable), singleLine = true,
            colors = fieldColors(), placeholder = { Text("Örn. Ahmet Telekom") })
        ExposedDropdownMenu(expanded = open && matches.isNotEmpty(), onDismissRequest = { open = false }) {
            matches.forEach { m -> DropdownMenuItem(text = { Text(m) }, onClick = { onChange(m); open = false }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusField(value: Int, atService: Boolean = false, onService: (() -> Unit)? = null, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(if (atService) "Dış serviste" else STATUSES[value], {}, Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), readOnly = true, colors = fieldColors(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) })
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            // "Teslim edildi" elle seçilmez: teslim, ücret kasaya/cari hesaba yazılarak "Teslim et" düğmeleriyle yapılır
            com.cepatolyesi.app.STATUS_ORDER.filter { it != com.cepatolyesi.app.ST_DELIVERED }.forEach { i ->
                DropdownMenuItem(text = { Text(STATUSES[i]) }, onClick = { onChange(i); open = false })
                if (i == 1 && onService != null) DropdownMenuItem(text = { Text("Dış serviste…") }, onClick = { open = false; onService() })
            }
        }
    }
}

