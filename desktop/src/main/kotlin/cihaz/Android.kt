package com.cepatolyesi.app.cihaz

/** Android: Google'ın adb aracıyla bilgi okuma (telefonda "USB hata ayıklama" açık olmalı) */
object Android {
    /** adb devices -l: seri no ve durum (device / unauthorized / offline) */
    fun liste(): List<Cihaz> {
        val r = Araclar.run("adb", "devices", "-l", timeoutSec = 15)
        return listeCoz(r.cikti)
    }
    fun listeCoz(text: String): List<Cihaz> = text.lines().drop(1).map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("*") }.mapNotNull { l ->
        val p = l.split(Regex("\\s+")); if (p.size < 2) return@mapNotNull null
        val model = p.firstOrNull { it.startsWith("model:") }?.removePrefix("model:")?.replace('_', ' ').orEmpty()
        val d = when (p[1]) { "device" -> Cihaz.Durum.HAZIR; "unauthorized" -> Cihaz.Durum.YETKISIZ; "recovery", "sideload", "bootloader" -> Cihaz.Durum.KURTARMA; else -> Cihaz.Durum.BAGLANAMADI }
        Cihaz(Cihaz.Tur.ANDROID, p[0], d, model = model)
    }

    private fun sh(id: String, cmd: String, t: Long = 15) = Araclar.run("adb", "-s", id, "shell", cmd, timeoutSec = t).cikti

    fun oku(id: String): Cihaz {
        val props = propsCoz(sh(id, "getprop"))
        val bat = sh(id, "dumpsys battery")
        val cycle = sh(id, "cat /sys/class/power_supply/battery/cycle_count 2>/dev/null").trim().toIntOrNull()
        val df = sh(id, "df /data 2>/dev/null")
        val acc = sh(id, "dumpsys account 2>/dev/null | grep -c 'type=com.google'").trim().toIntOrNull()
        val imeis = imei(id)
        val size = sh(id, "cat /sys/block/sda/size /sys/block/mmcblk0/size 2>/dev/null").lines().firstNotNullOfOrNull { it.trim().toLongOrNull() }?.times(512)
        val g = Kontrol.AndroidGirdi(
            props, bat,
            su = sh(id, "which su 2>/dev/null; ls /system/xbin/su /system/bin/su /sbin/su 2>/dev/null"),
            sensors = sh(id, "dumpsys sensorservice 2>/dev/null | head -150"),
            camera = sh(id, "dumpsys media.camera 2>/dev/null | grep -m3 -i 'camera devices'"),
            getevent = sh(id, "getevent -lp 2>/dev/null", 10),
            dpm = sh(id, "dpm list-owners 2>/dev/null"),
            meminfo = sh(id, "grep MemTotal /proc/meminfo"),
        )
        return coz(id, props, bat, cycle, df, acc, imeis, size).copy(kontroller = Kontrol.android(g))
    }

    /** IMEI: yeni Android'lerde izinsiz okunamıyor; servis çağrısıyla dener, olmazsa boş kalır */
    fun imei(id: String): List<String> {
        val out = mutableListOf<String>()
        for (slot in 0..1) {
            val r = sh(id, "service call iphonesubinfo 4 i32 $slot s16 com.android.shell 2>/dev/null", 8)
            parcelString(r)?.takeIf { it.length == 15 && it.all(Char::isDigit) }?.let { if (it !in out) out += it }
        }
        if (out.isEmpty()) parcelString(sh(id, "service call iphonesubinfo 1 2>/dev/null", 8))?.takeIf { it.length == 15 && it.all(Char::isDigit) }?.let { out += it }
        return out
    }
    /** "service call" çıktısındaki Parcel dökümünden metni çıkarır: '...1.2.3.4.5.' parçaları */
    fun parcelString(s: String): String? {
        if (!s.contains("Parcel")) return null
        val t = Regex("'([^']*)'").findAll(s).joinToString("") { it.groupValues[1] }.replace(".", "").replace(" ", "")
        return t.ifBlank { null }
    }

    fun propsCoz(text: String): Map<String, String> = Regex("\\[([^\\]]+)]: \\[([^\\]]*)]").findAll(text).associate { it.groupValues[1] to it.groupValues[2] }

    fun coz(id: String, p: Map<String, String>, battery: String, cycle: Int?, df: String, googleAcc: Int?, imeis: List<String>, sizeBytes: Long?): Cihaz {
        val b = battery.lines().mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim() to l.substring(it + 1).trim() } }.toMap()
        val level = b["level"]?.toIntOrNull()
        val temp = b["temperature"]?.toIntOrNull()?.let { it / 10.0 }
        val health = when (b["health"]) { "2" -> "İyi"; "3" -> "Aşırı ısınmış"; "4" -> "Ölü"; "5" -> "Aşırı voltaj"; "6" -> "Arızalı"; "7" -> "Soğuk"; else -> null }
        // Bazı telefonlar (Samsung, Pixel) kapasite yüzdesini verir
        val pct = (b["mSavedBatteryAsoc"] ?: b["Battery health"] ?: b["capacity level"])?.filter { it.isDigit() }?.toIntOrNull()?.takeIf { it in 1..100 }
        val dfLine = df.lines().drop(1).firstOrNull { it.isNotBlank() }?.trim()?.split(Regex("\\s+"))
        // df: Filesystem 1K-blocks Used Available ...
        val free = dfLine?.getOrNull(3)?.let { kb(it) }
        val total = sizeBytes ?: dfLine?.getOrNull(1)?.let { kb(it) }
        val marka = p["ro.product.brand"].orEmpty().replaceFirstChar { it.uppercase() }.ifBlank { p["ro.product.manufacturer"].orEmpty() }
        val model = p["ro.product.marketname"] ?: p["ro.config.marketing_name"] ?: p["ro.product.vendor.marketname"] ?: p["ro.product.model"].orEmpty()
        return Cihaz(
            Cihaz.Tur.ANDROID, id, Cihaz.Durum.HAZIR, marka, model, p["ro.product.model"].orEmpty(),
            surum = listOf("Android", p["ro.build.version.release"].orEmpty(), p["ro.build.version.security_patch"]?.takeIf { it.isNotBlank() }?.let { "(güvenlik $it)" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" "),
            seri = p["ro.serialno"] ?: p["ro.boot.serialno"] ?: id, imei = imeis.getOrElse(0) { "" }, imei2 = imeis.getOrElse(1) { "" },
            depolama = total?.let(Cihaz::gb).orEmpty(), bosAlan = free?.let(Cihaz::gbExact).orEmpty(),
            pilSaglik = pct, pilDongu = cycle?.takeIf { it > 0 }, pilSeviye = level, pilSicaklik = temp,
            kilit = googleAcc?.let { it > 0 }, kilitNot = when { googleAcc == null -> ""; googleAcc > 0 -> "Google hesabı ekli ($googleAcc)"; else -> "Google hesabı yok" },
            ekstra = listOfNotNull(
                health?.let { "Pil durumu" to it },
                p["ro.build.display.id"]?.takeIf { it.isNotBlank() }?.let { "Yapı" to it },
                p["gsm.version.baseband"]?.takeIf { it.isNotBlank() }?.let { "Modem" to it.split(',').first() },
                p["ro.boot.verifiedbootstate"]?.takeIf { it.isNotBlank() }?.let { "Önyükleme" to if (it == "green") "Kilitli (orijinal)" else "Açık/değiştirilmiş ($it)" },
                p["gsm.sim.operator.alpha"]?.split(',')?.firstOrNull { it.isNotBlank() }?.let { "Operatör" to it },
            ),
        )
    }
    private fun kb(s: String): Long? = s.toLongOrNull()?.times(1024) ?: run {
        // Bazı df sürümleri 12G / 512M gibi yazar
        val n = s.dropLast(1).toDoubleOrNull() ?: return null
        when (s.last().uppercaseChar()) { 'G' -> (n * 1073741824).toLong(); 'M' -> (n * 1048576).toLong(); 'T' -> (n * 1099511627776).toLong(); else -> null }
    }
}
