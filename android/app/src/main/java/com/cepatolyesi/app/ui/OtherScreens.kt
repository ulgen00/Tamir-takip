package com.cepatolyesi.app.ui

import androidx.compose.ui.input.nestedscroll.nestedScroll

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.ViewModule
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.saveable.rememberSaveable
import com.cepatolyesi.app.ST_DELIVERED
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.AppViewModel
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.cepatolyesi.app.BuildConfigInfo
import com.cepatolyesi.app.CAT_IN
import com.cepatolyesi.app.ShopMode
import com.cepatolyesi.app.CAT_OUT
import com.cepatolyesi.app.DEFAULT_SHOP
import com.cepatolyesi.app.ImeiState
import com.cepatolyesi.app.LabelPrinter
import com.cepatolyesi.app.PrinterCfg
import com.cepatolyesi.app.PrinterScan
import com.cepatolyesi.app.STATUSES
import com.cepatolyesi.app.Tx
import com.cepatolyesi.app.amountText
import com.cepatolyesi.app.dfmt
import com.cepatolyesi.app.money
import com.cepatolyesi.app.parseAmount
import com.cepatolyesi.app.today
import com.cepatolyesi.app.uid
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

private fun pad(p: PaddingValues, bottomExtra: Int = 24) =
    PaddingValues(start = 14.dp, end = 14.dp, top = p.calculateTopPadding() + 6.dp, bottom = p.calculateBottomPadding() + bottomExtra.dp)

private fun inMonth(d: String, m: YearMonth) = d.startsWith(m.toString())

// ---------------- Kasa ----------------

@Composable
fun CashScreen(vm: AppViewModel, padding: PaddingValues, onOpen: (String?) -> Unit) {
    val c = LocalColors.current
    val list = vm.store.tx.filter { inMonth(it.date, vm.month) }.sortedByDescending { it.date }
    val inc = list.filter { it.type == "in" }.sumOf { it.amt }
    val exp = list.filter { it.type == "out" }.sumOf { it.amt }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad(padding, 96), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Kasa", style = MaterialTheme.typography.titleLarge) }
        val orphans = vm.store.orphanTx().size + vm.store.orphanCari().size
        if (orphans > 0 && vm.can(com.cepatolyesi.app.Perm.CASH_EDIT)) item { OrphanCard(vm, orphans) }
        item { MonthBar(vm.month) { vm.month = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppCard(Modifier.weight(1f)) { Text("Gelir", style = mutStyle); Text(money(inc), color = c.inc, fontWeight = FontWeight.Bold) }
                AppCard(Modifier.weight(1f)) { Text("Gider", style = mutStyle); Text(money(exp), color = c.out, fontWeight = FontWeight.Bold) }
            }
        }
        if (list.isEmpty()) item {
            Text("Bu ay kayıt yok. + ile gelir veya gider ekleyin.", style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        items(list, key = { it.id }) { t ->
            AppCard(onClick = { onOpen(t.id) }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(t.cat, fontWeight = FontWeight.Bold)
                    Text((if (t.type == "in") "+" else "−") + money(t.amt), color = if (t.type == "in") c.inc else c.out, fontWeight = FontWeight.Bold)
                }
                Text(dfmt(t.date) + if (t.note.isNotBlank()) " · " + t.note else "", style = mutStyle)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxSheet(vm: AppViewModel, id: String?, onClose: () -> Unit) {
    val st = vm.store
    val old = remember(id) { st.tx.firstOrNull { it.id == id } }
    var type by remember { mutableStateOf(old?.type ?: "in") }
    var amt by remember { mutableStateOf(amountText(old?.amt ?: 0.0)) }
    var cat by remember { mutableStateOf(old?.cat ?: "") }
    var date by remember { mutableStateOf(old?.date ?: today()) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    // Kapalı bölümün kategorileri gösterilmez (eski kayıttaki kategori korunur)
    val hidden = buildSet { if (!vm.showTech) add("Tamir"); if (!vm.showSales) { add(com.cepatolyesi.app.CAT_PHONE_SALE); add(com.cepatolyesi.app.CAT_PHONE_BUY) } }
    val cats = (if (type == "in") CAT_IN else CAT_OUT).filter { it !in hidden || it == old?.cat }
    if (cat !in cats) cat = cats[0]

    AppSheet(onDismissRequest = onClose, containerColor = LocalColors.current.bg) {
        // Başlık ve × sabit; form altında kayar
        Column(Modifier.fillMaxWidth().tapHidesKeyboard().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (old == null) "Yeni kayıt" else "Kaydı düzenle", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().nestedScroll(KeepSheetOpen).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FChip("Gelir", type == "in") { type = "in" }
                FChip("Gider", type == "out") { type = "out" }
            }
            Label("Tutar (₺)", true)
            OutlinedTextField(amt, { amt = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Label("Kategori")
            var open by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
                OutlinedTextField(cat, {}, Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), readOnly = true, colors = fieldColors(),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) })
                ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    cats.forEach { k -> DropdownMenuItem(text = { Text(k) }, onClick = { cat = k; open = false }) }
                }
            }
            Label("Tarih")
            OutlinedButton(onClick = { pickDate = true }, Modifier.fillMaxWidth()) { Text(dfmt(date)) }
            Label("Not")
            OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors())
            Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!vm.can(com.cepatolyesi.app.Perm.CASH_EDIT)) Text("Kasa kaydı değiştirme yetkiniz yok.", color = LocalColors.current.out)
                else Button(onClick = {
                    val a = parseAmount(amt)
                    if (a <= 0) ask = Triple("Geçerli bir tutar girin.", { ask = null }, null)
                    else {
                        st.upsertTx(Tx(old?.id ?: uid(), type, a, cat, date, note.trim(), old?.rid))
                        vm.month = YearMonth.parse(date.take(7)); onClose()
                    }
                }) { Text("Kaydet", fontWeight = FontWeight.Bold) }
                if (old != null && vm.can(com.cepatolyesi.app.Perm.CASH_EDIT)) OutlinedButton(onClick = {
                    ask = Triple("Bu kayıt silinsin mi?", { ask = null; st.deleteTx(old.id); onClose() }, { ask = null })
                }) { Text("Sil", color = LocalColors.current.out) }
            }
            Spacer(Modifier.height(8.dp))
            }
        }
    }
    if (pickDate) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(onDismissRequest = { pickDate = false },
            confirmButton = { TextButton(onClick = {
                ds.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }; pickDate = false
            }) { Text("Tamam") } },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Vazgeç") } }) { DatePicker(ds) }
    }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

