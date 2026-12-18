package com.cepatolyesi.app.ui

import androidx.compose.foundation.background

import androidx.compose.ui.input.nestedscroll.nestedScroll

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.hasInput
import com.cepatolyesi.app.ramText
import com.cepatolyesi.app.COND_NEW
import com.cepatolyesi.app.COND_USED
import com.cepatolyesi.app.USED_GRADES
import com.cepatolyesi.app.condGrade
import com.cepatolyesi.app.condMain
import com.cepatolyesi.app.usedCond
import com.cepatolyesi.app.ImeiState
import com.cepatolyesi.app.Phone
import com.cepatolyesi.app.amountText
import com.cepatolyesi.app.dfmt
import com.cepatolyesi.app.fmtPhone
import com.cepatolyesi.app.money
import com.cepatolyesi.app.parseAmount
import com.cepatolyesi.app.phoneEdit
import com.cepatolyesi.app.today
import com.cepatolyesi.app.uid
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Alım-Satım sekmesi: stoktaki ve satılan telefonlar */
@Composable
fun PhonesScreen(vm: AppViewModel, padding: PaddingValues, onOpen: (String) -> Unit) {
    val gridCols = LocalGridCols.current
    val c = LocalColors.current
    val all = vm.store.phones
    var flt by rememberSaveable { mutableStateOf(0) }   // 0 stokta, 1 satıldı, 2 hepsi
    val stock = all.filter { !it.sold }
    val month = java.time.YearMonth.now().toString()
    val soldMonth = all.filter { it.sold && it.saleDate.startsWith(month) }
    val list = when (flt) { 0 -> stock; 1 -> all.filter { it.sold }; else -> all.toList() }
        .sortedByDescending { if (it.sold) it.saleDate else it.buyDate }
    // Toplu silme: karta uzun basarak ya da “Seç” ile
    val canDel = vm.can(com.cepatolyesi.app.Perm.PHONE_DELETE)
    val pick = rememberPicker()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 6.dp, bottom = padding.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Telefon alım-satım", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                SelectButton(pick, canDel && list.isNotEmpty())
            }
        }
        if (pick.on) @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class) stickyHeader(key = "secim") {
            SelectBar(pick, list.map { it.id }, "telefon kaydı", "Kasadaki alış ve satış kayıtları da silinir.") { vm.store.deletePhones(it) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppCard(Modifier.weight(1f)) {
                    Text("Stokta", style = mutStyle); Text("${stock.size} telefon", fontWeight = FontWeight.Bold)
                    Text("Alış değeri ${money(stock.sumOf { it.buyPrice })}", style = mutStyle)
                }
                AppCard(Modifier.weight(1f)) {
                    Text("Bu ay satış", style = mutStyle); Text("${soldMonth.size} telefon", fontWeight = FontWeight.Bold)
                    val k = soldMonth.sumOf { it.profit }
                    if (vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)) Text("Kâr ${money(k)}", color = if (k >= 0) c.inc else c.out, fontSize = 14.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FChip("Stokta ${stock.size}", flt == 0) { flt = 0 }
                FChip("Satıldı ${all.count { it.sold }}", flt == 1) { flt = 1 }
                FChip("Hepsi ${all.size}", flt == 2) { flt = 2 }
            }
        }
        if (list.isEmpty()) item {
            Text(if (all.isEmpty()) "Henüz telefon yok. Sağ alttaki + ile ilk alışı kaydedin." else "Bu listede telefon yok.",
                style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = TextAlign.Center)
        }
        val showProfit = vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)
        gridItems(list, gridCols, { it.id }) { p -> PhoneCard(p, showProfit, pick.state(p.id), if (canDel) ({ pick.start(p.id) }) else null) { pick.tap(p.id) { onOpen(p.id) } } }
    }
}

