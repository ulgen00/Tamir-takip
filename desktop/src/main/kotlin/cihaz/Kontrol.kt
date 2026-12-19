package com.cepatolyesi.app.cihaz

import com.cepatolyesi.app.TestItem

/**
 * Kabloyla okunan bilgilerden otomatik kontroller (test sonucuna eklenir).
 * r: "ok" geçti, "fail" sorunlu, "skip" bilgi / denenemedi.
 */
object Kontrol {
    // ---------------- iPhone ----------------

    /** Satış bölgesi (model numarasının sonundaki bölge kodu) */
    val BOLGE = mapOf(
        "TU" to "Türkiye", "LL" to "ABD", "B" to "İngiltere / İrlanda", "ZD" to "Avrupa", "ZP" to "Hong Kong", "CH" to "Çin", "J" to "Japonya",
        "KH" to "Güney Kore", "X" to "Avustralya", "C" to "Kanada", "AE" to "BAE", "AB" to "Suudi Arabistan / Körfez", "RU" to "Rusya",
        "TA" to "Tayvan", "HN" to "Hindistan", "ZA" to "Singapur", "FD" to "Avusturya / İsviçre", "DN" to "Almanya / Hollanda", "FN" to "Fransa",
        "T" to "İtalya", "Y" to "İspanya", "PO" to "Portekiz", "MG" to "Macaristan", "PL" to "Polonya", "CZ" to "Çekya", "GR" to "Yunanistan",
        "KN" to "İskandinavya", "TH" to "Tayland", "MY" to "Malezya", "PP" to "Filipinler", "ID" to "Endonezya", "VN" to "Vietnam",
        "LZ" to "Şili / Peru / Paraguay", "BZ" to "Brezilya", "E" to "Meksika", "LE" to "Arjantin", "AH" to "Bahreyn / Kuveyt", "IP" to "İsrail",
        "NF" to "Belçika / Fransa", "ZG" to "Danimarka", "SO" to "Güney Afrika", "QL" to "İtalya / İspanya", "QN" to "İskandinavya",
    )
    fun bolge(regionInfo: String): String? {
        val k = regionInfo.substringBefore('/').trim().uppercase().ifBlank { return null }
        return BOLGE[k] ?: k
    }