// ---------------- Özet ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummaryScreen(vm: AppViewModel, padding: PaddingValues) {
    val c = LocalColors.current
    val tx = vm.store.tx.filter { inMonth(it.date, vm.month) }
    val inc = tx.filter { it.type == "in" }.sumOf { it.amt }
    val exp = tx.filter { it.type == "out" }.sumOf { it.amt }
    val open = vm.store.repairs.filter { com.cepatolyesi.app.isOpen(it.st) }
    val cats = tx.filter { it.type == "out" }.groupBy { it.cat }.mapValues { e -> e.value.sumOf { it.amt } }.toList().sortedByDescending { it.second }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pad(padding), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Özet", style = MaterialTheme.typography.titleLarge) }
        item { DailyCard(vm) }
        item { MonthBar(vm.month) { vm.month = it } }
        // İşletme sahibi: bütün mağazaların bu ayki toplamı (sunucudan)
        if (vm.account?.isOwner == true && vm.multiBranch) item { AllBranchesCard(vm) }
        item {
            AppCard {
                Text("Net kâr", style = mutStyle)
                Text(money(inc - exp), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = if (inc - exp >= 0) c.inc else c.out)
                Text("Gelir ${money(inc)} − Gider ${money(exp)}", style = mutStyle)
            }
        }
        if (vm.showTech) item {
            AppCard {
                Text("Açık işler", style = mutStyle)
                Text("${open.size} cihaz", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text("Teslimde beklenen tahsilat: ${money(open.sumOf { it.price })}", style = mutStyle)
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in com.cepatolyesi.app.STATUS_ORDER.filter { com.cepatolyesi.app.isOpen(it) }) { val (fg, bg) = c.st[i]; Pill("${STATUSES[i]}: ${vm.store.repairs.count { it.st == i && !it.atService }}", fg, bg) }
                    vm.store.repairs.count { it.atService }.takeIf { it > 0 }?.let { n -> val (fg, bg) = c.st[4]; Pill("Dış serviste: $n", fg, bg) }
                }
            }
        }
        if (vm.showSales) item {
            // Alım-satım: stok ve bu ayki satış kârı
            val stock = vm.store.phones.filter { !it.sold }
            val sold = vm.store.phones.filter { it.sold && inMonth(it.saleDate, vm.month) }
            AppCard {
                Text("Telefon alım-satım", style = mutStyle)
                Text("${sold.size} telefon satıldı", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                val k = sold.sumOf { it.profit }
                Text("Satış kârı ${money(k)}", color = if (k >= 0) c.inc else c.out, fontWeight = FontWeight.Bold)
                Text("Stokta ${stock.size} telefon · alış değeri ${money(stock.sumOf { it.buyPrice })}", style = mutStyle)
            }
        }
        // Raporlar
        item { MonthlyChart(vm) }
        item { TopList("En çok gelen arızalar", vm.store.repairs.filter { inMonth(it.date, vm.month) }.map { it.issue.lineSequence().firstOrNull().orEmpty().trim() }) }
        item { TopList("En çok gelen modeller", vm.store.repairs.filter { inMonth(it.date, vm.month) }.map { it.model.trim() }) }
        if (vm.showTech) item { TopList("En çok değişen parçalar", vm.store.repairs.filter { inMonth(it.date, vm.month) }.flatMap { it.changed }, unit = "adet") }
        item { MonthCompare(vm) }
        if (vm.account != null && vm.showTech) item { StaffReport(vm) }
        if (vm.showTech && vm.store.techs.isNotEmpty()) item {
            StaffReport(vm, "Teknisyenlere göre teslim edilen işler") { vm.store.techName(it.tech).ifBlank { "Atanmadı" } }
        }
        if (vm.account != null) item {
            TopList("Çalışanlara göre cihaz kaydı", vm.store.repairs.filter { inMonth(it.date, vm.month) }.map { it.by.ifBlank { "Belirtilmemiş" } }, unit = "cihaz", groupCase = false)
        }
        item {
            AppCard {
                Text("Gider dağılımı", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                if (cats.isEmpty()) Text("Bu ay gider yok.", style = mutStyle)
                cats.forEach { (k, v) -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(k); Text(money(v), color = c.out) } }
            }
        }
    }
}

private val TR_MONTHS = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")

/** Günün özeti başlığı: "Bugün · 7 Aralık", "Dün · 6 Aralık", "5 Aralık 2026 Cumartesi" yerine kısa biçim */
fun dayTitle(d: String, now: String = today()): String {
    val x = LocalDate.parse(d); val n = LocalDate.parse(now)
    val base = "${x.dayOfMonth} ${TR_MONTHS[x.monthValue - 1]}" + if (x.year != n.year) " ${x.year}" else ""
    return when (d) { now -> "Bugün · $base"; n.minusDays(1).toString() -> "Dün · $base"; else -> base }
}

