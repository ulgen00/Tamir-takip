package com.cepatolyesi.app.ui

import androidx.compose.ui.input.nestedscroll.nestedScroll

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.TextButton
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.Phone
import com.cepatolyesi.app.STOCK_PART
import com.cepatolyesi.app.STOCK_SALE
import com.cepatolyesi.app.StockItem
import com.cepatolyesi.app.amountText
import com.cepatolyesi.app.money
import com.cepatolyesi.app.parseAmount
import com.cepatolyesi.app.uid

private fun String.norm() = lowercase(java.util.Locale.ROOT).replace('ı', 'i').replace('İ', 'i')

/**
 * Stok sekmesi. İki bölüm de açıksa tamir parçaları ve satış ürünleri (aksesuarlar + stoktaki telefonlar) birlikte;
 * yalnızca biri açıksa sadece onun stoğu görünür.
 */
@Composable
fun StockScreen(vm: AppViewModel, padding: PaddingValues, onOpen: (String) -> Unit, onOpenPhone: (String) -> Unit) {
    val c = LocalColors.current
    val cols = LocalGridCols.current
    val both = vm.showTech && vm.showSales
    var flt by rememberSaveable { mutableStateOf(0) }   // 0 hepsi, 1 tamir parçaları, 2 satış ürünleri, 3 azalanlar
    var q by rememberSaveable { mutableStateOf("") }
    var counting by rememberSaveable { mutableStateOf(false) }
    if (!both && (flt == 1 || flt == 2)) flt = 0
    val showParts = vm.showTech && flt != 2
    val showSale = vm.showSales && flt != 1
    val qn = q.trim().norm()
    fun hit(vararg s: String) = qn.isEmpty() || s.any { it.norm().contains(qn) }

    // −/+ yalnızca adet değiştirme yetkisiyle
    val adjust: ((String, Int) -> Unit)? = if (vm.can(com.cepatolyesi.app.Perm.STOCK_QTY)) { id, d -> vm.store.adjustStock(id, d) } else null
    val parts = vm.store.stock.filter { it.kind == STOCK_PART }
    val sale = vm.store.stock.filter { it.kind == STOCK_SALE }
    val phones = vm.store.phones.filter { !it.sold }
    val lowAll = (if (vm.showTech) parts else emptyList()) + (if (vm.showSales) sale else emptyList())
    val lowCount = lowAll.count { it.low }

    val partList = if (!showParts) emptyList() else parts.filter { (flt != 3 || it.low) && hit(it.name, it.note) }.sortedBy { it.name.norm() }
    val saleList = if (!showSale) emptyList() else sale.filter { (flt != 3 || it.low) && hit(it.name, it.note) }.sortedBy { it.name.norm() }
    val phoneList = if (!showSale || flt == 3) emptyList() else phones.filter { hit(it.model, it.imei, it.specs) }.sortedBy { it.model.norm() }

    // Toplu silme: stok kalemleri (stok silme yetkisi) ve stoktaki telefonlar (telefon silme yetkisi); telefon kimlikleri "tel:" ile başlar
    val canDelStock = vm.can(com.cepatolyesi.app.Perm.STOCK_DELETE)
    val canDelPhone = vm.can(com.cepatolyesi.app.Perm.PHONE_DELETE)
    val pick = rememberPicker()
    val selectable = (if (canDelStock) (partList + saleList).map { it.id } else emptyList()) + (if (canDelPhone) phoneList.map { "tel:" + it.id } else emptyList())
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = padding.calculateTopPadding() + 6.dp, bottom = padding.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Stok", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                SelectButton(pick, selectable.isNotEmpty())
            }
        }
        if (pick.on) @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class) stickyHeader(key = "secim") {
            SelectBar(pick, selectable, "kayıt", "Seçilen ürünler stoktan, telefonlar Alım-Satım'dan silinir. Kasadaki alış ve satış kayıtları da silinir.") { ids ->
                vm.store.deleteStocks(ids.filterNot { it.startsWith("tel:") })
                vm.store.deletePhones(ids.filter { it.startsWith("tel:") }.map { it.removePrefix("tel:") })
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.showTech) AppCard(Modifier.weight(1f)) {
                    Text("Tamir parçaları", style = mutStyle); Text("${parts.sumOf { it.qty }} adet", fontWeight = FontWeight.Bold)
                    if (vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)) Text("Değer ${money(parts.sumOf { it.qty * it.cost })}", style = mutStyle)
                }
                if (vm.showSales) AppCard(Modifier.weight(1f)) {
                    Text("Satış ürünleri", style = mutStyle)
                    Text("${sale.sumOf { it.qty }} ürün · ${phones.size} telefon", fontWeight = FontWeight.Bold)
                    if (vm.can(com.cepatolyesi.app.Perm.CASH_VIEW)) Text("Değer ${money(sale.sumOf { it.qty * it.cost } + phones.sumOf { it.buyPrice })}", style = mutStyle)
                }
            }
        }
        if (vm.can(com.cepatolyesi.app.Perm.STOCK_QTY) && lowAll.isNotEmpty()) item {
            androidx.compose.material3.OutlinedButton(onClick = { counting = true }, Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.QrCodeScanner, null, Modifier.padding(end = 6.dp)); Text("Stok sayımı")
            }
        }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text("Stokta ara") },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Filled.Close, "Aramayı temizle") } })
        }
        item {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FChip("Hepsi", flt == 0) { flt = 0 }
                if (both) {
                    FChip("Tamir parçaları", flt == 1) { flt = 1 }
                    FChip("Satış ürünleri", flt == 2) { flt = 2 }
                }
                FChip("Azalanlar $lowCount", flt == 3) { flt = 3 }
            }
        }
        if (partList.isEmpty() && saleList.isEmpty() && phoneList.isEmpty()) item {
            val empty = parts.isEmpty() && sale.isEmpty() && phones.isEmpty()
            Text(when { flt == 3 && qn.isEmpty() -> "Azalan ürün yok."; empty -> "Stok boş. Sağ alttaki + ile parça ya da ürün ekleyin."; else -> "Aramaya uyan ürün yok." },
                style = mutStyle, modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), textAlign = TextAlign.Center)
        }
        if (partList.isNotEmpty()) {
            if (both) item { SectionTitle("Tamir parçaları") }
            gridItems(partList, cols, { it.id }) { s -> StockCard(s, adjust?.let { f -> { d: Int -> f(s.id, d) } }, pick.state(s.id), if (canDelStock) ({ pick.start(s.id) }) else null) { pick.tap(s.id) { onOpen(s.id) } } }
        }
        if (saleList.isNotEmpty() || phoneList.isNotEmpty()) {
            if (both) item { SectionTitle("Satış ürünleri") }
            gridItems(saleList, cols, { it.id }) { s -> StockCard(s, adjust?.let { f -> { d: Int -> f(s.id, d) } }, pick.state(s.id), if (canDelStock) ({ pick.start(s.id) }) else null) { pick.tap(s.id) { onOpen(s.id) } } }
            if (phoneList.isNotEmpty()) {
                item { Text("Telefonlar (Alım-Satım)", style = mutStyle, modifier = Modifier.padding(top = 4.dp)) }
                gridItems(phoneList, cols, { "p" + it.id }) { p -> StockPhoneCard(p, pick.state("tel:" + p.id), if (canDelPhone) ({ pick.start("tel:" + p.id) }) else null) { pick.tap("tel:" + p.id) { onOpenPhone(p.id) } } }
            }
        }
    }
    if (counting) StockCountDialog(vm, lowAll) { counting = false }
}

