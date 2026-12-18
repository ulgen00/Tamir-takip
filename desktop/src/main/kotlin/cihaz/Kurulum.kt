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
    class Cevap(val sonuc: Sonuc, val mesaj: String)

    /** ideviceactivation state çıktısı: Activated, Unactivated, ... */
    fun durumCoz(text: String): String? = Regex("ActivationState:\\s*(\\S+)").find(text)?.groupValues?.get(1)
    fun aktifMi(udid: String): Boolean? = durumCoz(Araclar.run("ideviceactivation", "state", "-u", udid, timeoutSec = 20).let { it.cikti + it.hata })?.let { it == "Activated" || it == "FactoryActivated" }

    /** Kurulum Yardımcısı tamamlanmış mı (atlama yalnızca tamamlanmamışken işe yarar) */
    fun kurulumBittiMi(udid: String): Boolean? {
        val r = Araclar.run("ideviceinfo", "-u", udid, "-q", "com.apple.purplebuddy", "-k", "SetupDone", timeoutSec = 10)
        return when (r.cikti.trim().lowercase()) { "true" -> true; "false" -> false; else -> if (r.ok && r.cikti.isBlank()) false else null }
    }

    fun aktive(udid: String): Cevap = aktiveCoz(Araclar.run("ideviceactivation", "activate", "-b", "-u", udid, timeoutSec = 150))
    fun aktiveCoz(r: Araclar.Sonuc): Cevap {
        val t = r.cikti + "\n" + r.hata
        fun sunucu() = Regex("Server reports:\\s*\\n(.+)").find(t)?.groupValues?.get(1)?.trim()
            ?: Regex("Activation server reports errors\\.\\s*\\n\\s*(.+)").find(t)?.groupValues?.get(1)?.trim()
        return when {
            t.contains("Successfully activated") -> Cevap(Sonuc.TAMAM, "Telefon aktive edildi")
            t.contains("already activated", true) -> Cevap(Sonuc.ZATEN, "Telefon zaten aktive edilmiş")
            t.contains("requires input", true) -> Cevap(Sonuc.KILITLI,
                "Aktivasyon Kilidi (iCloud) açık: telefon önceki sahibinin Apple hesabına bağlı. Sahibi telefonda Apple hesabıyla giriş yapmalı ya da iCloud'dan (Aygıtları Bul) bu cihazı kaldırmalı. Kilit açılmadan aktive edilemez.")
            r.kod == -2 -> Cevap(Sonuc.HATA, "Aktivasyon zaman aşımına uğradı (Apple'ın sunucusuna ulaşılamadı olabilir)")
            t.contains("Failed to send request", true) || t.contains("drmHandshake", true) -> Cevap(Sonuc.HATA, "Apple'ın aktivasyon sunucusuna bağlanılamadı. İnternet bağlantısını kontrol edin.")
            sunucu() != null -> Cevap(Sonuc.HATA, "Apple aktivasyon sunucusu reddetti: ${sunucu()}")
            t.contains("No device found", true) || t.contains("not found", true) -> Cevap(Sonuc.HATA, "Telefon bulunamadı; kabloyu kontrol edin")
            t.contains("lockdownd", true) -> Cevap(Sonuc.HATA, "Telefonla bağlantı kurulamadı (telefon henüz açılıyor olabilir)")
            else -> Cevap(Sonuc.HATA, "Aktive edilemedi: " + t.trim().lines().lastOrNull { it.isNotBlank() }.orEmpty().take(200))
        }
    }

    fun atla(udid: String, ekranlar: Collection<String>): Cevap = atlaCoz(Araclar.run("cihazio-kurulum", "-u", udid, "atla", *ekranlar.toTypedArray(), timeoutSec = 30))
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
