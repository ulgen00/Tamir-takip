package com.cepatolyesi.app.cihaz

/**
 * Yazılım yüklemenin genel ilerlemesi (0..1): idevicerestore çıktısındaki aşamalara göre.
 * Her aşamanın genel çubuktaki payı var; dosya sistemi gönderme ve doğrulama yüzdeleri kendi payı içinde ilerler,
 * diğer aşamalarda her yeni satır çubuğu biraz ilerletir. Çubuk hiç geri gitmez.
 */
class GenelIlerleme {
    private class Faz(val bas: Double, val son: Double, val re: Regex, val yuzdeli: Boolean = false)
    private val fazlar = listOf(
        Faz(0.00, 0.05, Regex("Extracting|ApNonce|TSS|SHSH|ticket|Checking|Found device|BuildIdentity|Product Version|Variant", RegexOption.IGNORE_CASE)),
        Faz(0.05, 0.12, Regex("recovery mode|Sending iBSS|Sending iBEC|DeviceTree|RamDisk|Kernel|restore mode|Waiting for device|Connected to|Booting", RegexOption.IGNORE_CASE)),
        Faz(0.12, 0.17, Regex("NAND|partition|Creating|Clearing|Unmounting|Erasing|Preparing|Resizing|boot-args|storage|Formatting", RegexOption.IGNORE_CASE)),
        Faz(0.17, 0.62, Regex("Sending filesystem|Uploading filesystem|filesystem now|About to send filesystem", RegexOption.IGNORE_CASE), yuzdeli = true),
        Faz(0.62, 0.72, Regex("Verifying restore|Verifying fs|Restoring image|Checksum", RegexOption.IGNORE_CASE), yuzdeli = true),
        Faz(0.72, 0.96, Regex("Flashing|firmware|Baseband|Yonkers|Savage|Rose|Veridian|Personaliz|Certifying|Updating|Installing|Sending .*data|Fixing up|NVRAM|Sealing|Loading", RegexOption.IGNORE_CASE)),
        Faz(0.96, 1.00, Regex("Restore Finished|^DONE$|Restore successful|Cleaning up|Rebooting device", RegexOption.IGNORE_CASE)),
    )
    private var faz = -1
    var deger = 0.0; private set

    fun satir(line: String): Double {
        val l = line.trim()
        if (l.isEmpty()) return deger
        if (Regex("^DONE$|Restore successful|Status: Restore Finished|^Restore Finished", RegexOption.IGNORE_CASE).containsMatchIn(l)) { faz = fazlar.lastIndex; deger = 1.0; return deger }
        // Yalnızca ileri gidilir; ilgisiz bir kelime çubuğu birden sona atlatmasın diye en fazla iki aşama atlanabilir
        val yeni = fazlar.indices.lastOrNull { it > faz && it <= faz + 2 && fazlar[it].re.containsMatchIn(l) }
        if (yeni != null) { faz = yeni; deger = maxOf(deger, fazlar[faz].bas) }
        if (faz < 0) return deger
        val f = fazlar[faz]
        val yuzde = Regex("(\\d{1,3}(?:\\.\\d+)?)\\s*%").find(l)?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
        // Bileşen yüzdeleri ("Yonkers: 45%") genel çubuğu değiştirmez; yalnızca yüzdeli aşamaların kendi çubuğu
        val bilesen = Regex("^.+?:\\s*\\[?[=#\\- ]*\\]?\\s*\\d").containsMatchIn(l)
        if (yuzde != null) {
            if (f.yuzdeli && !bilesen) deger = maxOf(deger, f.bas + (f.son - f.bas) * yuzde / 100)
        } else {
            deger = maxOf(deger, minOf(deger + (f.son - deger) * 0.05, f.son - 0.002))
        }
        return deger
    }
}