@Composable
private fun PhoneCard(p: Phone, showProfit: Boolean, selected: Boolean? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalColors.current
    AppCard(onClick = onClick, onLongClick = onLongClick, selected = selected) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(p.model, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (p.sold) Pill("Satıldı", c.st[2].first, c.st[2].second) else Pill("Stokta", c.st[1].first, c.st[1].second)
        }
        listOf(p.specs, p.ram.takeIf { it.isNotBlank() }?.let { "RAM $it" }.orEmpty(), p.condition).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = mutStyle) }
        if (p.imei.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("IMEI ${p.imei}", style = mutStyle); p.edv?.let { Spacer(Modifier.padding(start = 6.dp)); EdvPill(it) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Alış ${money(p.buyPrice)} · ${dfmt(p.buyDate)}", style = mutStyle)
            if (p.sold) Text("Satış ${money(p.salePrice)}", fontWeight = FontWeight.Bold)
            else if (p.askPrice > 0) Text("Fiyat ${money(p.askPrice)}", fontWeight = FontWeight.Bold)
        }
        if (p.sold) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${dfmt(p.saleDate)}${if (p.buyer.isNotBlank()) " · " + p.buyer else ""}", style = mutStyle)
            if (showProfit) Text("Kâr ${money(p.profit)}", color = if (p.profit >= 0) c.inc else c.out, fontWeight = FontWeight.Bold)
        }
    }
}

