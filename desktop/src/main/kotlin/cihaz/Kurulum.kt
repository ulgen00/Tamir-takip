package com.cepatolyesi.app.cihaz

import java.util.prefs.Preferences

/**
 * Yazılım yüklendikten sonra: telefonu Apple'ın sunucusundan aktive etme (ideviceactivation) ve
 * ilk kurulum ekranlarını atlatma (cihazio-kurulum → MCInstall bulut yapılandırması, Apple Configurator'ın yöntemi).
 * Aktivasyon (iCloud) kilidi açık telefon aktive edilmez; kilidin sahibi tarafından kaldırılması gerekir.
 */
object Kurulum {
    /** Atlanabilecek kurulum ekranları: Apple'ın SkipSetup anahtarı → Türkçe ad */
    val EKRANLAR = linkedMapOf(
        "Location" to "Konum servisleri",
        "Restore" to "Uygulamalar ve veriler (yedekten yükleme)",
        "Android" to "Android'den taşıma",
        "TapToSetup" to "Yakındaki iPhone ile hızlı kurulum",
        "AppleID" to "Apple hesabıyla giriş",
        "TOS" to "Şartlar ve koşullar",
        "Siri" to "Siri",
        "ScreenTime" to "Ekran Süresi",
        "Diagnostics" to "Analiz ve tanılama paylaşımı",
        "SoftwareUpdate" to "Yazılım güncelleme",
        "Passcode" to "Parola oluşturma",
        "Biometric" to "Face ID / Touch ID",
        "Payment" to "Apple Pay",
        "Zoom" to "Ekran büyütme",
        "DisplayTone" to "True Tone",
        "Appearance" to "Görünüm (açık/koyu)",
        "Keyboard" to "Klavye",
        "Privacy" to "Veri ve gizlilik",
        "SIMSetup" to "SIM / eSIM kurulumu",
        "MessagingActivationUsingPhoneNumber" to "iMessage ve FaceTime",
        "iMessageAndFaceTime" to "iMessage ve FaceTime (yeni sürümler)",
        "HomeButtonSensitivity" to "Ana ekran düğmesi",
        "CloudStorage" to "iCloud depolama",
        "AppStore" to "App Store",
        "Safety" to "Güvenlik ve acil durum",
        "ActionButton" to "Eylem düğmesi",
        "TermsOfAddress" to "Hitap şekli",
        "IntendedUser" to "Bu iPhone kimin için",
        "WatchMigration" to "Apple Watch",
        "OnBoarding" to "Tanıtım ekranları",
        "Welcome" to "Başlarken ekranı",
        "RestoreCompleted" to "Geri yükleme tamamlandı",
        "UpdateCompleted" to "Güncelleme tamamlandı",
    )

    // Seçimler bilgisayarda saklanır (programı kapatıp açınca da aynı kalır)
    private val pref: Preferences? = runCatching { Preferences.userRoot().node("cihazio/kurulum") }.getOrNull()
    var otoAktive: Boolean
        get() = pref?.getBoolean("otoAktive", true) ?: true
        set(v) { runCatching { pref?.putBoolean("otoAktive", v) } }
    var otoAtla: Boolean
        get() = pref?.getBoolean("otoAtla", true) ?: true
        set(v) { runCatching { pref?.putBoolean("otoAtla", v) } }
    var sesli: Boolean
        get() = pref?.getBoolean("sesli", true) ?: true
        set(v) { runCatching { pref?.putBoolean("sesli", v) } }
    var secili: Set<String>
        get() = pref?.get("ekranlar", null)?.split(',')?.filter { it in EKRANLAR }?.toSet() ?: EKRANLAR.keys
        set(v) { runCatching { pref?.put("ekranlar", v.joinToString(",")) } }

