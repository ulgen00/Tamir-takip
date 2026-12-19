package com.cepatolyesi.app.cihaz

/** iPhone: libimobiledevice araçlarıyla bilgi okuma, kurtarma modu */
object IPhone {
    /** Ürün kodu → satış adı */
    val MODELLER = mapOf(
        "iPhone7,2" to "iPhone 6", "iPhone7,1" to "iPhone 6 Plus", "iPhone8,1" to "iPhone 6s", "iPhone8,2" to "iPhone 6s Plus", "iPhone8,4" to "iPhone SE",
        "iPhone9,1" to "iPhone 7", "iPhone9,3" to "iPhone 7", "iPhone9,2" to "iPhone 7 Plus", "iPhone9,4" to "iPhone 7 Plus",
        "iPhone10,1" to "iPhone 8", "iPhone10,4" to "iPhone 8", "iPhone10,2" to "iPhone 8 Plus", "iPhone10,5" to "iPhone 8 Plus",
        "iPhone10,3" to "iPhone X", "iPhone10,6" to "iPhone X", "iPhone11,2" to "iPhone XS", "iPhone11,4" to "iPhone XS Max", "iPhone11,6" to "iPhone XS Max",
        "iPhone11,8" to "iPhone XR", "iPhone12,1" to "iPhone 11", "iPhone12,3" to "iPhone 11 Pro", "iPhone12,5" to "iPhone 11 Pro Max",
        "iPhone12,8" to "iPhone SE (2. nesil)", "iPhone13,1" to "iPhone 12 mini", "iPhone13,2" to "iPhone 12", "iPhone13,3" to "iPhone 12 Pro", "iPhone13,4" to "iPhone 12 Pro Max",
        "iPhone14,4" to "iPhone 13 mini", "iPhone14,5" to "iPhone 13", "iPhone14,2" to "iPhone 13 Pro", "iPhone14,3" to "iPhone 13 Pro Max", "iPhone14,6" to "iPhone SE (3. nesil)",
        "iPhone14,7" to "iPhone 14", "iPhone14,8" to "iPhone 14 Plus", "iPhone15,2" to "iPhone 14 Pro", "iPhone15,3" to "iPhone 14 Pro Max",
        "iPhone15,4" to "iPhone 15", "iPhone15,5" to "iPhone 15 Plus", "iPhone16,1" to "iPhone 15 Pro", "iPhone16,2" to "iPhone 15 Pro Max",
        "iPhone17,3" to "iPhone 16", "iPhone17,4" to "iPhone 16 Plus", "iPhone17,1" to "iPhone 16 Pro", "iPhone17,2" to "iPhone 16 Pro Max", "iPhone17,5" to "iPhone 16e",
        "iPhone18,3" to "iPhone 17", "iPhone18,4" to "iPhone Air", "iPhone18,1" to "iPhone 17 Pro", "iPhone18,2" to "iPhone 17 Pro Max",
    )
    fun modelAdi(kod: String) = MODELLER[kod] ?: kod

    /** Bağlı iPhone'lar: normal moddakiler (UDID) ve kurtarma/DFU modundakiler (ECID) */
    fun liste(): List<Cihaz> {
        val out = mutableListOf<Cihaz>()
        Araclar.run("idevice_id", "-l", timeoutSec = 8).cikti.lines().map { it.trim() }.filter { it.length >= 20 }.distinct()
            .forEach { u -> val k = kodu(u); out += Cihaz(Cihaz.Tur.IPHONE, u, marka = "Apple", model = if (k.isBlank()) "" else modelAdi(k), kod = k) }
        kurtarmaModu()?.let { out += it }
        return out
    }

    /** UDID → model kodu (bir kez okunur; güven onayı verilmemişse boş kalır, sonra tekrar denenir) */
    private val kodlar = java.util.concurrent.ConcurrentHashMap<String, String>()
    private fun kodu(udid: String): String = kodlar[udid] ?: run {
        // -s: eşleşme istemeden okunur (kurulum ekranındaki ya da henüz "Güven" denmemiş telefonda da çalışır)
        val r = Araclar.run("ideviceinfo", "-u", udid, "-s", "-k", "ProductType", timeoutSec = 6)
        val k = r.cikti.trim().takeIf { r.ok && it.startsWith("iPhone") }.orEmpty()
        if (k.isNotBlank()) kodlar[udid] = k
        k
    }