    fun iphone(info: Map<*, *>, bat: Map<*, *>?, ioreg: Any?, bulut: Map<*, *>?, profiller: Map<*, *>?): List<TestItem> {
        fun s(k: String) = info[k]?.toString().orEmpty()
        val out = mutableListOf<TestItem>()
        // Şarj girişi: telefon kabloyla bağlı olduğu için güç algılanmalı
        val takili = (bat?.get("ExternalConnected") as? Boolean) ?: (Plist.find(ioreg, "ExternalConnected") as? Boolean)
        val sarjOluyor = (bat?.get("BatteryIsCharging") as? Boolean) ?: (Plist.find(ioreg, "IsCharging") as? Boolean)
        val akim = (Plist.find(ioreg, "InstantAmperage") ?: Plist.find(ioreg, "Amperage")) as? Number
        val volt = Plist.find(ioreg, "Voltage") as? Number
        val watt = (Plist.find(ioreg, "AdapterDetails") as? Map<*, *>)?.get("Watts") as? Number
        if (takili != null) {
            val not = listOfNotNull(
                if (sarjOluyor == true) "şarj oluyor" else if (takili) "güç algılandı" else null,
                akim?.toInt()?.takeIf { it > 0 }?.let { "$it mA" },
                volt?.toInt()?.takeIf { it > 1000 }?.let { "%.2f V".format(it / 1000.0) },
                watt?.toInt()?.takeIf { it > 0 }?.let { "adaptör $it W" },
            ).joinToString(" · ")
            out += TestItem("sarjgirisi", "Şarj girişi", if (takili) "ok" else "fail", if (takili) not else "Kablo takılı ama güç algılanmadı (şarj soketi / şarj entegresi)")
        }
        // Modem: IMEI varken modem sürümü okunamıyorsa şebeke bölümü arızalı olabilir
        val modem = s("BasebandVersion")
        if (modem.isNotBlank()) out += TestItem("modem", "Modem (baseband)", "ok", modem)
        else if (s("InternationalMobileEquipmentIdentity").isNotBlank() || s("ActivationState") == "Activated")
            out += TestItem("modem", "Modem (baseband)", "fail", "Modem yazılımı okunamadı (şebeke yok / modem arızası olabilir)")
        // SIM
        when (val sim = s("SIMStatus")) {
            "" -> {}
            "kCTSIMSupportSIMStatusReady" -> out += TestItem("sim", "SIM kart", "ok", "Takılı" + s("IntegratedCircuitCardIdentity").takeIf { it.isNotBlank() }?.let { " · ICCID $it" }.orEmpty())
            "kCTSIMSupportSIMStatusNotInserted" -> out += TestItem("sim", "SIM kart", "skip", "SIM takılı değil")
            "kCTSIMSupportSIMStatusPINLocked" -> out += TestItem("sim", "SIM kart", "fail", "SIM PIN kilitli")
            "kCTSIMSupportSIMStatusPUKLocked" -> out += TestItem("sim", "SIM kart", "fail", "SIM PUK kilitli")
            "kCTSIMSupportSIMStatusOperatorLocked" -> out += TestItem("sim", "SIM kart", "fail", "Operatör kilitli (bu SIM'i kabul etmiyor)")
            else -> out += TestItem("sim", "SIM kart", "skip", sim.removePrefix("kCTSIMSupportSIMStatus"))
        }
        // Wi-Fi ve Bluetooth çipi: adresleri okunamıyorsa çip/kart sorunu olabilir
        val wifi = s("WiFiAddress"); val bt = s("BluetoothAddress")
        if (s("ActivationState") == "Activated") {
            val eksik = listOfNotNull("Wi-Fi".takeIf { wifi.isBlank() }, "Bluetooth".takeIf { bt.isBlank() })
            out += TestItem("wifibt", "Wi-Fi / Bluetooth çipi", if (eksik.isEmpty()) "ok" else "fail",
                if (eksik.isEmpty()) "Adresler okundu" else eksik.joinToString(" ve ") + " adresi okunamadı (çip arızası olabilir)")
        }
        // Satış bölgesi
        bolge(s("RegionInfo"))?.let { b -> out += TestItem("bolge", "Satış bölgesi", if (b == "Türkiye") "ok" else "skip", b + if (b != "Türkiye") " (yurt dışı cihaz; IMEI kaydını kontrol edin)" else "") }
        // Kurumsal yönetim (MDM / Apple Business): uzaktan kilitlenebilir, sıfırlansa da geri gelir
        val org = bulut?.get("OrganizationName")?.toString().orEmpty()
        val mdmUrl = bulut?.get("ConfigurationURL")?.toString().orEmpty()
        val denetimli = bulut?.get("IsSupervised") as? Boolean
        val profil = (profiller?.get("ProfileMetadata") as? Map<*, *>)?.values?.mapNotNull { (it as? Map<*, *>)?.get("PayloadDisplayName")?.toString() }.orEmpty()
        if (bulut != null || profiller != null) {
            val sorun = org.isNotBlank() || mdmUrl.isNotBlank() || bulut?.get("IsMDMUnremovable") == true
            val not = listOfNotNull(
                org.takeIf { it.isNotBlank() }?.let { "Kurum: $it" },
                "Uzaktan yönetim kaydı var".takeIf { mdmUrl.isNotBlank() },
                "Denetimli (supervised)".takeIf { denetimli == true },
                profil.takeIf { it.isNotEmpty() }?.let { "Profiller: " + it.joinToString(", ").take(120) },
            ).joinToString(" · ").ifBlank { "Kurumsal yönetim yok" }
            out += TestItem("mdm", "Kurumsal kilit (MDM)", if (sorun) "fail" else if (profil.isNotEmpty() || denetimli == true) "skip" else "ok", not)
        }
        return out
    }

    // ---------------- Android ----------------

    class AndroidGirdi(
        val props: Map<String, String>, val battery: String, val su: String, val sensors: String, val camera: String,
        val getevent: String, val dpm: String, val meminfo: String,
    )

