package com.cepatolyesi.app.cihaz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.ui.AppCard
import com.cepatolyesi.app.ui.LocalColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date

/** Yazılım yükleme durumu: cihaz yükleme sırasında yeniden başlayıp listeden düşse de kaybolmaz */
class YazilimDurum {
    var kod by mutableStateOf("")
    var surumler by mutableStateOf<List<Yazilim.Surum>>(emptyList())
    var secim by mutableStateOf<Yazilim.Surum?>(null)
    var yerel by mutableStateOf<Yazilim.Yerel?>(null)
    var listeHata by mutableStateOf("")
    var calisiyor by mutableStateOf(false)
    var iptal = false
    var surec: Process? = null
    var ilerleme by mutableStateOf<Float?>(null)
    var adim by mutableStateOf("")
    var sonuc by mutableStateOf<Pair<Boolean, String>?>(null)   // (başarılı mı, açıklama)
    val satirlar = mutableStateListOf<Pair<String, Ceviri.Satir>>()
    val ham = mutableListOf<String>()
    var hamGoster by mutableStateOf(false)
    var hedef by mutableStateOf<Cihaz?>(null)

    private val saat = SimpleDateFormat("HH:mm:ss")
    fun ekle(metin: String, tur: Ceviri.Tur) { satirlar += saat.format(Date()) to Ceviri.Satir(metin, tur); if (satirlar.size > 1500) satirlar.removeRange(0, 300) }

    fun baslat(scope: CoroutineScope, d: Cihaz, sil: Boolean) {
        val y = yerel; val s = secim
        if (y == null && s == null) return
        calisiyor = true; iptal = false; sonuc = null; satirlar.clear(); ham.clear(); hedef = d
        ekle("İşlem başladı: ${d.ad} · " + if (sil) "Geri yükleme (her şey silinecek)" else "Güncelleme (veriler korunacak)", Ceviri.Tur.BILGI)
        scope.launch {
            Yazilim.mesgul = true
            try {
                val f = if (y != null) { ekle("Bilgisayardaki dosya kullanılıyor: ${y.dosya.name} (iOS ${y.surum})", Ceviri.Tur.BILGI); y.dosya }
                else {
                    if (Yazilim.hazir(s!!)) ekle("iOS ${s.surum} daha önce indirilmiş, tekrar indirilmeyecek", Ceviri.Tur.BILGI)
                    else ekle("iOS ${s.surum} Apple'ın sunucusundan indiriliyor (%.1f GB)".format(s.boyut / 1e9), Ceviri.Tur.ADIM)
                    adim = "Yazılım indiriliyor"
                    val file = withContext(Dispatchers.IO) { Yazilim.indir(s, { a, b -> ilerleme = if (b > 0) a.toFloat() / b else null; adim = "İndiriliyor: %.1f / %.1f GB".format(a / 1e9, b / 1e9) }) { iptal } }
                    ekle("İndirme tamamlandı ve dosya doğrulandı (SHA-1)", Ceviri.Tur.BASARI)
                    file
                }
                adim = "Yükleme başlıyor"; ilerleme = null
                val normal = d.durum == Cihaz.Durum.HAZIR
                val p = Yazilim.yukle(f, sil, if (normal) d.id else null, if (!normal) d.id.removePrefix("ecid:").takeIf { it.isNotBlank() } else null) { line ->
                    synchronized(ham) { ham += line; if (ham.size > 3000) ham.subList(0, 500).clear() }
                    Yazilim.adimCoz(line)?.yuzde?.let { ilerleme = (it / 100).toFloat() }
                    Ceviri.ilerlemeAdi(line)?.let { adim = it }
                    // Çevrilemeyen satırlar Türkçe kayda girmez (ham kayıtta durur)
                    Ceviri.cevir(line)?.takeIf { it.tur != Ceviri.Tur.AYRINTI }?.let { t ->
                        // Aynı satır art arda gelirse tekrar yazılmaz
                        if (satirlar.lastOrNull()?.second?.metin != t.metin) ekle(t.metin, t.tur)
                        if (t.tur == Ceviri.Tur.ADIM || t.tur == Ceviri.Tur.BASARI) { adim = t.metin; if (!line.contains('%')) ilerleme = null }
                    }
                }
                surec = p
                val kodu = withContext(Dispatchers.IO) { p.waitFor() }
                sonuc = if (kodu == 0) true to "Yükleme tamamlandı. Telefon yeniden başlıyor; kurulum ekranı gelene kadar kabloyu çıkarmayın."
                else false to Yazilim.hataAciklama(synchronized(ham) { ham.joinToString("\n") }) + " (kod $kodu)"
                ekle(sonuc!!.second, if (kodu == 0) Ceviri.Tur.BASARI else Ceviri.Tur.HATA)
            } catch (e: Exception) {
                sonuc = false to (e.message ?: "Hata"); ekle(sonuc!!.second, Ceviri.Tur.HATA)
            } finally {
                Yazilim.mesgul = false
            }
            calisiyor = false; surec = null; ilerleme = null; adim = ""
        }
    }
}

