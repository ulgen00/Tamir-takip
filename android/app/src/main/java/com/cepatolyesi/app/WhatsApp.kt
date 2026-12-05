package com.cepatolyesi.app

import android.content.Context
import android.content.Intent
import android.net.Uri

/** Müşteriye WhatsApp'ta hazır mesaj: wa.me bağlantısı (WhatsApp yoksa tarayıcıda açılır). Ücret/hesap gerekmez. */
object WhatsApp {
    /** 0532 123 45 67 / +90 532… / 532… → 905321234567; anlaşılamazsa null */
    fun number(phone: String): String? {
        val d = phone.filter(Char::isDigit)
        return when {
            d.length == 11 && d.startsWith("0") -> "90" + d.drop(1)
            d.length == 10 && d.startsWith("5") -> "90$d"
            d.length == 12 && d.startsWith("90") -> d
            d.length in 11..15 && phone.trim().startsWith("+") -> d
            else -> null
        }
    }

    /** Hazır mesajlar: (başlık, metin) */
    fun messages(r: Repair, shop: String, showChanged: Boolean = true, statusUrl: String? = null): List<Pair<String, String>> {
        val takip = statusUrl?.let { " Cihazınızın durumunu buradan takip edebilirsiniz: $it" } ?: ""
        val ad = r.name.split(" ").firstOrNull()?.ifBlank { null } ?: r.name
        val no = LabelPrinter.jobNo(r.id)
        val ucret = if (r.price > 0) money(r.price) else "belirlenince bildirilecek"
        return listOf(
            "Teslim alındı" to "Merhaba $ad, ${r.model} cihazınızı teslim aldık. Kayıt no: $no." +
                (if (r.issue.isNotBlank()) " Yapılacak iş: ${r.issue.replace('\n', ' ')}." else "") +
                (if (r.deposit > 0) " Alınan ön ödeme: ${money(r.deposit)}." else "") + takip + " – $shop",
            "Fiyat teklifi" to "Merhaba $ad, ${r.model} cihazınızın tamir ücreti $ucret. Onaylıyor musunuz? Kayıt no: $no.$takip – $shop",
        ) + listOfNotNull(r.tests.lastOrNull()?.let { t ->
            "Test sonuçları" to "Merhaba $ad, ${r.model} cihazınızın testi yapıldı: ${t.passed} madde geçti" +
                (if (t.failed.isNotEmpty()) ", sorunlu: ${t.failed.joinToString(", ") { it.t }}" else ", sorun bulunmadı") + ". Kayıt no: $no – $shop"
        }) + listOf(
            "Cihazınız hazır" to "Merhaba $ad, ${r.model} cihazınız hazır. " +
                (if (showChanged && r.changed.isNotEmpty()) "Değişen parçalar: ${r.changed.joinToString(", ")}. " else "") +
                (if (r.left > 0) "Ödenecek tutar: ${money(r.left)}${if (r.deposit > 0) " (ön ödeme düşüldü)" else ""}. " else "") +
                "Teslim almak için bekliyoruz. Kayıt no: $no – $shop",
        ) + listOfNotNull(if (r.st == ST_DELIVERED) "Teslim edildi" to delivered(r, shop, showChanged) else null)
    }

    /** Teslim mesajı: ücret, (veresiyeyse) borç, değişen parçalar, garanti bitişi */
    fun delivered(r: Repair, shop: String, showChanged: Boolean = true, credit: Boolean = false): String {
        val ad = r.name.trim().split(" ").firstOrNull().orEmpty()
        return "Merhaba${if (ad.isNotEmpty()) " $ad" else ""}, ${r.model} cihazınızı teslim ettik. " +
            (if (showChanged && r.changed.isNotEmpty()) "Değişen parçalar: ${r.changed.joinToString(", ")}. " else "") +
            (when {
                r.price <= 0 -> ""
                credit && r.left > 0 -> "Tamir ücreti ${money(r.price)}; ${money(r.left)} hesabınıza borç olarak yazıldı. "
                else -> "Tamir ücreti: ${money(r.price)}${if (r.deposit > 0) " (ön ödeme dahil)" else ""}. "
            }) +
            (r.warrantyUntil?.let { "Garanti ${dfmt(it)} tarihine kadar geçerlidir. " } ?: "") +
            "Bizi tercih ettiğiniz için teşekkür ederiz. Kayıt no: ${LabelPrinter.jobNo(r.id)} – $shop"
    }

    fun open(ctx: Context, phone: String, text: String): Boolean {
        val n = number(phone) ?: return false
        return runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=" + Uri.encode(text))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }

    /** Hazır olup teslim alınmayan cihaz için hatırlatma */
    fun reminderReady(r: Repair, days: Long, shop: String): String {
        val ad = r.name.trim().split(" ").firstOrNull().orEmpty()
        return "Merhaba${if (ad.isNotEmpty()) " $ad" else ""}, ${r.model} cihazınız $days gündür hazır, mağazamızdan teslim alabilirsiniz." +
            (if (r.left > 0) " Ödenecek tutar: ${money(r.left)}." else "") + " – $shop"
    }
    /** Garantisi bitmek üzere olan tamir için hatırlatma */
    fun reminderWarranty(r: Repair, shop: String): String {
        val ad = r.name.trim().split(" ").firstOrNull().orEmpty()
        return "Merhaba${if (ad.isNotEmpty()) " $ad" else ""}, ${r.model} cihazınızın tamir garantisi ${dfmt(r.warrantyUntil ?: "")} tarihinde bitiyor. " +
            "Cihazınızda bir sorun varsa garanti bitmeden mağazamıza uğrayabilirsiniz. – $shop"
    }
}