    fun android(g: AndroidGirdi): List<TestItem> {
        val p = g.props
        val out = mutableListOf<TestItem>()
        val b = g.battery.lines().mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim() to l.substring(it + 1).trim() } }.toMap()
        // Şarj girişi
        if (b.isNotEmpty()) {
            val usb = b["USB powered"] == "true"; val ac = b["AC powered"] == "true"; val kablosuz = b["Wireless powered"] == "true"
            val akim = b["Max charging current"]?.toLongOrNull()?.takeIf { it > 0 }?.let { "${it / 1000} mA" }
            val ok = usb || ac || kablosuz
            out += TestItem("sarjgirisi", "Şarj girişi", if (ok) "ok" else "fail",
                if (ok) listOfNotNull(if (usb) "USB ile güç algılandı" else if (ac) "Adaptör algılandı" else "Kablosuz şarj", akim).joinToString(" · ") else "Kablo takılı ama güç algılanmadı (şarj soketi)")
        }
        // SIM
        p["gsm.sim.state"]?.split(',')?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { st ->
            out += when (st) {
                "READY", "LOADED" -> TestItem("sim", "SIM kart", "ok", listOfNotNull("Takılı", p["gsm.sim.operator.alpha"]?.split(',')?.firstOrNull { it.isNotBlank() }).joinToString(" · "))
                "ABSENT" -> TestItem("sim", "SIM kart", "skip", "SIM takılı değil")
                "PIN_REQUIRED" -> TestItem("sim", "SIM kart", "fail", "SIM PIN kilitli")
                "PUK_REQUIRED" -> TestItem("sim", "SIM kart", "fail", "SIM PUK kilitli")
                "NETWORK_LOCKED" -> TestItem("sim", "SIM kart", "fail", "Operatör kilitli")
                else -> TestItem("sim", "SIM kart", "skip", st)
            }
        }
        // Modem
        val modem = p["gsm.version.baseband"].orEmpty().split(',').first().trim()
        if (modem.isNotBlank()) out += TestItem("modem", "Modem (baseband)", "ok", modem)
        // Root / önyükleme / Samsung Knox
        val rootlu = g.su.lines().any { it.trim().endsWith("/su") }
        val boot = p["ro.boot.verifiedbootstate"].orEmpty()
        val acikKilit = p["ro.boot.flash.locked"] == "0" || boot == "orange"
        val knox = (p["ro.boot.warranty_bit"] ?: p["ro.warranty_bit"]) == "1"
        out += TestItem("root", "Root / değiştirilmiş yazılım", if (rootlu || acikKilit || knox) "fail" else "ok",
            listOfNotNull("Root (su) bulundu".takeIf { rootlu }, "Önyükleyici kilidi açık".takeIf { acikKilit }, "Knox garanti biti bozulmuş".takeIf { knox }).joinToString(" · ").ifBlank { "Orijinal yazılım" })
        // Kurumsal yönetim (cihaz sahibi uygulaması)
        if (g.dpm.isNotBlank()) {
            val sahip = Regex("Device owner[^\\n]*?ComponentInfo\\{([^/}]+)").find(g.dpm)?.groupValues?.get(1)
            out += TestItem("mdm", "Kurumsal kilit (MDM)", if (sahip != null) "fail" else "ok", sahip?.let { "Cihaz yöneticisi: $it" } ?: "Kurumsal yönetim yok")
        }
        // Dokunmatik paneli
        if (g.getevent.isNotBlank()) {
            val dokun = Regex("add device \\d+: [^\\n]+\\n\\s*name:\\s*\"([^\"]+)\"((?:\\n(?!add device)[^\\n]*)*)").findAll(g.getevent)
                .firstOrNull { it.groupValues[2].contains("ABS_MT_POSITION_X") }?.groupValues?.get(1)
            out += TestItem("dokunpanel", "Dokunmatik paneli", if (dokun != null) "ok" else "fail", dokun?.let { "Algılandı ($it)" } ?: "Dokunmatik paneli bulunamadı (ekran / bağlantı arızası)")
        }
        // Sensörler
        if (g.sensors.isNotBlank()) {
            val s = g.sensors.lowercase()
            val liste = listOf("İvme" to listOf("accelerometer"), "Jiroskop" to listOf("gyroscope"), "Yakınlık" to listOf("proximity"),
                "Işık" to listOf(" light", "ambient light", "als "), "Pusula" to listOf("magnetic", "magnetometer"), "Barometre" to listOf("pressure", "barometer"))
            val var_ = liste.filter { (_, k) -> k.any { s.contains(it) } }.map { it.first }
            val eksik = listOf("İvme", "Yakınlık", "Işık").filterNot { it in var_ }
            out += TestItem("sensorler", "Sensörler", if (eksik.isEmpty()) "ok" else "fail",
                var_.joinToString(", ").ifBlank { "Sensör listesi okunamadı" } + if (eksik.isNotEmpty() && var_.isNotEmpty()) " · bulunamayan: " + eksik.joinToString(", ") else "")
        }
        // Kameralar
        Regex("Number of camera devices:\\s*(\\d+)").find(g.camera)?.groupValues?.get(1)?.toIntOrNull()?.let { n ->
            out += TestItem("kameralar", "Kameralar", if (n >= 2) "ok" else "fail", "$n kamera algılandı" + if (n < 2) " (bir kamera görünmüyor olabilir)" else "")
        }
        // RAM
        Regex("MemTotal:\\s*(\\d+)\\s*kB").find(g.meminfo)?.groupValues?.get(1)?.toLongOrNull()?.let { kb ->
            val gb = kb / 1_000_000.0
            val std = listOf(1, 2, 3, 4, 6, 8, 12, 16, 18, 24).firstOrNull { it >= gb * 0.95 } ?: Math.round(gb).toInt()
            out += TestItem("ram", "RAM", "ok", "$std GB")
        }
        return out
    }
}