/** Sol sütun: model, sürüm seçimi (Apple'dan ya da bilgisayardan), kurtarma modu, yükleme düğmeleri */
@Composable
fun YazilimSol(st: YazilimDurum, cihaz: Cihaz?, okuyucu: (Cihaz) -> Cihaz) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var mesaj by remember { mutableStateOf("") }
    var onay by remember { mutableStateOf<Boolean?>(null) }
    var dfu by remember { mutableStateOf(false) }
    val iphone = cihaz?.tur == Cihaz.Tur.IPHONE
    // Model kodu: kurtarma modunda listeden, normal modda bilgi okunarak
    LaunchedEffect(cihaz?.id) {
        if (cihaz == null || !iphone || st.calisiyor) return@LaunchedEffect
        val k = cihaz.kod.ifBlank { if (cihaz.durum == Cihaz.Durum.HAZIR) withContext(Dispatchers.IO) { runCatching { okuyucu(cihaz).kod }.getOrDefault("") } else "" }
        if (k.isNotBlank() && k != st.kod) {
            st.kod = k; st.surumler = emptyList(); st.secim = null; st.listeHata = ""
            if (st.yerel?.uyar(k) == false) st.yerel = null
            val r = withContext(Dispatchers.IO) { runCatching { Yazilim.imzali(k) } }
            r.onSuccess { st.surumler = it; st.secim = it.firstOrNull() }.onFailure { st.listeHata = it.message ?: "Sürüm listesi alınamadı" }
        }
    }
    Spacer(Modifier.height(4.dp))
    if (!iphone && !st.calisiyor) { AppCard { Text("Yazılım yükleme yalnızca iPhone için. Telefonu kabloyla bağlayın; açılmıyorsa kurtarma ya da DFU moduna alın.", color = c.mut, fontSize = 13.sp); TextButton({ dfu = !dfu }) { Text("DFU moduna nasıl alınır?") } } }
    if (cihaz != null && iphone) AppCard {
        val ad = if (cihaz.model.isBlank() && st.kod.isNotBlank()) IPhone.modelAdi(st.kod) else cihaz.ad
        Text(ad + if (st.kod.isNotBlank() && ad != st.kod) "  (${st.kod})" else "", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (cihaz.durum == Cihaz.Durum.HAZIR) OutlinedButton({ scope.launch { val r = withContext(Dispatchers.IO) { IPhone.kurtarmayaAl(cihaz.id) }; mesaj = if (r.ok) "Kurtarma moduna alındı." else "Kurtarma moduna alınamadı: " + (r.hata + r.cikti).trim().take(150) } }, enabled = !st.calisiyor) { Text("Kurtarma moduna al") }
            if (cihaz.durum == Cihaz.Durum.KURTARMA) OutlinedButton({ scope.launch { val r = withContext(Dispatchers.IO) { IPhone.kurtarmadanCik() }; mesaj = if (r.ok) "Normal açılış başlatıldı." else "Çıkılamadı: " + (r.hata + r.cikti).trim().take(150) } }, enabled = !st.calisiyor) { Text("Kurtarmadan çık") }
            TextButton({ dfu = !dfu }) { Text("DFU talimatı") }
        }
    }
    if (dfu) AppCard { Text(Yazilim.dfuTalimati(st.kod.ifBlank { cihaz?.kod.orEmpty() }), color = c.mut, fontSize = 13.sp) }
    if (mesaj.isNotBlank()) Text(mesaj, color = c.mut, fontSize = 13.sp)
    if ((cihaz != null && iphone) || st.calisiyor) AppCard {
        Text("Apple'ın imzaladığı sürümler", fontWeight = FontWeight.SemiBold)
        when {
            st.surumler.isNotEmpty() -> st.surumler.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(st.yerel == null && st.secim == s, { st.secim = s; st.yerel = null }, enabled = !st.calisiyor)
                    Text("iOS ${s.surum} (${s.yapi}) · %.1f GB".format(s.boyut / 1e9) + if (Yazilim.hazir(s)) " · indirildi" else "", fontSize = 14.sp)
                }
            }
            st.listeHata.isNotBlank() -> Text("Sürüm listesi alınamadı (${st.listeHata}). Bilgisayardaki dosyayı seçebilirsiniz.", color = c.mut, fontSize = 13.sp)
            st.kod.isBlank() -> Text("Model okunuyor…", color = c.mut, fontSize = 13.sp)
            else -> Text("Liste alınıyor…", color = c.mut, fontSize = 13.sp)
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = c.line)
        Text("Bilgisayardaki dosya", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(st.yerel != null, null, enabled = st.yerel != null && !st.calisiyor)
            Text(st.yerel?.let { "iOS ${it.surum} (${it.yapi})\n${it.dosya.name}" } ?: "Seçilmedi", Modifier.weight(1f), fontSize = 14.sp)
        }
        Row {
            OutlinedButton({
                val f = dosyaSec("iPhone yazılımı seçin (.ipsw)", coklu = false, uzanti = "ipsw").firstOrNull() ?: return@OutlinedButton
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { Yazilim.yerelOku(f) } }
                    r.onSuccess { y ->
                        if (!y.uyar(st.kod)) { mesaj = "Bu dosya ${IPhone.modelAdi(st.kod)} için değil (${y.modeller.joinToString { IPhone.modelAdi(it) }})."; return@onSuccess }
                        st.yerel = y; mesaj = ""
                    }.onFailure { mesaj = it.message ?: "Dosya okunamadı" }
                }
            }, enabled = !st.calisiyor) { Text("Dosya seç (.ipsw)") }
            if (st.yerel != null) TextButton({ st.yerel = null }, enabled = !st.calisiyor) { Text("Kaldır") }
        }
        Text("Apple'ın imzalamadığı eski bir sürüm seçilirse yükleme imza adımında durur; telefona bir şey olmaz.", color = c.mut, fontSize = 12.sp)
        val hazir = (st.yerel != null || st.secim != null) && cihaz != null && iphone
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button({ onay = false }, Modifier.fillMaxWidth(), enabled = !st.calisiyor && hazir && cihaz?.durum == Cihaz.Durum.HAZIR) { Text("Güncelle (veriler kalır)") }
            Button({ onay = true }, Modifier.fillMaxWidth(), enabled = !st.calisiyor && hazir, colors = ButtonDefaults.buttonColors(containerColor = c.out)) { Text("Geri yükle (her şey silinir)") }
            if (st.calisiyor) OutlinedButton({ st.iptal = true; st.surec?.destroy(); st.ekle("Kullanıcı işlemi durdurdu", Ceviri.Tur.UYARI) }, Modifier.fillMaxWidth()) { Text("Durdur") }
        }
    }
    onay?.let { sil ->
        val v = st.yerel?.surum ?: st.secim?.surum
        AlertDialog({ onay = null },
            title = { Text(if (sil) "Telefondaki her şey silinsin mi?" else "Yazılım güncellensin mi?") },
            text = { Text(if (sil) "iOS $v temiz olarak yüklenecek. Telefondaki bütün fotoğraflar, uygulamalar ve veriler kalıcı olarak silinir. Bul (Find My) açıksa telefon kurulumda iCloud şifresi ister." else "iOS $v veriler silinmeden yüklenecek. Yine de önemli veriler için müşteriden yedek almasını isteyin.") },
            confirmButton = { TextButton({ onay = null; cihaz?.let { st.baslat(scope, it, sil) } }) { Text(if (sil) "Sil ve yükle" else "Güncelle", color = if (sil) c.out else c.acc) } },
            dismissButton = { TextButton({ onay = null }) { Text("Vazgeç") } })
    }
}

