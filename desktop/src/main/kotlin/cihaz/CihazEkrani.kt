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
    LaunchedEffect(Unit) {
        while (true) {
            val l = withContext(Dispatchers.IO) { runCatching { liste() }.getOrDefault(emptyList()) }
            cihazlar = l
            if (secili == null || l.none { it.id == secili }) secili = l.firstOrNull()?.id
            if (!surekli) break
            delay(3000)
        }
    }
    val cihaz = cihazlar.firstOrNull { it.id == secili }
    Column(Modifier.fillMaxSize().background(c.bg).padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cihaz bağla", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            listOf("Bilgi ve test", "Panic analizi", "Yazılım yükle").forEachIndexed { i, t ->
                FilterChip(bolum == i, { bolum = i }, { Text(t) }, Modifier.padding(start = 6.dp))
            }
        }
        if (eksik.isNotEmpty()) AppCard { Text("Bazı araçlar bulunamadı (${eksik.joinToString()}). Programı Windows paketinden kurduysanız \"araclar\" klasörü silinmiş olabilir.", color = c.out) }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Sol: bağlı cihazlar
            Column(Modifier.width(280.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                when (bolum) {
                    0 -> BilgiBolumu(vm, cihaz, open, okuyucu)
                    1 -> PanicBolumu(cihaz)
                    else -> YazilimBolumu(cihaz, okuyucu)
                }
            }
        }
    }
}

