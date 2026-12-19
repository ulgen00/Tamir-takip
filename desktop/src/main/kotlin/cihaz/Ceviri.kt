package com.cepatolyesi.app.cihaz

/**
 * idevicerestore'un İngilizce çıktısını anlık Türkçe işlem satırlarına çevirir.
 * Yüzde satırları (ilerleme çubuğu) null döner; ekranda yalnızca çubuk ve adım adı güncellenir.
 */
object Ceviri {
    enum class Tur { BILGI, ADIM, BASARI, UYARI, HATA, AYRINTI }
    data class Satir(val metin: String, val tur: Tur)

    /** Telefon içindeki parçaların (yazılım bileşenleri) Türkçe adları */
    private val BILESEN = linkedMapOf(
        "basebanddata" to "Modem (baseband) verisi", "baseband" to "Modem (baseband)", "firmwareupdater" to "Parça yazılımı güncelleyici",
        "firmwareresponsepreflight" to "Parça yazılımı ön kontrol yanıtı", "firmwareresponse" to "Parça yazılımı yanıtı",
        "yonkers" to "Yonkers (Face ID/Touch ID güvenlik parçası)", "savage" to "Savage (kamera güvenlik parçası)", "rose" to "Rose (U1 konum çipi)",
        "veridian" to "Veridian (pil yönetimi)", "baobab" to "Baobab (ekran zamanlayıcı)", "se2" to "Güvenli çip (Apple Pay)", "se" to "Güvenli çip (Apple Pay)",
        "usbportcontroller" to "USB/şarj denetleyicisi", "ace3binary" to "USB-C/şarj denetleyicisi yazılımı", "ace" to "USB-C/şarj denetleyicisi",
        "stockholm" to "NFC çipi", "appletcon" to "Ekran denetleyicisi (TCON)", "tcon" to "Ekran denetleyicisi (TCON)", "vinyl" to "eSIM",
        "fdr trust data" to "Fabrika kalibrasyon verisi (FDR)", "fdr" to "Fabrika kalibrasyon verisi (FDR)", "nordata" to "Ön yükleyici dosyaları (NOR)",
        "buildidentitydict" to "Sürüm kimlik bilgisi", "buildidentity dict" to "Sürüm kimlik bilgisi", "receiptmanifest" to "Kurulum makbuzu",
        "recoveryosrootticket" to "Kurtarma sistemi imzası", "recoveryos roottticket" to "Kurtarma sistemi imzası", "recoveryos rootticket" to "Kurtarma sistemi imzası",
        "rootticket" to "Sistem imzası (RootTicket)", "apticket" to "Kurulum izni (APTicket)", "filesystem" to "Sistem dosyaları",
        "restoreramdisk" to "Kurulum sistemi (RAM disk)", "ramdisk" to "Kurulum sistemi (RAM disk)", "kernelcache" to "Sistem çekirdeği",
        "restorekernelcache" to "Kurulum çekirdeği", "devicetree" to "Donanım tanımları", "restoredevicetree" to "Donanım tanımları",
        "ibss" to "Başlatıcı (iBSS)", "ibec" to "Başlatıcı (iBEC)", "llb" to "İlk başlatıcı (LLB)", "iboot" to "Başlatıcı (iBoot)",
        "sep" to "Güvenlik işlemcisi (SEP)", "restoresep" to "Güvenlik işlemcisi (SEP)", "applelogo" to "Apple logosu", "batterycharging" to "Şarj görseli",
        "systemimage" to "Sistem görüntüsü", "cryptex1" to "Sistem eklentisi (Cryptex)", "cryptex" to "Sistem eklentisi (Cryptex)",
        "personalizeddata" to "Cihaza özel veriler", "ane" to "Yapay zekâ işlemcisi", "gfx" to "Grafik işlemci", "isp" to "Kamera işlemcisi",
        "ftap" to "Dokunmatik yazılımı", "ftsp" to "Dokunmatik yazılımı", "rtp" to "Dokunmatik yazılımı", "multitouch" to "Dokunmatik yazılımı",
        "aop" to "Sensör işlemcisi", "avefw" to "Görüntü işlemci yazılımı", "pmp" to "Güç yönetimi", "dcp" to "Ekran işlemcisi", "ans" to "Depolama denetleyicisi",
        "audiocodec" to "Ses yongası", "wifi" to "Wi-Fi", "bluetooth" to "Bluetooth", "systoppatch" to "sistem yaması", "trustcache" to "Güvenilir dosya listesi",
        "fdr trust" to "Fabrika kalibrasyon güven verisi", "fdr trust data" to "Fabrika kalibrasyon güven verisi",
        "firmwareupdaterpreflight" to "Parça yazılımı ön kontrolü", "firmwareupdaterpreflight response" to "Parça yazılımı ön kontrol yanıtı",
    )
    fun bilesen(raw: String): String {
        val s = raw.trim().trimEnd('.', ':').trim()
        if (s.isEmpty()) return s
        // "Yonkers,SysTopPatch1" → ana parça · alt parça
        val parts = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size > 1) return parts.joinToString(" · ") { bilesen(it) }
        val k = s.lowercase().replace(Regex("\\d+$"), "")
        BILESEN[s.lowercase()]?.let { return it }
        BILESEN[k]?.let { return it + (Regex("(\\d+)$").find(s)?.let { m -> " ${m.groupValues[1]}" } ?: "") }
        return s
    }

    /** restored işlem adları ("Waiting for NAND (28)") */
    private val ISLEM = mapOf(
        "Booting the baseband" to "Modem başlatılıyor", "Certifying SEP" to "Güvenlik işlemcisi doğrulanıyor", "Certifying Savage" to "Kamera güvenlik parçası doğrulanıyor",
        "Certifying Yonkers" to "Face ID/Touch ID güvenlik parçası doğrulanıyor", "Checking battery voltage" to "Pil voltajı kontrol ediliyor",
        "Checking for inappropriate bootable partitions" to "Önyükleme bölümleri kontrol ediliyor", "Checking for uncollected logs" to "Bekleyen kayıtlar kontrol ediliyor",
        "Clearing NVRAM" to "Ayar belleği (NVRAM) temizleniyor", "Clearing persistent boot-args" to "Önyükleme ayarları temizleniyor", "Closing modem tickets" to "Modem imzaları kapatılıyor",
        "Collecting updater output" to "Güncelleyici çıktıları toplanıyor", "Creating Protected Volume" to "Korumalı bölüm oluşturuluyor", "Creating Recovery OS Volume" to "Kurtarma sistemi bölümü oluşturuluyor",
        "Creating factory restore marker" to "Fabrika kurulum işareti yazılıyor", "Creating system key bag" to "Sistem anahtarlığı oluşturuluyor", "Executing iBEC to bootstrap update" to "Başlatıcı (iBEC) çalıştırılıyor",
        "Finalizing NAND epoch update" to "Depolama güncellemesi tamamlanıyor", "Fixing up /var" to "Sistem klasörleri düzenleniyor", "Flashing firmware" to "Donanım yazılımı yazılıyor",
        "Installing DeviceTree" to "Donanım tanımları yükleniyor", "Installing Recovery OS Files" to "Kurtarma sistemi dosyaları yükleniyor", "Installing Recovery OS Image" to "Kurtarma sistemi yükleniyor",
        "Installing kernelcache" to "Sistem çekirdeği yükleniyor", "Installing root" to "Ana sistem yükleniyor", "Loading firmware data to flash" to "Donanım yazılımı belleğe yükleniyor",
        "Migrating data" to "Veriler taşınıyor", "Modifying persistent boot-args" to "Önyükleme ayarları değiştiriliyor", "Pairing Stockholm" to "NFC çipi eşleştiriliyor",
        "Preparing for baseband update" to "Modem güncellemesine hazırlanılıyor", "Rebooting device" to "Telefon yeniden başlatılıyor", "Removing activation record" to "Eski etkinleştirme kaydı siliniyor",
        "Requesting EAN Data" to "EAN verisi isteniyor", "Requesting FUD data" to "Parça yazılımı verisi isteniyor", "Resizing Main Filesystem Partition" to "Ana bölüm boyutu ayarlanıyor",
        "Resizing system partition" to "Sistem bölümü boyutu ayarlanıyor", "Sealing System Volume" to "Sistem bölümü mühürleniyor", "Sending Apple logo to device" to "Apple logosu telefona gönderiliyor",
        "Setting boot stage" to "Önyükleme aşaması ayarlanıyor", "Setting date and time on device" to "Tarih ve saat ayarlanıyor", "Shutdown device" to "Telefon kapatılıyor",
        "Submitting Provinfo" to "Hazırlık bilgisi gönderiliyor", "Turning on accessory power" to "Aksesuar gücü açılıyor", "Unmounting filesystems" to "Dosya sistemleri ayrılıyor",
        "Updating AppleTCON" to "Ekran denetleyicisi güncelleniyor", "Updating IR MCU firmware" to "Kızılötesi sensör yazılımı güncelleniyor", "Updating NAND Firmware" to "Depolama yazılımı güncelleniyor",
        "Updating Rose" to "U1 konum çipi güncelleniyor", "Updating SE Firmware" to "Güvenli çip (Apple Pay) yazılımı güncelleniyor", "Updating SWDHID" to "Dahili denetleyici güncelleniyor",
        "Updating Savage" to "Kamera güvenlik parçası güncelleniyor", "Updating Stockholm" to "NFC çipi güncelleniyor", "Updating Veridian" to "Pil yönetimi yazılımı güncelleniyor",
        "Updating baseband" to "Modem yazılımı güncelleniyor", "Updating gas gauge software" to "Pil göstergesi yazılımı güncelleniyor", "Waiting for NAND" to "Depolama (NAND) bekleniyor",
        "Waiting for battery to charge" to "Pilin şarj olması bekleniyor", "Wiping storage device" to "Depolama tamamen siliniyor",
        "Verifying restore" to "Kurulum doğrulanıyor", "Restoring image" to "Sistem görüntüsü yazılıyor", "Checking filesystems" to "Dosya sistemi kontrol ediliyor",
        "Mounting filesystems" to "Dosya sistemleri bağlanıyor", "Partitioning NAND device" to "Depolama bölümleri oluşturuluyor", "Waiting for device" to "Depolama birimi bekleniyor",
        "Creating Protective MBR" to "Bölüm tablosu oluşturuluyor", "Erasing storage device" to "Depolama siliniyor", "Unknown operation" to "Kurulum adımı sürüyor",
    )

    private val STATUS = mapOf(
        "Restore Finished" to Satir("Kurulum başarıyla tamamlandı. Telefon yeniden başlıyor.", Tur.BASARI),
        "Disk Failure" to Satir("HATA: Depolama (NAND) arızası bildirildi", Tur.HATA),
        "Fail" to Satir("HATA: Telefon kurulumun başarısız olduğunu bildirdi", Tur.HATA),
        "Failed to load SEP Firmware." to Satir("HATA: Güvenlik işlemcisi (SEP) yazılımı yüklenemedi", Tur.HATA),
        "Failed to mount filesystems." to Satir("HATA: Dosya sistemleri bağlanamadı (depolama sorunu olabilir)", Tur.HATA),
        "Failed to recover FDR data." to Satir("HATA: Fabrika kalibrasyon verisi (FDR) kurtarılamadı", Tur.HATA),
        "Verification Error" to Satir("HATA: Kurulum doğrulaması başarısız", Tur.HATA),
        "X-Gold Baseband Update Failed. Defective Unit?" to Satir("HATA: Modem güncellenemedi; modem bölümü arızalı olabilir", Tur.HATA),
    )

    private val MOD = mapOf("Normal" to "normal", "Recovery" to "kurtarma", "DFU" to "DFU", "Restore" to "kurulum", "Port DFU" to "DFU", "WTF" to "DFU")
    private fun mod(s: String) = MOD[s.trim()] ?: s.trim()

    private class K(val re: Regex, val f: (MatchResult) -> Satir?)
    private fun k(p: String, f: (MatchResult) -> Satir?) = K(Regex(p, RegexOption.IGNORE_CASE), f)
    private fun a(t: String) = Satir(t, Tur.ADIM)
    private fun b(t: String) = Satir(t, Tur.BILGI)
    private fun ok(t: String) = Satir(t, Tur.BASARI)
    private fun h(t: String) = Satir(t, Tur.HATA)
    private fun u(t: String) = Satir(t, Tur.UYARI)
    private fun g(m: MatchResult, i: Int = 1) = m.groupValues[i].trim()

    /** Sıra önemli: özel kalıplar genel olanlardan önce */
    private val KURAL = listOf(
        k("^CIHAZIO_ESLESME yenileniyor") { Satir("Bilgisayardaki eski eşleşme kaydı telefonda geçersiz (telefon silinmiş). Kayıt silinip telefonla yeniden eşleşiliyor", Tur.UYARI) },
        k("^CIHAZIO_ESLESME sonuc (-?\\d+)") { m -> if (g(m) == "0") ok("Telefonla yeniden eşleşildi") else Satir("Telefonla eşleşilemedi (${Kurulum.lockdownTr(g(m).toInt())})", Tur.HATA) },
        k("^CIHAZIO_GUVEN") { Satir("Telefonda \"Bu bilgisayara güvenilsin mi?\" sorusuna Güven'e basın (ekran kilidi şifresi istenebilir)", Tur.UYARI) },
        k("^CIHAZIO_KILITLI") { Satir("Telefonun ekran kilidini açın; eşleşme için kilidin açık olması gerekiyor", Tur.UYARI) },
        k("Could not connect to lockdownd.*\\((-?\\d+)\\)") { m -> Satir("Telefonla bağlantı kurulamadı (${Kurulum.lockdownTr(g(m).toInt())})", Tur.HATA) },
        k("^Unable to place device into recovery mode from normal mode") { Satir("Telefon kurtarma moduna alınamadı", Tur.HATA) },
        k("^idevicerestore\\s+(\\S+)") { b("Yükleme aracı başlatıldı (sürüm ${g(it)})") },
        k("^Found device in (.+) mode") { ok("Telefon ${mod(g(it))} modda bulundu") },
        k("^Device mode changed from (.+) to (.+)") { b("Telefonun modu değişti: ${mod(g(it))} → ${mod(g(it, 2))}") },
        k("^ECID:\\s*(.+)") { b("Cihaz kimliği (ECID): ${g(it)}") },
        k("^Identified device as ([^,]+),\\s*(\\S+)") { ok("Cihaz tanındı: ${IPhone.modelAdi(g(it, 2))} (${g(it, 2)}, kart ${g(it)})") },
        k("^Device Product Version:\\s*(.+)") { b("Telefondaki iOS sürümü: ${g(it)}") },
        k("^Device Product Build:\\s*(.+)") { b("Telefondaki yapı numarası: ${g(it)}") },
        k("^IPSW Product Version:\\s*(.+)") { b("Yüklenecek iOS sürümü: ${g(it)}") },
        k("^IPSW Product Build:\\s*(\\S+)") { b("Yüklenecek yapı numarası: ${g(it)}") },
        k("^Device supports Image4:\\s*(\\S+)") { b("Cihaz yeni imza biçimini (Image4) " + if (g(it) == "true") "destekliyor" else "desteklemiyor") },
        k("^Variant:.*Erase") { b("Kurulum türü: Temiz kurulum (her şey silinir)") },
        k("^Variant:.*(Upgrade|Update)") { b("Kurulum türü: Güncelleme (veriler korunur)") },
        k("^Variant:\\s*(.+)") { b("Kurulum türü: ${g(it)}") },
        k("will erase all device data") { u("Bu işlem telefondaki tüm verileri silecek") },
        k("without erasing user data") { b("Bu işlem verileri silmeden güncelleyecek") },
        k("^Extracting BuildManifest") { a("Yazılım dosyasından sürüm bilgileri okunuyor") },
        k("^Extracting Restore.plist") { a("Yazılım dosyasından kurulum ayarları okunuyor") },
        k("^Extracting filesystem from IPSW") { a("Sistem dosyası (birkaç GB) yazılım dosyasından çıkarılıyor; birkaç dakika sürebilir") },
        k("^Extracting (\\S+)") { a("Dosyadan çıkarılıyor: ${bilesen(g(it))}") },
        k("^Checking IPSW for required components") { a("Yazılım dosyasında gerekli parçalar kontrol ediliyor") },
        k("^All required components found") { ok("Gerekli bütün parçalar dosyada mevcut") },
        k("^Getting ApNonce failed") { h("HATA: Telefondan imza anahtarı (ApNonce) alınamadı") },
        k("^Getting SepNonce failed") { h("HATA: Güvenlik işlemcisinden imza anahtarı (SepNonce) alınamadı") },
        k("^Getting ApNonce") { a("Telefondan tek kullanımlık imza anahtarı (ApNonce) alındı") },
        k("^Getting SepNonce") { a("Güvenlik işlemcisinden imza anahtarı (SepNonce) alındı") },
        k("^Unable to get nonce") { h("HATA: Telefondan imza anahtarı alınamadı") },
        k("^Trying to fetch new SHSH blob") { a("Apple'ın sunucusundan (gs.apple.com) bu cihaza özel kurulum izni isteniyor") },
        k("^Using cached SHSH") { b("Daha önce alınmış kurulum izni kullanılıyor") },
        k("^Unable to send TSS request") { h("HATA: Apple'ın imza sunucusuna (gs.apple.com) istek gönderilemedi") },
        k("^ERROR: Unable to send TSS request") { h("HATA: Apple'ın imza sunucusuna (gs.apple.com) istek gönderilemedi") },
        k("Unable to get SHSH blobs") { h("HATA: Apple kurulum iznini vermedi ya da izin alınamadı") },
        k("isn't eligible|not eligible|status=94") { h("HATA: Apple bu sürümü artık imzalamıyor (bu cihaza yüklenemez)") },
        k("^Received SHSH blobs") { ok("Apple kurulum iznini verdi") },
        k("^Received Baseband SHSH blobs") { ok("Modem için Apple kurulum izni alındı") },
        k("^Received (.+?),?\\s*Ticket$") { ok("İmza alındı: ${bilesen(g(it))}") },
        k("^Received (.+?) ticket") { ok("İmza alındı: ${bilesen(g(it))}") },
        k("^Received (.+)") { ok("Alındı: ${bilesen(g(it))}") },
        k("^Sending proxy payload failed") { h("HATA: Telefonun aracı internet bağlantısında veri gönderilemedi") },
        k("^Sending (.+?) TSS request") { a("Apple'dan imza isteniyor: ${bilesen(g(it))}") },
        k("^Sending (.+?) for (.+?)\\.\\.\\.") { a("${bilesen(g(it, 2))} için ${bilesen(g(it))} gönderiliyor") },
        k("^Sending filesystem now") { a("Sistem dosyaları telefona gönderiliyor (en uzun adım)") },
        k("^Done sending filesystem") { ok("Sistem dosyaları gönderildi") },
        k("^Filesystem validated") { ok("Sistem dosyaları doğrulandı") },
        k("^Validating the filesystem") { a("Sistem dosyaları doğrulanıyor") },
        k("^Sending APTicket") { a("Apple'ın kurulum izni (APTicket) telefona gönderiliyor") },
        k("^Sending (.+?) (?:data )?now") { a("Gönderiliyor: ${bilesen(g(it).removeSuffix(" data"))}") },
        k("^Sending (.+?) image list") { a("${bilesen(g(it))} dosya listesi gönderiliyor") },
        k("^Sending iBoot additional firmware files") { a("Başlatıcıya ek parça yazılımları gönderiliyor") },
        k("^Sending RecoveryOS version data") { a("Kurtarma sistemi sürüm bilgisi gönderiliyor") },
        k("^Sending data \\((\\d+) bytes\\)") { a("Veri gönderiliyor (${g(it).toLong() / 1024} KB)") },
        k("^Sending (\\S+?)(?: \\((\\d+) bytes\\))?\\.\\.\\.") { a("Telefona gönderiliyor: ${bilesen(g(it))}") },
        k("^Sending (.+)") { a("Telefona gönderiliyor: ${bilesen(g(it))}") },
        k("^Done sending (.+)") { ok("Gönderildi: ${bilesen(g(it).removeSuffix(" data").removeSuffix(" Data"))}") },
        k("^About to send (.+?)\\.*$") { a("Gönderime hazırlanıyor: ${bilesen(g(it))}") },
        k("^About to restore device") { a("Kurulum başlıyor") },
        k("^Not sending (.+?)\\.\\.\\.") { b("Gönderilmiyor (gerekli değil): ${bilesen(g(it))}") },
        k("^Connecting to (.+?) data port (\\d+)") { a("${bilesen(g(it))} için veri bağlantısı kuruluyor") },
        k("^Connecting now") { a("Telefondaki kurulum servisine bağlanılıyor") },
        k("^Connected to ASR") { ok("Sistem dosyası aktarım servisine bağlanıldı") },
        k("^Connected to (\\S+), version (\\d+)") { ok("Telefondaki kurulum servisine bağlanıldı (sürüm ${g(it, 2)})") },
        k("^connecting to DFU") { a("DFU moduna bağlanılıyor") },
        k("^Updating Baseband in progress") { a("Modem yazılımı güncelleniyor") },
        k("^Updating Baseband completed") { ok("Modem yazılımı güncellendi") },
        k("^Wrote baseband updater output") { b("Modem güncelleme kaydı kaydedildi") },
        k("^Entering recovery mode") { a("Telefon kurtarma moduna alınıyor (ekran kararıp kablo simgesi çıkacak)") },
        k("^Device entered recovery mode") { b("Telefon kurtarma moduna geçti") },
        k("^Waiting for device to enter restore mode") { a("Telefonun kurulum moduna geçmesi bekleniyor") },
        k("^Device (\\S+) has successfully entered restore mode") { ok("Telefon kurulum moduna geçti") },
        k("^Device is not responding, waiting for it to reappear") { u("Telefon yanıt vermiyor, yeniden bağlanması bekleniyor") },
        k("^Device reappeared") { ok("Telefon yeniden bağlandı") },
        k("^Rebooting restore mode device") { a("Telefon yeniden başlatılıyor") },
        k("^Personalizing IMG[34] component (\\S+?)\\.*$") { a("Bu cihaza özel imzalanıyor: ${bilesen(g(it))}") },
        k("^Not personalizing component (\\S+?)\\.*$") { b("İmzalanmıyor (gerekli değil): ${bilesen(g(it))}") },
        k("^Found (\\S+) component '?([^']+)'?") { b("Parça bulundu: ${bilesen(g(it, 2))}") },
        k("^Skipping missing optional component (.+)") { b("İsteğe bağlı parça yok, atlanıyor: ${bilesen(g(it))}") },
        k("^Getting firmware manifest") { a("Parça yazılımı listesi okunuyor") },
        k("^Hardware Information") { b("Donanım bilgileri alınıyor") },
        k("^BoardID:\\s*(.+)") { b("Kart kimliği: ${g(it)}") },
        k("^ChipID:\\s*(.+)") { b("İşlemci kimliği: ${g(it)}") },
        k("^UniqueChipID:\\s*(.+)") { b("Benzersiz çip kimliği: ${g(it)}") },
        k("^ProductionMode:\\s*(.+)") { b("Üretim modu: " + if (g(it) == "true") "evet (normal cihaz)" else "hayır") },
        k("^IMEI:\\s*(.+)") { b("IMEI: ${g(it)}") },
        k("^INFO: device serial number is (.+)") { b("Seri numarası: ${g(it)}") },
        k("^Previous restore exit status:\\s*(.+)") { b("Önceki kurulumun sonucu: ${g(it)}") },
        k("^Got status message") { b("Telefondan durum bilgisi geldi") },
        k("^Status:\\s*(.+)") { STATUS[g(it).trim()] ?: Satir("Telefon durumu: ${g(it)}", Tur.AYRINTI) },
        k("^RESTORE FAILED") { h("HATA: Kurulum başarısız oldu") },
        k("^DONE$|^Restored\\s*$|Restore successful|^Restore Finished") { ok("Kurulum başarıyla tamamlandı. Telefon yeniden başlıyor.") },
        k("^Checking if device requires stashbag") { a("Telefonun veri koruma anahtarı gerekip gerekmediği kontrol ediliyor") },
        k("^Device (does not require|requires) stashbag") { b(if (g(it).startsWith("does")) "Veri koruma anahtarı gerekmiyor" else "Veri koruma anahtarı gerekiyor") },
        k("^Committing stashbag|^Stashbag") { a("Veri koruma anahtarı kaydediliyor") },
        k("^Device will (not )?use nonce slots") { b("İmza anahtarı yuvaları " + if (it.groupValues[1].isNotEmpty()) "kullanılmayacak" else "kullanılacak") },
        k("^Starting FDR listener") { a("Fabrika kalibrasyon verisi (FDR) servisi başlatılıyor") },
        k("^Starting Reverse Proxy") { a("Telefonun internete erişimi için aracı bağlantı başlatılıyor") },
        k("^Checksum matches") { ok("Dosya bütünlüğü doğrulandı") },
        k("^Checksum does not match") { h("HATA: Dosya bütünlüğü tutmuyor (yazılım dosyası bozuk olabilir)") },
        k("^Verifying '(.+)'") { a("Doğrulanıyor: ${g(it)}") },
        k("^Using cached filesystem") { b("Daha önce çıkarılmış sistem dosyası kullanılıyor") },
        k("^Removing (.+)") { b("Geçici dosya siliniyor") },
        k("^Panic log is available") { u("Telefonda panic kaydı oluştu") },
        k("^\\*\\*\\* restored crashed") { h("HATA: Telefondaki kurulum servisi çöktü") },
        k("^Could not resolve host") { h("HATA: İnternet adresi çözülemedi (internet bağlantısını kontrol edin)") },
        k("SSL (connect|error|certificate|routines)|schannel|SEC_E_|certificate (verify|problem)|unable to get local issuer") { h("HATA: Güvenli bağlantı kurulamadı (bilgisayarın saatini ve internet bağlantısını kontrol edin)") },
        k("timed out|Timeout") { h("HATA: Bağlantı zaman aşımına uğradı") },
        k("^Waiting for device") { a("Telefonun bağlanması bekleniyor") },
        k("^Cleaning up") { b("Geçici dosyalar temizleniyor") },
        k("^ERROR:.*TSS") { h("HATA: Apple'ın imza sunucusundan gelen yanıt işlenemedi; biraz sonra tekrar deneyin") },
        k("^ERROR:.*(required .+ in (parameters|request)|Missing required)") { h("HATA: İmza isteği için gereken bilgi telefondan alınamadı; telefonu yeniden bağlayıp tekrar deneyin") },
        k("^ERROR:.*(manifest|Manifest|node|entry|blob|digest|TicketName)") { h("HATA: Yazılım dosyasında beklenen bilgi yok; dosya bu cihaza uygun değil ya da bozuk olabilir") },
        k("^ERROR:.*\\b(open|read|write|extract)") { h("HATA: Dosya açılamadı ya da okunamadı; diskte yer olduğundan emin olun") },
        k("^ERROR:") { h("HATA: Kurulum aracı bir hata bildirdi (ayrıntı \"Ham kayıt\" bölümünde)") },
        k("^WARNING:") { Satir(it.value, Tur.AYRINTI) },
    )

    /** "Yonkers,SysTopPatch1: 45.0%" gibi parça ilerleme satırı: o anki adımın adı */
    fun ilerlemeAdi(line: String): String? {
        val m = Regex("^(.+?):\\s*\\[?[=#\\- ]*\\]?\\s*\\d{1,3}(?:\\.\\d+)?%$").find(line.trim()) ?: return null
        return when (m.groupValues[1].trim().lowercase()) {
            "uploading filesystem" -> "Sistem dosyaları gönderiliyor"
            "verifying filesystem" -> "Sistem dosyaları doğrulanıyor"
            "flashing firmware" -> "Donanım yazılımı yazılıyor"
            "extracting" -> "Yazılım dosyası açılıyor"
            "downloading" -> "İndiriliyor"
            "verifying" -> "Yazılım dosyası doğrulanıyor"
            "uploading" -> "Başlatıcı dosyalar gönderiliyor"
            else -> "${bilesen(m.groupValues[1])} gönderiliyor"
        }
    }

    fun cevir(line: String): Satir? {
        val l = line.trim()
        if (l.isEmpty()) return null
        // Yalnızca ilerleme: "[====    ]  45.5%" ya da "Yonkers,SysTopPatch1: 45.0%"
        if (Regex("^\\[?[=#\\- ]*\\]?\\s*\\d{1,3}(\\.\\d+)?%$").matches(l) || ilerlemeAdi(l) != null) return null
        // restored işlemi: "Updating gas gauge software (47)"
        Regex("^(.+?)\\s*\\((\\d{1,3})\\)$").find(l)?.let { m ->
            val ad = m.groupValues[1].trim()
            ISLEM[ad]?.let { return a(if (ad == "Unknown operation") "$it (işlem ${m.groupValues[2]})" else it) }
        }
        for (r in KURAL) r.re.find(l)?.let { m -> r.f(m)?.let { return it } }
        return Satir(l, Tur.AYRINTI)
    }
}