    enum class Sonuc { TAMAM, ZATEN, KILITLI, HATA }
    /** Apple'ın aktivasyon formundaki alan (Aktivasyon Kilidi: Apple hesabı ve şifre) */
    data class Alan(val anahtar: String, val etiket: String, val gizli: Boolean)
    /** bekle: telefon henüz hazır değil (lockdownd yok); daha uzun aralıkla tekrar denenmeli */
    class Cevap(val sonuc: Sonuc, val mesaj: String, val alanlar: List<Alan> = emptyList(), val yanlis: Boolean = false, val bekle: Boolean = false)

    /** Etiketlerin Türkçesi (Apple İngilizce gönderir) */
    fun etiketTr(a: Alan) = when {
        a.anahtar.equals("login", true) || a.etiket.contains("Apple ID", true) || a.etiket.contains("Apple Account", true) || a.etiket.contains("email", true) -> "Apple hesabı (e-posta ya da telefon)"
        a.gizli || a.anahtar.contains("pass", true) || a.etiket.contains("password", true) -> "Şifre"
        a.etiket.contains("passcode", true) -> "Cihaz parolası"
        else -> a.etiket
    }

    /** ideviceactivation state çıktısı: Activated, Unactivated, ... */
    fun durumCoz(text: String): String? = Regex("ActivationState:\\s*(\\S+)").find(text)?.groupValues?.get(1)
    fun aktifMi(udid: String): Boolean? = durumCoz(Araclar.run("ideviceactivation", "state", "-u", udid, timeoutSec = 20).let { it.cikti + it.hata })?.let { it == "Activated" || it == "FactoryActivated" }

    /** Kurulum Yardımcısı tamamlanmış mı (atlama yalnızca tamamlanmamışken işe yarar) */
    fun kurulumBittiMi(udid: String): Boolean? {
        val r = Araclar.run("ideviceinfo", "-u", udid, "-q", "com.apple.purplebuddy", "-k", "SetupDone", timeoutSec = 10)
        return when (r.cikti.trim().lowercase()) { "true" -> true; "false" -> false; else -> if (r.ok && r.cikti.isBlank()) false else null }
    }

    /** alanlar: Aktivasyon Kilidi formu doldurulacaksa (anahtar → değer); değerler yalnızca araca ortam değişkeniyle verilir, hiçbir yere yazılmaz */
    fun aktive(udid: String, alanlar: Map<String, String> = emptyMap()): Cevap =
        aktiveCoz(Araclar.run("ideviceactivation", "activate", "-b", "-u", udid, timeoutSec = 150, env = alanlar.mapKeys { "CIHAZIO_ALAN_${it.key}" }))
    fun aktiveCoz(r: Araclar.Sonuc): Cevap {
        val t = r.cikti + "\n" + r.hata
        val alanlar = t.lines().filter { it.startsWith("CIHAZIO_ALAN\t") }.mapNotNull { l -> l.split('\t').takeIf { it.size >= 4 }?.let { Alan(it[1], it[2], it[3].trim() == "1") } }.distinctBy { it.anahtar }
        val yanlis = t.lines().any { it.trim() == "CIHAZIO_YANLIS" }
        fun sunucu() = Regex("Server reports:\\s*\\n(.+)").find(t)?.groupValues?.get(1)?.trim()
            ?: Regex("Activation server reports errors\\.\\s*\\n\\s*(.+)").find(t)?.groupValues?.get(1)?.trim()
        return when {
            t.contains("Successfully activated") -> Cevap(Sonuc.TAMAM, "Telefon aktive edildi")
            t.contains("already activated", true) -> Cevap(Sonuc.ZATEN, "Telefon zaten aktive edilmiş")
            t.contains("requires input", true) -> Cevap(Sonuc.KILITLI,
                if (yanlis) "Apple hesabı ya da şifre yanlış. Bilgileri kontrol edip tekrar deneyin."
                else "Aktivasyon Kilidi (iCloud) açık: telefon bir Apple hesabına bağlı. Telefonun sahibi Apple hesabı ve şifresiyle kilidi açabilir ya da iCloud'dan (Aygıtları Bul) bu cihazı kaldırabilir.",
                alanlar, yanlis)
            r.kod == -2 -> Cevap(Sonuc.HATA, "Aktivasyon zaman aşımına uğradı (Apple'ın sunucusuna ulaşılamadı olabilir)")
            t.contains("Failed to send request", true) || t.contains("drmHandshake", true) -> Cevap(Sonuc.HATA, "Apple'ın aktivasyon sunucusuna bağlanılamadı. İnternet bağlantısını kontrol edin.")
            sunucu() != null -> Cevap(Sonuc.HATA, "Apple aktivasyon sunucusu reddetti: ${sunucu()}")
            t.contains("No device found", true) || t.contains("not found", true) -> Cevap(Sonuc.HATA, "Telefon bulunamadı; kabloyu kontrol edin")
            t.contains("lockdownd", true) || t.contains("Could not connect", true) -> Cevap(Sonuc.HATA,
                "Telefonla bağlantı kurulamadı" + (Regex("lockdownd \\((-?\\d+)\\)").find(t)?.groupValues?.get(1)?.toIntOrNull()?.let { " (${lockdownTr(it)})" } ?: ""), bekle = true)
            else -> Cevap(Sonuc.HATA, "Aktive edilemedi: " + t.trim().lines().lastOrNull { it.isNotBlank() }.orEmpty().take(200))
        }
    }

