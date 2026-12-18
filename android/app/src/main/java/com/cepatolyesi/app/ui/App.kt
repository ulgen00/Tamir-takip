package com.cepatolyesi.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Store
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.ShopMode
import com.cepatolyesi.app.ThemeMode
import kotlinx.coroutines.launch

enum class Tab(val title: String, val short: String, val icon: ImageVector) {
    REPAIRS("Tamir", "Tamir", Icons.Filled.Build),
    PHONES("Alım-Satım", "Al-Sat", Icons.Filled.PhoneAndroid),
    CUSTOMERS("Müşteriler", "Müşteri", Icons.Filled.PersonSearch),
    STOCK("Stok", "Stok", Icons.Filled.Inventory2),
    CASH("Kasa", "Kasa", Icons.Filled.AccountBalanceWallet),
    CARI("Cari hesap", "Cari", Icons.Filled.People),
    SUM("Özet", "Özet", Icons.Filled.BarChart),
    IMEI("IMEI Sorgula", "IMEI", Icons.Filled.QrCodeScanner),
    DEVICE("Cihaz bağla", "Cihaz", Icons.Filled.Usb),
    SETTINGS("Ayarlar", "Ayarlar", Icons.Filled.Settings),
}

/** Ayardaki bölüm seçimine göre görünen sekmeler (IMEI sorgu iki bölümde de işe yarar, hep açık) */
/** Kullanıcının seçtiği sıraya göre dizer; sırada olmayan sekmeler (yeni ya da gizliyken açılan) varsayılan yerinde kalır */
fun orderTabs(tabs: List<Tab>, order: List<String>): List<Tab> {
    if (order.isEmpty()) return tabs
    val known = tabs.filter { it.name in order }.sortedBy { order.indexOf(it.name) }.toMutableList()
    tabs.forEachIndexed { i, t -> if (t.name !in order) known.add(i.coerceAtMost(known.size), t) }
    return known
}

fun visibleTabs(m: ShopMode) = Tab.entries.filter { when (it) { Tab.REPAIRS -> m != ShopMode.SALES; Tab.PHONES -> m != ShopMode.TECH; Tab.DEVICE -> DeviceHook.screen != null; else -> true } }

