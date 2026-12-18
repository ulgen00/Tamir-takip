package com.cepatolyesi.app.cihaz

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.*
import com.cepatolyesi.app.ui.AppCard
import com.cepatolyesi.app.ui.LocalColors
import com.cepatolyesi.app.ui.Pill
import com.cepatolyesi.app.ui.TestSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Masaüstü "Cihaz bağla" sekmesi: kabloyla bağlı telefonu test et, panic kayıtlarını incele, iPhone'a yazılım yükle */
@Composable
fun CihazEkrani(
    vm: AppViewModel, padding: PaddingValues, open: (Int, String?) -> Unit,
    /** Testlerde gerçek araçlar yerine örnek cihazlar verilir */
    liste: () -> List<Cihaz> = { IPhone.liste() + Android.liste() },
    okuyucu: (Cihaz) -> Cihaz = { d -> if (d.tur == Cihaz.Tur.IPHONE) IPhone.oku(d.id) else Android.oku(d.id) },
    araclarVar: Boolean = true,
    /** false: liste bir kez okunur (testlerde sonsuz döngü beklemeyi kilitler) */
    surekli: Boolean = true,
) {
    val c = LocalColors.current
    var cihazlar by remember { mutableStateOf<List<Cihaz>>(emptyList()) }
    var secili by remember { mutableStateOf<String?>(null) }
    var bolum by remember { mutableStateOf(0) }
    val eksik = remember { if (araclarVar) listOf("idevice_id", "adb").filterNot { Araclar.has(it) } else emptyList() }
    // Bağlı cihazlar 3 saniyede bir yenilenir
    val yaz = remember { YazilimDurum() }
    LaunchedEffect(Unit) {
        while (true) {
            // Yükleme sürerken cihaz yoklanmaz (araçlar aynı anda USB'ye erişince yükleme bozulabilir)
            if (Yazilim.mesgul) { delay(1000); continue }
            val l = withContext(Dispatchers.IO) { runCatching { liste() }.getOrDefault(emptyList()) }
            cihazlar = l
            if (secili == null || l.none { it.id == secili }) secili = l.firstOrNull()?.id
            if (!surekli) break
            delay(3000)
        }
    }
    val cihaz = cihazlar.firstOrNull { it.id == secili }
    Column(Modifier.fillMaxSize().background(c.bg).padding(padding).padding(horizontal = 4.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cihaz bağla", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            listOf("Bilgi ve test", "Panic analizi", "Yazılım yükle").forEachIndexed { i, t ->
                FilterChip(bolum == i, { bolum = i }, { Text(t) }, Modifier.padding(start = 6.dp))
            }
        }
        if (eksik.isNotEmpty()) AppCard { Text("Bazı araçlar bulunamadı (${eksik.joinToString()}). Programı Windows paketinden kurduysanız \"araclar\" klasörü silinmiş olabilir.", color = c.out) }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Sol: bağlı cihazlar (Yazılım yükle bölümünde altında sürüm seçimi ve düğmeler)
            Column(Modifier.width(if (bolum == 2) 400.dp else 280.dp).fillMaxHeight().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bağlı cihazlar", color = c.mut, fontSize = 13.sp)
                if (cihazlar.isEmpty()) AppCard {
                    Text("Telefon bulunamadı", fontWeight = FontWeight.SemiBold)
                    Text("• iPhone: kabloyla bağlayın, kilidi açın ve \"Bu Bilgisayara Güven\" deyin. Windows'ta Apple Devices (ya da iTunes) kurulu olmalı.\n• Android: Ayarlar › Geliştirici seçenekleri › USB hata ayıklama açık olmalı.", color = c.mut, fontSize = 13.sp)
                }
                cihazlar.forEach { d ->
                    AppCard(onClick = { secili = d.id }, selected = d.id == secili) {
                        Text(d.ad, fontWeight = FontWeight.SemiBold)
                        Text(durumYazi(d), color = if (d.durum == Cihaz.Durum.HAZIR) c.inc else c.out, fontSize = 13.sp)
                    }
                }
                if (bolum == 2) YazilimSol(yaz, cihaz, okuyucu)
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when (bolum) {
                    0 -> BilgiBolumu(vm, cihaz, open, okuyucu)
                    1 -> PanicBolumu(cihaz)
                    else -> YazilimSag(yaz)
                }
            }
        }
    }
}