/** Seçilen günün kasası ve işleri (varsayılan bugün; oklarla önceki günlere gidilir) */
@Composable
private fun DailyCard(vm: AppViewModel) {
    val c = LocalColors.current
    val st = vm.store
    var day by rememberSaveable { mutableStateOf(today()) }
    val tx = st.tx.filter { it.date == day }
    val inc = tx.filter { it.type == "in" }.sumOf { it.amt }
    val exp = tx.filter { it.type == "out" }.sumOf { it.amt }
    val showMoney = vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)
    AppCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Günlük özet", style = mutStyle)
                Text(dayTitle(day), fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { day = LocalDate.parse(day).minusDays(1).toString() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Önceki gün") }
            IconButton(onClick = { day = LocalDate.parse(day).plusDays(1).toString() }, enabled = day < today()) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sonraki gün") }
        }
        if (showMoney) {
            Text(money(inc - exp), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = if (inc - exp >= 0) c.inc else c.out)
            Text("Gelir ${money(inc)} − Gider ${money(exp)}", style = mutStyle)
        }
        val lines = buildList {
            if (vm.showTech) {
                add("Gelen cihaz" to "${st.repairs.count { it.date == day }}")
                val done = st.repairs.filter { it.st == ST_DELIVERED && it.doneDate == day }
                add("Teslim edilen" to "${done.size}" + if (showMoney && done.isNotEmpty()) " · ${money(done.sumOf { it.price })}" else "")
            }
            if (vm.showSales) {
                val bought = st.phones.filter { it.buyDate == day }
                add("Alınan telefon" to "${bought.size}" + if (showMoney && bought.isNotEmpty()) " · ${money(bought.sumOf { it.buyPrice })}" else "")
                val sold = st.phones.filter { it.sold && it.saleDate == day }
                add("Satılan telefon" to "${sold.size}" + if (showMoney && sold.isNotEmpty()) " · kâr ${money(sold.sumOf { it.profit })}" else "")
            }
        }
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            lines.forEach { (k, v) -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(k); Text(v, fontWeight = FontWeight.Bold) } }
        }
        if (showMoney && tx.any { it.type == "out" }) {
            Text("Giderler", style = mutStyle, modifier = Modifier.padding(top = 8.dp))
            tx.filter { it.type == "out" }.groupBy { it.cat }.mapValues { e -> e.value.sumOf { it.amt } }.toList().sortedByDescending { it.second }
                .forEach { (k, v) -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(k); Text(money(v), color = c.out) } }
        }
    }
}

// ---------------- IMEI Sorgula ----------------

