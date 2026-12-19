package com.cepatolyesi.app.cihaz

import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.Icons
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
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
/** Aktivasyon Kilidi: Apple hesabı formu; cevap null ise vazgeçildi */
class IcloudIstek(val alanlar: List<Kurulum.Alan>, val hata: String?, val cevap: kotlinx.coroutines.CompletableDeferred<Map<String, String>?>)

class YazilimDurum {
    // Kendi yaşam döngüsü olan scope: kullanıcı bölümler arasında geçince (ekran yeniden çizilince) işlem yarıda kesilmez
    private val isScope = kotlinx.coroutines.CoroutineScope(Dispatchers.Main + kotlinx.coroutines.SupervisorJob())
    var icloud by mutableStateOf<IcloudIstek?>(null)
    var kod by mutableStateOf("")
    var surumler by mutableStateOf<List<Yazilim.Surum>>(emptyList())
    var secim by mutableStateOf<Yazilim.Surum?>(null)
    var yerel by mutableStateOf<Yazilim.Yerel?>(null)
    var listeHata by mutableStateOf("")
    var calisiyor by mutableStateOf(false)
    var iptal = false
    var surec: Process? = null
    var ilerleme by mutableStateOf<Float?>(null)        // genel ilerleme (üstteki çubuk)
    var adimYuzde by mutableStateOf<Float?>(null)       // o anki adımın kendi yüzdesi (bilgi olarak)
    // Genel çubukta paylar: indirme (gerekirse), yükleme, yükleme sonrası (aktivasyon/atlama)
    private var yA = 0.0; private var yB = 1.0
    private fun genel(x: Double) { ilerleme = (yA + (yB - yA) * x).toFloat().coerceIn(0f, 1f) }
    var adim by mutableStateOf("")
    var sonuc by mutableStateOf<Pair<Boolean, String>?>(null)   // (başarılı mı, açıklama)
    val satirlar = mutableStateListOf<Pair<String, Ceviri.Satir>>()
    val ham = mutableListOf<String>()
    var hamGoster by mutableStateOf(false)
    var hedef by mutableStateOf<Cihaz?>(null)

    private val saat = SimpleDateFormat("HH:mm:ss")
    /** Kayda satır ekler. Arka plandan (yükleme aracının çıktısı) çağrılsa da liste yalnızca arayüz iş parçacığında değişir;
     *  yoksa ekran listeyi çizerken boyutu değişip "Index 8, size 8" hatası çıkar. tekrarsiz: son satırla aynıysa eklenmez */
    fun ekle(metin: String, tur: Ceviri.Tur, tekrarsiz: Boolean = false) {
        val z = saat.format(Date())
        val f = Runnable {
            if (!(tekrarsiz && satirlar.lastOrNull()?.second?.metin == metin)) {
                satirlar += z to Ceviri.Satir(metin, tur)
                if (satirlar.size > 1500) satirlar.removeRange(0, 300)
            }
        }
        if (java.awt.EventQueue.isDispatchThread()) f.run() else java.awt.EventQueue.invokeLater(f)
    }

    /** Aktivasyon ve kurulum ekranlarını atlama (yükleme sonrası ya da elle) */
    /** İş bitince: ses ve ekranda bildirim */
    private fun bitti(ok: Boolean, baslik: String, metin: String) {
        if (Kurulum.sesli) Ses.cal(ok)
        Bildirim.goster(ok, baslik, metin.take(240))
    }