/** Açık olan alttan form: kind 0 cihaz (tamir), 1 kasa kaydı, 2 alım-satım telefonu, 3 stok kalemi; id null = yeni */
private data class SheetReq(val kind: Int, val id: String?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(vm: AppViewModel, dark: Boolean) {
    val c = LocalColors.current
    // Kasa ve Özet: kârı görme yetkisi olmayan çalışana gizli
    val tabs = orderTabs(visibleTabs(vm.mode).filter { (it != Tab.CASH && it != Tab.SUM && it != Tab.CARI) || vm.can(com.cepatolyesi.app.Perm.CASH_VIEW) }.filter { it != Tab.CARI || vm.featCari }, vm.tabOrder)
    val home = if (Tab.REPAIRS in tabs) Tab.REPAIRS else tabs.first()   // Tamir; yalnızca alım-satım açıksa Alım-Satım (sekme sırası değişse de)
    var tab by rememberSaveable { mutableStateOf(home) }
    // Ayardan bir bölüm kapatılırsa o sekmede kalınmaz
    if (tab !in tabs) tab = home
    var sheet by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.listSaver(
        save = { s -> if (s == null) emptyList() else listOf(s.kind, s.id ?: "") },
        restore = { l -> if (l.isEmpty()) null else SheetReq(l[0] as Int, (l[1] as String).ifEmpty { null }) },
    )) { mutableStateOf<SheetReq?>(null) }
    // Ana sekme dışındaki sekmelerde geri tuşu ana sekmeye döner; ana sekmedeyken uygulamadan çıkılır (Android varsayılanı)
    BackHandler(enabled = tab != home) { tab = home }

    val canAdd = when (tab) {
        Tab.REPAIRS -> vm.can(com.cepatolyesi.app.Perm.REPAIR_EDIT); Tab.CASH, Tab.CARI -> vm.can(com.cepatolyesi.app.Perm.CASH_EDIT)
        Tab.PHONES -> vm.can(com.cepatolyesi.app.Perm.PHONE_BUY); Tab.STOCK -> vm.can(com.cepatolyesi.app.Perm.STOCK_ADD)
        Tab.CUSTOMERS -> vm.can(com.cepatolyesi.app.Perm.REPAIR_EDIT) || vm.can(com.cepatolyesi.app.Perm.PHONE_BUY); else -> false
    }
    val addKind = when (tab) { Tab.CASH -> 1; Tab.PHONES -> 2; Tab.STOCK -> 3; Tab.CARI -> 4; Tab.CUSTOMERS -> 5; else -> 0 }
    val addLabel = when (tab) { Tab.PHONES -> "Telefon al"; Tab.STOCK -> "Stoğa ekle"; Tab.CARI -> "Cari hesap ekle"; Tab.CUSTOMERS -> "Müşteri ekle"; else -> "Yeni kayıt ekle" }
    val screen: @Composable (Tab, androidx.compose.foundation.layout.PaddingValues) -> Unit = { t, padding ->
        when (t) {
            Tab.REPAIRS -> RepairsScreen(vm, padding) { sheet = SheetReq(0, it) }
            Tab.PHONES -> PhonesScreen(vm, padding) { sheet = SheetReq(2, it) }
            Tab.STOCK -> StockScreen(vm, padding, { sheet = SheetReq(3, it) }) { sheet = SheetReq(2, it) }
            Tab.CASH -> CashScreen(vm, padding) { sheet = SheetReq(1, it) }
            Tab.CARI -> CariScreen(vm, padding) { sheet = SheetReq(4, it) }
            Tab.CUSTOMERS -> CustomersScreen(vm, padding, { k, id -> sheet = SheetReq(k, id) }) { vm.cariKind = com.cepatolyesi.app.CARI_CUSTOMER; tab = Tab.CARI; sheet = SheetReq(4, it) }
            Tab.SUM -> SummaryScreen(vm, padding)
            Tab.IMEI -> ImeiScreen(vm, padding)
            Tab.DEVICE -> DeviceHook.screen?.invoke(vm, padding) { k, id -> sheet = SheetReq(k, id) }
            Tab.SETTINGS -> SettingsScreen(vm, padding)
        }
    }

    val content: @Composable () -> Unit = {
        Scaffold(
            containerColor = c.bg,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(vm.shopTitle, color = c.acc, fontWeight = FontWeight.Bold, fontSize = if (vm.multiBranch) 20.sp else 23.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            if (vm.multiBranch) BranchPicker(vm)
                        }
                    },
                    actions = { if (vm.account != null) SyncButton(vm); KurButton(vm); ThemeSwitch(dark) { vm.updateTheme(it) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = c.bg, scrolledContainerColor = c.bg),
                )
            },
            bottomBar = {
                // Alt çubuk: ekranın altına yapışık değil, kenarlardan boşluklu yuvarlak bir kutu
                Box(Modifier.background(c.bg).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp)) {
                  val pill = RoundedCornerShape(28.dp)
                  // Kendi sekme düğmelerimiz: 7 sekme dar ekrana da sığsın (vurgu ve yazı kesilmesin)
                  // Basılı tutup sürükleyince sekmenin yeri değişir (bırakınca kaydedilir)
                  val order = remember(tabs) { androidx.compose.runtime.mutableStateListOf(*tabs.toTypedArray()) }
                  var dragging by remember { mutableStateOf<Tab?>(null) }
                  var dragX by remember { mutableStateOf(0f) }
                  var itemW by remember { mutableStateOf(1f) }
                  val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                  // Çok sekme dar ekrana sığmıyorsa simge ve yazı küçülür (bütün sekmeler hep görünür)
                  androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
                  val tight = (maxWidth - 12.dp) / order.size.coerceAtLeast(1) < 44.dp
                  Row(Modifier.fillMaxWidth().shadow(6.dp, pill).clip(pill).border(1.dp, c.line, pill).background(c.surf)
                      .padding(horizontal = if (tight) 3.dp else 6.dp, vertical = 6.dp)
                      .onSizeChanged { itemW = it.width.toFloat() / order.size.coerceAtLeast(1) },
                      horizontalArrangement = Arrangement.SpaceEvenly) {
                    order.forEach { t -> androidx.compose.runtime.key(t) {
                        val on = tab == t
                        val moving = dragging == t
                        Column(Modifier.weight(1f).testTag("sekme:" + t.title).zIndex(if (moving) 1f else 0f)
                            .graphicsLayer { if (moving) { translationX = dragX; scaleX = 1.12f; scaleY = 1.12f } }
                            .clip(RoundedCornerShape(16.dp)).background(if (moving) c.st[1].second else Color.Transparent)
                            .pointerInput(t) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragging = t; dragX = 0f; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                                    onDrag = { change, amount ->
                                        change.consume(); dragX += amount.x
                                        val from = order.indexOf(t)
                                        val to = when { dragX > itemW / 2 && from < order.lastIndex -> from + 1; dragX < -itemW / 2 && from > 0 -> from - 1; else -> from }
                                        if (to != from) { order.add(to, order.removeAt(from)); dragX -= (to - from) * itemW }
                                    },
                                    onDragEnd = { dragging = null; dragX = 0f; vm.updateTabOrder(order.map { it.name }) },
                                    onDragCancel = { dragging = null; dragX = 0f },
                                )
                            }
                            .clickable(role = androidx.compose.ui.semantics.Role.Tab) { tab = t }.padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.width(if (tight) 34.dp else 44.dp).height(30.dp).background(if (on) c.st[1].second else c.surf, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                                Icon(t.icon, null, tint = if (on) c.acc else c.mut, modifier = Modifier.size(22.dp))
                            }
                            Text(t.short, maxLines = 1, softWrap = false, fontSize = if (tight) 9.5.sp else 11.sp, color = if (on) c.acc else c.mut,
                                fontWeight = if (on) FontWeight.Bold else null, modifier = Modifier.padding(top = 2.dp))
                        }
                    } }
                  }
                  }
                }
            },
            floatingActionButton = {
                if (canAdd) FloatingActionButton(onClick = { sheet = SheetReq(addKind, null) }, containerColor = c.acc, contentColor = c.onAcc, shape = CircleShape) {
                    Icon(Icons.Filled.Add, addLabel)
                }
            },
        ) { padding ->
            // Sekme değişince içerik gidilen yönden kayarak gelir
            AnimatedContent(tab, label = "sekme", transitionSpec = {
                val dir = if (tabs.indexOf(targetState) > tabs.indexOf(initialState)) 1 else -1
                (slideInHorizontally(tween(320)) { it / 12 * dir } + fadeIn(tween(320))) togetherWith fadeOut(tween(120))
            }) { t ->
                // İçerik alt çubuğun üstünde biter (son satırlar çubuğun arkasında kalmaz)
                Box(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                    screen(t, androidx.compose.foundation.layout.PaddingValues(top = padding.calculateTopPadding()))
                }
            }
        }
    }

  androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
   val wide = maxWidth >= WIDE_MIN
   androidx.compose.runtime.CompositionLocalProvider(LocalWide provides wide) {
    if (wide) DesktopShell(vm, dark, tabs, tab, { tab = it }, if (canAdd) when (tab) { Tab.REPAIRS -> "Yeni cihaz"; Tab.CASH -> "Kasa kaydı ekle"; else -> addLabel } else null, { sheet = SheetReq(addKind, null) }) { w ->
        // Liste sekmeleri geniş; ayar, özet gibi sayfalar okunaklı genişlikte ortada
        val list = tab in setOf(Tab.REPAIRS, Tab.PHONES, Tab.CUSTOMERS, Tab.STOCK, Tab.CARI)
        val cols = if (list) (w.value / 380).toInt().coerceIn(1, 4) else 1
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = if (tab == Tab.DEVICE) androidx.compose.ui.unit.Dp.Infinity else if (list) 1600.dp else 920.dp).fillMaxSize()) {
                androidx.compose.runtime.CompositionLocalProvider(LocalGridCols provides cols) {
                    AnimatedContent(tab, label = "sekme", transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(100)) }) { t ->
                        screen(t, androidx.compose.foundation.layout.PaddingValues(top = 10.dp, bottom = 0.dp))
                    }
                }
            }
        }
    } else content()

    if (vm.showOverview && vm.account?.isOwner == true) OverviewScreen(vm)

    sheet?.let { s ->
        when (s.kind) { 1 -> TxSheet(vm, s.id) { sheet = null }; 2 -> PhoneSheet(vm, s.id) { sheet = null }; 3 -> StockSheet(vm, s.id) { sheet = null }; 4 -> CariSheet(vm, s.id) { sheet = null }; 5 -> ContactSheet(vm, s.id) { sheet = null }; else -> RepairSheet(vm, s.id) { sheet = null } }
    }
   }
  }
}