@Composable
fun ImeiScreen(vm: AppViewModel, padding: PaddingValues) {
    val scope = rememberCoroutineScope()
    val s = remember { ImeiState(vm.store, vm.tacDb, scope, solo = true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad(padding)).imePadding()) {
        Text("IMEI sorgulama", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
        AppCard {
            Text("IMEI", style = mutStyle, modifier = Modifier.padding(bottom = 4.dp))
            ImeiBlock(s)
        }
    }
}

// ---------------- Ayarlar ----------------

@Composable
fun SettingsScreen(vm: AppViewModel, padding: PaddingValues) {
    val ctx = LocalContext.current
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { it.write(vm.store.toJson().toByteArray()) } }.isSuccess
        ask = Triple(if (ok) "Yedek kaydedildi." else "Yedek kaydedilemedi.", { ask = null }, null)
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching { ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }.getOrNull()
        val probe = com.cepatolyesi.app.Store(null)
        val valid = text != null && runCatching { probe.fromJson(text) }.isSuccess
        ask = if (!valid) Triple("Bu dosya bir Cihazio yedeği değil.", { ask = null }, null)
        else Triple("Yedekte ${probe.repairs.size} cihaz ve ${probe.tx.size} kasa kaydı var. Telefondaki kayıtların yerine konsun mu? Şu anki kayıtlar silinir.", {
            ask = null; vm.store.fromJson(text!!); vm.store.save()
        }, { ask = null })
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad(padding)), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ayarlar", style = MaterialTheme.typography.titleLarge)
        AccountSection(vm) { t -> ask = Triple(t, { ask = null }, null) }
        Text("İşletme adı", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Text("Sol üstte ve etiketlerde görünür. Boş bırakılırsa “$DEFAULT_SHOP” yazar.", style = mutStyle)
        OutlinedTextField(vm.shopName, { vm.updateShopName(it.take(40)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
            placeholder = { Text(DEFAULT_SHOP) }, keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words))
        // Görünüm ayarları tek satırda: renk paleti, sekmelerin yeri, özellikler
        ExpandRow("Uygulama ayarları", "Renk paleti, sekme sırası, özellikler", Icons.Filled.Tune, "uygulama") {
            PaletteSection(vm, inline = true)
            Text("Sekme sırası", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
            Text("Alt çubukta bir sekmeye basılı tutup sağa sola sürükleyerek sırasını değiştirebilirsiniz.", style = mutStyle)
            if (vm.tabOrder.isNotEmpty()) TextButton(onClick = { vm.updateTabOrder(emptyList()) }) { Text("Varsayılan sıraya dön") }
            FeatureSection(vm)
            ReceiptSection(vm)
        }

        // Bölümler: dokununca açılır, seçenekler içinde
        val modeName = when (vm.mode) { ShopMode.BOTH -> "Teknik servis ve alım-satım"; ShopMode.TECH -> "Yalnızca teknik servis"; ShopMode.SALES -> "Yalnızca alım-satım" }
        ExpandRow("Bölümler", modeName, Icons.Filled.ViewModule, "bolumler") {
            Text("Kullanmadığınız bölümün sekmesi gizlenir; kayıtlar silinmez, tekrar açınca geri gelir.", style = mutStyle)
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Option("Teknik servis ve alım-satım", "Tamir ve Alım-Satım sekmeleri birlikte görünür.", vm.mode == ShopMode.BOTH) { vm.updateMode(ShopMode.BOTH) }
                Option("Yalnızca teknik servis", "Alım-Satım sekmesi gizlenir.", vm.mode == ShopMode.TECH) { vm.updateMode(ShopMode.TECH) }
                Option("Yalnızca alım-satım", "Tamir sekmesi gizlenir; uygulama Alım-Satım ile açılır.", vm.mode == ShopMode.SALES) { vm.updateMode(ShopMode.SALES) }
            }
        }

        PrinterSection(vm) { t -> ask = Triple(t, { ask = null }, null) }
        if (vm.showTech) PriceListSection(vm)
        if (vm.showTech && vm.featChanged) ChangePartsSection(vm)
        if (vm.showTech && (vm.account == null || vm.account?.isOwner == true)) TechSection(vm) { t -> ask = Triple(t, { ask = null }, null) }
        if (vm.showTech && vm.can(com.cepatolyesi.app.Perm.REPAIR_EDIT)) ServicesSection(vm)
        if (vm.showSales && vm.can(com.cepatolyesi.app.Perm.PHONE_BUY)) ImportSection(vm)


        Text("Yedekleme", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Text("Kayıtlar sunucuda saklanır ve telefonlar arasında eşitlenir. İsterseniz ayrıca bir yedek dosyası alabilirsiniz.", style = mutStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { export.launch("cihazio-yedek-${today()}.json") }) { Text("Yedeği kaydet") }
            if (vm.can(com.cepatolyesi.app.Perm.BACKUP_RESTORE)) OutlinedButton(onClick = { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Yedekten yükle") }
        }
        if (vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)) {
            Text("Excel'e aktar", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
            Text("Tamirler, kasa, stok, telefonlar ve cari hesap ayrı sayfalarda tek Excel dosyasına yazılır; muhasebeciye gönderebilir ya da Drive'a kaydedebilirsiniz.", style = mutStyle)
            OutlinedButton(onClick = {
                val f = java.io.File(java.io.File(ctx.cacheDir, "belgeler").apply { mkdirs() }, "cihazio-${today()}.xlsx")
                runCatching { f.writeBytes(com.cepatolyesi.app.Xlsx.export(vm.store, vm.showTech, vm.showSales)) }
                    .onSuccess { com.cepatolyesi.app.Receipt.share(ctx, f, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") }
                    .onFailure { ask = Triple("Excel dosyası hazırlanamadı.", { ask = null }, null) }
            }) { Text("Excel dosyası oluştur") }
        }
        Text("Hakkında", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
        Text("Cihazio T.C. devleti, e-Devlet Kapısı ya da herhangi bir kamu kurumuyla bağlantılı değildir. IMEI kayıt durumu, e-Devlet’in herkese açık sorgusundan alınır.", style = mutStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val open = { url: String -> runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } }
            TextButton(onClick = { open(com.cepatolyesi.app.PRIVACY_URL) }) { Text("Gizlilik politikası") }
            TextButton(onClick = { open(com.cepatolyesi.app.DELETE_ACCOUNT_URL) }) { Text("Hesap silme") }
        }
        Text("Sürüm ${BuildConfigInfo.versionName(ctx)}", style = mutStyle)
    }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

/** Renk paleti: hazır paletler ve özel ton */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteSection(vm: AppViewModel, inline: Boolean = false) {
    val dark = when (vm.theme) { com.cepatolyesi.app.ThemeMode.AUTO -> androidx.compose.foundation.isSystemInDarkTheme(); com.cepatolyesi.app.ThemeMode.DARK -> true; else -> false }
    val summary = if (vm.palette == "ozel") "Özel ton (${vm.customHue.toInt()}°)" else PALETTES.firstOrNull { it.id == vm.palette }?.name ?: "Kahve"
    Section("Renk paleti", summary, Icons.Filled.Palette, "palet", inline) {
    Text("Uygulamanın renkleri. Açık/koyu tema sağ üstteki güneş ve ay düğmeleriyle seçilir.", style = mutStyle)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
        PALETTES.forEach { p -> Swatch(p.name, colorsFor(p.id, 0f, dark), vm.palette == p.id) { vm.updatePalette(p.id) } }
        Swatch("Özel", colorsFor("ozel", vm.customHue, dark), vm.palette == "ozel") { vm.updatePalette("ozel") }
    }
    if (vm.palette == "ozel") {
        Text("Renk tonu", style = mutStyle, modifier = Modifier.padding(top = 8.dp))
        // Ton kaydırıcısının arkasında gökkuşağı şeridi
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(12.dp).padding(horizontal = 10.dp)
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient((0..12).map { androidx.compose.ui.graphics.Color.hsl(it * 30f % 360f, 0.55f, if (dark) 0.68f else 0.40f) }), androidx.compose.foundation.shape.RoundedCornerShape(6.dp)))
        androidx.compose.material3.Slider(vm.customHue, { vm.updatePalette("ozel", it) }, valueRange = 0f..359f,
            modifier = Modifier.testTag("palet-ton"))
    }
    }
}

/** Dokununca açılıp kapanan ayar satırı; kapalıyken başlık ve o anki ayarın özeti görünür */
/** Açılıp kapanabilen özellikler: tamir kaydında fotoğraf, ön ödeme ve garanti; alışta kimlik fotoğrafı */
@Composable
private fun FeatureSection(vm: AppViewModel) {
    val on = listOf(vm.featPhotos to "Fotoğraf", vm.featDeposit to "Ön ödeme", vm.featWarranty to "Garanti", vm.featChanged to "Değişen parçalar", vm.featStatus to "Durum sayfası", vm.featIdPhoto to "Kimlik", vm.featCari to "Cari hesap").filter { it.first }.map { it.second }
    ExpandRow("Açılıp kapanabilen özellikler", if (on.isEmpty()) "Hepsi kapalı" else on.joinToString(", ") + " açık", Icons.Filled.ToggleOn, "ozellikler") {
        Text("Kapattığınız özellik kayıt formunda ve listede görünmez. Daha önce girilmiş bilgiler silinmez; tekrar açınca geri gelir.", style = mutStyle)
        FeatureSwitch("Cihaz fotoğrafları", "Tamir kaydına fotoğraf çekme ve galeriden ekleme", vm.featPhotos) { vm.updateFeatPhotos(it) }
        FeatureSwitch("Ön ödeme", "Tamir alınırken peşin alınan tutar; teslimde kalanı tahsil edilir", vm.featDeposit) { vm.updateFeatDeposit(it) }
        FeatureSwitch("Garanti", "Teslimde verilen garanti süresi ve garanti uyarıları", vm.featWarranty) { vm.updateFeatWarranty(it) }
        FeatureSwitch("Değişen parçalar", "Tamir kaydında değişen parçaları (ekran, batarya, kasa…) tikle seçme; listede olmayanı elle yazma", vm.featChanged) { vm.updateFeatChanged(it) }
        FeatureSwitch("Müşteri durum sayfası", "Müşteri cihazının durumunu ve ücretini cihazio.com'daki bağlantıdan görür; WhatsApp mesajlarına bağlantı eklenir (çevrimiçi hesapla)", vm.featStatus) { vm.updateFeatStatus(it) }
        FeatureSwitch("Cari hesap sekmesi", "Veresiye müşteriler ve toptancı borçları için ayrı sekme; tamiri veresiye teslim etme", vm.featCari) { vm.updateFeatCari(it) }
        FeatureSwitch("Kimlik fotoğrafı", "Telefon alırken satanın kimlik kartını ön ve arka yüzüyle çekme (kart görülünce kendiliğinden çekilir)", vm.featIdPhoto) { vm.updateFeatIdPhoto(it) }
    }
}

/** Fiyat listesi: model + iş → standart ücret (tamir formunda öneri olarak çıkar) */
@Composable
private fun PriceListSection(vm: AppViewModel) {
    val c = LocalColors.current
    val st = vm.store
    ExpandRow("Fiyat listesi", if (st.prices.isEmpty()) "Model ve işe göre standart ücretler" else "${st.prices.size} fiyat", Icons.Filled.Sell, "fiyat") {
        Text("Tamir formunda model yazınca bu listedeki işler ücretleriyle çıkar; dokununca ücret yazılır. Modeli boş bırakılan fiyat bütün modellerde görünür.", style = mutStyle)
        var model by remember { mutableStateOf("") }
        var job by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("") }
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text("Model (ör. iPhone 13)") }, colors = fieldColors())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
            OutlinedTextField(job, { job = it }, Modifier.weight(1.4f), singleLine = true, label = { Text("İş (ör. Ekran değişimi)") }, colors = fieldColors())
            OutlinedTextField(price, { price = it }, Modifier.weight(1f), singleLine = true, label = { Text("Ücret (₺)") }, colors = fieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
        }
        Button(enabled = job.isNotBlank() && com.cepatolyesi.app.parseAmount(price) > 0, onClick = {
            val ex = st.prices.firstOrNull { com.cepatolyesi.app.trNorm(it.model) == com.cepatolyesi.app.trNorm(model) && com.cepatolyesi.app.trNorm(it.job) == com.cepatolyesi.app.trNorm(job) }
            st.upsertPrice(com.cepatolyesi.app.PriceItem(ex?.id ?: uid(), model.trim(), job.trim(), com.cepatolyesi.app.parseAmount(price)))
            job = ""; price = ""
        }, modifier = Modifier.padding(top = 6.dp)) { Text("Listeye ekle") }
        st.prices.sortedWith(compareBy({ it.model.ifBlank { "\u0000" }.lowercase() }, { it.job.lowercase() })).forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.job, fontWeight = FontWeight.Bold)
                    Text(p.model.ifBlank { "Bütün modeller" }, style = mutStyle)
                }
                Text(money(p.price), fontWeight = FontWeight.Bold)
                IconButton(onClick = { model = p.model; job = p.job; price = com.cepatolyesi.app.amountText(p.price) }) { Icon(Icons.Filled.Edit, "${p.job} düzenle", tint = c.mut) }
                IconButton(onClick = { st.deletePrice(p.id) }) { Icon(Icons.Filled.Delete, "${p.job} sil", tint = c.mut) }
            }
        }
    }
}