    /** lockdownd hata kodu → Türkçe sebep */
    fun lockdownTr(kod: Int): String = when (kod) {
        -5 -> "şifreli bağlantı kurulamadı (eski eşleşme kaydı)"
        -21, -20 -> "eşleşme kaydı geçersiz (telefon silindiği için eski kayıt kullanılamıyor)"
        -29, -31, -2 -> "eşleşme kaydı yok ya da bozuk"
        -30 -> "eşleşme kaydı bilgisayara yazılamadı (Apple Mobile Device Service çalışıyor mu?)"
        -7 -> "eşleşme kaydı okunamadı (Apple Mobile Device Service yanıt vermiyor)"
        -8 -> "USB bağlantı hatası"
        -17 -> "telefonda ekran parolası var; kilidi açın"
        -18 -> "telefonda 'Güvenme' seçildi"
        -19 -> "telefonda 'Bu bilgisayara güven' onayı bekleniyor"
        -36 -> "bu bağlantı üzerinden eşleşmeye izin verilmiyor"
        -4 -> "eşleşme başarısız"
        else -> "hata kodu $kod"
    }

    class Esles(val ok: Boolean, val mesaj: String, val kayitYenilendi: Boolean)
    /** Eşleşmeyi kontrol eder; eski (geçersiz) kayıt varsa silip yeniden eşleşir */
    /** Aktivasyon olmazsa ayrıntılı tanılama: araçların tam çıktısı masaüstündeki bir dosyaya yazılır, dosya döner */
    fun tani(udid: String, atla: Boolean = false): java.io.File? = runCatching {
        val sb = StringBuilder("Cihazio tanılama · ${java.time.LocalDateTime.now()}\n")
        fun ekle(baslik: String, vararg a: String, sn: Long = 60) {
            val r = Araclar.run(a[0], *a.drop(1).toTypedArray(), timeoutSec = sn)
            sb.append("\n===== ").append(baslik).append(" (kod ${r.kod}) =====\n").append(r.cikti.take(20_000)).append('\n').append(r.hata.take(40_000)).append('\n')
        }
        ekle("Cihaz listesi", "idevice_id", "-l")
        ekle("Ağdaki cihazlar", "idevice_id", "-n", sn = 10)
        ekle("Temel bilgi (eşleşmesiz)", "ideviceinfo", "-u", udid, "-s")
        ekle("Eşleşme doğrula", "idevicepair", "-u", udid, "validate")
        ekle("Eşleşme yenile", "cihazio-kurulum", "-u", udid, "esles", sn = 40)
        ekle("Aktivasyon durumu", "ideviceactivation", "state", "-u", udid, sn = 20)
        if (atla) {
            ekle("Kurulum yardımcısı", "ideviceinfo", "-u", udid, "-q", "com.apple.purplebuddy", "-x")
            ekle("Telefondaki yapılandırma", "cihazio-kurulum", "-u", udid, "durum", sn = 30)
            ekle("Ekran atlama", "cihazio-kurulum", "-u", udid, "atla", *secili.toTypedArray(), sn = 30)
            ekle("Yapılandırma (atlamadan sonra)", "cihazio-kurulum", "-u", udid, "durum", sn = 30)
        } else ekle("Aktivasyon (ayrıntılı)", "ideviceactivation", "-d", "activate", "-b", "-u", udid, sn = 150)
        val masa = javax.swing.filechooser.FileSystemView.getFileSystemView().homeDirectory.takeIf { it.isDirectory }
            ?: java.io.File(System.getProperty("user.home"))
        java.io.File(masa, "Cihazio-tani.txt").also { it.writeText(sb.toString()) }
    }.getOrNull()