/** Geniş ekran düzeni: solda sabit menü, üstte başlık çubuğu ve ana işlem düğmesi, ortada içerik */
@Composable
private fun DesktopShell(vm: AppViewModel, dark: Boolean, tabs: List<Tab>, tab: Tab, onTab: (Tab) -> Unit, addLabel: String?, onAdd: () -> Unit,
                         body: @Composable (androidx.compose.ui.unit.Dp) -> Unit) {
    val c = LocalColors.current
    if (TopTabs.on) { TopTabShell(vm, dark, tabs, tab, onTab, addLabel, onAdd, body); return }
    Row(Modifier.fillMaxSize().background(c.bg)) {
        // Yan menü
        Column(Modifier.width(248.dp).fillMaxSize().background(c.surf).border(androidx.compose.foundation.BorderStroke(1.dp, c.line)).padding(horizontal = 14.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, bottom = 22.dp)) {
                Box(Modifier.size(38.dp).background(c.acc, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Build, null, tint = c.onAcc, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.padding(start = 10.dp)) {
                    Text("Cihazio", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = c.ink)
                    Text("Yönetim paneli", fontSize = 12.sp, color = c.mut)
                }
            }
            tabs.forEach { t ->
                val on = tab == t
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) c.st[1].second else Color.Transparent)
                    .clickable(role = androidx.compose.ui.semantics.Role.Tab) { onTab(t) }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(t.icon, null, tint = if (on) c.acc else c.mut, modifier = Modifier.size(20.dp))
                    Text(t.title, color = if (on) c.acc else c.ink, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 15.sp,
                        modifier = Modifier.padding(start = 12.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            ThemeSwitch(dark) { vm.updateTheme(it) }
        }
        Column(Modifier.weight(1f).fillMaxSize()) {
            // Başlık çubuğu
            Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(vm.shopTitle, color = c.acc, fontWeight = FontWeight.Bold, fontSize = 21.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    if (vm.multiBranch) BranchPicker(vm)
                }
                if (vm.account != null) SyncButton(vm)
                KurButton(vm)
                if (addLabel != null) androidx.compose.material3.Button(onClick = onAdd, modifier = Modifier.padding(start = 12.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = c.acc, contentColor = c.onAcc), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                    Text(addLabel, modifier = Modifier.padding(start = 6.dp))
                }
            }
            androidx.compose.material3.HorizontalDivider(color = c.line)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) { body(maxWidth) }
        }
    }
}