/** Teslim alma fişi ve alış belgesindeki yazılar */
@Composable
private fun ReceiptSection(vm: AppViewModel) {
    ExpandRow("Fiş ve belge yazıları", "Teslim alma fişi koşulları, alış beyanı", Icons.Filled.Receipt, "fis") {
        Text("Tamir kaydında ve alım-satımda “Fiş / belge” ile PDF hazırlanır; müşteri ekranda imzalar, WhatsApp ile gönderilir ya da yazdırılır.", style = mutStyle)
        var t by remember { mutableStateOf(vm.receiptTerms) }
        var p by remember { mutableStateOf(vm.phoneTerms) }
        OutlinedTextField(t, { t = it; vm.updateReceiptTerms(it) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Teslim alma fişi koşulları") }, minLines = 3)
        OutlinedTextField(p, { p = it; vm.updatePhoneTerms(it) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Alış belgesinde satanın beyanı") }, minLines = 3)
        TextButton(onClick = { t = com.cepatolyesi.app.Receipt.DEFAULT_TERMS; p = com.cepatolyesi.app.Receipt.DEFAULT_PHONE_TERMS; vm.updateReceiptTerms(t); vm.updatePhoneTerms(p) }) { Text("Varsayılana dön") }
    }
}

@Composable
private fun FeatureSwitch(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Bold); Text(desc, style = mutStyle) }
        androidx.compose.material3.Switch(checked, null)
    }
}

@Composable
fun ExpandRow(title: String, summary: String, icon: androidx.compose.ui.graphics.vector.ImageVector, key: String, content: @Composable () -> Unit) {
    val c = LocalColors.current
    var open by androidx.compose.runtime.saveable.rememberSaveable(key) { mutableStateOf(false) }
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, label = "ok")
    Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
        .background(c.surf).border(1.dp, c.line, androidx.compose.foundation.shape.RoundedCornerShape(12.dp))) {
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Kapat" else "Aç") { open = !open }.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = c.acc, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(summary, style = mutStyle, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Icon(Icons.Filled.ExpandMore, if (open) "Daralt" else "Genişlet", tint = c.mut, modifier = Modifier.graphicsLayer { rotationZ = turn })
        }
        androidx.compose.animation.AnimatedVisibility(open) {
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) { content() }
        }
    }
}

