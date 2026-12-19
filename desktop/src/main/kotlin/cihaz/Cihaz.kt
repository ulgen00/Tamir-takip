package com.cepatolyesi.app.cihaz

import com.cepatolyesi.app.DeviceTest
import com.cepatolyesi.app.TestItem

/** Kabloyla bağlı telefon (iPhone ya da Android) ve okunan bilgileri */
data class Cihaz(
    val tur: Tur, val id: String,
    /** Bağlantı durumu: hazır, güven onayı bekleniyor, USB hata ayıklama kapalı, kurtarma/DFU modu… */
    val durum: Durum = Durum.HAZIR,
    val marka: String = "", val model: String = "", val kod: String = "",
    val surum: String = "", val seri: String = "", val imei: String = "", val imei2: String = "",
    val renk: String = "", val depolama: String = "", val bosAlan: String = "",
    val pilSaglik: Int? = null, val pilDongu: Int? = null, val pilSeviye: Int? = null, val pilSicaklik: Double? = null,
    /** iPhone: Activated / Unactivated…; Android: boş */
    val aktivasyon: String = "",
    /** Bul (Find My) / Google hesabı (FRP): true açık, false kapalı, null bilinmiyor */
    val kilit: Boolean? = null, val kilitNot: String = "",
    val ekstra: List<Pair<String, String>> = emptyList(),
    /** Otomatik kontroller (şarj girişi, SIM, modem, MDM, root, sensörler…) */
    val kontroller: List<TestItem> = emptyList(),
) {
    enum class Tur { IPHONE, ANDROID }
    enum class Durum { HAZIR, GUVEN_BEKLIYOR, YETKISIZ, KURTARMA, DFU, BAGLANAMADI }
    val ad get() = (if (marka == "Apple" && model.isNotBlank() || model.startsWith(marka, true)) listOf(model) else listOf(marka, model)).filter { it.isNotBlank() }.joinToString(" ").ifBlank { if (tur == Tur.IPHONE) "iPhone" else "Android telefon" }

    /** Kayıtta saklanan test sonucu (tamir ve alım-satım kayıtlarındaki "Cihaz testleri") */
    fun test(at: Long = System.currentTimeMillis()): DeviceTest {
        val items = mutableListOf<TestItem>()
        pilSaglik?.let { items += TestItem("pil", "Pil sağlığı", if (it >= 80) "ok" else "fail", "%$it" + (pilDongu?.let { d -> " · $d döngü" } ?: "")) }
            ?: pilDongu?.let { items += TestItem("pil", "Pil", "skip", "$it şarj döngüsü") }
        if (kilit != null) items += TestItem("kilit", if (tur == Tur.IPHONE) "iCloud (Bul) kilidi" else "Google hesabı (FRP)", if (kilit) "fail" else "ok", kilitNot.ifBlank { if (kilit) "Açık" else "Kapalı" })
        if (aktivasyon.isNotBlank()) items += TestItem("aktivasyon", "Aktivasyon", if (aktivasyon == "Activated") "ok" else "fail", aktivasyonTr(aktivasyon))
        if (depolama.isNotBlank()) items += TestItem("depolama", "Depolama", "ok", depolama + if (bosAlan.isNotBlank()) " (boş $bosAlan)" else "")
        if (surum.isNotBlank()) items += TestItem("surum", "Yazılım", "ok", surum)
        items += kontroller.filter { k -> items.none { it.k == k.k } }
        val note = listOfNotNull("Kablolu test", seri.takeIf { it.isNotBlank() }?.let { "Seri no $it" }, imei.takeIf { it.isNotBlank() }?.let { "IMEI $it" }).joinToString(" · ")
        return DeviceTest(at, ad, note, items)
    }

    companion object {
        fun aktivasyonTr(s: String) = when (s) {
            "Activated" -> "Etkin"; "Unactivated" -> "Etkinleştirilmemiş"; "FactoryActivated" -> "Fabrika etkin"
            "SoftActivation" -> "Geçici etkin"; "MismatchedIMEI", "MismatchedICCID" -> "Uyuşmazlık ($s)"; else -> s
        }
        /** Bayt → "128 GB" (üreticinin yazdığı gibi 1000'lik) */
        fun gb(bytes: Long): String {
            val g = bytes / 1_000_000_000.0
            val std = listOf(8, 16, 32, 64, 128, 256, 512, 1000, 2000).firstOrNull { it >= g * 0.9 && it <= g * 1.25 }
            return when { std == 1000 -> "1 TB"; std == 2000 -> "2 TB"; std != null -> "$std GB"; else -> "%.0f GB".format(g) }
        }
        fun gbExact(bytes: Long) = if (bytes >= 10_000_000_000) "%.0f GB".format(bytes / 1e9) else "%.1f GB".format(bytes / 1e9)
    }
}