    fun esles(udid: String): Esles = eslesCoz(Araclar.run("cihazio-kurulum", "-u", udid, "esles", timeoutSec = 40))
    fun eslesCoz(r: Araclar.Sonuc): Esles {
        val t = r.cikti + "\n" + r.hata
        val adim = Regex("ESLESME (\\w+) (-?\\d+)").findAll(t).associate { it.groupValues[1] to it.groupValues[2].toInt() }
        val yenilendi = "esles" in adim
        if (t.lines().any { it.trim() == "TAMAM" }) return Esles(true, if (yenilendi) "Eski eşleşme kaydı silindi, telefonla yeniden eşleşildi" else "Telefonla eşleşme geçerli", yenilendi)
        val kod = adim["oturum2"] ?: adim["esles"] ?: adim["baglanti"] ?: adim["oturum"]
        val neden = kod?.let { lockdownTr(it) } ?: t.lines().lastOrNull { it.isNotBlank() }?.removePrefix("HATA: ")?.take(160).orEmpty()
        val asama = when { "oturum2" in adim -> "Yeniden eşleşildi ama oturum açılamadı"; "esles" in adim -> "Yeniden eşleşme başarısız"; "baglanti" in adim -> "Telefona bağlanılamadı"; else -> "Eşleşme başarısız" }
        return Esles(false, "$asama: $neden", yenilendi)
    }

    fun atla(udid: String, ekranlar: Collection<String>): Cevap = atlaCoz(Araclar.run("cihazio-kurulum", "-u", udid, "atla", *ekranlar.toTypedArray(), timeoutSec = 60))

    /** Telefonun yapılandırma servisi cevap veriyor mu (telefon tamamen açılmış ve eşleşilmiş) */
    fun servisHazir(udid: String): Boolean =
        Araclar.run("cihazio-kurulum", "-u", udid, "durum", timeoutSec = 45).let { r -> r.ok && r.cikti.lines().any { it.trim() == "TAMAM" } }

    /**
     * Yüklemeden sonra telefon USB'de görünse de bir süre daha açılmaya devam eder (servisler hazır değildir).
     * Servis arka arkaya iki kez cevap verene kadar beklenir (en fazla dk dakika).
     */
    fun hazirBekle(udid: String, dk: Int = 8, takildi: (() -> Unit)? = null, iptal: () -> Boolean): Boolean {
        val bas = System.currentTimeMillis()
        val son = bas + dk * 60_000L
        var arka = 0
        var uyarildi = false
        while (System.currentTimeMillis() < son && !iptal()) {
            if (servisHazir(udid)) { if (++arka >= 2) return true; Thread.sleep(5000); continue }
            arka = 0
            // Windows'ta telefon yüklemeden sonra bazen kablo çıkarılıp takılana kadar bağlantı vermiyor:
            // 90 saniye sonra durum kaydedilir ve kullanıcı uyarılır; kablo takılınca bekleme kendiliğinden sürer
            if (!uyarildi && takildi != null && System.currentTimeMillis() - bas > 90_000L) {
                uyarildi = true
                baglantiTani(udid)
                takildi()
            }
            Thread.sleep(6000)
        }
        return false
    }