@Composable
private fun Swatch(name: String, colors: AppColors, selected: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)
        .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).clickable(onClickLabel = name, onClick = onClick).padding(4.dp)) {
        androidx.compose.foundation.layout.Box(Modifier.size(52.dp).clip(androidx.compose.foundation.shape.CircleShape).background(colors.bg)
            .border(if (selected) 3.dp else 1.dp, if (selected) c.acc else c.line, androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center) {
            androidx.compose.foundation.layout.Box(Modifier.size(26.dp).clip(androidx.compose.foundation.shape.CircleShape).background(colors.acc))
        }
        Text(name, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Ağdaki etiket yazıcısı ayarları ve deneme etiketi */
@Composable
private fun PrinterSection(vm: AppViewModel, say: (String) -> Unit) {
    val cfg = vm.printer
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var busyKind by remember { mutableStateOf<com.cepatolyesi.app.LabelKind?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var found by remember { mutableStateOf(emptyList<PrinterScan.Found>()) }
    var scanMsg by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    var editKind by remember { mutableStateOf<com.cepatolyesi.app.LabelKind?>(null) }
    editKind?.let { k -> LabelEditor(vm, k) { editKind = null } }
    var ip by remember { mutableStateOf(cfg.ip) }
    var port by remember { mutableStateOf(cfg.port.toString()) }
    var wmm by remember { mutableStateOf(cfg.widthMm.toString()) }
    var hmm by remember { mutableStateOf(cfg.heightMm.toString()) }
    var gap by remember { mutableStateOf(cfg.gapMm.toString()) }
    fun num(t: String, def: Int, range: IntRange) = t.toIntOrNull()?.coerceIn(range) ?: def
    fun save(c: PrinterCfg = vm.printer) = vm.updatePrinter(c.copy(
        ip = ip.trim(), port = num(port, 9100, 1..65535), widthMm = num(wmm, 60, 20..120), heightMm = num(hmm, 30, 10..120), gapMm = num(gap, 2, 0..10),
    ))

    val summary = if (cfg.ip.isBlank()) "Ayarlanmadı" else "${cfg.ip}:${cfg.port} · ${cfg.lang} · ${cfg.widthMm}x${cfg.heightMm} mm"
    ExpandRow("Etiket yazıcısı", summary, Icons.Filled.Print, "yazici") {
    Text("Ağdaki termal etiket yazıcısı (Wi-Fi ya da kabloyla modeme bağlı). Yazıcı telefonla aynı ağda olmalı; IP adresini “Ağda yazıcı ara” bulur ya da yazıcının ağ ayarları fişinde yazar.", style = mutStyle)
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(2f)) {
                Label("IP adresi")
                OutlinedTextField(ip, { ip = it; save() }, singleLine = true, colors = fieldColors(), placeholder = { Text("192.168.1.50") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            }
            Column(Modifier.weight(1f)) {
                Label("Port")
                OutlinedTextField(port, { port = it.filter(Char::isDigit); save() }, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }
        // Ağda yazıcı bulma
        OutlinedButton(enabled = !scanning, modifier = Modifier.padding(top = 8.dp), onClick = {
            scanning = true; found = emptyList(); scanMsg = ""; progress = 0f
            scope.launch {
                val (list, m) = PrinterScan.findPrinters(ctx) { d, t -> progress = d.toFloat() / t }
                found = list; scanMsg = m; scanning = false
            }
        }) { Icon(Icons.Filled.Search, null, Modifier.padding(end = 6.dp)); Text(if (scanning) "Ağ taranıyor…" else "Ağda yazıcı ara") }
        if (scanning) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        if (scanMsg.isNotEmpty()) Text(scanMsg, style = mutStyle, modifier = Modifier.padding(top = 6.dp))
        found.forEach { f ->
            val chosen = f.ip == ip.trim() && f.port.toString() == port
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Print, null, Modifier.padding(end = 8.dp))
                Column(Modifier.weight(1f)) { Text(f.ip, fontWeight = FontWeight.Bold); Text("Port ${f.port}", style = mutStyle) }
                if (chosen) Pill("Seçili", LocalColors.current.st[2].first, LocalColors.current.st[2].second)
                else OutlinedButton(onClick = { ip = f.ip; port = f.port.toString(); save() }) { Text("Seç") }
            }
        }
        // Yazıcının komut dili ve hangisini anladığını bulmak için deneme
        Label("Yazıcı dili")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("TSPL", "ZPL", "EPL").forEach { l -> FChip(l, cfg.lang == l) { save(vm.printer.copy(lang = l)) } }
        }
        Text("Etiket çıkmıyorsa dilleri tek tek deneyin; hangi deneme etiketi çıkarsa o dili seçin. Çoğu Xprinter/Gprinter TSPL, Zebra ZPL, bazı HPRT modelleri EPL ya da ZPL kullanır.",
            style = mutStyle, modifier = Modifier.padding(top = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
            listOf("TSPL", "ZPL", "EPL").forEach { l ->
                OutlinedButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        val err = LabelPrinter.send(vm.printer, LabelPrinter.langTest(l, vm.printer))
                        busy = false
                        say(err ?: "$l deneme etiketi gönderildi. Yazıcıdan \"$l CALISIYOR\" yazılı etiket çıktıysa yukarıdan $l’yi seçin.")
                    }
                }) { Text("$l dene") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((label, value, set) in listOf(
                Triple("Genişlik (mm)", wmm) { v: String -> wmm = v },
                Triple("Yükseklik (mm)", hmm) { v: String -> hmm = v },
                Triple("Boşluk (mm)", gap) { v: String -> gap = v },
            )) Column(Modifier.weight(1f)) {
                Label(label)
                OutlinedTextField(value, { set(it.filter(Char::isDigit)); save() }, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        }
        SwitchRow("Yeni kayıtta otomatik yazdır", "Kaydet’e basınca etiket kendiliğinden basılır.", cfg.autoPrint) { save(vm.printer.copy(autoPrint = it)) }
        SwitchRow("Etiketi 180° çevir", "Etiket ters çıkıyorsa açın.", cfg.rotate) { save(vm.printer.copy(rotate = it)) }
        SwitchRow("Siyah ve beyazı ters çevir", "Zemin siyah, yazılar beyaz çıkıyorsa açın.", cfg.invert) { save(vm.printer.copy(invert = it)) }
        // Tamir ve satış etiketlerinin ayrı tasarımları (kapalı bölümünki gösterilmez)
        Text("Etiket tasarımları", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        for (k in listOfNotNull(com.cepatolyesi.app.LabelKind.REPAIR.takeIf { vm.showTech }, com.cepatolyesi.app.LabelKind.SALE.takeIf { vm.showSales })) {
            val sale = k == com.cepatolyesi.app.LabelKind.SALE
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (sale) "Satış etiketi" else "Tamir etiketi")
                    Text((if (sale) "Satılık telefonun fiyat etiketi. " else "Tamire alınan cihaz. ") +
                        (if (vm.customTemplate(k) == null) "Hazır tasarım." else "Sizin tasarımınız."), style = mutStyle)
                }
                OutlinedButton(onClick = { editKind = k }) { Text("Düzenle") }
            }
            if (sale) SwitchRow("Satış etiketinde IMEI'yi sansürle", "İlk 3 ve son 3 hane görünür, aradakiler * olur (356*********519). Barkoda da sansürlü hali basılır.",
                vm.maskSaleImei) { vm.updateMaskSaleImei(it) }
        }
        // Deneme etiketi: tamir ya da satış etiketi örnek kayıtla basılır (kapalı bölümünki gösterilmez)
        Text("Deneme etiketi", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Text("Örnek bir kayıtla, şu anki tasarımla basılır.", style = mutStyle)
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (k in listOfNotNull(com.cepatolyesi.app.LabelKind.REPAIR.takeIf { vm.showTech }, com.cepatolyesi.app.LabelKind.SALE.takeIf { vm.showSales })) {
                val sale = k == com.cepatolyesi.app.LabelKind.SALE
                OutlinedButton(enabled = busyKind == null, onClick = {
                    busyKind = k
                    scope.launch {
                        val err = LabelPrinter.print(sampleData(k, vm.labelShop, vm.maskSaleImei), vm.printer, vm.templateFor(k))
                        busyKind = null
                        say(err ?: if (sale) "Satış deneme etiketi yazıcıya gönderildi." else "Tamir deneme etiketi yazıcıya gönderildi.")
                    }
                }) {
                    Icon(Icons.Filled.Print, null, Modifier.padding(end = 6.dp))
                    Text(if (busyKind == k) "Gönderiliyor…" else if (sale) "Satış etiketi" else "Tamir etiketi")
                }
            }
        }
    }
    }
}

@Composable
private fun SwitchRow(title: String, desc: String, on: Boolean, onChange: (Boolean) -> Unit) {
    // Satırın tamamına dokunmak da anahtarı değiştirir
    Row(Modifier.fillMaxWidth().padding(top = 10.dp).toggleable(on, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title); Text(desc, style = mutStyle) }
        Switch(on, null)
    }
}

@Composable
private fun Option(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val c = LocalColors.current
    AppCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.Bold)
            if (selected) Pill("Seçili", c.st[2].first, c.st[2].second)
        }
        Text(desc, style = mutStyle)
    }
}