/** Sağ: anlık Türkçe işlem akışı */
@Composable
fun YazilimSag(st: YazilimDurum) {
    val c = LocalColors.current
    val liste = rememberLazyListState()
    LaunchedEffect(st.satirlar.size) { if (st.satirlar.isNotEmpty()) liste.animateScrollToItem(st.satirlar.lastIndex) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(when { st.calisiyor -> st.adim.ifBlank { "Çalışıyor…" }; st.sonuc?.first == true -> "Tamamlandı"; st.sonuc != null -> "İşlem başarısız"; else -> "Yapılan işlemler burada anlık olarak görünecek" },
                    Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = when { st.sonuc?.first == false && !st.calisiyor -> c.out; st.sonuc?.first == true -> c.inc; else -> c.ink })
                st.ilerleme?.let { Text("%%%.0f".format(it * 100), color = c.mut) }
            }
            if (st.calisiyor) {
                val p = st.ilerleme
                if (p != null) LinearProgressIndicator({ p }, Modifier.fillMaxWidth().padding(top = 8.dp)) else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                Text("Bitene kadar kabloyu çıkarmayın ve bilgisayarı uyku moduna almayın. Telefon birkaç kez yeniden başlayabilir.", color = c.out, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            st.sonuc?.let { (ok, t) -> if (!st.calisiyor) Text(t, color = if (ok) c.inc else c.out, modifier = Modifier.padding(top = 6.dp)) }
        }
        AppCard(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("İşlem kaydı", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton({ st.hamGoster = !st.hamGoster }) { Text(if (st.hamGoster) "Türkçe kayıt" else "Ham kayıt (İngilizce)") }
            }
            if (st.hamGoster) SelectionContainer {
                LazyColumn(Modifier.fillMaxSize()) { itemsIndexed(synchronized(st.ham) { st.ham.toList() }) { _, l -> Text(l, fontFamily = FontFamily.Monospace, fontSize = 11.sp) } }
            } else if (st.satirlar.isEmpty()) Text("Soldan sürümü seçip Güncelle ya da Geri yükle'ye basın.", color = c.mut)
            else SelectionContainer {
                LazyColumn(Modifier.fillMaxSize(), state = liste, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    itemsIndexed(st.satirlar) { _, (zaman, s) ->
                        val renk = when (s.tur) { Ceviri.Tur.HATA -> c.out; Ceviri.Tur.BASARI -> c.inc; Ceviri.Tur.UYARI -> Color(0xFFB26A00); Ceviri.Tur.AYRINTI -> c.mut; else -> c.ink }
                        val isaret = when (s.tur) { Ceviri.Tur.HATA -> "✗"; Ceviri.Tur.BASARI -> "✓"; Ceviri.Tur.UYARI -> "!"; Ceviri.Tur.ADIM -> "›"; else -> "·" }
                        Row {
                            Text(zaman, color = c.mut, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(70.dp))
                            Text(isaret, color = renk, fontWeight = FontWeight.Bold, modifier = Modifier.width(16.dp))
                            Text(s.metin, color = renk, fontSize = if (s.tur == Ceviri.Tur.AYRINTI) 12.sp else 14.sp,
                                fontWeight = if (s.tur == Ceviri.Tur.ADIM || s.tur == Ceviri.Tur.HATA) FontWeight.Medium else FontWeight.Normal)
                        }
                    }
                }
            }
        }
    }
}