private fun durumYazi(d: Cihaz) = when (d.durum) {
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

@Composable
private fun YazilimBolumu(cihaz: Cihaz?, okuyucu: (Cihaz) -> Cihaz) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var kod by remember(cihaz?.id) { mutableStateOf(cihaz?.kod.orEmpty()) }
    // Normal moddaki iPhone'un model kodu bilgi okunarak bulunur
    LaunchedEffect(cihaz?.id) {
        if (cihaz?.tur == Cihaz.Tur.IPHONE && kod.isBlank() && cihaz.durum == Cihaz.Durum.HAZIR)
            kod = withContext(Dispatchers.IO) { runCatching { okuyucu(cihaz).kod }.getOrDefault("") }
    }
    var surumler by remember(kod) { mutableStateOf<List<Yazilim.Surum>>(emptyList()) }
    var secim by remember(kod) { mutableStateOf<Yazilim.Surum?>(null) }
    /** Bilgisayardan seçilen .ipsw (seçiliyse internetteki sürüm yerine bu yüklenir) */
    var yerel by remember(cihaz?.id) { mutableStateOf<Yazilim.Yerel?>(null) }
    var mesaj by remember { mutableStateOf("") }
    var ilerleme by remember { mutableStateOf<Float?>(null) }
    var adim by remember { mutableStateOf("") }
    var log by remember { mutableStateOf(listOf<String>()) }
    var calisiyor by remember { mutableStateOf(false) }
    var iptal by remember { mutableStateOf(false) }
    var onay by remember { mutableStateOf<Boolean?>(null) }   // true: sil (geri yükle), false: güncelle
    var surec by remember { mutableStateOf<Process?>(null) }
    var dfu by remember { mutableStateOf(false) }
    LaunchedEffect(kod) {
        if (kod.isNotBlank()) {
            surumler = withContext(Dispatchers.IO) { runCatching { Yazilim.imzali(kod) }.onFailure { mesaj = it.message ?: "Sürüm listesi alınamadı" }.getOrDefault(emptyList()) }
            secim = surumler.firstOrNull()
        }
    }
    val iphone = cihaz?.tur == Cihaz.Tur.IPHONE
    fun baslat(sil: Boolean) {
        val d = cihaz ?: return; val y = yerel; val s = secim
        if (y == null && s == null) return
        calisiyor = true; iptal = false; log = emptyList(); mesaj = ""
        scope.launch {
            try {
                adim = if (y != null) "Yükleme hazırlanıyor" else "Yazılım indiriliyor"
                val f = y?.dosya ?: withContext(Dispatchers.IO) { Yazilim.indir(s!!, { a, b -> ilerleme = if (b > 0) a.toFloat() / b else null; adim = "İndiriliyor: %.1f / %.1f GB".format(a / 1e9, b / 1e9) }) { iptal } }
                adim = "Yükleme başlıyor"; ilerleme = null
                val normal = d.durum == Cihaz.Durum.HAZIR
                val p = Yazilim.yukle(f, sil, if (normal) d.id else null, if (!normal) d.id.removePrefix("ecid:").takeIf { it.isNotBlank() } else null) { line ->
                    log = (log + line).takeLast(400)
                    Yazilim.adimCoz(line)?.let { a -> if (a.metin.isNotBlank() && a.metin.length < 60) adim = a.metin; a.yuzde?.let { ilerleme = (it / 100).toFloat() } }
                }
                surec = p
                val kodu = withContext(Dispatchers.IO) { p.waitFor() }
                mesaj = if (kodu == 0) "Yükleme tamamlandı. Telefon yeniden başlıyor." else "Hata: " + Yazilim.hataAciklama(log.joinToString("\n")) + " (kod $kodu)"
            } catch (e: Exception) { mesaj = e.message ?: "Hata" }
            calisiyor = false; surec = null; ilerleme = null; adim = ""
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (cihaz == null || !iphone) { AppCard { Text("Yazılım yükleme yalnızca iPhone için. Telefonu kabloyla bağlayın; açılmıyorsa kurtarma ya da DFU moduna alın (talimat aşağıda).", color = c.mut) } }
        if (cihaz != null && iphone) AppCard {
            Text(cihaz.ad + if (kod.isNotBlank() && cihaz.ad != kod) "  ($kod)" else "", fontWeight = FontWeight.SemiBold)
            Text(durumYazi(cihaz), color = c.mut)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                if (cihaz.durum == Cihaz.Durum.HAZIR) OutlinedButton({ scope.launch { val r = withContext(Dispatchers.IO) { IPhone.kurtarmayaAl(cihaz.id) }; mesaj = if (r.ok) "Kurtarma moduna alındı." else "Kurtarma moduna alınamadı: " + (r.hata + r.cikti).trim().take(150) } }, enabled = !calisiyor) { Text("Kurtarma moduna al") }
                if (cihaz.durum == Cihaz.Durum.KURTARMA) OutlinedButton({ scope.launch { val r = withContext(Dispatchers.IO) { IPhone.kurtarmadanCik() }; mesaj = if (r.ok) "Normal açılış başlatıldı." else "Çıkılamadı: " + (r.hata + r.cikti).trim().take(150) } }, enabled = !calisiyor) { Text("Kurtarma modundan çık") }
                TextButton({ dfu = !dfu }) { Text("DFU moduna nasıl alınır?") }
            }
            if (dfu) Text(Yazilim.dfuTalimati(kod), color = c.mut, modifier = Modifier.padding(top = 6.dp))
        }
        if (cihaz != null && iphone) AppCard {
            Text("Apple'ın imzaladığı sürümler", fontWeight = FontWeight.SemiBold)
            if (surumler.isEmpty()) Text(if (kod.isBlank()) "Model okunamadı; sürüm listesi gösterilemiyor. Bilgisayardaki bir yazılım dosyasını seçebilirsiniz." else "Sürüm listesi alınamadı. Bilgisayardaki bir yazılım dosyasını seçebilirsiniz.", color = c.mut, fontSize = 13.sp)
            if (surumler.isNotEmpty()) Text("Yalnızca Apple'ın hâlâ onayladığı sürümler yüklenebilir. İnen dosya ${Yazilim.klasor.path} klasöründe saklanır, aynı model için tekrar inmez.", color = c.mut, fontSize = 13.sp)
            surumler.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(yerel == null && secim == s, { secim = s; yerel = null }, enabled = !calisiyor)
                    Text("iOS ${s.surum} (${s.yapi}) · %.1f GB".format(s.boyut / 1e9) + if (Yazilim.hazir(s)) " · indirildi" else "")
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = c.line)
            Text("Bilgisayardaki dosya", fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(yerel != null, null, enabled = yerel != null && !calisiyor)
                Text(yerel?.let { "iOS ${it.surum} (${it.yapi}) · ${it.dosya.name}" } ?: "Seçilmedi", Modifier.weight(1f))
                OutlinedButton({
                    val f = dosyaSec("iPhone yazılımı seçin (.ipsw)", coklu = false, uzanti = "ipsw").firstOrNull() ?: return@OutlinedButton
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { Yazilim.yerelOku(f) } }
                        r.onSuccess { y ->
                            if (!y.uyar(kod)) { mesaj = "Hata: Bu dosya ${IPhone.modelAdi(kod)} için değil (${y.modeller.joinToString { IPhone.modelAdi(it) }})."; return@onSuccess }
                            yerel = y; mesaj = ""
                        }.onFailure { mesaj = "Hata: " + (it.message ?: "Dosya okunamadı") }
                    }
                }, enabled = !calisiyor) { Text("Dosya seç (.ipsw)") }
                if (yerel != null) TextButton({ yerel = null }, enabled = !calisiyor) { Text("Kaldır") }
            }
            Text("Apple'ın imzalamadığı (eski) bir sürüm seçerseniz yükleme \"imzalanmıyor\" hatasıyla durur; telefona bir şey olmaz.", color = c.mut, fontSize = 13.sp)
            val hazir = yerel != null || secim != null
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button({ onay = false }, enabled = !calisiyor && hazir && cihaz.durum == Cihaz.Durum.HAZIR) { Text("Güncelle (veriler kalır)") }
                Button({ onay = true }, enabled = !calisiyor && hazir, colors = ButtonDefaults.buttonColors(containerColor = c.out)) { Text("Geri yükle (her şey silinir)") }
                if (calisiyor) OutlinedButton({ iptal = true; surec?.destroy() }) { Text("Durdur") }
            }
        }
        if (calisiyor || adim.isNotBlank()) AppCard {
            Text(adim.ifBlank { "Çalışıyor…" })
            ilerleme?.let { LinearProgressIndicator({ it }, Modifier.fillMaxWidth().padding(top = 6.dp)) } ?: LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
            Text("Bitene kadar kabloyu çıkarmayın ve bilgisayarı uyku moduna almayın.", color = c.out, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
        if (mesaj.isNotBlank()) AppCard { Text(mesaj, color = if (mesaj.startsWith("Hata")) c.out else c.ink) }
        if (log.isNotEmpty()) AppCard {
            Text("Kayıt", color = c.mut)
            SelectionContainer { Text(log.takeLast(60).joinToString("\n"), fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
        }
    }
    onay?.let { sil ->
        AlertDialog({ onay = null },
            title = { Text(if (sil) "Telefondaki her şey silinsin mi?" else "Yazılım güncellensin mi?") },
            text = { Text(if (sil) "iOS ${yerel?.surum ?: secim?.surum} temiz olarak yüklenecek. Telefondaki bütün fotoğraflar, uygulamalar ve veriler kalıcı olarak silinir. Bul (Find My) açıksa telefon kurulumda iCloud şifresi ister." else "iOS ${yerel?.surum ?: secim?.surum} veriler silinmeden yüklenecek. Yine de önemli veriler için müşteriden yedek almasını isteyin.") },
            confirmButton = { TextButton({ onay = null; baslat(sil) }) { Text(if (sil) "Sil ve yükle" else "Güncelle", color = if (sil) c.out else c.acc) } },
            dismissButton = { TextButton({ onay = null }) { Text("Vazgeç") } })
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