    /** Başarılıysa true */
    suspend fun kurulumAdimlari(udid: String, aktiveEt: Boolean, atlaEt: Boolean, bekleDk: Int = 8): Boolean {
        var aktif = false
        // Telefon tamamen açılana kadar beklenir (yüklemeden hemen sonra servisler birkaç dakika hazır olmayabilir)
        if (!iptal) {
            adim = "Telefonun tamamen açılması bekleniyor"
            ekle("Telefonun tamamen açılması bekleniyor (birkaç dakika sürebilir)", Ceviri.Tur.ADIM)
            val hazir = withContext(Dispatchers.IO) {
                Kurulum.hazirBekle(udid, bekleDk, takildi = {
                    java.awt.EventQueue.invokeLater {
                        ekle("Telefon bağlantı vermiyor: kabloyu telefondan çıkarıp tekrar takın. Takınca işlem kendiliğinden devam eder.", Ceviri.Tur.UYARI)
                        adim = "Kabloyu çıkarıp tekrar takın"
                    }
                    if (Kurulum.sesli) Ses.cal(false)
                    Bildirim.windows("Kabloyu çıkarıp tekrar takın", "Telefon bağlantı vermiyor. Kabloyu çıkarıp takınca aktivasyon ve kurulum kendiliğinden devam eder.")
                }) { iptal }
            }
            ekle(if (hazir) "Telefon hazır" else "Telefon $bekleDk dakikada hazır olmadı; yine de deneniyor", if (hazir) Ceviri.Tur.BASARI else Ceviri.Tur.UYARI)
        }
        if (aktiveEt) {
            adim = "Aktivasyon"; genel(0.45)
            val durum = withContext(Dispatchers.IO) { Kurulum.aktifMi(udid) }
            if (durum == true) { ekle("Telefon zaten aktive edilmiş", Ceviri.Tur.BASARI); aktif = true }
            else {
                // Önce eşleşme: telefon silindiyse bilgisayardaki eski kayıt geçersizdir, silinip yeniden eşleşilir
                adim = "Telefonla eşleşiliyor"
                val e0 = withContext(Dispatchers.IO) { Kurulum.esles(udid) }
                ekle(e0.mesaj, if (e0.ok) Ceviri.Tur.BASARI else Ceviri.Tur.UYARI)
                ekle("Telefon Apple'ın sunucusundan aktive ediliyor", Ceviri.Tur.ADIM); adim = "Aktive ediliyor"
                var c = withContext(Dispatchers.IO) { Kurulum.aktive(udid) }
                // Telefon henüz hazır değilse (lockdownd yok) daha uzun ve daha çok denenir; diğer hatalarda 2 kez
                var deneme = 1
                while (c.sonuc == Kurulum.Sonuc.HATA && !iptal && (if (c.bekle) deneme < 10 else deneme < 3)) {
                    ekle(c.mesaj + " · tekrar deneniyor (${deneme})", Ceviri.Tur.UYARI)
                    adim = if (c.bekle) "Telefonun hazır olması bekleniyor" else "Aktivasyon tekrar deneniyor"
                    kotlinx.coroutines.delay(if (c.bekle) 8_000L else 15_000L)
                    if (iptal) break
                    // Bağlantı yoksa eşleşme yenilenir; sonucu (değiştiyse) kayda yazılır
                    if (c.bekle) {
                        val e = withContext(Dispatchers.IO) { Kurulum.esles(udid) }
                        if (satirlar.lastOrNull()?.second?.metin != e.mesaj) ekle(e.mesaj, if (e.ok) Ceviri.Tur.BASARI else Ceviri.Tur.UYARI)
                    }
                    c = withContext(Dispatchers.IO) { Kurulum.aktive(udid) }; deneme++
                }
                if (c.bekle) ekle("Telefonla bağlantı kurulamadı. Kabloyu çıkarıp takın ve 'Şimdi aktive et'e tekrar basın.", Ceviri.Tur.HATA)
                if (c.sonuc == Kurulum.Sonuc.HATA && !iptal) {
                    adim = "Tanılama kaydı hazırlanıyor"; ekle("Ayrıntılı tanılama kaydı hazırlanıyor (1-2 dakika)", Ceviri.Tur.ADIM)
                    val f = withContext(Dispatchers.IO) { Kurulum.tani(udid) }
                    if (f != null && f.readText().contains("Successfully activated")) c = Kurulum.Cevap(Kurulum.Sonuc.TAMAM, "Telefon aktive edildi")
                    else if (f != null) ekle("Tanılama kaydı masaüstüne kaydedildi: ${f.name} · bu dosyayı gönderin", Ceviri.Tur.UYARI)
                }
                // Aktivasyon Kilidi: sahibinin Apple hesabı ve şifresi sorulur
                var icloudDeneme = 0
                while (c.sonuc == Kurulum.Sonuc.KILITLI && c.alanlar.isNotEmpty() && !iptal && icloudDeneme < 5) {
                    ekle(c.mesaj, Ceviri.Tur.UYARI)
                    val istek = IcloudIstek(c.alanlar, if (c.yanlis) c.mesaj else null, kotlinx.coroutines.CompletableDeferred())
                    icloud = istek; adim = "Apple hesabı bilgisi bekleniyor"
                    if (icloudDeneme == 0) { if (Kurulum.sesli) Ses.cal(false); Bildirim.windows("Apple hesabı gerekiyor", "Telefonda Aktivasyon Kilidi açık. Programda Apple hesabı ve şifreyi girin.") }
                    val v = istek.cevap.await(); icloud = null
                    if (v == null) { ekle("Apple hesabı girişinden vazgeçildi", Ceviri.Tur.UYARI); break }
                    ekle("Apple hesabıyla aktivasyon deneniyor", Ceviri.Tur.ADIM); adim = "Apple hesabıyla aktive ediliyor"
                    c = withContext(Dispatchers.IO) { Kurulum.aktive(udid, v) }
                    icloudDeneme++
                }
                aktif = c.sonuc == Kurulum.Sonuc.TAMAM || c.sonuc == Kurulum.Sonuc.ZATEN
                ekle(c.mesaj, if (aktif) Ceviri.Tur.BASARI else Ceviri.Tur.HATA)
                if (!aktif && !atlaEt) return false
                if (c.sonuc == Kurulum.Sonuc.KILITLI) { if (atlaEt) ekle("Kilit açılmadan kurulum ekranları atlanamaz", Ceviri.Tur.UYARI); return false }
            }
        } else aktif = withContext(Dispatchers.IO) { Kurulum.aktifMi(udid) } != false
        genel(if (atlaEt) 0.7 else 1.0)
        if (atlaEt && !iptal) {
            adim = "Kurulum ekranları"; genel(0.75)
            if (!aktif) { ekle("Telefon aktive edilmeden kurulum ekranları atlanamaz", Ceviri.Tur.UYARI); return false }
            if (withContext(Dispatchers.IO) { Kurulum.kurulumBittiMi(udid) } == true) {
                ekle("Telefonun kurulumu zaten tamamlanmış; ekranları atlamak için telefon sıfırlanmış (Merhaba ekranında) olmalı", Ceviri.Tur.UYARI); return false
            }
            val ekranlar = Kurulum.secili
            ekle("${ekranlar.size} kurulum ekranı atlanacak şekilde ayarlanıyor", Ceviri.Tur.ADIM)
            var c = withContext(Dispatchers.IO) { Kurulum.atla(udid, ekranlar) }
            // Telefon ayarı reddetmediyse (zaman aşımı, bağlantı) birkaç kez daha denenir
            var deneme = 1
            while (c.sonuc != Kurulum.Sonuc.TAMAM && !c.mesaj.contains("kabul etmedi") && deneme < 5 && !iptal) {
                ekle(c.mesaj + " · tekrar deneniyor ($deneme)", Ceviri.Tur.UYARI)
                kotlinx.coroutines.delay(12_000L)
                withContext(Dispatchers.IO) { Kurulum.hazirBekle(udid, dk = 2) { iptal } }
                c = withContext(Dispatchers.IO) { Kurulum.atla(udid, ekranlar) }; deneme++
            }
            ekle(c.mesaj, if (c.sonuc == Kurulum.Sonuc.TAMAM) Ceviri.Tur.BASARI else Ceviri.Tur.HATA)
            if (c.sonuc == Kurulum.Sonuc.TAMAM) {
                genel(1.0)
                // Yeniden başlatmaya gerek yok: Kurulum Yardımcısı ayarı akış başlarken okur
                ekle("Telefonda Merhaba ekranını kaydırıp devam edin; seçilen ekranlar sorulmayacak. (Yine de sorulursa telefonu bir kez kapatıp açın.)", Ceviri.Tur.BILGI)
            } else return false
        }
        return !iptal
    }

