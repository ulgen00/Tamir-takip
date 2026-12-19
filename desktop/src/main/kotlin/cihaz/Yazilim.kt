package com.cepatolyesi.app.cihaz

import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest

/**
 * iPhone'a yazılım (iOS) yükleme: Apple'ın hâlâ imzaladığı sürümler api.ipsw.me'den öğrenilir,
 * dosya Apple'ın sunucusundan indirilir, idevicerestore ile yüklenir.
 */
object Yazilim {
    /** Yükleme sürerken true: cihaz listesi yoklaması durur */
    @Volatile var mesgul = false
    data class Surum(val kod: String, val surum: String, val yapi: String, val url: String, val boyut: Long, val sha1: String, val tarih: String) {
        val dosyaAdi get() = url.substringAfterLast('/')
    }

    /** İmzalı (yüklenebilir) sürümler, yeniden eskiye */
    fun imzali(kod: String): List<Surum> {
        val c = URI("https://api.ipsw.me/v4/device/$kod?type=ipsw").toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 30000; c.setRequestProperty("Accept", "application/json")
        if (c.responseCode != 200) error("Sürüm listesi alınamadı (${c.responseCode})")
        return imzaliCoz(c.inputStream.bufferedReader().readText())
    }
    fun imzaliCoz(json: String): List<Surum> {
        val a = JSONObject(json).optJSONArray("firmwares") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optBoolean("signed") }.map {
            Surum(it.optString("identifier"), it.optString("version"), it.optString("buildid"), it.optString("url"), it.optLong("filesize"), it.optString("sha1sum"), it.optString("releasedate").take(10))
        }
    }

    /** Yazılım dosyalarının saklandığı klasör (bir kez inen dosya sonraki cihazlarda tekrar kullanılır) */
    val klasor: File get() = File(System.getProperty("user.home"), "Cihazio/yazilim").apply { mkdirs() }
    fun yerel(s: Surum) = File(klasor, s.dosyaAdi)
    fun hazir(s: Surum) = yerel(s).let { it.isFile && it.length() == s.boyut }

    /**
     * İndirir; yarım kalan indirme kaldığı yerden devam eder. Bitince SHA-1 kontrolü yapılır.
     * ilerleme(inen, toplam); iptal() true dönerse durur.
     */
    fun indir(s: Surum, ilerleme: (Long, Long) -> Unit, iptal: () -> Boolean): File {
        val f = yerel(s); val part = File(f.path + ".part")
        if (hazir(s)) return f
        var have = if (part.isFile) part.length() else 0L
        val c = URI(s.url).toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 60000
        if (have > 0) c.setRequestProperty("Range", "bytes=$have-")
        val code = c.responseCode
        if (code == 200) have = 0 else if (code != 206) error("İndirme başlamadı ($code)")
        RandomAccessFile(part, "rw").use { out ->
            out.setLength(have); out.seek(have)
            c.inputStream.use { inp ->
                val buf = ByteArray(1 shl 16); var last = 0L
                while (true) {
                    if (iptal()) error("İndirme durduruldu")
                    val n = inp.read(buf); if (n < 0) break
                    out.write(buf, 0, n); have += n
                    if (have - last > 1_000_000) { ilerleme(have, s.boyut); last = have }
                }
            }
        }
        ilerleme(have, s.boyut)
        if (s.sha1.isNotBlank() && sha1(part) != s.sha1.lowercase()) { part.delete(); error("İnen dosya bozuk çıktı, tekrar indirin") }
        f.delete(); if (!part.renameTo(f)) error("Dosya kaydedilemedi")
        return f
    }
    fun sha1(f: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        f.inputStream().use { i -> val b = ByteArray(1 shl 16); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Bilgisayardaki .ipsw dosyası: içindeki BuildManifest.plist'ten sürüm ve desteklenen modeller okunur */
    data class Yerel(val dosya: File, val surum: String, val yapi: String, val modeller: List<String>) {
        fun uyar(kod: String) = kod.isBlank() || modeller.isEmpty() || kod in modeller
    }
    fun yerelOku(f: File): Yerel {
        if (!f.isFile) error("Dosya bulunamadı")
        java.util.zip.ZipFile(f).use { z ->
            val e = z.getEntry("BuildManifest.plist") ?: error("Bu dosya bir iPhone yazılımı (.ipsw) değil")
            val text = z.getInputStream(e).use { it.readBytes() }.toString(Charsets.UTF_8)
            if (!text.trimStart().startsWith("<")) error("Yazılım bilgisi okunamadı (ikili plist)")
            val m = Plist.parse(text) as? Map<*, *> ?: error("Yazılım bilgisi okunamadı")
            val types = (m["SupportedProductTypes"] as? List<*>)?.map { it.toString() }.orEmpty()
            return Yerel(f, m["ProductVersion"]?.toString().orEmpty(), m["ProductBuildVersion"]?.toString().orEmpty(), types)
        }
    }

    /** idevicerestore çıktısındaki adım ve yüzde */
    data class Adim(val metin: String, val yuzde: Double?)
    fun adimCoz(line: String): Adim? {
        val pct = Regex("(\\d{1,3}(?:\\.\\d+)?)\\s*%").find(line)?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
        val l = line.trim()
        val tr = when {
            l.contains("Extracting", true) -> "Dosyalar açılıyor"
            l.contains("Requesting", true) && l.contains("shsh", true) || l.contains("TSS", false) -> "Apple'dan imza alınıyor"
            l.contains("Sending filesystem", true) || l.contains("Uploading filesystem", true) -> "Sistem dosyaları gönderiliyor"
            l.contains("Verifying restore", true) || l.contains("Verifying", true) && l.contains("filesystem", true) -> "Doğrulanıyor"
            l.contains("Flashing firmware", true) || l.contains("Updating", true) && l.contains("firmware", true) -> "Donanım yazılımı yazılıyor"
            l.contains("Entering recovery", true) -> "Kurtarma moduna alınıyor"
            l.contains("Sending iBEC", true) || l.contains("Sending iBSS", true) || l.contains("Sending", true) && l.contains("kernel", true) -> "Başlatıcı dosyalar gönderiliyor"
            l.contains("Waiting for device", true) -> "Cihaz bekleniyor"
            l.contains("Restoring image", true) || l.contains("Writing", true) -> "Yazılım yazılıyor"
            l.contains("DONE", false) || l.contains("Restore finished", true) -> "Tamamlandı"
            pct != null -> null
            else -> return if (l.length > 3) Adim(l.take(120), null) else null
        }
        return Adim(tr ?: "", pct)
    }

    /**
     * Yükleme. sil=true: temiz kurulum (veriler silinir, "Geri yükle"); false: güncelleme (veriler kalır).
     * udid normal moddaki cihaz için, ecid kurtarma/DFU modundaki için.
     */
    fun yukle(ipsw: File, sil: Boolean, udid: String?, ecid: String?, onLine: (String) -> Unit): Process {
        // Önbellek kullanıcı klasöründe (program klasörü yazılamaz olabilir)
        val args = mutableListOf("-y", "-C", File(klasor, "onbellek").apply { mkdirs() }.path)
        if (sil) args += "-e"
        if (!udid.isNullOrBlank()) { args += "-u"; args += udid }
        else if (!ecid.isNullOrBlank()) { args += "-i"; args += ecid }
        args += ipsw.path
        return Araclar.start("idevicerestore", args, onLine)
    }

    /** idevicerestore hata koduna göre Türkçe açıklama (bilinen sık hatalar) */
    fun hataAciklama(log: String): String = when {
        log.contains("Unable to place device into recovery mode", true) -> "Telefon kurtarma moduna alınamadı (bağlantı/eşleşme kurulamadı). Kabloyu çıkarıp takıp tekrar deneyin; olmazsa telefonu elle kurtarma moduna alıp öyle yükleyin."
        log.contains("not signed", true) || log.contains("This device isn't eligible", true) -> "Apple bu sürümü artık imzalamıyor. Listeyi yenileyip imzalı sürümü seçin."
        log.contains("Unable to connect to device", true) || log.contains("No device found", true) -> "Cihaz bulunamadı. Kabloyu değiştirip tekrar deneyin; gerekirse kurtarma/DFU moduna alın."
        log.contains("NAND", true) || log.contains("storage", true) && log.contains("fail", true) -> "Depolama hatası. Depolama (NAND) arızalı olabilir."
        log.contains("baseband", true) -> "Modem (baseband) yazılımı yüklenemedi. Modem bölümü arızalı olabilir."
        log.contains("ERROR: Unable to send", true) -> "Bağlantı koptu. Kabloyu ve USB girişini değiştirin, arka USB girişini deneyin."
        else -> "Yükleme tamamlanamadı. Ayrıntılar aşağıdaki kayıtta."
    }

    /** DFU moduna alma tuş sırası (model ailesine göre) */
    fun dfuTalimati(kod: String): String {
        val n = Regex("iPhone(\\d+),").find(kod)?.groupValues?.get(1)?.toIntOrNull() ?: 99
        return when {
            n <= 8 -> "1. Telefonu kabloyla bağlayın.\n2. Güç ve Ana Ekran (Home) tuşlarını birlikte 8 saniye basılı tutun.\n3. Güç tuşunu bırakın, Home tuşunu ekranda bir şey çıkmadan 5–10 saniye daha tutun.\n4. Ekran siyah kalırsa DFU modundadır."
            n == 9 -> "1. Telefonu kabloyla bağlayın.\n2. Güç ve Sesi Kısma tuşlarını birlikte 8 saniye basılı tutun.\n3. Güç tuşunu bırakın, Sesi Kısma tuşunu 5–10 saniye daha tutun.\n4. Ekran siyah kalırsa DFU modundadır."
            else -> "1. Telefonu kabloyla bağlayın.\n2. Sesi Açma tuşuna basıp bırakın, Sesi Kısma tuşuna basıp bırakın.\n3. Yan tuşu ekran kararana kadar basılı tutun, sonra yan tuşu bırakmadan Sesi Kısma tuşunu da 5 saniye basılı tutun.\n4. Yan tuşu bırakın, Sesi Kısma'yı 10 saniye daha tutun.\n5. Ekran siyah kalırsa DFU modundadır (Apple logosu çıkarsa baştan deneyin)."
        }
    }
}