internal fun durumYazi(d: Cihaz) = when (d.durum) {
    Cihaz.Durum.HAZIR -> if (d.tur == Cihaz.Tur.IPHONE) "iPhone · bağlı" else "Android · bağlı"
    Cihaz.Durum.GUVEN_BEKLIYOR -> "Telefonda \"Güven\" deyin"
    Cihaz.Durum.YETKISIZ -> "Telefonda USB hata ayıklamaya izin verin"
    Cihaz.Durum.KURTARMA -> "Kurtarma modunda"
    Cihaz.Durum.DFU -> "DFU modunda"
    Cihaz.Durum.BAGLANAMADI -> "Bağlanılamadı"
}

@Composable
private fun BilgiBolumu(vm: AppViewModel, cihaz: Cihaz?, open: (Int, String?) -> Unit, okuyucu: (Cihaz) -> Cihaz) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var bilgi by remember(cihaz?.id) { mutableStateOf<Cihaz?>(null) }
    var okunuyor by remember(cihaz?.id) { mutableStateOf(false) }
    var mesaj by remember(cihaz?.id) { mutableStateOf("") }
    fun oku() {
        val d = cihaz ?: return
        okunuyor = true
        scope.launch {
            bilgi = withContext(Dispatchers.IO) { runCatching { okuyucu(d) }.getOrNull() }
            okunuyor = false
        }
    }
    // Cihaz hazır olunca kendiliğinden okunur; güven bekleniyorsa birkaç saniyede bir tekrar denenir
    LaunchedEffect(cihaz?.id, cihaz?.durum) {
        if (cihaz?.durum == Cihaz.Durum.HAZIR && bilgi == null) oku()
        while (bilgi?.durum == Cihaz.Durum.GUVEN_BEKLIYOR) { delay(3000); oku() }
    }
    if (cihaz == null) { Text("Soldan bir cihaz seçin.", color = c.mut); return }
    if (cihaz.durum == Cihaz.Durum.KURTARMA || cihaz.durum == Cihaz.Durum.DFU) {
        AppCard { Text("${cihaz.ad} ${if (cihaz.durum == Cihaz.Durum.DFU) "DFU" else "kurtarma"} modunda. Bu modda bilgi okunamaz; \"Yazılım yükle\" bölümünden yazılım yükleyebilir ya da normal açılışa döndürebilirsiniz.") }
        return
    }
    val d = bilgi
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (okunuyor && d == null) Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Text("  Bilgiler okunuyor…") }
        if (d?.durum == Cihaz.Durum.GUVEN_BEKLIYOR) AppCard { Text("Telefonun kilidini açıp ekrandaki \"Bu Bilgisayara Güvenilsin mi?\" sorusuna \"Güven\" deyin ve şifrenizi girin.", fontWeight = FontWeight.SemiBold) }
        if (d?.durum == Cihaz.Durum.BAGLANAMADI) AppCard { Text("Bilgiler okunamadı. " + d.ekstra.joinToString { it.second }, color = c.out); TextButton({ oku() }) { Text("Tekrar dene") } }
        if (d != null && d.durum == Cihaz.Durum.HAZIR) {
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(d.ad, style = MaterialTheme.typography.titleMedium)
                        Text(listOf(d.depolama, d.renk, d.surum).filter { it.isNotBlank() }.joinToString(" · "), color = c.mut)
                    }
                    TextButton({ oku() }, enabled = !okunuyor) { Text("Yenile") }
                }
                Spacer(Modifier.height(8.dp))
                val satirlar = buildList {
                    if (d.imei.isNotBlank()) add("IMEI" to d.imei)
                    if (d.imei2.isNotBlank()) add("IMEI 2" to d.imei2)
                    if (d.seri.isNotBlank()) add("Seri no" to d.seri)
                    if (d.kod.isNotBlank()) add("Model kodu" to d.kod)
                    d.pilSaglik?.let { add("Pil sağlığı" to "%$it") }
                    d.pilDongu?.let { add("Şarj döngüsü" to "$it") }
                    d.pilSeviye?.let { add("Şarj" to "%$it" + (d.pilSicaklik?.let { t -> " · %.1f °C".format(t) } ?: "")) }
                    if (d.bosAlan.isNotBlank()) add("Boş alan" to d.bosAlan)
                    if (d.aktivasyon.isNotBlank()) add("Aktivasyon" to Cihaz.aktivasyonTr(d.aktivasyon))
                    if (d.kilitNot.isNotBlank()) add((if (d.tur == Cihaz.Tur.IPHONE) "iCloud" else "Google (FRP)") to d.kilitNot)
                    addAll(d.ekstra)
                }
                SelectionContainer { Column { satirlar.forEach { (k, v) -> Row(Modifier.padding(vertical = 2.dp)) { Text(k, color = c.mut, modifier = Modifier.width(150.dp)); Text(v) } } } }
            }
            if (d.kilit == true) AppCard {
                Text(if (d.tur == Cihaz.Tur.IPHONE) "Dikkat: Bul (Find My) açık" else "Dikkat: Telefonda Google hesabı ekli", color = c.out, fontWeight = FontWeight.SemiBold)
                Text(if (d.tur == Cihaz.Tur.IPHONE) "Satın alıyorsanız satıcıdan Ayarlar › [adı] › Bul › iPhone'umu Bul'u kapatmasını isteyin. Açıkken sıfırlanan telefon iCloud kilidine düşer." else "Satın alıyorsanız satıcıdan hesabı telefondan kaldırmasını isteyin. Kaldırılmadan sıfırlanan telefon Google (FRP) kilidine düşer.", color = c.mut)
            }
            val test = remember(d) { d.test() }
            AppCard { Text("Test sonucu", fontWeight = FontWeight.SemiBold); TestSummary(test, expanded = true) }
            val st = vm.store
            val eslesen = d.imei.takeIf { it.length >= 14 }?.let { im -> st.repairs.filter { it.imei.contains(im) || (d.imei2.isNotBlank() && it.imei.contains(d.imei2)) } to st.phones.filter { it.imei.contains(im) || (d.imei2.isNotBlank() && it.imei.contains(d.imei2)) } }
            AppCard {
                Text("Kayda ekle", fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    Button({
                        vm.repairDraft = Repair(uid(), today(), "", "", d.ad, "", d.imei, "", 0.0, 0.0, 0, null, tests = listOf(test))
                        open(0, null)
                    }) { Text("Yeni tamir kaydı") }
                    OutlinedButton({
                        vm.phoneDraft = Phone(uid(), d.ad, d.imei, listOf(d.depolama, d.renk).filter { it.isNotBlank() }.joinToString(" "), "", today(), 0.0, "", "", "", "", null, tests = listOf(test))
                        open(2, null)
                    }) { Text("Telefon alımı") }
                }
                eslesen?.let { (rs, ps) ->
                    if (rs.isNotEmpty() || ps.isNotEmpty()) Text("Bu IMEI ile kayıtlı cihazlar:", color = c.mut, modifier = Modifier.padding(top = 10.dp))
                    rs.forEach { r -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Tamir · ${r.name} · ${r.date}", Modifier.weight(1f))
                        TextButton({ st.upsertRepair(r.copy(tests = r.tests + test)); mesaj = "Test sonucu ${r.name} kaydına eklendi." }) { Text("Sonucu ekle") }
                        TextButton({ open(0, r.id) }) { Text("Aç") }
                    } }
                    ps.forEach { p -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Alım-satım · ${p.model} · ${p.buyDate}", Modifier.weight(1f))
                        TextButton({ st.upsertPhone(p.copy(tests = p.tests + test)); mesaj = "Test sonucu telefon kaydına eklendi." }) { Text("Sonucu ekle") }
                        TextButton({ open(2, p.id) }) { Text("Aç") }
                    } }
                }
                if (mesaj.isNotBlank()) Text(mesaj, color = c.inc, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun PanicBolumu(cihaz: Cihaz?) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var kayitlar by remember { mutableStateOf<List<Panic.Kayit>>(emptyList()) }
    var calisiyor by remember { mutableStateOf(false) }
    var mesaj by remember { mutableStateOf("") }
    var acik by remember { mutableStateOf<Panic.Kayit?>(null) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppCard {
            Text("Telefon kendiliğinden yeniden başlıyorsa iOS her seferinde bir panic kaydı yazar. Kayıtlardan arızanın hangi parçadan geldiği tahmin edilir.", color = c.mut)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button({
                    val d = cihaz ?: return@Button
                    calisiyor = true; mesaj = "Kayıtlar telefondan alınıyor…"
                    scope.launch {
                        val dir = File(System.getProperty("user.home"), "Cihazio/panic/" + (d.seri.ifBlank { d.id.take(12) }) + "-" + System.currentTimeMillis())
                        val l = withContext(Dispatchers.IO) { Panic.cek(d.id, dir).mapNotNull { Panic.oku(it) } }
                        kayitlar = l; calisiyor = false
                        mesaj = if (l.isEmpty()) "Telefonda panic kaydı yok." else "${l.size} panic kaydı bulundu (${dir.path})."
                    }
                }, enabled = !calisiyor && cihaz?.tur == Cihaz.Tur.IPHONE && cihaz.durum == Cihaz.Durum.HAZIR) { Text("Bağlı iPhone'dan al") }
                OutlinedButton({
                    val files = dosyaSec("Panic dosyası seçin (.ips / .panic)")
                    if (files.isNotEmpty()) { kayitlar = files.mapNotNull { Panic.oku(it) }; mesaj = "${kayitlar.size} dosya okundu." }
                }) { Text("Dosya aç") }
            }
            if (calisiyor) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            if (mesaj.isNotBlank()) Text(mesaj, color = c.mut, modifier = Modifier.padding(top = 6.dp))
        }
        if (kayitlar.size > 1) AppCard {
            Text("En sık görülen", fontWeight = FontWeight.SemiBold)
            Panic.ozet(kayitlar).take(5).forEach { (b, n) -> Text("• ${b.baslik}: ${n}/${kayitlar.size} kayıtta → ${b.parca}") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(kayitlar) { k ->
                AppCard(onClick = { acik = if (acik == k) null else k }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(listOf(k.tarih, k.model, k.surum).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { k.dosya }, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        if (k.bulgular.isEmpty()) Pill("Bilinen kalıp yok", c.mut, c.line)
                    }
                    k.bulgular.forEach { b ->
                        Column(Modifier.padding(top = 6.dp)) {
                            Text("${b.baslik} → ${b.parca}", color = c.out, fontWeight = FontWeight.Medium)
                            Text(b.aciklama, color = c.mut, fontSize = 13.sp)
                        }
                    }
                    if (acik == k) SelectionContainer {
                        Text(Panic.ozKisim(k.metin).take(3000), fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                            modifier = Modifier.padding(top = 8.dp).fillMaxWidth().background(c.bg, RoundedCornerShape(8.dp)).padding(8.dp).horizontalScroll(rememberScrollState()))
                    }
                }
            }
        }
    }
}

/** Dosya seçme penceresi (birden çok dosya) */
fun dosyaSec(baslik: String, coklu: Boolean = true, uzanti: String? = null): List<File> {
    val d = java.awt.FileDialog(null as java.awt.Frame?, baslik, java.awt.FileDialog.LOAD)
    d.isMultipleMode = coklu
    // Windows dosya penceresi süzgeci "file" kalıbıyla, diğerleri FilenameFilter ile çalışır
    if (uzanti != null) { d.file = "*.$uzanti"; d.setFilenameFilter { _, n -> n.endsWith(".$uzanti", true) } }
    d.isVisible = true
    return d.files?.toList().orEmpty()
}