/** inline: başka bir açılır satırın içinde başlıkla düz gösterilir; değilse kendi açılır satırıdır */
@Composable
private fun Section(title: String, summary: String, icon: androidx.compose.ui.graphics.vector.ImageVector, key: String, inline: Boolean, content: @Composable () -> Unit) {
    if (!inline) return ExpandRow(title, summary, icon, key, content)
    Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
    content()
}

@Composable
private fun AllBranchesCard(vm: AppViewModel) {
    val c = LocalColors.current
    val a = vm.account ?: return
    var list by remember { mutableStateOf<List<com.cepatolyesi.app.BranchSummary>?>(null) }
    var error by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(vm.month, a.branches) {
        error = ""
        try { list = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vm.api.summary(a.token, vm.month.toString()) } }
        catch (e: com.cepatolyesi.app.ApiError) { error = e.message ?: "" }
    }
    AppCard {
        Text("Tüm mağazalar", fontWeight = FontWeight.Bold)
        if (error.isNotEmpty()) Text(error, color = c.out)
        val l = list
        if (l == null && error.isEmpty()) Text("Yükleniyor…", style = mutStyle)
        if (l != null) {
            l.forEach { b ->
                val net = b.income - b.expense
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, fontWeight = if (b.id == vm.branch) FontWeight.Bold else null)
                        Text("Gelir ${money(b.income)} · Gider ${money(b.expense)} · ${b.open} açık iş", style = mutStyle)
                    }
                    Text(money(net), fontWeight = FontWeight.Bold, color = if (net >= 0) c.inc else c.out)
                }
            }
            val inc = l.sumOf { it.income }; val exp = l.sumOf { it.expense }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 8.dp), color = c.line)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Toplam", fontWeight = FontWeight.Bold); Text("Gelir ${money(inc)} · Gider ${money(exp)}", style = mutStyle) }
                Text(money(inc - exp), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if (inc - exp >= 0) c.inc else c.out)
            }
            Text("Telefondaki değişiklikler eşitlendikten sonra burada görünür.", style = mutStyle, modifier = Modifier.padding(top = 6.dp))
            androidx.compose.material3.OutlinedButton(onClick = { vm.showOverview = true }, modifier = Modifier.padding(top = 8.dp)) { Text("Bütün işletmeyi aç") }
        }
    }
}

