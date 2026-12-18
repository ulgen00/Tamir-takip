package com.cepatolyesi.app.cihaz

import org.json.JSONObject
import java.io.File

/**
 * iPhone panic (çökme) kayıtları: telefon kendiliğinden yeniden başladığında iOS "panic-full-....ips" dosyası yazar.
 * İçindeki panicString'e bakılarak arızanın büyük ihtimalle hangi parçadan geldiği tahmin edilir.
 */
object Panic {
    data class Kayit(val dosya: String, val tarih: String, val model: String, val surum: String, val metin: String, val bulgular: List<Bulgu>)
    data class Bulgu(val baslik: String, val parca: String, val aciklama: String, val eslesen: String)
    private class Kural(val baslik: String, val parca: String, val aciklama: String, val re: Regex)
    private fun k(baslik: String, parca: String, aciklama: String, re: String) = Kural(baslik, parca, aciklama, Regex(re, RegexOption.IGNORE_CASE))

    /** Sıra önemli: özel kurallar genel olanlardan önce */
    private val KURALLAR = listOf(
        k("Sensör bulunamadı: mic1", "Alt mikrofon / şarj soketi bordu", "Alt mikrofon (mic1) görünmüyor. Genelde şarj soketi bordu ya da filmi arızalı, takılı değil ya da orijinal değil.", "Missing sensor\\(s\\):[^\\n]*\\bmic1\\b"),
        k("Sensör bulunamadı: mic2", "Üst mikrofon / güç-ses filmi", "Üst mikrofon (mic2) görünmüyor. Çoğu modelde güç tuşu/ses filmi ya da flaş filmi.", "Missing sensor\\(s\\):[^\\n]*\\bmic2\\b"),
        k("Sensör bulunamadı: prs0", "Barometre / ses tuşu filmi", "Barometre (prs0) görünmüyor. Genelde ses tuşları ya da güç tuşu filmi.", "Missing sensor\\(s\\):[^\\n]*\\bprs0\\b"),
        k("Sensör bulunamadı: TG0B / TG0V", "Pil ya da pil konnektörü", "Pil sıcaklık/voltaj sensörü (TG0B/TG0V) okunamıyor. Pil, pil konnektörü ya da pil bağlantı filmi.", "Missing sensor\\(s\\):[^\\n]*\\bTG0[BV]\\b"),
        k("Sensör bulunamadı", "Filmler / sensörler", "Telefon açılışta bazı sensörleri bulamıyor ve yaklaşık 3 dakikada bir yeniden başlıyor. Listede yazan sensörün bağlı olduğu filme bakın.", "Missing sensor\\(s\\)"),
        k("thermalmonitord yanıt vermiyor", "Sensör filmleri / pil", "Isı izleme servisi sensörlerden veri alamadı (çoğu zaman 'missing sensor' ile birlikte). Şarj soketi, güç filmi ya da pil.", "thermalmonitord"),
        k("userspace watchdog", "Yazılım ya da sensör", "Bir sistem servisi takıldı. Yalnızca tek seferse yazılımsal olabilir; tekrarlıyorsa yanında yazan servise bakın.", "userspace watchdog timeout"),
        k("SEP (Secure Enclave) hatası", "İşlemci / Face ID-Touch ID", "Güvenli işlemci (SEP) panic verdi. Face ID/Touch ID parçası değiştirilmişse ya da işlemci bölgesinde sorun varsa görülür.", "\\bSEP\\b[^\\n]*(panic|Panic)|sep_panic|AppleSEP"),
        k("AOP hatası", "Sensör yardımcı işlemcisi / filmler", "Her zaman açık işlemci (AOP) panic verdi. Genelde sensör filmleri (yakınlık, ivme ölçer) ya da ekran filmi.", "\\bAOP\\b|aop panic|AppleSPU"),
        k("Depolama (NAND) hatası", "Depolama (NAND) / anakart", "Depolama denetleyicisi (ANS) yanıt vermiyor. NAND ya da anakart sorunu; yazılım yüklemede de hata verebilir.", "\\bANS2?\\b|AppleANS|NVMe|nand|s3e"),
        k("Modem (baseband) hatası", "Modem / anakart", "Modem (baseband) çöktü. Şebeke yok, IMEI görünmüyor gibi belirtilerle birlikte olur. Anakart (modem bölümü).", "baseband|\\bBB\\b[^\\n]*(crash|reset)|AppleBaseband|bbpanic"),
        k("I2C hattı hatası", "Filmler / anakart I2C hattı", "Bir I2C hattındaki parça yanıt vermiyor. Çoğu zaman kamera, ekran ya da şarj soketi filmi; yazan i2c numarası hangi hatta olduğunu gösterir.", "\\bi2c\\d?\\b|AppleS5L8940XI2C|I2C"),
        k("Kamera hatası", "Kamera modülü / filmi", "Kamera işlemcisi (ISP) panic verdi. Ön ya da arka kamera, ya da kamera filmi.", "\\bISP\\b|AppleH\\d+CamIn|camera"),
        k("Ekran (DCP) hatası", "Ekran / ekran filmi", "Ekran denetleyicisi (DCP) panic verdi. Ekran, ekran filmi ya da konnektörü.", "\\bDCP\\b|AppleDCP|dcp panic"),
        k("Grafik işlemci (GPU) hatası", "İşlemci / anakart", "GPU (AGX) hatası. Yazılım güncellemesiyle düzelmezse anakart (işlemci) sorunu.", "\\bAGX\\b|AppleAGX|GPU"),
        k("Güç yönetimi (SMC/PMU) hatası", "Pil / güç entegresi", "Güç yönetimi denetleyicisi hata verdi. Pil, şarj entegresi ya da güç entegresi (PMU).", "\\bSMC\\b|\\bPMU\\b|AppleSMC|charger|tristar|hydra"),
        k("Dokunmatik hatası", "Ekran / dokunmatik", "Dokunmatik denetleyici yanıt vermiyor. Ekran (orijinal olmayan ekranlarda sık görülür) ya da dokunmatik entegresi.", "multitouch|AppleMultitouch"),
        k("Wi-Fi / Bluetooth hatası", "Wi-Fi modülü", "Wi-Fi/Bluetooth modülü yanıt vermiyor. Anakart (Wi-Fi bölümü).", "wlan|AppleBCMWLAN|wifi|bluetooth"),
        k("Çekirdek bellek hatası", "Anakart / yazılım", "Çekirdek geçersiz belleğe erişti (data abort). Tek seferse yazılım; sık tekrarlıyorsa anakart (RAM/işlemci lehimi).", "Kernel data abort|kernel instruction fetch abort|Unexpected fault"),
    )

