package com.cepatolyesi.app.cihaz

/**
 * idevicerestore'un İngilizce çıktısını anlık Türkçe işlem satırlarına çevirir.
 * Yüzde satırları (ilerleme çubuğu) null döner; ekranda yalnızca çubuk güncellenir.
 */
object Ceviri {
    enum class Tur { BILGI, ADIM, BASARI, UYARI, HATA, AYRINTI }
    data class Satir(val metin: String, val tur: Tur)

    private fun g(s: String, re: String) = Regex(re, RegexOption.IGNORE_CASE).find(s)?.groupValues?.getOrNull(1)?.trim()

    /** restored'ın sayısal işlem kodları (idevicerestore "(NN)" olarak yazar) */
    private val ISLEM = mapOf(
        11 to "Depolama bölümleri oluşturuluyor", 12 to "Depolama birimi bekleniyor", 13 to "Sistem görüntüsü yazılıyor",
        14 to "Yazılan sistem doğrulanıyor", 15 to "Dosya sistemi kontrol ediliyor", 16 to "Dosya sistemleri bağlanıyor",
        17 to "Ön yükleyici yazılıyor", 18 to "Donanım yazılımı (firmware) yazılıyor", 19 to "Modem (baseband) yazılımı güncelleniyor",
        20 to "Pil bilgisi alınıyor", 25 to "Sistem dosyaları değiştiriliyor", 26 to "Depolama boyutu ayarlanıyor",
        27 to "Kurulum tamamlanıyor", 28 to "Depolama (NAND) bekleniyor", 29 to "Ön yükleyici dosyaları yazılıyor",
        31 to "Dosya sistemi güncelleniyor", 35 to "Sistem bölümü hazırlanıyor", 36 to "Kullanıcı verileri taşınıyor",
        46 to "Depolama verisi değiştiriliyor", 47 to "Pil yazılımı (gas gauge) güncelleniyor", 48 to "Güvenlik işlemcisi yazılımı yükleniyor",
        49 to "Dokunmatik yazılımı güncelleniyor", 50 to "Güvenlik verileri hazırlanıyor", 51 to "Önyükleme verisi yazılıyor",
        52 to "Güvenlik ayarları yazılıyor", 53 to "Kayıt verileri temizleniyor", 55 to "Donanım yazılımı belleğe yükleniyor",
        58 to "Depolama yazılımı güncelleniyor", 59 to "Kişiselleştirilmiş veriler yazılıyor", 60 to "Sistem hazırlanıyor",
        61 to "Ek parçalar güncelleniyor", 62 to "Kurulum sonrası kontroller yapılıyor",
    )

