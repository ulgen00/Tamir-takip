package com.cepatolyesi.app

/**
 * Çalışan yetkileri. İşletme sahibi her şeyi yapabilir; çalışanınkileri sahip Ayarlar > Hesap > Çalışanlar'dan açıp kapatır.
 * Sunucuda {anahtar: true/false} olarak saklanır; kaydı olmayan yetki için varsayılan geçerlidir.
 * Yeni kayıt girerken fiyat yazmak serbesttir; "fiyat düzeltme" yetkileri var olan kaydın fiyatını değiştirmek içindir.
 */
const val TECH_GROUP = "Teknisyen"

enum class Perm(val key: String, val group: String, val title: String, val desc: String, val default: Boolean) {
    REPAIR_EDIT("tamir_duzenle", "Tamir", "Cihaz ekleme ve düzenleme", "Yeni cihaz kaydı, durum ve arıza değiştirme, stoktan parça takma.", true),
    REPAIR_PRICE("tamir_fiyat", "Tamir", "Tamir ücretini düzeltme", "Kayıtlı cihazın ücretini ve parça maliyetini değiştirme.", false),
    REPAIR_DELIVER("tamir_teslim", "Tamir", "Teslim et ve tahsil et", "Cihazı teslim edip ücreti kasaya yazma.", true),
    REPAIR_DELETE("tamir_sil", "Tamir", "Cihaz kaydı silme", "", false),

    PHONE_BUY("telefon_al", "Alım-Satım", "Telefon alma", "Yeni alış kaydı ve telefon bilgilerini düzenleme.", true),
    PHONE_SELL("telefon_sat", "Alım-Satım", "Telefon satma", "Satış kaydı ve satışı geri alma.", true),
    PHONE_PRICE("telefon_fiyat", "Alım-Satım", "Telefon fiyatını düzeltme", "Kayıtlı telefonun alış ve etiket fiyatını değiştirme.", false),
    PHONE_DELETE("telefon_sil", "Alım-Satım", "Telefon kaydı silme", "", false),

    STOCK_ADD("stok_ekle", "Stok", "Stoğa ekleme", "Yeni parça ya da ürün ekleme.", true),
    STOCK_QTY("stok_adet", "Stok", "Stok adedini değiştirme", "−/+ düğmeleri ve adet düzeltme.", true),
    STOCK_PRICE("stok_fiyat", "Stok", "Stok fiyatını düzeltme", "Kayıtlı ürünün alış ve satış fiyatını değiştirme.", false),
    STOCK_SELL("stok_sat", "Stok", "Stoktan satış", "Aksesuar vb. ürün satıp kasaya yazma.", true),
    STOCK_DELETE("stok_sil", "Stok", "Stok kalemi silme", "", false),

    CASH_VIEW("kasa_gor", "Kasa", "Kasa, Özet ve kârı görme", "Kapalıysa Kasa ve Özet sekmeleri ile kâr tutarları gizlenir.", false),
    CASH_EDIT("kasa_duzenle", "Kasa", "Kasa kaydı ekleme ve düzeltme", "Gelir/gider ekleme, değiştirme, silme (Kasa'yı görme yetkisi de gerekir).", false),

    /** Teknisyen yetkileri: yalnızca işletmede teknisyen varsa gösterilir ve geçerlidir */
    TECH_ALL("tamir_hepsi", TECH_GROUP, "Bütün cihazları görme", "Kapalıysa ve bu kişi teknisyen olarak bağlıysa yalnızca kendisine atanan cihazları görür.", true),
    TECH_ASSIGN("teknisyen_ata", TECH_GROUP, "Teknisyen atama", "Kayıtlı cihazı bir teknisyene verme ya da teknisyenini değiştirme.", true),

    BACKUP_RESTORE("yedek_yukle", "Ayarlar", "Yedekten geri yükleme", "Telefona kaydedilmiş yedek dosyasıyla işletmenin kayıtlarını değiştirme.", false);

    companion object {
        /** techs: işletmede teknisyen var mı (yoksa teknisyen yetkileri gizlenir) */
        fun shown(techs: Boolean) = entries.filter { techs || it.group != TECH_GROUP }
        val GROUPS = entries.map { it.group }.distinct()
        fun of(key: String) = entries.firstOrNull { it.key == key }
        /** Sunucudan gelen {anahtar: bool} → izin verilenler (eksikler için varsayılan) */
        fun resolve(saved: Map<String, Boolean>): Set<Perm> = entries.filter { saved[it.key] ?: it.default }.toSet()
        fun toMap(set: Set<Perm>): Map<String, Boolean> = entries.associate { it.key to (it in set) }
    }
}