    /** panicString'den bulgular (aynı başlık bir kez) */
    fun analiz(tum: String): List<Bulgu> {
        // Yalnızca panic açıklaması: sonraki kısımda yüklü sürücülerin listesi var (her kuralı yanlışlıkla tutturur)
        val metin = ozKisim(tum)
        val out = mutableListOf<Bulgu>()
        for (k in KURALLAR) {
            val m = k.re.find(metin) ?: continue
            // "Sensör bulunamadı" genel kuralı, özel sensör kuralı tuttuysa eklenmez
            if (k.baslik == "Sensör bulunamadı" && out.any { it.baslik.startsWith("Sensör bulunamadı:") }) continue
            if (out.none { it.baslik == k.baslik }) out += Bulgu(k.baslik, k.parca, k.aciklama, satir(metin, m.range.first))
        }
        return out
    }
    fun ozKisim(s: String): String {
        val cut = listOf("Debugger message:", "Kernel Extensions in backtrace", "loaded kexts", "Memory ID:", "Panicked task")
            .mapNotNull { m -> s.indexOf(m).takeIf { it > 0 } }.minOrNull() ?: s.length
        return s.substring(0, minOf(cut, 4000))
    }
    private fun satir(s: String, i: Int): String {
        val a = s.lastIndexOf('\n', i).let { if (it < 0) 0 else it + 1 }
        val b = s.indexOf('\n', i).let { if (it < 0) s.length else it }
        return s.substring(a, b).trim().take(200)
    }

    /** .ips dosyası: ilk satır JSON başlık, kalanı JSON gövde (panicString). Eski .panic dosyaları düz metin. */
    fun oku(f: File): Kayit? = runCatching { coz(f.name, f.readText()) }.getOrNull()
    fun coz(ad: String, text: String): Kayit {
        var model = ""; var surum = ""; var tarih = ""; var metin = text
        val nl = text.indexOf('\n')
        val head = if (nl > 0) runCatching { JSONObject(text.substring(0, nl)) }.getOrNull() else null
        val body = if (nl > 0) runCatching { JSONObject(text.substring(nl + 1)) }.getOrNull() else runCatching { JSONObject(text) }.getOrNull()
        if (head != null) { tarih = head.optString("timestamp"); surum = head.optString("os_version") }
        if (body != null) {
            metin = body.optString("panicString").ifBlank { body.toString() }
            model = body.optString("product").ifBlank { model }
            surum = surum.ifBlank { body.optString("build") }
            tarih = tarih.ifBlank { body.optString("date") }
        }
        if (model.isBlank()) Regex("(iPhone\\d+,\\d+)").find(metin)?.let { model = it.value }
        if (tarih.isBlank()) Regex("(\\d{4}-\\d{2}-\\d{2}[ -]\\d{2}[:\\-]?\\d{2}[:\\-]?\\d{2})").find(ad)?.let { tarih = it.value }
        return Kayit(ad, tarih.take(19), IPhone.modelAdi(model), surum, metin, analiz(metin))
    }
    fun panicMi(f: File) = f.isFile && (f.name.startsWith("panic", true) || f.name.endsWith(".panic", true) ||
        (f.name.endsWith(".ips", true) && runCatching { f.bufferedReader().use { r -> r.readLine().orEmpty() + (r.readLine()?.take(4000) ?: "") } }.getOrDefault("").contains("panicString")))

    /** Telefondan kayıtları çeker (idevicecrashreport); panic dosyalarını döner */
    fun cek(udid: String, hedef: File): List<File> {
        hedef.mkdirs()
        Araclar.run("idevicecrashreport", "-u", udid, "-k", "-e", hedef.path, timeoutSec = 180)
        return hedef.walkTopDown().filter { panicMi(it) }.sortedByDescending { it.name }.toList()
    }

    /** Birden çok kayıtta en sık görülen bulgular: (bulgu, kaç kayıtta) */
    fun ozet(kayitlar: List<Kayit>): List<Pair<Bulgu, Int>> =
        kayitlar.flatMap { it.bulgular }.groupBy { it.baslik }.map { (_, l) -> l.first() to l.size }.sortedByDescending { it.second }
}