/** Masaüstü programı (Windows/Mac): sekmeler soldaki menü yerine üstte yan yana baloncuklar. Web panelinde kapalı. */
object TopTabs { var on = false }

@Composable
private fun TopTabShell(vm: AppViewModel, dark: Boolean, tabs: List<Tab>, tab: Tab, onTab: (Tab) -> Unit, addLabel: String?, onAdd: () -> Unit,
                        body: @Composable (androidx.compose.ui.unit.Dp) -> Unit) {
    val c = LocalColors.current
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Row(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(c.acc, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Build, null, tint = c.onAcc, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(vm.shopTitle, color = c.acc, fontWeight = FontWeight.Bold, fontSize = 21.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (vm.multiBranch) BranchPicker(vm)
            }
            ThemeSwitch(dark) { vm.updateTheme(it) }
            if (vm.account != null) SyncButton(vm)
            KurButton(vm)
            if (addLabel != null) androidx.compose.material3.Button(onClick = onAdd, modifier = Modifier.padding(start = 12.dp),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = c.acc, contentColor = c.onAcc), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                Text(addLabel, modifier = Modifier.padding(start = 6.dp))
            }
        }
        // Sekmeler: yan yana baloncuklar (pencere darsa alt satıra geçer)
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 12.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
            tabs.forEach { t ->
                val on = tab == t
                Row(Modifier.clip(RoundedCornerShape(99.dp)).background(if (on) c.acc else c.surf)
                    .border(1.dp, if (on) c.acc else c.line, RoundedCornerShape(99.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Tab) { onTab(t) }.padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(t.icon, null, tint = if (on) c.onAcc else c.mut, modifier = Modifier.size(17.dp))
                    Text(t.title, color = if (on) c.onAcc else c.ink, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp,
                        modifier = Modifier.padding(start = 7.dp))
                }
            }
        }
        androidx.compose.material3.HorizontalDivider(color = c.line)
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)) { body(maxWidth) }
    }
}