    /** Bağlantı takıldığında araçların gördüğü durum (sebebi anlamak için) masaüstüne yazılır */
    fun baglantiTani(udid: String): java.io.File? = runCatching {
        val sb = StringBuilder("Cihazio bağlantı tanılaması · ${java.time.LocalDateTime.now()}\nUDID: $udid\n")
        fun ekle(baslik: String, vararg a: String, sn: Long = 30) {
            val r = Araclar.run(a[0], *a.drop(1).toTypedArray(), timeoutSec = sn)
            sb.append("\n===== ").append(baslik).append(" (kod ${r.kod}) =====\n").append(r.cikti.take(10_000)).append('\n').append(r.hata.take(20_000)).append('\n')
        }
        ekle("Cihaz listesi", "idevice_id", "-l")
        ekle("Temel bilgi (eşleşmesiz)", "ideviceinfo", "-u", udid, "-s", "-k", "ProductType")
        ekle("Eşleşme doğrula", "idevicepair", "-u", udid, "validate")
        ekle("Yapılandırma servisi", "cihazio-kurulum", "-u", udid, "durum", sn = 45)
        ekle("Eşleşme yenile", "cihazio-kurulum", "-u", udid, "esles", sn = 40)
        val masa = javax.swing.filechooser.FileSystemView.getFileSystemView().homeDirectory.takeIf { it.isDirectory }
            ?: java.io.File(System.getProperty("user.home"))
        java.io.File(masa, "Cihazio-tani-baglanti.txt").also { it.writeText(sb.toString()) }
    }.getOrNull()
    fun atlaCoz(r: Araclar.Sonuc): Cevap {
        val t = (r.cikti + "\n" + r.hata).trim()
        return when {
            r.ok && t.lines().any { it.trim() == "TAMAM" } -> Cevap(Sonuc.TAMAM, "Kurulum ekranları atlanacak şekilde ayarlandı")
            t.contains("eşleşilemedi") -> Cevap(Sonuc.HATA, "Telefonla eşleşilemedi. Telefonda 'Bu bilgisayara güven' sorusu çıktıysa Güven'e basın.")
            t.contains("reddetti") -> Cevap(Sonuc.HATA, "Telefon ayarı kabul etmedi. Kurulumu zaten tamamlanmış ya da başka bir yönetim profili yüklü olabilir. " +
                t.substringAfter("reddetti:").replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim().take(160))
            t.contains("bulunamadı") -> Cevap(Sonuc.HATA, "Telefon bulunamadı; kabloyu kontrol edin")
            else -> Cevap(Sonuc.HATA, "Kurulum ekranları atlanamadı: " + t.lines().lastOrNull { it.isNotBlank() }.orEmpty().removePrefix("HATA: ").take(200))
        }
    }

    fun yenidenBaslat(udid: String) = Araclar.run("idevicediagnostics", "-u", udid, "restart", timeoutSec = 20)

    /** Yüklemeden sonra telefonun normal modda açılmasını bekler (en fazla dk dakika) */
    fun bekle(dk: Int = 12, iptal: () -> Boolean): Cihaz? {
        val son = System.currentTimeMillis() + dk * 60_000L
        while (System.currentTimeMillis() < son && !iptal()) {
            IPhone.liste().firstOrNull { it.durum == Cihaz.Durum.HAZIR }?.let { return it }
            Thread.sleep(5000)
        }
        return null
    }
}
