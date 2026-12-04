package com.cepatolyesi.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.ApiError
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.Overview
import com.cepatolyesi.app.STOCK_PART
import com.cepatolyesi.app.dfmt
import com.cepatolyesi.app.money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Mağaza seçicideki "Tüm mağazalar": bütün işletmenin seçilen aydaki gelir-gideri, mağaza mağaza durum,
 * bütün kasa hareketleri, birleşik stok ve stok giriş-çıkışları (sunucudan; yalnızca işletme sahibi).
 */
@Composable
fun OverviewScreen(vm: AppViewModel) {
    val c = LocalColors.current
    val a = vm.account ?: return
    var data by remember { mutableStateOf<Overview?>(null) }
    var error by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    BackHandler { vm.showOverview = false }
    LaunchedEffect(vm.month, reload) {
        error = ""; data = null
        runCatching { vm.syncNow() }   // bu telefondaki son değişiklikler de özete girsin
        try { data = withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.overview(a.token, vm.month.toString()) } }
        catch (e: ApiError) { error = e.message ?: "Özet alınamadı." }
    }
    val names = a.branches.associate { it.id to it.name }
    val order = a.branches.withIndex().associate { (i, b) -> b.id to i }   // mağazalar hep aynı sırada (Merkez önce)

    // Alttaki ekrana dokunuş geçmesin
    Column(Modifier.fillMaxSize().background(c.bg).pointerInput(Unit) {}.safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.showOverview = false }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = c.acc) }
            Column(Modifier.weight(1f)) {
                Text("Bütün işletme", color = c.acc, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                Text("${vm.shopTitle} · tüm mağazalar (${a.branches.size})", style = mutStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, "Yenile", tint = c.mut) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { MonthBar(vm.month) { vm.month = it } }
            val d = data
            if (d == null) {
                item { Text(error.ifEmpty { "Yükleniyor…" }, color = if (error.isEmpty()) c.mut else c.out) }
                return@LazyColumn
            }
            val inc = d.branches.sumOf { it.income }; val exp = d.branches.sumOf { it.expense }
            item {
                AppCard {
                    Text("Net kâr", style = mutStyle)
                    Text(money(inc - exp), fontWeight = FontWeight.Bold, fontSize = 28.sp, color = if (inc - exp >= 0) c.inc else c.out)
                    Text("Gelir ${money(inc)} − Gider ${money(exp)}", style = mutStyle)
                    Text("${d.branches.sumOf { it.open }} açık tamir işi", style = mutStyle)
                }
            }
            item {
                AppCard {
                    Text("Stok ve satılık telefonlar", style = mutStyle)
                    Text("${d.branches.sumOf { it.stockQty }} adet ürün · ${money(d.branches.sumOf { it.stockValue })}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("${d.branches.sumOf { it.phones }} telefon · alış değeri ${money(d.branches.sumOf { it.phonesValue })}", style = mutStyle)
                    val low = d.branches.sumOf { it.low }
                    if (low > 0) Text("$low üründe stok azaldı", color = c.out, fontSize = 14.sp)
                }
            }
            item {
                AppCard {
                    Text("Mağazalar", fontWeight = FontWeight.Bold)
                    d.branches.forEachIndexed { i, b ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = c.line)
                        val net = b.income - b.expense
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b.name, fontWeight = FontWeight.Bold)
                                Text("Gelir ${money(b.income)} · Gider ${money(b.expense)}", style = mutStyle)
                                Text("${b.open} açık iş · stok ${b.stockQty} adet (${money(b.stockValue)}) · ${b.phones} telefon", style = mutStyle)
                            }
                            Text(money(net), fontWeight = FontWeight.Bold, color = if (net >= 0) c.inc else c.out)
                        }
                    }
                }
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FChip("Kasa hareketleri ${d.tx.size}", tab == 0) { tab = 0 }
                    FChip("Stok ${d.stock.size}", tab == 1) { tab = 1 }
                    FChip("Stok giriş-çıkış ${d.moves.size}", tab == 2) { tab = 2 }
                }
            }
            when (tab) {
                0 -> {
                    item {
                        AppCard {
                            for ((type, title) in listOf("in" to "Gelir kalemleri", "out" to "Gider kalemleri")) {
                                val l = d.cats.filter { it.type == type }
                                Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = if (type == "out") 10.dp else 0.dp))
                                if (l.isEmpty()) Text("Yok", style = mutStyle)
                                l.forEach { k -> Row(Modifier.fillMaxWidth().padding(top = 3.dp)) { Text(k.cat, Modifier.weight(1f)); Text(money(k.total), color = if (type == "in") c.inc else c.out) } }
                            }
                        }
                    }
                    if (d.tx.isEmpty()) item { Text("Bu ay kasa hareketi yok.", style = mutStyle) }
                    items(d.tx) { t ->
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(t.note.ifBlank { t.cat }, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(listOf(dfmt(t.date), names[t.branch] ?: t.branch, t.cat).filter(String::isNotBlank).joinToString(" · "), style = mutStyle)
                                }
                                Text((if (t.type == "in") "+" else "−") + money(t.amt), fontWeight = FontWeight.Bold, color = if (t.type == "in") c.inc else c.out)
                            }
                        }
                    }
                }
                1 -> {
                    if (d.stock.isEmpty()) item { Text("Stokta ürün yok.", style = mutStyle) }
                    items(d.stock) { s ->
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, fontWeight = FontWeight.Bold)
                                    Text((if (s.kind == STOCK_PART) "Tamir parçası" else "Satış ürünü") + " · " + money(s.value), style = mutStyle)
                                    Text(s.per.sortedBy { (b, _) -> order[b] ?: Int.MAX_VALUE }.joinToString(" · ") { (b, q) -> "${names[b] ?: b} $q" }, style = mutStyle)
                                }
                                if (s.low) Pill("Az kaldı", c.st[2].first, c.st[2].second)
                                Text("${s.qty} adet", fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp))
                            }
                        }
                    }
                }
                else -> {
                    if (d.moves.isEmpty()) item { Text("Bu ay stok giriş-çıkışı yok.", style = mutStyle) }
                    items(d.moves) { m ->
                        AppCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(m.name, fontWeight = FontWeight.Bold)
                                    Text(listOf(dfmt(m.date), names[m.branch] ?: m.branch, moveKind(m.kind), m.note).filter(String::isNotBlank).distinct().joinToString(" · "),
                                        style = mutStyle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text((if (m.delta > 0) "+" else "") + m.delta, fontWeight = FontWeight.Bold, color = if (m.delta > 0) c.inc else c.out)
                            }
                        }
                    }
                }
            }
            item { Text("Diğer telefonlardaki değişiklikler, o telefonlar eşitledikten sonra burada görünür.", style = mutStyle) }
        }
    }
}

private fun moveKind(k: String) = when (k) {
    "ekle" -> "Stoğa eklendi"; "sat" -> "Satıldı"; "tak" -> "Cihaza takıldı"; "iade" -> "Cihazdan döndü"
    "transfer" -> "Transfer"; "duzelt", "elle" -> "Düzeltme"; "sayim" -> "Sayım"; else -> ""
}