    /** Bağlı telefonda elle: aktive et ve/veya kurulumu atla */
    fun kurulumBaslat(scope: CoroutineScope, d: Cihaz, aktiveEt: Boolean, atlaEt: Boolean) {
        calisiyor = true; iptal = false; sonuc = null; hedef = d; yA = 0.0; yB = 1.0; ilerleme = 0f; adimYuzde = null
        ekle(if (aktiveEt && atlaEt) "Aktivasyon ve kurulum atlama başladı: ${d.ad}" else if (aktiveEt) "Aktivasyon başladı: ${d.ad}" else "Kurulum ekranlarını atlama başladı: ${d.ad}", Ceviri.Tur.BILGI)
        isScope.launch {
            Yazilim.mesgul = true
            var ok = true
            try { ok = kurulumAdimlari(d.id, aktiveEt, atlaEt, bekleDk = 1) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { ok = false; ekle(e.message ?: "Hata", Ceviri.Tur.HATA) }
            finally { Yazilim.mesgul = false }
            val sonMesaj = satirlar.lastOrNull()?.second?.metin ?: ""
            // Kurulum atlama olmadıysa ayrıntılı tanılama kaydı (aktivasyon hatasında zaten hazırlanır)
            if (!ok && !iptal && atlaEt && !sonMesaj.startsWith("Tanılama kaydı")) {
                adim = "Tanılama kaydı hazırlanıyor"; ekle("Ayrıntılı tanılama kaydı hazırlanıyor", Ceviri.Tur.ADIM)
                val f = withContext(Dispatchers.IO) { Kurulum.tani(d.id, atla = true) }
                if (f != null) ekle("Tanılama kaydı masaüstüne kaydedildi: ${f.name} · bu dosyayı gönderin", Ceviri.Tur.UYARI)
            }
            if (!iptal) bitti(ok, if (ok) "İşlem tamamlandı" else "İşlem tamamlanamadı", "${d.ad}: $sonMesaj")
            calisiyor = false; ilerleme = null; adimYuzde = null; adim = ""
        }
    }

    fun baslat(scope: CoroutineScope, d: Cihaz, sil: Boolean) {
        val y = yerel; val s = secim
        if (y == null && s == null) return
        calisiyor = true; iptal = false; sonuc = null; satirlar.clear(); synchronized(ham) { ham.clear() }; hedef = d
        val indirilecek = y == null && s != null && !Yazilim.hazir(s)
        val sonrasi = Kurulum.otoAktive || (sil && Kurulum.otoAtla)
        // Pay: indirme %30, yükleme kalan, yükleme sonrası %8
        val iSon = if (sonrasi) 0.92 else 1.0
        yA = 0.0; yB = if (indirilecek) 0.30 else 0.0; ilerleme = 0f; adimYuzde = null
        ekle("İşlem başladı: ${d.ad} · " + if (sil) "Geri yükleme (her şey silinecek)" else "Güncelleme (veriler korunacak)", Ceviri.Tur.BILGI)
        isScope.launch {
            Yazilim.mesgul = true
            var sonrasiHata = false
            try {
                val f = if (y != null) { ekle("Bilgisayardaki dosya kullanılıyor: ${y.dosya.name} (iOS ${y.surum})", Ceviri.Tur.BILGI); y.dosya }
                else {
                    if (Yazilim.hazir(s!!)) ekle("iOS ${s.surum} daha önce indirilmiş, tekrar indirilmeyecek", Ceviri.Tur.BILGI)
                    else ekle("iOS ${s.surum} Apple'ın sunucusundan indiriliyor (%.1f GB)".format(s.boyut / 1e9), Ceviri.Tur.ADIM)
                    adim = "Yazılım indiriliyor"
                    val file = withContext(Dispatchers.IO) { Yazilim.indir(s, { a, b -> if (b > 0) { adimYuzde = a.toFloat() / b; genel(a.toDouble() / b) }; adim = "İndiriliyor: %.1f / %.1f GB".format(a / 1e9, b / 1e9) }) { iptal } }
                    ekle("İndirme tamamlandı ve dosya doğrulandı (SHA-1)", Ceviri.Tur.BASARI)
                    file
                }
                adim = "Yükleme başlıyor"; adimYuzde = null
                yA = if (indirilecek) 0.30 else 0.0; yB = iSon; genel(0.0)
                val gi = GenelIlerleme()
                val normal = d.durum == Cihaz.Durum.HAZIR
                val p = Yazilim.yukle(f, sil, if (normal) d.id else null, if (!normal) d.id.removePrefix("ecid:").takeIf { it.isNotBlank() } else null) { line ->
                    synchronized(ham) { ham += line; if (ham.size > 3000) ham.subList(0, 500).clear() }
                    Yazilim.adimCoz(line)?.yuzde?.let { adimYuzde = (it / 100).toFloat() }
                    genel(gi.satir(line))
                    Ceviri.ilerlemeAdi(line)?.let { adim = it }
                    // Çevrilemeyen satırlar Türkçe kayda girmez (ham kayıtta durur)
                    Ceviri.cevir(line)?.takeIf { it.tur != Ceviri.Tur.AYRINTI }?.let { t ->
                        // Aynı satır art arda gelirse tekrar yazılmaz
                        ekle(t.metin, t.tur, tekrarsiz = true)
                        if (t.tur == Ceviri.Tur.ADIM || t.tur == Ceviri.Tur.BASARI) { adim = t.metin; if (!line.contains('%')) adimYuzde = null }
                    }
                }
                surec = p
                val kodu = withContext(Dispatchers.IO) { p.waitFor() }
                if (kodu == 0) { yA = 0.0; yB = 1.0; genel(iSon); adimYuzde = null }
                sonuc = if (kodu == 0) true to "Yükleme tamamlandı. Telefon yeniden başlıyor; kurulum ekranı gelene kadar kabloyu çıkarmayın."
                else false to Yazilim.hataAciklama(synchronized(ham) { ham.joinToString("\n") }) + " (kod $kodu)"
                ekle(sonuc!!.second, if (kodu == 0) Ceviri.Tur.BASARI else Ceviri.Tur.HATA)
                // Yükleme başarılıysa: telefon açılınca aktivasyon ve kurulum ekranlarını atlama
                val akt = Kurulum.otoAktive; val atl = sil && Kurulum.otoAtla
                if (kodu == 0 && !iptal && (akt || atl)) {
                    ekle("Telefonun açılması bekleniyor (birkaç dakika sürebilir)", Ceviri.Tur.ADIM)
                    yA = iSon; yB = 1.0; genel(0.0)
                    adim = "Telefonun açılması bekleniyor"
                    val t = withContext(Dispatchers.IO) { Kurulum.bekle { iptal } }
                    if (t == null) sonrasiHata = true
                    if (t == null) ekle("Telefon normal modda görünmedi. Açıldıktan sonra soldaki 'Şimdi aktive et' / 'Kurulumu atla' düğmelerini kullanabilirsiniz.", Ceviri.Tur.UYARI)
                    else {
                        ekle("Telefon açıldı", Ceviri.Tur.BASARI); genel(0.35)
                        withContext(Dispatchers.IO) { Thread.sleep(15_000) }   // servislerin hazır olması için
                        if (!kurulumAdimlari(t.id, akt, atl)) sonrasiHata = true
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e
            } catch (e: Exception) {
                sonuc = false to (e.message ?: "Hata"); ekle(sonuc!!.second, Ceviri.Tur.HATA)
            } finally {
                Yazilim.mesgul = false
            }
            calisiyor = false; surec = null; ilerleme = null; adimYuzde = null; adim = ""
            // Bitti sesi (kullanıcı durdurduysa çalmaz)
            if (!iptal) {
                val ok = sonuc?.first == true && !sonrasiHata
                bitti(ok, when { ok -> "Yazılım yükleme tamamlandı"; sonuc?.first == true -> "Yükleme tamamlandı, sonraki adımda sorun var"; else -> "Yazılım yüklenemedi" },
                    "${d.ad}: " + (satirlar.lastOrNull()?.second?.metin ?: sonuc?.second.orEmpty()))
            }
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
        // Bilgisayardaki dosya: başlığa dokununca açılır (dosya seçiliyse açık gelir)
        var dosyaAcik by remember { mutableStateOf(false) }
        val acik = dosyaAcik || st.yerel != null || st.listeHata.isNotBlank()
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { dosyaAcik = !acik }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Bilgisayardaki dosyadan yükle", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            st.yerel?.let { Text("iOS ${it.surum}", color = c.acc, fontSize = 13.sp, modifier = Modifier.padding(end = 6.dp)) }
            Icon(if (acik) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, if (acik) "Kapat" else "Aç", tint = c.mut)
        }
        if (acik) Column {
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
        }
        Text("Apple'ın imzalamadığı eski bir sürüm seçilirse yükleme imza adımında durur; telefona bir şey olmaz.", color = c.mut, fontSize = 12.sp)
        val hazir = (st.yerel != null || st.secim != null) && cihaz != null && iphone
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Button({ onay = false }, Modifier.fillMaxWidth(), enabled = !st.calisiyor && hazir && cihaz?.durum == Cihaz.Durum.HAZIR) { Text("Güncelle (veriler kalır)") }
            Button({ onay = true }, Modifier.fillMaxWidth(), enabled = !st.calisiyor && hazir, colors = ButtonDefaults.buttonColors(containerColor = c.out)) { Text("Geri yükle (her şey silinir)") }
            if (st.calisiyor) OutlinedButton({ if (!st.iptal) { st.iptal = true; st.surec?.destroy(); st.icloud?.cevap?.complete(null); st.ekle("Durduruluyor…", Ceviri.Tur.UYARI) } }, Modifier.fillMaxWidth(), enabled = !st.iptal) { Text("Durdur") }
        }
    }
    if ((cihaz != null && iphone) || st.calisiyor) KurulumKarti(st, cihaz)
    st.icloud?.let { IcloudPenceresi(it) }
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
                if (st.calisiyor) st.ilerleme?.let { Text("Genel %%%.0f".format(it * 100), color = c.acc, fontWeight = FontWeight.SemiBold) }
            }
            if (st.calisiyor) {
                val p = st.ilerleme
                if (p != null) LinearProgressIndicator({ p }, Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp)) else LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp).height(8.dp))
                st.adimYuzde?.let { Text("Bu adım: %%%.0f".format(it * 100), color = c.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }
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

/** Yükleme sonrası otomatik aktivasyon / kurulum ekranlarını atlama seçenekleri ve elle çalıştırma */
@Composable
fun KurulumKarti(st: YazilimDurum, cihaz: Cihaz?) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var akt by remember { mutableStateOf(Kurulum.otoAktive) }
    var atl by remember { mutableStateOf(Kurulum.otoAtla) }
    var secili by remember { mutableStateOf(Kurulum.secili) }
    var liste by remember { mutableStateOf(false) }
    AppCard {
        Text("Yüklemeden sonra", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(akt, { akt = it; Kurulum.otoAktive = it })
            Text("Otomatik aktive et", fontSize = 14.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(atl, { atl = it; Kurulum.otoAtla = it })
            Text("Kurulum ekranlarını atla (geri yüklemede)", fontSize = 14.sp)
        }
        var ses by remember { mutableStateOf(Kurulum.sesli) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(ses, { ses = it; Kurulum.sesli = it })
            Text("Bitince sesli uyar", fontSize = 14.sp, modifier = Modifier.weight(1f))
            TextButton({ if (ses) Ses.cal(true); Bildirim.goster(true, "Deneme bildirimi", "Yükleme bitince bu bildirim ve ses gelecek.") }) { Text("Dene", fontSize = 13.sp) }
        }
        TextButton({ liste = !liste }) { Text("Atlanacak ekranlar (${secili.size}/${Kurulum.EKRANLAR.size})") }
        if (liste) {
            Row {
                TextButton({ secili = Kurulum.EKRANLAR.keys.toSet(); Kurulum.secili = secili }) { Text("Hepsi") }
                TextButton({ secili = emptySet(); Kurulum.secili = secili }) { Text("Hiçbiri") }
            }
            Kurulum.EKRANLAR.forEach { (k, ad) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(k in secili, { secili = if (it) secili + k else secili - k; Kurulum.secili = secili }, Modifier.size(34.dp))
                    Text(ad, fontSize = 13.sp)
                }
            }
        }
        Text("Aktivasyon Apple'ın sunucusuyla yapılır; iCloud (Aktivasyon) kilidi açıksa sahibinin Apple hesabı ve şifresi sorulur. Dil ve bölge ekranları her zaman sorulabilir.", color = c.mut, fontSize = 12.sp)
        val hazir = cihaz != null && cihaz.tur == Cihaz.Tur.IPHONE && cihaz.durum == Cihaz.Durum.HAZIR && !st.calisiyor
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton({ cihaz?.let { st.kurulumBaslat(scope, it, aktiveEt = true, atlaEt = false) } }, Modifier.weight(1f), enabled = hazir) { Text("Şimdi aktive et", fontSize = 13.sp) }
            OutlinedButton({ cihaz?.let { st.kurulumBaslat(scope, it, aktiveEt = true, atlaEt = secili.isNotEmpty()) } }, Modifier.weight(1f), enabled = hazir && secili.isNotEmpty()) { Text("Kurulumu atla", fontSize = 13.sp) }
        }
    }
}