    /** irecovery -q: kurtarma ya da DFU modunda bekleyen cihaz */
    fun kurtarmaModu(): Cihaz? {
        val r = Araclar.run("irecovery", "-q", timeoutSec = 6)
        if (!r.ok) return null
        return kurtarmaCoz(r.cikti)
    }
    fun kurtarmaCoz(text: String): Cihaz? {
        val m = text.lines().mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim().uppercase() to l.substring(it + 1).trim() } }.toMap()
        val mode = m["MODE"] ?: return null
        val product = m["PRODUCT"].orEmpty()
        val ecid = m["ECID"].orEmpty()
        val d = if (mode.contains("DFU", true)) Cihaz.Durum.DFU else Cihaz.Durum.KURTARMA
        return Cihaz(Cihaz.Tur.IPHONE, "ecid:$ecid", d, "Apple", modelAdi(product), product, ekstra = listOfNotNull("Mod" to mode, m["NONC"]?.let { "Nonce" to it }))
    }

    /** Ayrıntılı bilgi; telefon "Bu Bilgisayara Güven" sorusunu bekliyorsa durum GUVEN_BEKLIYOR olur */
    fun oku(udid: String): Cihaz {
        val base = Cihaz(Cihaz.Tur.IPHONE, udid, marka = "Apple")
        val r = Araclar.run("ideviceinfo", "-u", udid, "-x", timeoutSec = 15)
        if (!r.ok) {
            val msg = (r.hata + r.cikti)
            // Eşleşmeden okunabilen temel bilgiler (model, iOS, aktivasyon durumu)
            val basit = Plist.parse(Araclar.run("ideviceinfo", "-u", udid, "-s", "-x", timeoutSec = 10).cikti) as? Map<*, *>
            val esles = Araclar.run("idevicepair", "-u", udid, "pair", timeoutSec = 10)
            if (esles.ok) return oku2(udid)
            if (basit != null) {
                val d = coz(udid, basit, null, null, null, null)
                // Aktive edilmemiş (kurulum ekranındaki) telefonda güven sorusu çıkmaz: temel bilgilerle hazır sayılır
                return if (d.aktivasyon != "Activated")
                    d.copy(ekstra = d.ekstra + ("Not" to "Telefon kurulum ekranında; pil ve depolama gibi ayrıntılar kurulumdan sonra okunur"))
                else d.copy(durum = Cihaz.Durum.GUVEN_BEKLIYOR)
            }
            if (msg.contains("pair", true) || msg.contains("lockdown", true) || msg.contains("trust", true)) return base.copy(durum = Cihaz.Durum.GUVEN_BEKLIYOR)
            return base.copy(durum = Cihaz.Durum.BAGLANAMADI, ekstra = listOf("Hata" to msg.trim().take(200)))
        }
        val info = Plist.parse(r.cikti) as? Map<*, *> ?: return base.copy(durum = Cihaz.Durum.BAGLANAMADI)
        return tam(udid, info)
    }

    /** Eşleşmiş telefonda bütün bilgiler (disk, pil, Bul) */
    private fun tam(udid: String, info: Map<*, *>): Cihaz {
        val disk = Plist.parse(Araclar.run("ideviceinfo", "-u", udid, "-q", "com.apple.disk_usage", "-x", timeoutSec = 10).cikti) as? Map<*, *>
        val bat = Plist.parse(Araclar.run("ideviceinfo", "-u", udid, "-q", "com.apple.mobile.battery", "-x", timeoutSec = 10).cikti) as? Map<*, *>
        val ioreg = Plist.parse(Araclar.run("idevicediagnostics", "-u", udid, "ioregentry", "AppleSmartBattery", timeoutSec = 15).cikti)
        val fmip = Plist.parse(Araclar.run("ideviceinfo", "-u", udid, "-q", "com.apple.fmip", "-x", timeoutSec = 10).cikti) as? Map<*, *>
        // Kurumsal yönetim (MDM): yapılandırma ve yüklü profiller
        val bulut = Plist.parse(Araclar.run("cihazio-kurulum", "-u", udid, "durum", timeoutSec = 15).cikti) as? Map<*, *>
        val profiller = Plist.parse(Araclar.run("cihazio-kurulum", "-u", udid, "profiller", timeoutSec = 15).cikti) as? Map<*, *>
        val d = coz(udid, info, disk, bat, ioreg, fmip)
        return d.copy(kontroller = Kontrol.iphone(info, bat, ioreg, bulut, profiller))
    }

    private fun oku2(udid: String): Cihaz {
        val r = Araclar.run("ideviceinfo", "-u", udid, "-x", timeoutSec = 15)
        val info = Plist.parse(r.cikti) as? Map<*, *> ?: return Cihaz(Cihaz.Tur.IPHONE, udid, Cihaz.Durum.GUVEN_BEKLIYOR, "Apple")
        return tam(udid, info)
    }

    fun coz(udid: String, info: Map<*, *>, disk: Map<*, *>?, bat: Map<*, *>?, ioreg: Any?, fmip: Map<*, *>?): Cihaz {
        fun s(k: String) = info[k]?.toString().orEmpty()
        val kod = s("ProductType")
        val total = (disk?.get("TotalDiskCapacity") as? Long) ?: (disk?.get("TotalDataCapacity") as? Long)
        val free = disk?.get("TotalDataAvailable") as? Long
        val pil = Pil.coz(ioreg)
        val fmi = (fmip?.get("IsAssociated") ?: fmip?.get("FMIPEnabled")) as? Boolean
        val renk = renkAdi(s("DeviceEnclosureColor").ifBlank { s("DeviceColor") })
        return Cihaz(
            Cihaz.Tur.IPHONE, udid, Cihaz.Durum.HAZIR, "Apple", modelAdi(kod), kod,
            surum = listOf("iOS", s("ProductVersion"), s("BuildVersion").takeIf { it.isNotBlank() }?.let { "($it)" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" "),
            seri = s("SerialNumber"), imei = s("InternationalMobileEquipmentIdentity"), imei2 = s("InternationalMobileEquipmentIdentity2"),
            renk = renk, depolama = total?.let(Cihaz::gb).orEmpty(), bosAlan = free?.let(Cihaz::gbExact).orEmpty(),
            pilSaglik = pil.saglik, pilDongu = pil.dongu, pilSeviye = (bat?.get("BatteryCurrentCapacity") as? Long)?.toInt() ?: pil.seviye, pilSicaklik = pil.sicaklik,
            aktivasyon = s("ActivationState"), kilit = fmi, kilitNot = when (fmi) { true -> "Bul (Find My) açık"; false -> "Bul (Find My) kapalı"; null -> "" },
            ekstra = listOfNotNull(
                s("ModelNumber").takeIf { it.isNotBlank() }?.let { "Model no" to (it + s("RegionInfo")) },
                s("HardwareModel").takeIf { it.isNotBlank() }?.let { "Kart" to it },
                s("BasebandVersion").takeIf { it.isNotBlank() }?.let { "Modem" to it },
                s("PhoneNumber").takeIf { it.isNotBlank() }?.let { "Hat" to it },
                s("WiFiAddress").takeIf { it.isNotBlank() }?.let { "Wi-Fi MAC" to it },
                pil.tasarim?.let { "Pil kapasitesi" to "${pil.tam ?: "?"} / $it mAh" },
                (info["PasswordProtected"] as? Boolean)?.let { "Ekran kilidi" to if (it) "Var" else "Yok" },
            ),
        )
    }

    /** Kasa rengi kodu → ad (kodlar modele göre değişir; bilinmeyen kod olduğu gibi kalır) */
    fun renkAdi(c: String): String = when (c.lowercase()) { "", "unknown" -> ""; "1", "#ffffff", "#e1e4e3" -> "Beyaz"; "2", "#000000", "#3b3b3c", "#272728" -> "Siyah"; else -> c }

    /** Kurtarma moduna alır (yazılım yüklemeden önce ya da açılmayan cihaz için) */
    fun kurtarmayaAl(udid: String) = Araclar.run("ideviceenterrecovery", udid, timeoutSec = 20)
    /** Kurtarma modundan normal açılışa döndürür */
    fun kurtarmadanCik() = Araclar.run("irecovery", "-n", timeoutSec = 20)
}

/** AppleSmartBattery (ioreg) bilgisinden pil sağlığı */
data class Pil(val saglik: Int?, val dongu: Int?, val tam: Int?, val tasarim: Int?, val seviye: Int?, val sicaklik: Double?) {
    companion object {
        fun coz(ioreg: Any?): Pil {
            fun n(k: String) = (Plist.find(ioreg, k) as? Number)?.toInt()
            val design = n("DesignCapacity")
            val full = n("AppleRawMaxCapacity") ?: n("NominalChargeCapacity")
            val pct = n("MaximumCapacityPercent")
            val health = pct ?: if (design != null && design > 0 && full != null && full > 0) ((full * 100.0 / design).toInt()).coerceAtMost(100) else null
            return Pil(health, n("CycleCount"), full, design, n("CurrentCapacity")?.takeIf { it in 0..100 }, n("Temperature")?.let { it / 100.0 })
        }
    }
}