@Composable
private fun SectionTitle(t: String) = Text(t, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp))

@Composable
private fun StockCard(s: StockItem, onAdjust: ((Int) -> Unit)?, selected: Boolean? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalColors.current
    AppCard(onClick = onClick, onLongClick = onLongClick, selected = selected) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f, fill = false))
                    if (s.qty == 0) { Spacer(Modifier.size(6.dp)); Pill("Tükendi", c.st[5].first, c.st[5].second) }
                    else if (s.low) { Spacer(Modifier.size(6.dp)); Pill("Az kaldı", c.st[4].first, c.st[4].second) }
                }
                Text(listOfNotNull("Alış ${money(s.cost)}", if (s.price > 0) "Satış ${money(s.price)}" else null).joinToString(" · "), style = mutStyle)
                if (s.note.isNotBlank()) Text(s.note, style = mutStyle, maxLines = 1)
            }
            if (onAdjust != null && selected == null) OutlinedIconButton(onClick = { onAdjust(-1) }, Modifier.size(38.dp), enabled = s.qty > 0) { Icon(Icons.Filled.Remove, "${s.name} bir azalt") }
            Text("${s.qty}", fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 44.dp))
            if (onAdjust != null && selected == null) OutlinedIconButton(onClick = { onAdjust(1) }, Modifier.size(38.dp)) { Icon(Icons.Filled.Add, "${s.name} bir artır") }
        }
    }
}