/** Sağ üstte güneş (açık tema) ve ay (koyu tema) */
@Composable
private fun ThemeSwitch(dark: Boolean, onSet: (ThemeMode) -> Unit) {
    val c = LocalColors.current
    Row(Modifier.padding(end = 12.dp).border(1.dp, c.line, RoundedCornerShape(99.dp)).background(c.surf, RoundedCornerShape(99.dp)).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        for ((mode, icon, label) in listOf(Triple(ThemeMode.LIGHT, Icons.Filled.LightMode, "Açık tema"), Triple(ThemeMode.DARK, Icons.Filled.DarkMode, "Koyu tema"))) {
            val on = (mode == ThemeMode.DARK) == dark
            Box(Modifier.size(38.dp).background(if (on) c.acc else c.surf, CircleShape), contentAlignment = Alignment.Center) {
                IconButton(onClick = { onSet(mode) }, Modifier.size(38.dp)) { Icon(icon, label, tint = if (on) c.onAcc else c.mut, modifier = Modifier.size(20.dp)) }
            }
            if (mode == ThemeMode.LIGHT) Spacer(Modifier.width(2.dp))
        }
    }
}

/** Üst çubukta eşitleme durumu: dokununca hemen eşitler */
@Composable
private fun SyncButton(vm: AppViewModel) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val (icon, label, tint) = when {
        vm.syncBusy -> Triple(Icons.Filled.CloudSync, "Eşitleniyor", c.mut)
        vm.syncError.isNotEmpty() -> Triple(Icons.Filled.CloudOff, "Eşitlenemedi: ${vm.syncError}", c.out)
        vm.syncPending > 0 -> Triple(Icons.Filled.CloudUpload, "${vm.syncPending} değişiklik gönderilecek", c.mut)
        else -> Triple(Icons.Filled.CloudDone, "Eşitlendi", c.inc)
    }
    IconButton(onClick = { scope.launch { vm.syncNow() } }) { Icon(icon, label, tint = tint) }
}

/** Birden çok mağazası olan kullanıcı için mağaza seçici (başlığın altında) */
@Composable
private fun BranchPicker(vm: AppViewModel) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var open by androidx.compose.runtime.remember { mutableStateOf(false) }
    var busy by androidx.compose.runtime.remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Mağaza seç") { open = true }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (busy) "Mağaza açılıyor…" else vm.branchName, fontSize = 14.sp, color = c.mut, maxLines = 1)
            Icon(Icons.Filled.ArrowDropDown, null, tint = c.mut)
        }
        // Yumuşak köşeli, ince kenarlı, hafif gölgeli açılır panel; satırlar da yuvarlak vurgulu
        val itemShape = RoundedCornerShape(14.dp)
        androidx.compose.material3.DropdownMenu(open, { open = false },
            shape = RoundedCornerShape(22.dp), containerColor = c.surf, tonalElevation = 0.dp, shadowElevation = 10.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, c.line),
            modifier = Modifier.padding(horizontal = 6.dp).widthIn(min = 200.dp)) {
            // İşletme sahibi bütün işletmeyi tek ekranda görür
            if (vm.account?.isOwner == true) {
                androidx.compose.material3.DropdownMenuItem(text = { Text("Tüm mağazalar", fontWeight = FontWeight.Bold, color = c.acc) },
                    leadingIcon = { Icon(Icons.Filled.Store, null, tint = c.acc) },
                    modifier = Modifier.clip(itemShape),
                    onClick = { open = false; vm.showOverview = true })
                androidx.compose.material3.HorizontalDivider(color = c.line, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
            }
            vm.account?.branches?.forEach { b ->
                val sel = b.id == vm.branch
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(b.name, fontWeight = if (sel) FontWeight.Bold else null, color = if (sel) c.acc else c.ink) },
                    trailingIcon = { if (sel) Icon(Icons.Filled.Check, "Açık", tint = c.acc) },
                    modifier = Modifier.clip(itemShape).background(if (sel) c.st[1].second else Color.Transparent),
                    onClick = {
                        open = false
                        if (b.id != vm.branch) { busy = true; scope.launch { vm.switchBranch(b.id); busy = false } }
                    })
            }
        }
    }
}
