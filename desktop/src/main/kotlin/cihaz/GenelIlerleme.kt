package com.cepatolyesi.app.cihaz

/**
 * Yazılım yüklemenin genel ilerlemesi (0..1): idevicerestore çıktısına göre.
 *
 * idevicerestore asıl ilerlemeyi üç "genel" satırla verir: "Uploading filesystem: 45.0%",
 * "Verifying filesystem: 12.0%", "Flashing firmware: 80.0%". Çubuk bu yüzdelerle ilerler.
 * Aşamalar yalnızca sırayla ve yalnızca kesin işaret satırlarıyla değişir; başka satırlar
 * (bileşen adları, "Personalizing", "Sending ..." vb.) çubuğu yalnızca bulunduğu aşama içinde
 * azıcık ilerletir, bir sonraki aşamaya atlatmaz. Çubuk hiç geri gitmez.
 */
class GenelIlerleme {
    private class Faz(val bas: Double, val son: Double, val isaret: Regex?, val genel: Regex? = null)
    private fun r(s: String) = Regex(s, RegexOption.IGNORE_CASE)
    private val fazlar = listOf(
        /* 0 hazırlık */ Faz(0.00, 0.04, null),
        /* 1 kurtarma */ Faz(0.04, 0.10, r("Entering recovery mode|Device is in recovery|Sending iBSS|Sending iBEC|DFU mode")),
        /* 2 restore  */ Faz(0.10, 0.15, r("successfully entered restore mode|Waiting for device to enter restore mode|Connected to com\\.apple\\.mobile\\.restored")),
        /* 3 dosya    */ Faz(0.15, 0.60, r("About to send filesystem|Sending filesystem now"), r("^Uploading filesystem:")),
        /* 4 doğrula  */ Faz(0.60, 0.75, r("^Verifying restore \\(|Done sending filesystem"), r("^Verifying filesystem:")),
        /* 5 yazılım  */ Faz(0.75, 0.97, r("^Flashing firmware \\(|About to send NORData"), r("^Flashing firmware:")),
        /* 6 bitti    */ Faz(0.97, 1.00, null),
    )
    private var faz = 0
    var deger = 0.0; private set

    private fun ilerle(yeni: Int) { if (yeni > faz) { faz = yeni; deger = maxOf(deger, fazlar[faz].bas) } }

    fun satir(line: String): Double {
        val l = line.trim()
        if (l.isEmpty()) return deger
        if (r("^DONE$|Status: Restore Finished|^Restore Finished|Restore successful").containsMatchIn(l)) { faz = fazlar.lastIndex; deger = 1.0; return deger }
        val yuzde = Regex("(\\d{1,3}(?:\\.\\d+)?)\\s*%").find(l)?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }

        // Genel yüzde satırı: o aşamaya (ileriyse) geç ve yüzdeyi aşamanın payına yerleştir
        val gi = fazlar.indexOfFirst { it.genel?.containsMatchIn(l) == true }
        if (gi >= 0 && yuzde != null) {
            if (gi >= faz) {
                ilerle(gi)
                val f = fazlar[gi]
                deger = maxOf(deger, f.bas + (f.son - f.bas) * yuzde / 100)
            }
            return deger
        }
        // Kesin işaret satırı: yalnızca ileri; dosya gönderme başlamadan sonraki aşamalara geçilmez
        val ii = fazlar.indices.lastOrNull { it > faz && fazlar[it].isaret?.containsMatchIn(l) == true }
        if (ii != null && (ii <= 3 || faz >= 3)) { ilerle(ii); return deger }

        // Diğer satırlar (bileşen yüzdeleri dahil): aşama içinde azıcık ilerle, aşama sonuna değmeden
        if (yuzde == null || faz != 3) {
            val f = fazlar[faz]
            val tavan = f.son - (f.son - f.bas) * 0.15
            if (deger < tavan) deger = minOf(deger + (tavan - deger) * 0.04, tavan)
        }
        return deger
    }
}