@Composable
private fun StockPhoneCard(p: Phone, selected: Boolean? = null, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    AppCard(onClick = onClick, onLongClick = onLongClick, selected = selected) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.model, fontWeight = FontWeight.Bold)
                listOf(p.specs, p.condition).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Text(it, style = mutStyle) }
            }
            if (p.askPrice > 0) Text(money(p.askPrice), fontWeight = FontWeight.Bold) else Text("Alış " + money(p.buyPrice), style = mutStyle)
        }
    }
}

/** Stok kalemi ekle (id == null) / düzenle; satış ürünüyse adet satma */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StockSheet(vm: AppViewModel, id: String?, onClose: () -> Unit) {
    val st = vm.store
    val c = LocalColors.current
    val old = remember(id) { st.stock.firstOrNull { it.id == id } }
    val both = vm.showTech && vm.showSales
    var kind by remember { mutableStateOf(old?.kind ?: if (vm.showTech) STOCK_PART else STOCK_SALE) }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var qty by remember { mutableStateOf(old?.qty?.toString() ?: "1") }
    var min by remember { mutableStateOf(old?.min?.takeIf { it > 0 }?.toString() ?: "") }
    var cost by remember { mutableStateOf(amountText(old?.cost ?: 0.0)) }
    var price by remember { mutableStateOf(amountText(old?.price ?: 0.0)) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var barcode by remember { mutableStateOf(old?.barcode ?: "") }
    var scanning by remember { mutableStateOf(false) }
    var toCash by remember { mutableStateOf(true) }
    // Yetkiler: yeni üründe adet ve fiyat yazmak serbest (stoğa ekleme yetkisiyle); kayıtlıda ayrı yetkiler
    val canAdd = vm.can(com.cepatolyesi.app.Perm.STOCK_ADD)
    val canQty = if (old == null) canAdd else vm.can(com.cepatolyesi.app.Perm.STOCK_QTY)
    val canPrice = if (old == null) canAdd else vm.can(com.cepatolyesi.app.Perm.STOCK_PRICE)
    val canSave = if (old == null) canAdd else canAdd || canQty || canPrice
    var selling by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var sellN by remember { mutableStateOf("1") }
    var sellPrice by remember { mutableStateOf(amountText(old?.price ?: 0.0)) }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    val fName = remember { FocusRequester() }; val fSell = remember { FocusRequester() }

    fun build() = StockItem(old?.id ?: uid(), kind, name.trim(), qty.toIntOrNull() ?: 0, parseAmount(cost), parseAmount(price), min.toIntOrNull() ?: 0, note.trim(), barcode.trim())
    fun warn(t: String, f: FocusRequester) { ask = Triple(t, { ask = null; runCatching { f.requestFocus() } }, null) }

    AppSheet(onDismissRequest = onClose, containerColor = c.bg) {
        Column(Modifier.fillMaxWidth().tapHidesKeyboard().imePadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (old == null) "Stoğa ekle" else "Stok kalemi", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Kapat") }
            }
            Column(Modifier.fillMaxWidth().nestedScroll(KeepSheetOpen).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                if (both) {
                    Label("Tür")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FChip("Tamir parçası", kind == STOCK_PART) { kind = STOCK_PART }
                        FChip("Satış ürünü", kind == STOCK_SALE) { kind = STOCK_SALE }
                    }
                }
                Label("Ürün adı", true)
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().focusRequester(fName), singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    placeholder = { Text(if (kind == STOCK_PART) "Örn. iPhone 11 ekran (orijinal)" else "Örn. 20W şarj adaptörü") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label("Adet")
                        OutlinedTextField(qty, { qty = it.filter(Char::isDigit).take(5) }, enabled = canQty, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                    Column(Modifier.weight(1f)) {
                        Label("Uyarı adedi")
                        OutlinedTextField(min, { min = it.filter(Char::isDigit).take(4) }, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            placeholder = { Text("Örn. 2") })
                    }
                }
                Text("Adet uyarı adedine inince “Az kaldı” yazar.", style = mutStyle, modifier = Modifier.padding(top = 2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Label("Alış fiyatı (₺)")
                        OutlinedTextField(cost, { cost = it }, enabled = canPrice, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    Column(Modifier.weight(1f)) {
                        Label("Satış fiyatı (₺)")
                        OutlinedTextField(price, { price = it }, enabled = canPrice, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                }
                Label("Not")
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), placeholder = { Text("Örn. raf 3, toptancı adı") })
                Label("Barkod")
                OutlinedTextField(barcode, { barcode = it }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(), placeholder = { Text("Ürünün barkodu (stok sayımında okutulur)") },
                    trailingIcon = { IconButton(onClick = { scanning = true }) { Icon(Icons.Filled.QrCodeScanner, "Barkodu okut") } })
                if (old == null) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Alışı kasaya gider yaz")
                        Text("Adet × alış fiyatı Kasa’ya “${if (kind == STOCK_PART) "Parça" else "Aksesuar alışı"}” olarak eklenir.", style = mutStyle)
                    }
                    Switch(toCash, { toCash = it })
                }

                // Satış ürünü sat: adetten düşer, Kasa'ya gelir
                if (selling) AppCard(Modifier.padding(top = 12.dp)) {
                    Text("Sat", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Label("Adet")
                            OutlinedTextField(sellN, { sellN = it.filter(Char::isDigit).take(4) }, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                        Column(Modifier.weight(1f)) {
                            Label("Birim fiyat (₺)", true)
                            OutlinedTextField(sellPrice, { sellPrice = it }, Modifier.focusRequester(fSell), singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        }
                    }
                    val n = sellN.toIntOrNull() ?: 0; val up = parseAmount(sellPrice)
                    if (n > 0 && up > 0) Text("Toplam ${money(n * up)}", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                    Button(modifier = Modifier.padding(top = 10.dp), onClick = {
                        val have = old?.qty ?: 0
                        when {
                            n <= 0 -> warn("Satılan adedi yazın.", fSell)
                            n > have -> warn("Stokta $have adet var.", fSell)
                            up <= 0 -> warn("Satış fiyatını yazın.", fSell)
                            else -> ask = Triple("$n × ${old!!.name} toplam ${money(n * up)} satılsın mı? Satış Kasa’ya gelir olarak eklenir.", {
                                ask = null; st.sellStock(old.id, n, up); onClose()
                            }, { ask = null })
                        }
                    }) { Text("Satışı kaydet", fontWeight = FontWeight.Bold) }
                }

                if (old != null && !(canQty && canPrice)) Text(listOfNotNull(if (!canQty) "adedini" else null, if (!canPrice) "fiyatını" else null)
                    .joinToString(" ve ").let { "Kayıtlı ürünün $it değiştirme yetkiniz yok." }, style = mutStyle, modifier = Modifier.padding(top = 8.dp))
                FlowRow(Modifier.padding(top = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canSave) Button(onClick = {
                        if (name.isBlank()) { warn("Ürün adını yazın.", fName); return@Button }
                        val s = build()
                        if (old == null) st.addStock(s, toCash) else st.upsertStock(s)
                        onClose()
                    }) { Text(if (old == null) "Stoğa ekle" else "Kaydet", fontWeight = FontWeight.Bold) }
                    if (old != null && old.kind == STOCK_SALE && kind == STOCK_SALE && !selling && old.qty > 0 && vm.can(com.cepatolyesi.app.Perm.STOCK_SELL)) OutlinedButton(onClick = { selling = true }) { Text("Sat") }
                    if (old != null && vm.account?.isOwner == true && vm.multiBranch && old.qty > 0) OutlinedButton(onClick = { sending = true }) { Text("Mağazaya gönder") }
                    if (old != null && vm.can(com.cepatolyesi.app.Perm.STOCK_DELETE)) OutlinedButton(onClick = {
                        ask = Triple("${old.name} stoktan silinsin mi? Kasadaki alış ve satış kayıtları da silinir.", { ask = null; st.deleteStock(old.id); onClose() }, { ask = null })
                    }) { Text("Sil", color = c.out) }
                }
                // Stok geçmişi: ne zaman eklendi, satıldı, hangi cihaza takıldı
                if (old != null) StockHistory(vm, old.id)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    if (sending && old != null) TransferDialog(vm, old, { sending = false }) { msg -> sending = false; ask = Triple(msg, { ask = null; onClose() }, null) }
    if (scanning) BarcodeScanDialog("Ürünün barkodunu çerçeveye getirin", onCode = { barcode = it; scanning = false }) { scanning = false }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

/** Kalemin stok hareketleri (yeniden eskiye). Takılan parçada cihaz ve kayıt no görünür. */
@Composable
private fun StockHistory(vm: AppViewModel, id: String) {
    val c = LocalColors.current
    val moves = vm.store.stockLog.filter { it.stockId == id }.asReversed()
    Text("Stok geçmişi", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
    if (moves.isEmpty()) { Text("Henüz hareket yok.", style = mutStyle); return }
    moves.forEach { m ->
        val r = if (m.rid.isNotEmpty()) vm.store.repairs.firstOrNull { it.id == m.rid } else null
        val title = when (m.kind) {
            "tak" -> "Takıldı: " + (r?.let { listOf(it.model, it.name).filter(String::isNotBlank).joinToString(" · ") } ?: m.note)
            else -> m.note.ifEmpty { "Değişiklik" }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = if (m.kind == "tak") FontWeight.Bold else null)
                Text(listOfNotNull(com.cepatolyesi.app.dfmt(m.date), if (m.rid.isNotEmpty()) "Kayıt no " + com.cepatolyesi.app.LabelPrinter.jobNo(m.rid) else null,
                    if (m.kind == "tak" && r == null) "kayıt silinmiş" else null).joinToString(" · "), style = mutStyle)
            }
            Text((if (m.delta > 0) "+" else "") + m.delta, fontWeight = FontWeight.Bold, color = if (m.delta > 0) c.inc else c.out)
        }
    }
}

/** Stoktaki ürünü başka mağazaya gönderme (işletme sahibi) */
@Composable
private fun TransferDialog(vm: AppViewModel, item: StockItem, onClose: () -> Unit, onDone: (String) -> Unit) {
    val c = LocalColors.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val others = vm.account?.branches?.filter { it.id != vm.branch } ?: emptyList()
    var to by remember { mutableStateOf(others.firstOrNull()?.id ?: "") }
    var qty by remember { mutableStateOf("1") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = wideDialogProps()) {
        Column(Modifier.tapHidesKeyboard().padding(16.dp).widthIn(max = 460.dp).fillMaxWidth().background(c.surf, androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).padding(18.dp)) {
            Text("Mağazaya gönder", style = MaterialTheme.typography.titleLarge)
            Text("${item.name} · ${vm.branchName} mağazasında ${item.qty} adet", style = mutStyle)
            Label("Gönderilecek mağaza")
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { others.forEach { b -> FChip(b.name, to == b.id) { to = b.id } } }
            Label("Adet")
            OutlinedTextField(qty, { qty = it.filter(Char::isDigit).take(4) }, singleLine = true, colors = fieldColors(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Text("Karşı mağazada aynı adlı ürün varsa adedi artar, yoksa yeni ürün açılır. İki mağazanın stok geçmişine yazılır.", style = mutStyle, modifier = Modifier.padding(top = 6.dp))
            if (error.isNotEmpty()) Text(error, color = c.out, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) { Text("Vazgeç") }
                TextButton(enabled = !busy, onClick = {
                    val n = qty.toIntOrNull() ?: 0
                    error = when { to.isEmpty() -> "Mağaza seçin."; n <= 0 -> "Adedi yazın."; n > item.qty -> "Bu mağazada ${item.qty} adet var."; else -> "" }
                    if (error.isNotEmpty()) return@TextButton
                    busy = true
                    scope.launch {
                        val e = vm.transferStock(item.id, to, n)
                        busy = false
                        if (e != null) error = e else onDone("$n adet ${item.name} “${others.first { it.id == to }.name}” mağazasına gönderildi.")
                    }
                }) { Text(if (busy) "Gönderiliyor…" else "Gönder") }
            }
        }
    }
}