    fun cevir(line: String): Satir? {
        val l = line.trim()
        if (l.isEmpty()) return null
        // Yalnızca ilerleme çubuğu: [====      ]  45.5%
        if (Regex("^\\[?[=#\\- ]*\\]?\\s*\\d{1,3}(\\.\\d+)?%$").matches(l)) return null
        val b = Tur.BILGI; val a = Tur.ADIM; val ok = Tur.BASARI; val h = Tur.HATA; val u = Tur.UYARI
        fun s(t: String, tur: Tur = a) = Satir(t, tur)
        return when {
            l.startsWith("idevicerestore", true) -> s("Yükleme aracı başlatıldı (" + l.substringAfter(' ').substringBefore(' ') + ")", b)
            l.contains("Found device in Normal mode", true) -> s("Telefon normal modda bulundu", ok)
            l.contains("Found device in Recovery mode", true) -> s("Telefon kurtarma modunda bulundu", ok)
            l.contains("Found device in DFU mode", true) -> s("Telefon DFU modunda bulundu", ok)
            l.contains("Found device in Restore mode", true) -> s("Telefon kurulum modunda bulundu", ok)
            l.contains("Found device in Port DFU mode", true) -> s("Telefon DFU modunda bulundu", ok)
            l.startsWith("ECID:", true) -> s("Cihaz kimliği (ECID): " + l.substringAfter(':').trim(), b)
            l.contains("Identified device as", true) -> {
                val kod = g(l, ",\\s*(\\S+)$").orEmpty()
                s("Cihaz tanındı: ${IPhone.modelAdi(kod)} (${l.substringAfter("as").trim()})", ok)
            }
            l.contains("Device Product Version", true) -> s("Telefondaki iOS sürümü: " + l.substringAfter(':').trim(), b)
            l.contains("Device Product Build", true) -> s("Telefondaki yapı numarası: " + l.substringAfter(':').trim(), b)
            l.contains("Extracting BuildManifest", true) -> s("Yazılım dosyasından sürüm bilgileri okunuyor")
            l.contains("IPSW Product Version", true) -> s("Yüklenecek iOS sürümü: " + l.substringAfter(':').trim(), b)
            l.contains("IPSW Product Build", true) -> s("Yüklenecek yapı numarası: " + l.substringAfter(':').trim().substringBefore(' '), b)
            l.contains("Device supports Image4", true) -> s("Cihaz yeni imza biçimini (Image4) " + if (l.contains("true", true)) "destekliyor" else "desteklemiyor", b)
            l.contains("Variant:", true) && l.contains("Erase", true) -> s("Kurulum türü: Temiz kurulum (her şey silinir)", b)
            l.contains("Variant:", true) && (l.contains("Upgrade", true) || l.contains("Update", true)) -> s("Kurulum türü: Güncelleme (veriler korunur)", b)
            l.contains("will erase all device data", true) -> s("Bu işlem telefondaki tüm verileri silecek", u)
            l.contains("without erasing", true) -> s("Bu işlem verileri silmeden güncelleyecek", b)
            l.contains("Checking IPSW for required components", true) -> s("Yazılım dosyasında gerekli parçalar kontrol ediliyor")
            l.contains("All required components found", true) -> s("Gerekli bütün parçalar dosyada mevcut", ok)
            l.contains("Getting ApNonce", true) -> s("Telefondan tek kullanımlık imza anahtarı (ApNonce) alındı")
            l.contains("Getting SepNonce", true) -> s("Güvenlik işlemcisinden imza anahtarı (SepNonce) alındı")
            l.contains("Trying to fetch new SHSH blob", true) || l.contains("Requesting SHSH", true) -> s("Apple'ın sunucusundan (gs.apple.com) bu cihaza özel kurulum izni isteniyor")
            l.contains("Unable to send TSS request", true) -> s("HATA: Apple'ın imza sunucusuna (gs.apple.com) istek gönderilemedi", h)
            l.contains("Unable to get SHSH blobs", true) -> s("HATA: Apple kurulum iznini vermedi ya da izin alınamadı", h)
            l.contains("isn't eligible", true) || l.contains("not eligible", true) || l.contains("status=94", true) -> s("HATA: Apple bu sürümü artık imzalamıyor (bu cihaza yüklenemez)", h)
            l.contains("Received SHSH blobs", true) || l.contains("response successfully received", true) -> s("Apple kurulum iznini verdi", ok)
            l.contains("Could not resolve host", true) -> s("HATA: İnternet adresi çözülemedi (internet bağlantısını kontrol edin)", h)
            l.contains("SSL", false) && (l.contains("error", true) || l.contains("fail", true)) || l.contains("schannel", true) ->
                s("HATA: Güvenli bağlantı kurulamadı: $l", h)
            l.contains("timed out", true) || l.contains("Timeout", false) -> s("HATA: Bağlantı zaman aşımına uğradı: $l", h)
            l.contains("Entering recovery mode", true) -> s("Telefon kurtarma moduna alınıyor (ekran kararıp kablo simgesi çıkacak)")
            l.contains("Waiting for device to enter", true) || l.contains("Waiting for device to reconnect", true) || l.contains("waiting for device", true) ->
                s("Telefonun yeniden bağlanması bekleniyor")
            l.contains("Device entered recovery mode", true) || l.contains("entered Recovery Mode", true) -> s("Telefon kurtarma moduna geçti", ok)
            l.contains("has successfully entered restore mode", true) -> s("Telefon kurulum moduna geçti", ok)
            l.contains("Extracting", true) && l.contains("filesystem", true) -> s("Sistem dosyası (birkaç GB) yazılım dosyasından çıkarılıyor; bu birkaç dakika sürebilir")
            l.contains("Extracting", true) -> s("Dosyadan çıkarılıyor: " + l.substringAfter("Extracting").trim().trimEnd('.'))
            l.contains("Personalizing", true) -> s("Bu cihaza özel imzalanıyor: " + (g(l, "component\\s+(\\S+)") ?: l.substringAfter("Personalizing").trim().trimEnd('.')))
            l.contains("Sending iBSS", true) || l.contains("Sending iBEC", true) -> s("Başlatıcı yazılım (${if (l.contains("iBSS")) "iBSS" else "iBEC"}) telefona gönderiliyor")
            l.contains("Sending APTicket", true) -> s("Apple'ın kurulum izni (APTicket) telefona gönderiliyor")
            l.contains("RestoreRamDisk", true) || l.contains("ramdisk", true) && l.contains("Send", true) -> s("Kurulum sistemi (RAM disk) telefona gönderiliyor")
            l.contains("DeviceTree", true) -> s("Donanım tanımları (DeviceTree) gönderiliyor")
            l.contains("KernelCache", true) -> s("Sistem çekirdeği (kernel) gönderiliyor")
            l.contains("Sending filesystem", true) || l.contains("Uploading filesystem", true) -> s("Sistem dosyaları telefona gönderiliyor (en uzun adım)")
            l.contains("About to restore device", true) -> s("Kurulum başlıyor")
            l.contains("Connecting now", true) -> s("Telefondaki kurulum servisine bağlanılıyor")
            l.contains("Connected to com.apple.mobile.restored", true) -> s("Telefondaki kurulum servisine bağlanıldı", ok)
            l.contains("Hardware Information", true) -> s("Donanım bilgileri alınıyor", b)
            l.contains("Previous restore exit status", true) -> s("Önceki kurulumun sonucu: " + l.substringAfter(':').trim(), b)
            l.contains("Sending NORData", true) || l.contains("NOR data", true) -> s("Donanım yazılımları (NOR) telefona gönderiliyor")
            l.contains("baseband", true) && l.contains("Sending", true) -> s("Modem (baseband) yazılımı gönderiliyor")
            l.contains("Sending", true) && l.contains("firmware", true) -> s("Parça yazılımı gönderiliyor: " + l.substringAfter("Sending").trim().trimEnd('.'))
            l.contains("Restore Finished", true) || l == "DONE" || l.contains("Restore successful", true) -> s("Kurulum başarıyla tamamlandı. Telefon yeniden başlıyor.", ok)
            l.contains("Cleaning up", true) -> s("Geçici dosyalar temizleniyor", b)
            Regex("\\((\\d{1,3})\\)\\s*$").find(l) != null -> {
                val n = Regex("\\((\\d{1,3})\\)\\s*$").find(l)!!.groupValues[1].toInt()
                s(ISLEM[n] ?: (l.substringBefore('(').trim() + " ($n)"))
            }
            l.startsWith("ERROR", true) -> s("HATA: " + l.substringAfter(':').trim(), h)
            l.startsWith("WARNING", true) -> s("Uyarı: " + l.substringAfter(':').trim(), u)
            else -> s(l, Tur.AYRINTI)
        }
    }
}