/** Telefon al (id == null) ya da telefon detayı; stoktaysa satış, satıldıysa satışı geri alma */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhoneSheet(vm: AppViewModel, id: String?, onClose: () -> Unit) {
    val st = vm.store
    val ctx = LocalContext.current
    val c = LocalColors.current
    val old = remember(id) { st.phones.firstOrNull { it.id == id } }
    // Yeni alışta: önceki kapatılan formun taslağı (yazılanlar kaybolmasın)
    val src = remember(id) { old ?: vm.phoneDraft }
    val recId = remember { old?.id ?: src?.id ?: uid() }
    var model by remember { mutableStateOf(src?.model ?: "") }
    var autoModel by remember { mutableStateOf("") }
    var specs by remember { mutableStateOf(src?.specs ?: "") }
    var ram by remember { mutableStateOf(src?.ram ?: "") }
    var cond by remember { mutableStateOf(src?.condition ?: "") }
    var buyPrice by remember { mutableStateOf(amountText(src?.buyPrice ?: 0.0)) }
    var buyDate by remember { mutableStateOf(src?.buyDate ?: today()) }
    var seller by remember { mutableStateOf(src?.seller ?: "") }
    var sellerPhone by remember { mutableStateOf(TextFieldValue(src?.sellerPhone?.let { fmtPhone(it) } ?: "")) }
    var sellerId by remember { mutableStateOf(src?.sellerId ?: "") }
    var note by remember { mutableStateOf(src?.note ?: "") }
    var askPrice by remember { mutableStateOf(amountText(src?.askPrice ?: 0.0)) }
    // Yetkiler: yeni alışta fiyat yazmak serbest; kayıtlı telefonun fiyatını değiştirmek ayrı yetki
    val canEdit = vm.can(com.cepatolyesi.app.Perm.PHONE_BUY)
    val canPrice = canEdit && (old == null || vm.can(com.cepatolyesi.app.Perm.PHONE_PRICE))
    var printing by remember { mutableStateOf(false) }
    var toCash by remember { mutableStateOf(true) }
    var selling by remember { mutableStateOf(false) }
    var salePrice by remember { mutableStateOf("") }
    var buyer by remember { mutableStateOf("") }
    var buyerPhone by remember { mutableStateOf(TextFieldValue("")) }
    var warranty by remember { mutableStateOf("") }
    var pickDate by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    val scope = rememberCoroutineScope()
    val imei = remember {
        ImeiState(st, vm.tacDb, scope, solo = false, initImei = src?.imei ?: "", initEdv = src?.edv) { m ->
            if (model.isBlank() || model == autoModel) { model = m; autoModel = m; true } else false
        }
    }
    val fModel = remember { FocusRequester() }; val fPrice = remember { FocusRequester() }; val fSeller = remember { FocusRequester() }
    val fId = remember { FocusRequester() }; val fSale = remember { FocusRequester() }

    var tests by remember { mutableStateOf(src?.tests ?: emptyList()) }
    var testing by remember { mutableStateOf(false) }
    var showDocs by remember { mutableStateOf(false) }
    var idFront by remember { mutableStateOf(src?.idFront ?: "") }
    var idBack by remember { mutableStateOf(src?.idBack ?: "") }
    fun build(): Phone = (old ?: Phone(recId, "", "", "", "", today(), 0.0, "", "", "", "", null)).copy(tests = tests, idFront = idFront, idBack = idBack,
        sellerSign = st.phones.firstOrNull { it.id == recId }?.sellerSign ?: "", buyerSign = st.phones.firstOrNull { it.id == recId }?.buyerSign ?: "",
        model = model.trim(), imei = imei.imei, specs = specs.trim(), ram = ramText(ram), condition = cond, buyDate = buyDate, buyPrice = parseAmount(buyPrice),
        seller = seller.trim(), sellerPhone = sellerPhone.text.trim(), sellerId = sellerId.trim(), note = note.trim(), askPrice = parseAmount(askPrice),
        edv = imei.edvFor(imei.imei) ?: old?.edv?.takeIf { it.imei == imei.imei },
    )
    fun warn(text: String, f: FocusRequester) { ask = Triple(text, { ask = null; runCatching { f.requestFocus() } }, null) }
    fun validate(): Boolean = when {
        model.isBlank() -> { warn("Telefonun marka/modelini yazın.", fModel); false }
        parseAmount(buyPrice) <= 0 -> { warn("Alış fiyatını yazın.", fPrice); false }
        seller.isBlank() -> { warn("Telefonu satan kişinin adını yazın.", fSeller); false }
        sellerId.isNotBlank() && sellerId.filter(Char::isDigit).length != 11 -> { warn("TC kimlik numarası 11 haneli olmalı.", fId); false }
        else -> true
    }
    val edvBad = imei.edv?.sinif in listOf("kapali", "kayitsiz")
    // e-Devlet sonucundaki dikkat edilecek durumlar (çalıntı, yurt dışı, kararla kapatılmış, yenilenmiş…)
    val edvNow = imei.edvFor(imei.imei) ?: old?.edv?.takeIf { it.imei == imei.imei }
    val edvWarn = edvNow?.warnings.orEmpty()

    // Yeni alış kaydedilmeden kapanırsa yazılanlar taslak olarak saklanır
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { if (old == null) vm.phoneDraft = if (st.phones.any { it.id == recId }) null else build().takeIf { it.hasInput() } }
    }
    fun clearForm() {
        vm.phoneDraft = null
        model = ""; autoModel = ""; specs = ""; ram = ""; cond = ""; buyPrice = ""; buyDate = today(); seller = ""; sellerPhone = TextFieldValue("")
        sellerId = ""; note = ""; askPrice = ""; tests = emptyList(); idFront = ""; idBack = ""; imei.input("")
    }
    AppSheet(onDismissRequest = onClose, containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().tapHidesKeyboard().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (old == null) "Telefon al" else if (old.sold) "Satılan telefon" else "Stoktaki telefon", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (old == null) TextButton(onClick = { clearForm() }) { Text("Temizle") }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().nestedScroll(KeepSheetOpen).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                // Satılmışsa satış özeti
                if (old?.sold == true) AppCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Satış: ${money(old.salePrice)}", fontWeight = FontWeight.Bold)
                        if (vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)) Text("Kâr ${money(old.profit)}", color = if (old.profit >= 0) c.inc else c.out, fontWeight = FontWeight.Bold)
                    }
                    Text("${dfmt(old.saleDate)}${if (old.buyer.isNotBlank()) " · " + old.buyer else ""}${if (old.buyerPhone.isNotBlank()) " · " + fmtPhone(old.buyerPhone) else ""}", style = mutStyle)
                    if (old.warranty > 0) Text("Garanti: ${old.warranty} ay (${dfmt(LocalDate.parse(old.saleDate).plusMonths(old.warranty.toLong()).toString())} tarihine kadar)", style = mutStyle)
                }
                Label("Telefon (marka / model)", true)
                OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth().focusRequester(fModel), singleLine = true, colors = fieldColors(), placeholder = { Text("Örn. iPhone 13 128 GB") })
                Label("IMEI")
                ImeiBlock(imei)
                if (edvWarn.isNotEmpty() || edvBad) EdvWarnCard(edvWarn.ifEmpty { listOf(edvNow?.durum ?: "") }, if (old?.sold == true) "Satılmış telefon" else if (old != null) "Bu telefonu satmadan önce kontrol edin." else "Bu telefonu almadan önce kontrol edin.")
                Label("Özellikler (hafıza, renk vb.)")
                OutlinedTextField(specs, { specs = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), placeholder = { Text("Örn. 128 GB, siyah, kutulu") })
                Label("RAM")
                OutlinedTextField(ram, { ram = it.take(12) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), placeholder = { Text("Örn. 8 GB") })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (g in listOf("3", "4", "6", "8", "12", "16")) { val v = "$g GB"; FChip(v, ramText(ram) == v) { ram = if (ramText(ram) == v) "" else v } }
                }
                Label("Kondisyon")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FChip(COND_NEW, cond == COND_NEW) { cond = if (cond == COND_NEW) "" else COND_NEW }
                    FChip(COND_USED, condMain(cond) == COND_USED) { cond = if (condMain(cond) == COND_USED) "" else COND_USED }
                }
                // İkinci elin alt başlığı: "İkinci el (İyi)"
                if (condMain(cond) == COND_USED) FlowRow(Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    USED_GRADES.forEach { g -> FChip(g, condGrade(cond) == g) { cond = usedCond(if (condGrade(cond) == g) "" else g) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label("Alış fiyatı (₺)", true)
                        OutlinedTextField(buyPrice, { buyPrice = it }, Modifier.focusRequester(fPrice), enabled = canPrice, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    Column(Modifier.weight(1f)) {
                        Label("Alış tarihi")
                        OutlinedButton(onClick = { pickDate = true }, Modifier.fillMaxWidth().height(56.dp)) { Text(dfmt(buyDate)) }
                    }
                }
                if (old?.sold != true) {
                    Label("Satış fiyatı (etiket)")
                    OutlinedTextField(askPrice, { askPrice = it }, Modifier.fillMaxWidth(), enabled = canPrice, singleLine = true, colors = fieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), placeholder = { Text("Satış etiketine basılır") })
                }
                Label("Satan kişi", true)
                OutlinedTextField(seller, { seller = it }, Modifier.fillMaxWidth().focusRequester(fSeller), singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    trailingIcon = { NamePickButtons(vm) { n, p -> if (n.isNotBlank()) seller = n; if (p.isNotBlank()) sellerPhone = TextFieldValue(p, TextRange(p.length)) } })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label("Satanın telefonu")
                        PhoneField(sellerPhone) { sellerPhone = it }
                    }
                    Column(Modifier.weight(1f)) {
                        Label("TC kimlik no")
                        OutlinedTextField(sellerId, { sellerId = it.filter(Char::isDigit).take(11) }, Modifier.focusRequester(fId), singleLine = true, colors = fieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                }
                if (vm.featIdPhoto) IdPhotosSection(vm, idFront, idBack, canEdit, onChange = { f, b -> idFront = f; idBack = b; old?.let { o -> st.phones.firstOrNull { it.id == o.id }?.let { cur -> st.upsertPhone(cur.copy(idFront = f, idBack = b)) } } }) { info ->
                    if (sellerId.isBlank() && info.tc.isNotEmpty()) sellerId = info.tc
                    if (seller.isBlank() && info.name.isNotEmpty()) seller = info.name
                }
                Label("Not")
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), minLines = 2, colors = fieldColors())
                if (old == null) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Alışı kasaya gider yaz"); Text("Kasa’ya “Telefon alışı” olarak eklenir.", style = mutStyle) }
                    Switch(toCash, { toCash = it })
                }

                // Satış bilgileri
                if (selling) AppCard(Modifier.padding(top = 12.dp)) {
                    Text("Satış", fontWeight = FontWeight.Bold)
                    if (edvWarn.isNotEmpty()) Text("Dikkat: ${edvWarn.joinToString(", ")}", color = c.out, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                    Label("Satış fiyatı (₺)", true)
                    OutlinedTextField(salePrice, { salePrice = it }, Modifier.fillMaxWidth().focusRequester(fSale), singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    parseAmount(salePrice).takeIf { it > 0 }?.let { sp ->
                        val k = sp - parseAmount(buyPrice)
                        if (vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)) Text("Kâr: ${money(k)}", color = if (k >= 0) c.inc else c.out, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                    }
                    Label("Alan kişi")
                    OutlinedTextField(buyer, { buyer = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        trailingIcon = { NamePickButtons(vm) { n, p -> if (n.isNotBlank()) buyer = n; if (p.isNotBlank()) buyerPhone = TextFieldValue(p, TextRange(p.length)) } })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) { Label("Alanın telefonu"); PhoneField(buyerPhone) { buyerPhone = it } }
                        Column(Modifier.weight(1f)) {
                            Label("Garanti (ay)")
                            OutlinedTextField(warranty, { warranty = it.filter(Char::isDigit).take(2) }, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                    }
                    Button(modifier = Modifier.padding(top = 10.dp), onClick = {
                        val price = parseAmount(salePrice)
                        if (price <= 0) { warn("Satış fiyatını yazın.", fSale); return@Button }
                        if (!validate()) return@Button
                        val wtxt = if (edvWarn.isNotEmpty()) "Dikkat, e-Devlet kaydında: ${edvWarn.joinToString(", ")}.\n\n" else ""
                        ask = Triple("$wtxt${model.trim()} ${money(price)} fiyatla satılsın mı? Satış Kasa’ya gelir olarak eklenir.", {
                            ask = null
                            st.sellPhone(build(), price, buyer.trim(), buyerPhone.text.trim(), warranty.toIntOrNull() ?: 0)
                            onClose()
                        }, { ask = null })
                    }) { Text("Satışı kaydet", fontWeight = FontWeight.Bold) }
                }

                // Cihaz testleri: almadan önce telefonu test edin (QR ile, telefonda kurulum gerekmez)
                if (tests.isNotEmpty()) {
                    Label("Cihaz testleri")
                    tests.asReversed().forEach { TestSummary(it) }
                }
                if (!canEdit) Text("Telefon kaydı değiştirme yetkiniz yok.", color = c.out, modifier = Modifier.padding(top = 12.dp))
                else if (!canPrice) Text("Kayıtlı telefonun fiyatını değiştirme yetkiniz yok.", style = mutStyle, modifier = Modifier.padding(top = 12.dp))
                FlowRow(Modifier.padding(top = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canEdit) Button(onClick = {
                        if (!validate()) return@Button
                        val p = build()
                        if (old == null) {
                            val save = { st.buyPhone(p, toCash); onClose() }
                            val bad = tests.lastOrNull()?.failed.orEmpty()
                            when {
                                edvBad || edvWarn.isNotEmpty() -> ask = Triple("e-Devlet kaydında dikkat edilecek durum var: ${edvWarn.ifEmpty { listOf(imei.edv?.durum ?: "") }.joinToString(", ")}. Yine de alış kaydedilsin mi?", { ask = null; save() }, { ask = null })
                                bad.isNotEmpty() -> ask = Triple("Cihaz testinde sorunlu çıkan maddeler var: ${bad.joinToString(", ") { it.t }}. Yine de alışı kaydedelim mi?", { ask = null; save() }, { ask = null })
                                else -> save()
                            }
                        } else { st.upsertPhone(p); onClose() }
                    }) { Text(if (old == null) "Alışı kaydet" else "Kaydet", fontWeight = FontWeight.Bold) }
                    if (canEdit && vm.account != null) OutlinedButton(onClick = { testing = true }) {
                        Icon(Icons.Filled.QrCode2, null, Modifier.padding(end = 6.dp)); Text("Cihazı test et")
                    }
                    if (old != null && !old.sold && !selling && vm.can(com.cepatolyesi.app.Perm.PHONE_SELL)) OutlinedButton(onClick = {
                        selling = true; if (parseAmount(salePrice) <= 0 && parseAmount(askPrice) > 0) salePrice = askPrice
                    }) { Text("Sat") }
                    OutlinedButton(enabled = !printing, onClick = {
                        if (model.isBlank()) { warn("Etiket için telefonun modelini yazın.", fModel); return@OutlinedButton }
                        printing = true
                        vm.printSaleLabel(build()) { msg -> printing = false; ask = Triple(msg, { ask = null }, null) }
                    }) { Icon(Icons.Filled.Print, null, Modifier.padding(end = 6.dp)); Text(if (printing) "Gönderiliyor…" else "Etiket yazdır") }
                    if (old?.sold == true && vm.can(com.cepatolyesi.app.Perm.PHONE_SELL)) OutlinedButton(onClick = {
                        ask = Triple("Satış geri alınsın mı? Telefon stoğa döner, Kasa’daki satış geliri silinir.", { ask = null; st.undoSale(old); onClose() }, { ask = null })
                    }) { Text("Satışı geri al") }
                    if (old != null) OutlinedButton(onClick = { showDocs = true }) { Text(if (old.sold) "Belgeler" else "Alış belgesi") }
                    val callTo = sellerPhone.text.ifBlank { null }
                    if (old != null && callTo != null) OutlinedButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + callTo.filter { it.isDigit() || it == '+' }))) }
                    }) { Text("Satanı ara") }
                    if (old != null && vm.can(com.cepatolyesi.app.Perm.PHONE_DELETE)) OutlinedButton(onClick = {
                        ask = Triple("Bu telefon kaydı silinsin mi? Kasadaki alış ve satış kayıtları da silinir.", { ask = null; st.deletePhone(old.id); onClose() }, { ask = null })
                    }) { Text("Sil", color = c.out) }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    if (pickDate) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(buyDate).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = { ds.selectedDateMillis?.let { buyDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }; pickDate = false }) { Text("Tamam") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Vazgeç") } }) { DatePicker(ds) }
    }
    if (showDocs) {
        val p0 = build(); val shop = vm.labelShop
        fun signTo(f: (Phone, String) -> Phone) = { s: String -> st.phones.firstOrNull { it.id == recId }?.let { st.upsertPhone(f(it, s)) }; Unit }
        DocumentsDialog(listOfNotNull(
            DocChoice("Alış belgesi", "Satan", p0.sellerSign, p0.sellerPhone, "alis-${recId.takeLast(6)}.pdf", signTo { p, s -> p.copy(sellerSign = s) }) {
                com.cepatolyesi.app.Receipt.phoneBuy(shop, p0.copy(sellerSign = it), vm.phoneTerms) },
            if (p0.sold) DocChoice("Satış belgesi", "Alan", p0.buyerSign, p0.buyerPhone, "satis-${recId.takeLast(6)}.pdf", signTo { p, s -> p.copy(buyerSign = s) }) {
                com.cepatolyesi.app.Receipt.phoneSale(shop, p0.copy(buyerSign = it)) } else null,
        )) { showDocs = false }
    }
    if (testing) DeviceTestDialog(vm, recId, sellerPhone.text, kind = "phones", model = model.trim(), onResult = { t ->
        tests = tests + t
        // Kayıtlı telefonsa sonuç hemen kayda yazılır
        st.phones.firstOrNull { it.id == recId }?.let { cur -> st.upsertPhone(cur.copy(tests = cur.tests + t)) }
    }) { testing = false }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

/** Telefon numarası kutusu: başa 0, 0532 123 45 67 biçimi */
@Composable
fun PhoneField(value: TextFieldValue, onChange: (TextFieldValue) -> Unit) {
    OutlinedTextField(value, { v -> val (t, cur) = phoneEdit(value.text, v.text, v.selection.end); onChange(TextFieldValue(t, TextRange(cur))) },
        Modifier.fillMaxWidth().onFocusChanged { f ->
            if (f.isFocused && value.text.isEmpty()) onChange(TextFieldValue("0", TextRange(1)))
            if (!f.isFocused && value.text.trim() == "0") onChange(TextFieldValue(""))
        }, singleLine = true, colors = fieldColors(), placeholder = { Text("0532 …") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
}

/** e-Devlet IMEI sonucundaki uyarılar (alışta ve satışta formun üstünde) */
@Composable
fun EdvWarnCard(items: List<String>, footer: String) {
    val c = LocalColors.current
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).background(c.badBg, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text("Dikkat: e-Devlet kaydı", color = c.out, fontWeight = FontWeight.Bold)
        items.forEach { Text("• $it", color = c.out, fontWeight = FontWeight.Bold) }
        Text(footer, style = mutStyle)
    }
}