/** Son 6 ayın gelir ve gideri (sütun grafik); seçili ay vurgulu */
@Composable
private fun MonthlyChart(vm: AppViewModel) {
    val c = LocalColors.current
    val months = (5 downTo 0).map { vm.month.minusMonths(it.toLong()) }
    val data = months.map { m -> val t = vm.store.tx.filter { inMonth(it.date, m) }; Triple(m, t.filter { it.type == "in" }.sumOf { it.amt }, t.filter { it.type == "out" }.sumOf { it.amt }) }
    val max = data.maxOf { maxOf(it.second, it.third) }.coerceAtLeast(1.0)
    val tr = java.util.Locale("tr", "TR")
    AppCard {
        Text("Son 6 ay", fontWeight = FontWeight.Bold)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(c.inc, androidx.compose.foundation.shape.RoundedCornerShape(2.dp))); Text(" Gelir   ", style = mutStyle)
            Box(Modifier.size(10.dp).background(c.out, androidx.compose.foundation.shape.RoundedCornerShape(2.dp))); Text(" Gider", style = mutStyle)
        }
        Row(Modifier.fillMaxWidth().height(150.dp).padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            data.forEach { (m, inc, out) ->
                val sel = m == vm.month
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
                    contentDescription = "${m.month.getDisplayName(java.time.format.TextStyle.FULL, tr)}: gelir ${money(inc)}, gider ${money(out)}"
                }) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.width(12.dp).fillMaxHeight((inc / max).toFloat().coerceAtLeast(0.01f)).background(c.inc.copy(alpha = if (sel) 1f else 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                        Box(Modifier.width(12.dp).fillMaxHeight((out / max).toFloat().coerceAtLeast(0.01f)).background(c.out.copy(alpha = if (sel) 1f else 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                    }
                    Text(m.month.getDisplayName(java.time.format.TextStyle.SHORT, tr), fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else null, color = if (sel) c.acc else c.mut, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        val cur = data.last()
        Text("Bu ay net: ${money(cur.second - cur.third)}", style = mutStyle, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Seçili ayda en sık geçen değerler (ilk 5) */
/** Bu ay ile geçen ayın karşılaştırması */
@Composable
private fun MonthCompare(vm: AppViewModel) {
    val c = LocalColors.current
    val st = vm.store
    val now = vm.month; val prev = now.minusMonths(1)
    fun stats(m: YearMonth): List<Double> {
        val t = st.tx.filter { inMonth(it.date, m) }
        val inc = t.filter { it.type == "in" }.sumOf { it.amt }; val exp = t.filter { it.type == "out" }.sumOf { it.amt }
        return listOf(inc, exp, inc - exp, st.repairs.count { inMonth(it.date, m) }.toDouble(), st.phones.count { it.sold && inMonth(it.saleDate, m) }.toDouble())
    }
    val a = stats(now); val b = stats(prev)
    val names = listOf("Gelir", "Gider", "Net kâr", "Gelen cihaz", "Satılan telefon")
    AppCard {
        Text("Geçen aya göre", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("", Modifier.weight(1.2f)); Text(trMonth(prev), Modifier.weight(1f), style = mutStyle, textAlign = androidx.compose.ui.text.style.TextAlign.End)
            Text(trMonth(now), Modifier.weight(1f), style = mutStyle, textAlign = androidx.compose.ui.text.style.TextAlign.End); Text("", Modifier.weight(0.7f))
        }
        names.forEachIndexed { i, n ->
            if ((i == 3 && !vm.showTech) || (i == 4 && !vm.showSales)) return@forEachIndexed
            val f = { v: Double -> if (i >= 3) v.toInt().toString() else money(v) }
            val ch = if (b[i] != 0.0) ((a[i] - b[i]) / kotlin.math.abs(b[i]) * 100).toInt() else null
            val good = if (i == 1) a[i] <= b[i] else a[i] >= b[i]
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(n, Modifier.weight(1.2f)); Text(f(b[i]), Modifier.weight(1f), style = mutStyle, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                Text(f(a[i]), Modifier.weight(1f), fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                Text(ch?.let { (if (it > 0) "+" else "") + "%$it" } ?: "", Modifier.weight(0.7f), fontSize = 12.sp, color = if (good) c.inc else c.out,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
}

private fun trMonth(m: YearMonth) = m.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale("tr", "TR")) + " " + (m.year % 100).toString().padStart(2, '0')

/** Çalışanlara (ya da teknisyenlere) göre bu ay teslim edilen tamirler: adet, ciro ve kâr (ücret − parça − dış servis) */
@Composable
private fun StaffReport(vm: AppViewModel, title: String = "Çalışanlara göre teslim edilen işler", key: (com.cepatolyesi.app.Repair) -> String = { it.by.ifBlank { "Belirtilmemiş" } }) {
    val rows = vm.store.repairs.filter { it.st == com.cepatolyesi.app.ST_DELIVERED && inMonth(it.doneDate, vm.month) }
        .groupBy(key)
        .map { (who, l) -> Triple(who, l.size, l.sumOf { it.price } to l.sumOf { it.price - it.totalCost }) }
        .sortedByDescending { it.third.first }
    AppCard {
        Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
        if (rows.isEmpty()) Text("Bu ay teslim edilen tamir yok.", style = mutStyle)
        rows.forEach { (who, n, m) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(who, fontWeight = FontWeight.Bold); Text("$n iş · ciro ${money(m.first)}", style = mutStyle) }
                Text("kâr ${money(m.second)}", color = LocalColors.current.inc, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TopList(title: String, values: List<String>, unit: String = "kez", groupCase: Boolean = true) {
    val c = LocalColors.current
    val groups = values.filter { it.isNotBlank() }.groupBy { if (groupCase) it.lowercase(java.util.Locale("tr", "TR")) else it }
        .map { (_, v) -> v.groupingBy { it }.eachCount().maxBy { it.value }.key to v.size }.sortedByDescending { it.second }
    AppCard {
        Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
        if (groups.isEmpty()) Text("Bu ay kayıt yok.", style = mutStyle)
        val top = groups.firstOrNull()?.second ?: 1
        groups.take(5).forEach { (name, n) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Box(Modifier.padding(top = 2.dp).fillMaxWidth(n.toFloat() / top).height(5.dp).background(c.acc.copy(alpha = 0.5f), androidx.compose.foundation.shape.RoundedCornerShape(3.dp)))
                }
                Text("$n $unit", style = mutStyle, modifier = Modifier.padding(start = 10.dp))
            }
        }
    }
}

/** Daha önce silinmiş tamir/telefon kayıtlarından kasada ve cari hesapta kalan hareketler: onayla temizlenir */
@Composable
private fun OrphanCard(vm: AppViewModel, n: Int) {
    val c = LocalColors.current
    var ask by remember { mutableStateOf(false) }
    AppCard {
        Text("Silinmiş kayıtlardan kalan $n hareket", fontWeight = FontWeight.Bold)
        Text("Daha önce silinen tamir, telefon ve stok kayıtlarının kasa ve cari hesap hareketleri duruyor. Temizlenince kasa, cari hesap ve özetten çıkar.", style = mutStyle)
        OutlinedButton(onClick = { ask = true }, Modifier.padding(top = 6.dp)) { Text("Temizle", color = c.out) }
    }
    if (ask) AlertDialog(onDismissRequest = { ask = false },
        title = { Text("$n hareket silinsin mi?") },
        text = { Text("Silinmiş kayıtlara ait kasa ve cari hesap hareketleri silinir. Bu geri alınamaz.") },
        confirmButton = { TextButton(onClick = { ask = false; vm.store.cleanOrphans() }) { Text("Sil", color = c.out) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Vazgeç") } })
}