/** İş bitince program içinde açılan bildirim penceresi */
@Composable
fun BildirimPenceresi() {
    val b = Bildirim.acik ?: return
    val c = LocalColors.current
    AlertDialog({ Bildirim.acik = null },
        icon = { Text(if (b.first) "✓" else "✗", color = if (b.first) c.inc else c.out, fontSize = 30.sp, fontWeight = FontWeight.Bold) },
        title = { Text(b.second) },
        text = { Text(b.third) },
        confirmButton = { TextButton({ Bildirim.acik = null }) { Text("Tamam") } })
}

/** Aktivasyon Kilidi açık telefonda Apple hesabı ve şifre girişi (bilgiler yalnızca Apple'a gönderilir, kaydedilmez) */
@Composable
fun IcloudPenceresi(istek: IcloudIstek) {
    val c = LocalColors.current
    val degerler = remember(istek) { mutableStateMapOf<String, String>() }
    var goster by remember(istek) { mutableStateOf(false) }
    val dolu = istek.alanlar.all { degerler[it.anahtar].orEmpty().isNotBlank() }
    AlertDialog({ },
        title = { Text("Aktivasyon Kilidi (iCloud)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Bu telefon bir Apple hesabına bağlı. Kilidi açmak için telefonun sahibinin Apple hesabını ve şifresini girin. Bilgiler yalnızca Apple'ın aktivasyon sunucusuna gönderilir, hiçbir yere kaydedilmez.", color = c.mut, fontSize = 13.sp)
                istek.hata?.let { Text(it, color = c.out, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                istek.alanlar.forEach { a ->
                    OutlinedTextField(degerler[a.anahtar].orEmpty(), { degerler[a.anahtar] = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(Kurulum.etiketTr(a)) },
                        visualTransformation = if (a.gizli && !goster) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None)
                }
                if (istek.alanlar.any { it.gizli }) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(goster, { goster = it }); Text("Şifreyi göster", fontSize = 13.sp)
                }
                Text("Sahibi yanınızda değilse: sahibi icloud.com/find adresinden bu cihazı hesabından kaldırırsa, telefon bilgi girmeden aktive olur.", color = c.mut, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton({ istek.cevap.complete(istek.alanlar.associate { it.anahtar to degerler[it.anahtar].orEmpty() }) }, enabled = dolu) { Text("Kilidi aç ve aktive et") } },
        dismissButton = { TextButton({ istek.cevap.complete(null) }) { Text("Vazgeç") } })
}
