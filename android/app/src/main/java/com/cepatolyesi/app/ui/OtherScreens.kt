package com.cepatolyesi.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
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
import com.cepatolyesi.app.DriveBackup
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.BuildConfigInfo
import com.cepatolyesi.app.CAT_IN
import com.cepatolyesi.app.ShopMode
import com.cepatolyesi.app.CAT_OUT
import com.cepatolyesi.app.DEFAULT_SHOP
import com.cepatolyesi.app.ImeiState
import com.cepatolyesi.app.LabelPrinter
import com.cepatolyesi.app.NavMode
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

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = LocalColors.current.bg) {
        // Başlık ve × sabit; form altında kayar
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (old == null) "Yeni kayıt" else "Kaydı düzenle", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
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
        item { MonthBar(vm.month) { vm.month = it } }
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
                    for (i in com.cepatolyesi.app.STATUS_ORDER.filter { com.cepatolyesi.app.isOpen(it) }) { val (fg, bg) = c.st[i]; Pill("${STATUSES[i]}: ${vm.store.repairs.count { it.st == i }}", fg, bg) }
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
        item {
            AppCard {
                Text("Gider dağılımı", fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                if (cats.isEmpty()) Text("Bu ay gider yok.", style = mutStyle)
                cats.forEach { (k, v) -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(k); Text(money(v), color = c.out) } }
            }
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
        ask = if (!valid) Triple("Bu dosya bir Cep Atölyesi yedeği değil.", { ask = null }, null)
        else Triple("Yedekte ${probe.repairs.size} cihaz ve ${probe.tx.size} kasa kaydı var. Telefondaki kayıtların yerine konsun mu? Şu anki kayıtlar silinir.", {
            ask = null; vm.store.fromJson(text!!); vm.store.save()
        }, { ask = null })
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad(padding)), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Ayarlar", style = MaterialTheme.typography.titleLarge)
        AccountSection(vm) { t -> ask = Triple(t, { ask = null }, null) }
        Text("Dükkan adı", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Text("Sol üstte ve etiketlerde görünür. Boş bırakılırsa “$DEFAULT_SHOP” yazar.", style = mutStyle)
        OutlinedTextField(vm.shopName, { vm.updateShopName(it.take(40)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
            placeholder = { Text(DEFAULT_SHOP) }, keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words))
        PaletteSection(vm)

        Text("Bölümler", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Text("Kullanmadığınız bölümün sekmesi gizlenir; kayıtlar silinmez, tekrar açınca geri gelir.", style = mutStyle)
        Option("Teknik servis ve alım-satım", "Tamir ve Alım-Satım sekmeleri birlikte görünür.", vm.mode == ShopMode.BOTH) { vm.updateMode(ShopMode.BOTH) }
        Option("Yalnızca teknik servis", "Alım-Satım sekmesi gizlenir.", vm.mode == ShopMode.TECH) { vm.updateMode(ShopMode.TECH) }
        Option("Yalnızca alım-satım", "Tamir sekmesi gizlenir; uygulama Alım-Satım ile açılır.", vm.mode == ShopMode.SALES) { vm.updateMode(ShopMode.SALES) }

        Text("Sekmelerin yeri", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
        Option("Soldan menü", "Sol üstteki ☰ düğmesiyle ya da ekranın sol kenarından sağa kaydırarak açılır.", vm.nav == NavMode.DRAWER) { vm.updateNav(NavMode.DRAWER) }
        Option("Alt çubuk", "Sekmeler ekranın altında, her zaman görünür.", vm.nav == NavMode.BOTTOM) { vm.updateNav(NavMode.BOTTOM) }

        PrinterSection(vm) { t -> ask = Triple(t, { ask = null }, null) }

        DriveSection(vm) { t -> ask = Triple(t, { ask = null }, null) }

        Text("Yedekleme", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
        Text("Kayıtlar yalnızca bu telefonda durur. Telefon değiştirirken ya da kaybolmaya karşı yedek alın. Yedek dosyası web sürümüyle de uyumludur.", style = mutStyle)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { export.launch("cep-atolyesi-yedek-${today()}.json") }) { Text("Yedeği kaydet") }
            if (vm.can(com.cepatolyesi.app.Perm.BACKUP_RESTORE)) OutlinedButton(onClick = { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Yedekten yükle") }
        }
        Text("Sürüm ${BuildConfigInfo.versionName(ctx)}", style = mutStyle, modifier = Modifier.padding(top = 16.dp))
    }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

/** Renk paleti: hazır paletler ve özel ton */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteSection(vm: AppViewModel) {
    val dark = when (vm.theme) { com.cepatolyesi.app.ThemeMode.AUTO -> androidx.compose.foundation.isSystemInDarkTheme(); com.cepatolyesi.app.ThemeMode.DARK -> true; else -> false }
    val summary = if (vm.palette == "ozel") "Özel ton (${vm.customHue.toInt()}°)" else PALETTES.firstOrNull { it.id == vm.palette }?.name ?: "Kahve"
    ExpandRow("Renk paleti", summary, Icons.Filled.Palette, "palet") {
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

/** Google Drive'a günlük yedek: hesap bağlama, otomatik yedek, şimdi yedekle, geri yükle */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DriveSection(vm: AppViewModel, say: (String) -> Unit) {
    val ctx = LocalContext.current
    // Yedek ve durum her zaman uygulamanın kendi nesnesi üzerinden (ViewModel ve günlük görevle aynı ayar/dosya)
    val appCtx: android.content.Context = vm.getApplication()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf("") }   // boş değilse işlem sürüyor; metni düğmede görünür
    var backups by remember { mutableStateOf<List<com.cepatolyesi.app.DriveClient.Backup>?>(null) }
    var token by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<com.cepatolyesi.app.DriveClient.Backup?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) { vm.refreshDrive() }   // arka planda alınan yedek de görünsün
    val email = vm.driveEmail
    val tr = java.util.Locale("tr", "TR")
    fun whenText(ms: Long) = if (ms == 0L) "henüz yok" else java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", tr).format(java.util.Date(ms))

    /** Erişim anahtarıyla bir işi arka planda yürütür; hatayı anlaşılır mesaja çevirir */
    fun withToken(t: String, label: String, job: suspend (String) -> String?) {
        busy = label
        scope.launch {
            val msg = runCatching { job(t) }.getOrElse { DriveBackup.explain(it).also { m -> DriveBackup.recordError(appCtx, m) } }
            vm.refreshDrive()
            busy = ""; msg?.let(say)
        }
    }
    // Google'ın izin ekranından dönüş
    var pending by remember { mutableStateOf<(suspend (String) -> String?)?>(null) }
    var pendingLabel by remember { mutableStateOf("") }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        val job = pending; pending = null
        if (res.resultCode != android.app.Activity.RESULT_OK || job == null) { busy = ""; say("Google hesabına izin verilmedi."); return@rememberLauncherForActivityResult }
        val t = runCatching { com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(res.data).accessToken }.getOrNull()
        if (t == null) { busy = ""; say("Google izni alınamadı.") } else { token = t; withToken(t, pendingLabel, job) }
    }
    /** Önce izin (gerekirse Google ekranı), sonra iş */
    fun run(label: String, job: suspend (String) -> String?) {
        busy = label
        scope.launch {
            try {
                DriveBackup.tokenOverride?.let { o -> val t = o(ctx); if (t != null) { token = t; withToken(t, label, job) } else { busy = ""; say("Google izni alınamadı.") }; return@launch }
                val r = DriveBackup.authorize(ctx)
                if (r.hasResolution()) {
                    pending = job; pendingLabel = label
                    consent.launch(androidx.activity.result.IntentSenderRequest.Builder(r.pendingIntent!!.intentSender).build())
                } else { token = r.accessToken; withToken(r.accessToken!!, label, job) }
            } catch (e: Exception) { busy = ""; say(DriveBackup.explain(e)) }
        }
    }

    val summary = when {
        email == null -> "Bağlı değil"
        vm.driveError -> "$email · Son yedekte sorun var"
        else -> "$email · Son yedek: ${whenText(vm.driveLast)}"
    }
    ExpandRow("Google Drive yedekleme", summary, Icons.Filled.CloudUpload, "drive") {
        Text("Kayıtlar her gün Google Drive’ınızdaki “${com.cepatolyesi.app.DriveClient.FOLDER}” klasörüne yüklenir; son ${com.cepatolyesi.app.DriveClient.KEEP} günün yedeği tutulur. Uygulama Drive’da yalnızca kendi oluşturduğu dosyalara erişebilir.", style = mutStyle)
        if (email == null) {
            Button(enabled = busy.isEmpty(), modifier = Modifier.padding(top = 8.dp), onClick = {
                run("Bağlanıyor…") { t ->
                    val c = DriveBackup.clientFactory(t)
                    val mail = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { c.email() }
                    vm.driveConnected(mail.ifEmpty { "Google hesabı" })
                    "Google hesabı bağlandı ($mail). " + DriveBackup.backup(appCtx, t, vm.store.toJson())
                }
            }) { Text(busy.ifEmpty { "Google hesabını bağla" }) }
        } else {
            Text("Hesap: $email", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text("Son yedek: ${whenText(vm.driveLast)}", style = mutStyle)
            if (vm.driveStatus.isNotBlank()) Text(vm.driveStatus, style = if (vm.driveError) mutStyle.copy(color = LocalColors.current.out) else mutStyle)
            SwitchRow("Her gün otomatik yedekle", "İnternet varken günde bir kez, arka planda.", vm.driveAuto) { vm.driveSetAuto(it) }
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(enabled = busy.isEmpty(), onClick = { run("Yedekleniyor…") { t -> DriveBackup.backup(appCtx, t, vm.store.toJson()) } }) { Text(if (busy == "Yedekleniyor…") busy else "Şimdi yedekle") }
                if (vm.can(com.cepatolyesi.app.Perm.BACKUP_RESTORE)) OutlinedButton(enabled = busy.isEmpty(), onClick = {
                    run("Yedekler getiriliyor…") { t ->
                        val c = DriveBackup.clientFactory(t)
                        val l = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { c.list(c.folderId()) }
                        if (l.isEmpty()) "Drive’da henüz yedek yok." else { backups = l; null }
                    }
                }) { Text(if (busy == "Yedekler getiriliyor…") busy else "Drive’dan geri yükle") }
                OutlinedButton(enabled = busy.isEmpty(), onClick = { vm.driveDisconnect(); say("Google hesabı kaldırıldı. Drive’daki yedekler silinmedi.") }) { Text("Hesabı kaldır") }
            }
        }
    }

    // Yedek seçimi ve onay
    backups?.let { list ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { backups = null }, containerColor = LocalColors.current.bg,
            title = { Text("Hangi yedek yüklensin?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    list.forEach { b ->
                        val d = b.createdTime.take(16).replace('T', ' ').let { iso -> runCatching {
                            java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", tr).format(java.time.Instant.parse(b.createdTime).toEpochMilli().let { java.util.Date(it) }) }.getOrDefault(iso) }
                        TextButton(onClick = { confirm = b; backups = null }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) { Text(d, fontWeight = FontWeight.Bold); Text("${b.name} · ${(b.size / 1024.0).let { "%.1f".format(it) }} KB", style = mutStyle) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { backups = null }) { Text("Vazgeç") } })
    }
    confirm?.let { b ->
        AskDialog("“${b.name}” yedeği telefondaki kayıtların yerine konsun mu? Şu anki kayıtlar silinir.", {
            confirm = null
            val t = token
            if (t == null) say("Google izni alınamadı.") else withToken(t, "Yükleniyor…") { tk ->
                val c = DriveBackup.clientFactory(tk)
                val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { String(c.download(b.id), Charsets.UTF_8) }
                val probe = com.cepatolyesi.app.Store(null)
                if (runCatching { probe.fromJson(text) }.isFailure) "Bu dosya bir Cep Atölyesi yedeği değil."
                else { vm.restoreFrom(text); "Yedek yüklendi: ${probe.repairs.size} cihaz, ${probe.tx.size} kasa kaydı." }
            }
        }, { confirm = null })
    }
}

/** Dokununca açılıp kapanan ayar satırı; kapalıyken başlık ve o anki ayarın özeti görünür */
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
                        val err = LabelPrinter.print(sampleData(k, vm.shopTitle, vm.maskSaleImei), vm.printer, vm.templateFor(k))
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
