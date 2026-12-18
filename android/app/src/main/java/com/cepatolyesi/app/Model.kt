package com.cepatolyesi.app

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Cihaz durumları. Kayıtta sıra numarası (st) saklanır; eski kayıtlarla ve web sürümüyle uyum için
 * yeni durumlar sona eklendi. Ekranda STATUS_ORDER sırasıyla gösterilir.
 */
val STATUSES = listOf("Bekliyor", "Tamirde", "Hazır", "Teslim edildi", "Parça bekliyor", "İade")
const val ST_DELIVERED = 3
const val ST_RETURNED = 5
/** Ekranda gösterim sırası */
val STATUS_ORDER = listOf(0, 1, 4, 2, 3, 5)
/** Açık iş: henüz teslim edilmemiş ya da iade edilmemiş */
fun isOpen(st: Int) = st != ST_DELIVERED && st != ST_RETURNED
fun statusName(st: Int) = STATUSES[st.coerceIn(0, STATUSES.lastIndex)]
val CAT_IN = listOf("Tamir", "Telefon satışı", "Aksesuar satışı", "Diğer gelir")
val CAT_OUT = listOf("Parça", "Dış servis", "Telefon alışı", "Aksesuar alışı", "Kira", "Fatura", "Maaş", "Diğer gider")
const val CAT_SERVICE = "Dış servis"
const val CAT_PHONE_SALE = "Telefon satışı"
const val CAT_PHONE_BUY = "Telefon alışı"
const val CAT_ACC_SALE = "Aksesuar satışı"
const val CAT_ACC_BUY = "Aksesuar alışı"
const val CAT_PART = "Parça"
private val STOCK_NOTE = Regex("^\\d+ × ")
/** Stok kalemi türü: tamir parçası ya da satış ürünü (aksesuar vb.) */
const val STOCK_PART = "parca"
const val STOCK_SALE = "satis"
/** Telefonun kondisyonu: "Sıfır" ya da "İkinci el", ikinci elde alt başlık: "İkinci el (İyi)" */
const val COND_NEW = "Sıfır"
const val COND_USED = "İkinci el"
val USED_GRADES = listOf("Çok iyi", "İyi", "Orta", "Kötü", "Arızalı")
fun usedCond(grade: String) = if (grade.isEmpty()) COND_USED else "$COND_USED ($grade)"
/** Ana kondisyon (Sıfır / İkinci el / boş) ve ikinci el derecesi */
fun condMain(c: String) = when { c == COND_NEW -> COND_NEW; c.startsWith(COND_USED) -> COND_USED; else -> "" }
fun condGrade(c: String) = c.substringAfter("(", "").substringBefore(")")
/**
 * Kaydedilmiş kondisyonu yeni biçime çevirir: eski kayıtlardaki tek başına "İyi" -> "İkinci el (İyi)";
 * başka programlardan gelen "İkinci El", "2. el", "Yeni" gibi yazımlar da tanınır. Tanınmayan metin olduğu gibi kalır.
 */
fun normCond(raw: String): String {
    val t = raw.trim()
    if (t.isEmpty()) return ""
    val l = t.lowercase(java.util.Locale("tr", "TR"))
    USED_GRADES.firstOrNull { it.lowercase(java.util.Locale("tr", "TR")) == l }?.let { return usedCond(it) }
    if (l == "sıfır" || l == "sifir" || l == "yeni" || l == "sıfır ürün") return COND_NEW
    val used = Regex("^(ikinci el|i̇kinci el|2\\.? ?el|ikinciel)").find(l)
    if (used != null) {
        val g = condGrade(t).trim().lowercase(java.util.Locale("tr", "TR"))
        return usedCond(USED_GRADES.firstOrNull { it.lowercase(java.util.Locale("tr", "TR")) == g } ?: "")
    }
    return t
}

/** e-Devlet IMEI kaydı sonucu. sinif: kayitli / kayitsiz / kapali / bilinmiyor */
data class Edv(val imei: String, val durum: String, val sinif: String, val kaynak: String, val tarih: String, val model: String) {
    /**
     * Alım-satımda dikkat edilecek durumlar (e-Devlet'in yazdığı durum ve kaynaktan):
     * çalıntı/kayıp, yurt dışı kaydı, bir kararla haberleşmeye kapatılma, yenilenmiş cihaz, kaçak/klon, kayıtsız.
     */
    val warnings: List<String> get() {
        val t = "$durum $kaynak".lowercase(java.util.Locale("tr", "TR"))
            .map { when (it) { 'ı' -> 'i'; 'ş' -> 's'; 'ğ' -> 'g'; 'ü' -> 'u'; 'ö' -> 'o'; 'ç' -> 'c'; else -> it } }.joinToString("")
            .replace("i̇", "i")
        fun has(vararg w: String) = w.any { it in t }
        return buildList {
            if (has("calinti", "kayip", "hirsiz")) add("Çalıntı / kayıp bildirimi var")
            if (has("kacak", "klon", "sahte")) add("Kaçak / klon cihaz kaydı")
            if (has("karar")) add("Bir kararla haberleşmeye kapatılmış")
            else if (sinif == "kapali" && isEmpty()) add("Haberleşmeye kapatılmış")
            if (has("yurt disi", "yurtdisi", "yurt-disi", "pasaport", "yolcu beraber")) add("Yurt dışı kaydı (süresi dolunca kapanabilir)")
            if (has("yenilenmis", "yenileme", "refurb")) add("Yenilenmiş cihaz")
            if (sinif == "kayitsiz") add("e-Devlet'te kayıtsız")
        }
    }
}

/** Tamir formunda tikle seçilen ana parçalar ("Diğer" ayrıca elle yazılır) */
val CHANGE_PARTS = listOf("Ekran", "Batarya", "Kasa", "Arka kapak", "Şarj soketi", "Ön kamera", "Arka kamera", "Kamera camı",
    "Hoparlör", "Ahize", "Mikrofon", "Güç / ses tuşu", "Titreşim motoru", "Face ID / parmak izi", "Anakart")

data class Repair(
    val id: String, val date: String, val name: String, val phone: String, val model: String,
    val issue: String, val imei: String, val sup: String, val price: Double, val cost: Double,
    val st: Int, val edv: Edv?,
    /** Ekran kilidi: "" yok, "pin", "sifre", "desen"; lock: PIN/şifre metni ya da desen noktaları (1-9 sırasıyla, ör. "12369") */
    val lockType: String = "", val lock: String = "",
    /** Stoktan takılan parçalar (boşsa parça toptancıdan alınmıştır) */
    val parts: List<UsedPart> = emptyList(),
    /** Durumun son değiştiği gün (bekleyen iş uyarıları için); boşsa kayıt günü */
    val stDate: String = "",
    /** Değişen parçalar (listeden işaretlenen ya da "Diğer"e elle yazılan adlar) */
    val changed: List<String> = emptyList(),
    /** Müşteri durum sayfasının kodu (cihazio.com/d/<pub>); tahmin edilemez, eşitlemede sunucuda kayda bağlanır */
    val pub: String = "",
    /** Müşteri imzaları (teslim alırken / teslim ederken), Receipt.strokes biçiminde */
    val signIn: String = "", val signOut: String = "",
    /** Alınan ön ödeme; kasaya hemen gelir yazılır, teslimde kalanı tahsil edilir */
    val deposit: Double = 0.0,
    /** Tamir garantisi (ay) ve teslim günü */
    val warranty: Int = 0, val doneDate: String = "",
    /** Kaydı açan kişi (e-posta/ad; raporlarda çalışana göre iş sayısı) */
    val by: String = "",
    /** Cihaz fotoğraflarının kimlikleri */
    val photos: List<String> = emptyList(),
    /** QR ile yapılan cihaz testleri (en yenisi sonda) */
    val tests: List<DeviceTest> = emptyList(),
    /** Dış servis: servis kimliği ve adı (servis silinse de görünsün), gönderildiği ve geri geldiği gün, servisin aldığı ücret */
    val svc: String = "", val svcName: String = "", val svcOut: String = "", val svcBack: String = "", val svcCost: Double = 0.0,
    /** Tamiri yapan teknisyen (Tech.id) */
    val tech: String = "",
) {
    /** Cihaz şu an dış serviste (gönderildi, geri gelmedi). Kayıtta durum "Tamirde" kalır; eski sürümler ve müşteri sayfası öyle görür. */
    val atService get() = svc.isNotEmpty() && svcBack.isEmpty() && isOpen(st)
    /** Maliyet toplamı: parça + dış servis ücreti */
    val totalCost get() = cost + parts.sumOf { it.cost * it.qty } + svcCost
    /** Ekranda gösterilen durum adı (dış servis dahil) */
    val stName get() = if (atService) "Dış serviste" else statusName(st)
    val stSince get() = stDate.ifEmpty { date }
    val left get() = (price - deposit).coerceAtLeast(0.0)
    /** Garantinin bittiği gün (garanti yoksa null) */
    val warrantyUntil: String? get() = if (warranty > 0 && doneDate.isNotEmpty()) runCatching { LocalDate.parse(doneDate).plusMonths(warranty.toLong()).toString() }.getOrNull() else null
}

/** Cihaz testi: test edilen telefonda QR ile açılan sayfanın sonucu. at: sunucuya geldiği an (ms) */
data class DeviceTest(val at: Long, val device: String, val note: String, val items: List<TestItem>) {
    val passed get() = items.count { it.r == "ok" }
    val failed get() = items.filter { it.r == "fail" }
}
/** k: anahtar, t: başlık, r: ok | fail | skip, n: not */
data class TestItem(val k: String, val t: String, val r: String, val n: String = "")

fun deviceTestOf(o: JSONObject) = DeviceTest(o.optLong("at"), o.optString("device"), o.optString("note"),
    o.optJSONArray("items")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).let { x -> TestItem(x.optString("k"), x.optString("t"), x.optString("r"), x.optString("n")) } } } ?: emptyList())
fun DeviceTest.toJson(): JSONObject = JSONObject().put("at", at).put("device", device).put("note", note)
    .put("items", JSONArray().apply { items.forEach { put(JSONObject().put("k", it.k).put("t", it.t).put("r", it.r).put("n", it.n)) } })

/** Ön ödemenin kasa kaydı: her tamir için tek kayıt */
fun depositTxId(repairId: String) = "kapora-$repairId"

/** Tamirde stoktan kullanılan parça: hangi stok kalemi, kaç adet, birim alış fiyatı */
data class UsedPart(val stockId: String, val name: String, val qty: Int, val cost: Double)

/**
 * Stok hareketi (stok geçmişi). kind: ekle, duzelt, elle, sat, tak (cihaza takıldı), iade (cihazdan stoğa döndü).
 * rid: tamir kaydı (takılan/iade edilen parçada); note: o anki cihaz bilgisi.
 */
data class StockMove(val id: String, val stockId: String, val date: String, val delta: Int, val kind: String, val note: String = "", val rid: String = "")

val LOCK_TYPES = listOf("" to "Yok", "pin" to "PIN", "sifre" to "Şifre", "desen" to "Desen")
/** Etikette/özette okunur kilit bilgisi: "PIN 1234", "Desen 1-2-3-6-9" */
fun lockText(type: String, v: String): String = when {
    type.isEmpty() || v.isEmpty() -> ""
    type == "desen" -> "Desen " + v.toList().joinToString("-")
    type == "pin" -> "PIN $v"
    else -> "Şifre $v"
}

/**
 * Alım-satım: işletmeye alınan (ikinci el) telefon. Satılınca sold=true ve satış bilgileri dolar.
 * sellerId: satıcının TC kimlik numarası (isteğe bağlı). warranty: satışta verilen garanti (ay).
 */
data class Phone(
    val id: String, val model: String, val imei: String, val specs: String, val condition: String,
    val buyDate: String, val buyPrice: Double, val seller: String, val sellerPhone: String, val sellerId: String,
    val note: String, val edv: Edv?,
    val sold: Boolean = false, val saleDate: String = "", val salePrice: Double = 0.0,
    val buyer: String = "", val buyerPhone: String = "", val warranty: Int = 0,
    /** Stoktayken istenen satış fiyatı (etikete basılır, satışta öneri olur) */
    val askPrice: Double = 0.0,
    /** QR ile yapılan cihaz testleri (alırken ya da satarken; en yenisi sonda) */
    val tests: List<DeviceTest> = emptyList(),
    /** Satanın kimlik kartı fotoğrafları (ön ve arka yüz; fotoğraf kimliği, boşsa yok) */
    val idFront: String = "", val idBack: String = "",
    /** Satanın (alışta) ve alanın (satışta) imzası */
    val sellerSign: String = "", val buyerSign: String = "",
    /** RAM (ör. "8 GB"); satış etiketinde {ram} */
    val ram: String = "",
) {
    val profit: Double get() = salePrice - buyPrice
}

data class Tx(val id: String, val type: String, val amt: Double, val cat: String, val date: String, val note: String, val rid: String?)

/** Stok kalemi: tamir parçası (ekran, batarya…) ya da satılık ürün (kılıf, şarj aleti…) */
data class StockItem(
    val id: String, val kind: String, val name: String, val qty: Int, val cost: Double, val price: Double = 0.0,
    val min: Int = 0, val note: String = "",
    /** Ürünün kendi barkodu (sayımda okutulur); boşsa kalemin kendi kodu kullanılır */
    val barcode: String = "",
) { val low get() = min > 0 && qty <= min }

/** Fiyat listesi: model (boşsa bütün modeller) + iş → standart ücret */
data class PriceItem(val id: String, val model: String, val job: String, val price: Double)

/** Formdaki modele uyan fiyatlar: önce o modele özel olanlar, sonra bütün modeller için olanlar */
fun pricesFor(list: List<PriceItem>, model: String): List<PriceItem> {
    val m = trNorm(model)
    if (m.isBlank()) return emptyList()
    val own = list.filter { it.model.isNotBlank() && (trNorm(it.model) == m || m.contains(trNorm(it.model))) }
        .sortedByDescending { it.model.length }
    val general = list.filter { it.model.isBlank() && own.none { o -> trNorm(o.job) == trNorm(it.job) } }
    return (own.distinctBy { trNorm(it.job) } + general).sortedBy { trNorm(it.job) }
}
fun trNorm(s: String) = s.trim().lowercase(java.util.Locale("tr", "TR")).replace(Regex("\\s+"), " ")

/** Dış servis: cihazın tamire gönderildiği başka servis */
data class ExtService(val id: String, val name: String, val phone: String = "", val note: String = "")
/**
 * Teknisyen: tamire atanan kişi. uid: bağlı çalışan hesabı (varsa yetkileri Ayarlar'dan değiştirilir, "yalnızca kendi cihazlarını görsün" ona uygulanır).
 * Hiç teknisyen eklenmemişse teknisyen alanı, filtresi ve yetkileri görünmez.
 */
data class Tech(val id: String, val name: String, val phone: String = "", val uid: String = "")

/** Cari hesap: veresiye müşteri ya da toptancı */
const val CARI_CUSTOMER = "musteri"
const val CARI_SUPPLIER = "toptanci"
/** Müşteri özeti (kayıtlardan çıkarılır, ayrıca saklanmaz). soldUs: bize telefon satan, bought: bizden telefon alan */
data class Customer(val key: String, val name: String, val phone: String, val repairs: List<Repair>, val soldUs: List<Phone>,
    val bought: List<Phone>, val cari: Cari?, val last: String, val contact: Contact? = null) {
    val jobs get() = repairs.size + soldUs.size + bought.size
}
/** Formda bir şey yazılmış mı (taslak saklamak için; telefonun başındaki tek "0" sayılmaz) */
fun Repair.hasInput() = name.isNotBlank() || phone.filter(Char::isDigit).length > 1 || model.isNotBlank() || issue.isNotBlank() || imei.isNotBlank() ||
    price > 0 || cost > 0 || deposit > 0 || photos.isNotEmpty() || lock.isNotEmpty()
fun Phone.hasInput() = model.isNotBlank() || ram.isNotBlank() || imei.isNotBlank() || specs.isNotBlank() || buyPrice > 0 || seller.isNotBlank() ||
    sellerPhone.filter(Char::isDigit).length > 1 || sellerId.isNotBlank() || note.isNotBlank() || idFront.isNotEmpty()
/** Elle eklenen müşteri */
data class Contact(val id: String, val name: String, val phone: String, val note: String = "")
/** Aynı müşteriyi bulmak için: telefonun son 10 hanesi, telefon yoksa küçük harfli ad */
fun customerKey(name: String, phone: String): String? {
    val d = phone.filter(Char::isDigit).takeLast(10)
    if (d.length == 10) return d
    val n = name.trim().lowercase().replace(Regex("\\s+"), " ")
    return if (n.isEmpty()) null else "ad:$n"
}
data class Cari(val id: String, val kind: String, val name: String, val phone: String = "", val note: String = "")
/**
 * Cari hareket: kind "borc" bakiyeyi artırır (müşteri bize / biz toptancıya borçlandık), "odeme" azaltır.
 * Ödeme kasaya işlendiyse kasa kaydının kimliği "cari-<id>"dir. rid: bağlı tamir kaydı.
 */
data class CariMove(val id: String, val cid: String, val date: String, val kind: String, val amt: Double, val note: String = "", val rid: String = "")
const val CARI_DEBT = "borc"
const val CARI_PAY = "odeme"
fun cariTxId(moveId: String) = "cari-$moveId"

/** Müşteri durum sayfası kodu: 20 haneli rastgele (tahmin edilemez) */
fun newPub(): String = java.security.SecureRandom().let { r -> ByteArray(10).also(r::nextBytes) }.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

fun uid(): String = java.lang.Long.toString(System.currentTimeMillis(), 36) + java.lang.Long.toString((Math.random() * 1679616).toLong(), 36)
fun today(): String = LocalDate.now().toString()

/**
 * Kayıtlar: telefonda tek bir JSON dosyası. Biçim web sürümündeki
 * "tamir-defteri-v1" ile aynıdır; yedek dosyaları iki yönde de kullanılabilir.
 */
class Store(var file: File?) {
    val repairs = mutableStateListOf<Repair>()
    val tx = mutableStateListOf<Tx>()
    /** Alım-satım telefonları */
    val phones = mutableStateListOf<Phone>()
    /** Stok: parçalar ve satılık ürünler (telefonlar phones'ta) */
    val stock = mutableStateListOf<StockItem>()
    /** Stok geçmişi */
    val stockLog = mutableStateListOf<StockMove>()
    /** Elle eklenen müşteriler (tamir/alım-satım kaydı olmadan da müşteri listesinde görünür) */
    val contacts = mutableStateListOf<Contact>()
    /** IMEI'nin ilk 8 hanesi -> bu işletmede kaydedilen model adı */
    val tac = mutableStateMapOf<String, String>()
    /** Cari hesaplar (veresiye müşteriler, toptancılar) ve hareketleri */
    val cari = mutableStateListOf<Cari>()
    val cariLog = mutableStateListOf<CariMove>()
    /** Fiyat listesi */
    val prices = mutableStateListOf<PriceItem>()
    /** Dış servisler ve teknisyenler */
    val services = mutableStateListOf<ExtService>()
    val techs = mutableStateListOf<Tech>()

    /** Dosyadan okur; dosya yoksa boş başlar (mağaza değişince önceki mağazanın kayıtları kalmasın) */
    fun load() {
        val f = file ?: return
        runCatching { fromJson(if (f.exists()) f.readText() else "{}") }
    }

    /** Her kayıttan sonra çağrılır (online eşitlemeyi tetikler) */
    var onChange: (() -> Unit)? = null
    private var muted = false
    /** Toplu işlemde her adımda değil, sonunda bir kez kaydedilir */
    private var holding = false
    private fun batch(f: () -> Unit) { holding = true; try { f() } finally { holding = false }; save() }

    fun save() {
        if (holding) return
        val f = file
        if (f != null) {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(toJson())
            tmp.renameTo(f)
        }
        if (!muted) onChange?.invoke()
    }

    // ---- Online eşitleme ----
    /** Koleksiyon -> kayıt kimliği -> JSON metni (sunucuya gönderilen biçim) */
    fun snapshot(): Map<String, Map<String, String>> = linkedMapOf(
        "repairs" to repairs.associate { it.id to it.toJson().toString() },
        "tx" to tx.associate { it.id to it.toJson().toString() },
        "phones" to phones.associate { it.id to it.toJson().toString() },
        "stock" to stock.associate { it.id to it.toJson().toString() },
        "stockLog" to stockLog.associate { it.id to it.toJson().toString() },
        "tac" to tac.entries.associate { it.key to JSONObject.quote(it.value) },
        "cari" to cari.associate { it.id to it.toJson().toString() },
        "cariLog" to cariLog.associate { it.id to it.toJson().toString() },
        "prices" to prices.associate { it.id to it.toJson().toString() },
        "services" to services.associate { it.id to it.toJson().toString() },
        "techs" to techs.associate { it.id to it.toJson().toString() },
        "contacts" to contacts.associate { it.id to it.toJson().toString() },
    )
    fun isEmptyData() = repairs.isEmpty() && tx.isEmpty() && phones.isEmpty() && stock.isEmpty() && stockLog.isEmpty() && cari.isEmpty() && cariLog.isEmpty() && prices.isEmpty() && services.isEmpty() && techs.isEmpty() && contacts.isEmpty()

    /** Sunucudan gelen kayıtları yazar (d == null: silindi). Yan etkisi yoktur (stok düşme vb. yapılmaz), eşitlemeyi tetiklemez. */
    fun applyRemote(changes: List<Triple<String, String, String?>>) {
        fun <T> put(list: MutableList<T>, id: String, idOf: (T) -> String, v: T?) {
            val i = list.indexOfFirst { idOf(it) == id }
            if (v == null) { if (i >= 0) list.removeAt(i) } else if (i >= 0) list[i] = v else list.add(v)
        }
        for ((c, id, d) in changes) runCatching {
            val o = if (d == null || c == "tac") null else JSONObject(d)
            when (c) {
                "repairs" -> put(repairs, id, { it.id }, o?.let { repairOf(it) })
                "tx" -> put(tx, id, { it.id }, o?.let { txOf(it) })
                "phones" -> put(phones, id, { it.id }, o?.let { phoneOf(it) })
                "stock" -> put(stock, id, { it.id }, o?.let { stockOf(it) })
                "stockLog" -> put(stockLog, id, { it.id }, o?.let { moveOf(it) })
                "cari" -> put(cari, id, { it.id }, o?.let { cariOf(it) })
                "cariLog" -> put(cariLog, id, { it.id }, o?.let { cariMoveOf(it) })
                "prices" -> put(prices, id, { it.id }, o?.let { priceOf(it) })
                "services" -> put(services, id, { it.id }, o?.let { serviceOf(it) })
                "techs" -> put(techs, id, { it.id }, o?.let { techOf(it) })
                "contacts" -> put(contacts, id, { it.id }, o?.let { contactOf(it) })
                "tac" -> if (d == null) tac.remove(id) else tac[id] = org.json.JSONTokener(d).nextValue().toString()
            }
        }
        muted = true
        try { save() } finally { muted = false }
    }

    fun toJson(): String = JSONObject().apply {
        put("repairs", JSONArray().apply { repairs.forEach { put(it.toJson()) } })
        put("tx", JSONArray().apply { tx.forEach { put(it.toJson()) } })
        put("phones", JSONArray().apply { phones.forEach { put(it.toJson()) } })
        put("stock", JSONArray().apply { stock.forEach { put(it.toJson()) } })
        put("stockLog", JSONArray().apply { stockLog.forEach { put(it.toJson()) } })
        put("tac", JSONObject().apply { tac.forEach { (k, v) -> put(k, v) } })
        put("cari", JSONArray().apply { cari.forEach { put(it.toJson()) } })
        put("cariLog", JSONArray().apply { cariLog.forEach { put(it.toJson()) } })
        put("prices", JSONArray().apply { prices.forEach { put(it.toJson()) } })
        put("services", JSONArray().apply { services.forEach { put(it.toJson()) } })
        put("techs", JSONArray().apply { techs.forEach { put(it.toJson()) } })
        put("contacts", JSONArray().apply { contacts.forEach { put(it.toJson()) } })
    }.toString()

    /** Yedeği/kaydı okur ve mevcut kayıtların yerine koyar. Biçim hatalıysa istisna atar, hiçbir şey değişmez. */
    fun fromJson(s: String) {
        val o = JSONObject(s)
        val r = o.optJSONArray("repairs") ?: JSONArray()
        val t = o.optJSONArray("tx") ?: JSONArray()
        val newR = (0 until r.length()).map { repairOf(r.getJSONObject(it)) }
        val newT = (0 until t.length()).map { txOf(t.getJSONObject(it)) }
        val ph = o.optJSONArray("phones") ?: JSONArray()
        val newP = (0 until ph.length()).map { phoneOf(ph.getJSONObject(it)) }
        val sk = o.optJSONArray("stock") ?: JSONArray()
        val sl = o.optJSONArray("stockLog") ?: JSONArray()
        val newL = (0 until sl.length()).map { moveOf(sl.getJSONObject(it)) }
        val newS = (0 until sk.length()).map { stockOf(sk.getJSONObject(it)) }
        val tc = o.optJSONObject("tac")
        val newC = o.optJSONArray("cari")?.let { a -> (0 until a.length()).map { cariOf(a.getJSONObject(it)) } } ?: emptyList()
        val newPr = o.optJSONArray("prices")?.let { a -> (0 until a.length()).map { priceOf(a.getJSONObject(it)) } } ?: emptyList()
        val newSv = o.optJSONArray("services")?.let { a -> (0 until a.length()).map { serviceOf(a.getJSONObject(it)) } } ?: emptyList()
        val newTc = o.optJSONArray("techs")?.let { a -> (0 until a.length()).map { techOf(a.getJSONObject(it)) } } ?: emptyList()
        val newCt = o.optJSONArray("contacts")?.let { a -> (0 until a.length()).map { contactOf(a.getJSONObject(it)) } } ?: emptyList()
        val newCl = o.optJSONArray("cariLog")?.let { a -> (0 until a.length()).map { cariMoveOf(a.getJSONObject(it)) } } ?: emptyList()
        repairs.clear(); repairs.addAll(newR)
        tx.clear(); tx.addAll(newT)
        phones.clear(); phones.addAll(newP)
        stock.clear(); stock.addAll(newS)
        stockLog.clear(); stockLog.addAll(newL)
        tac.clear(); tc?.keys()?.forEach { k -> tac[k] = tc.optString(k) }
        cari.clear(); cari.addAll(newC)
        cariLog.clear(); cariLog.addAll(newCl)
        prices.clear(); prices.addAll(newPr)
        services.clear(); services.addAll(newSv)
        techs.clear(); techs.addAll(newTc)
        contacts.clear(); contacts.addAll(newCt)
    }

    // ---- Dış servis ve teknisyen ----
    fun upsertService(v: ExtService) {
        val i = services.indexOfFirst { it.id == v.id }; if (i >= 0) services[i] = v else services.add(v)
        // Ad değiştiyse kayıtlardaki ad da güncellenir
        for (k in repairs.indices) if (repairs[k].svc == v.id && repairs[k].svcName != v.name) repairs[k] = repairs[k].copy(svcName = v.name)
        save()
    }
    /** Servis listeden kalkar; ona gönderilmiş kayıtlarda adı kalır */
    fun deleteService(id: String) { services.removeAll { it.id == id }; save() }
    /** Bu ada sahip servis varsa o, yoksa yenisi (listeye eklenir) */
    fun serviceNamed(name: String, phone: String = ""): ExtService =
        services.firstOrNull { trNorm(it.name) == trNorm(name) } ?: ExtService(uid(), name.trim(), phone.trim()).also { upsertService(it) }
    fun upsertTech(t: Tech) { val i = techs.indexOfFirst { it.id == t.id }; if (i >= 0) techs[i] = t else techs.add(t); save() }
    /** Teknisyen silinince ona atanmış kayıtlar "atanmadı" olur */
    fun deleteTech(id: String) {
        techs.removeAll { it.id == id }
        for (k in repairs.indices) if (repairs[k].tech == id) repairs[k] = repairs[k].copy(tech = "")
        save()
    }
    fun techName(id: String) = techs.firstOrNull { it.id == id }?.name ?: ""

    fun upsertPrice(p: PriceItem) { val i = prices.indexOfFirst { it.id == p.id }; if (i >= 0) prices[i] = p else prices.add(p); save() }
    fun deletePrice(id: String) { prices.removeAll { it.id == id }; save() }

    /** Stok sayımı sonucu: sayılan adetler stoğa yazılır, farklar "Sayım" hareketi olur. Değişen kalem sayısını döner. */
    fun applyCount(counted: Map<String, Int>): Int {
        var n = 0
        for ((sid, q) in counted) {
            val k = stock.indexOfFirst { it.id == sid }
            if (k < 0) continue
            val d = q - stock[k].qty
            if (d == 0) continue
            stockLog.add(StockMove(uid(), sid, today(), d, "sayim", if (d > 0) "Sayımda fazla çıktı" else "Sayımda eksik çıktı"))
            stock[k] = stock[k].copy(qty = q); n++
        }
        save(); return n
    }

    // ---- Cari hesap ----
    /** Bakiye: borçlar - ödemeler (müşteride alacağımız, toptancıda borcumuz) */
    fun balance(cid: String): Double = cariLog.filter { it.cid == cid }.sumOf { if (it.kind == CARI_DEBT) it.amt else -it.amt }
    fun upsertCari(c: Cari) { val i = cari.indexOfFirst { it.id == c.id }; if (i >= 0) cari[i] = c else cari.add(c); save() }
    /** Hesap silinince hareketleri de silinir; kasaya işlenmiş ödemeler kasada kalır */
    fun deleteCari(id: String) { cari.removeAll { it.id == id }; cariLog.removeAll { it.cid == id }; save() }
    /** Hareket ekler; ödeme ve toCash ise kasaya da yazılır (müşteriden tahsilat gelir, toptancıya ödeme gider) */
    fun addCariMove(m: CariMove, toCash: Boolean) {
        cariLog.add(m)
        val c = cari.firstOrNull { it.id == m.cid }
        if (toCash && m.kind == CARI_PAY && c != null) {
            val cust = c.kind == CARI_CUSTOMER
            tx.add(Tx(cariTxId(m.id), if (cust) "in" else "out", m.amt, if (cust) "Veresiye tahsilatı" else "Toptancı ödemesi", m.date,
                c.name + if (m.note.isNotBlank()) " - " + m.note else "", null))
        }
        save()
    }
    fun deleteCariMove(id: String) { cariLog.removeAll { it.id == id }; tx.removeAll { it.id == cariTxId(id) }; save() }
    /** Telefon numarasına göre veresiye müşteri hesabı; yoksa açılır */
    fun customerCari(name: String, phone: String): Cari {
        val d = phone.filter(Char::isDigit).takeLast(10)
        cari.firstOrNull { it.kind == CARI_CUSTOMER && ((d.length == 10 && it.phone.filter(Char::isDigit).takeLast(10) == d) || (d.length < 10 && it.name.equals(name.trim(), true))) }?.let { return it }
        return Cari(uid(), CARI_CUSTOMER, name.trim().ifEmpty { "Müşteri" }, phone.trim()).also { cari.add(it) }
    }

    fun upsertRepair(r0: Repair) {
        val i = repairs.indexOfFirst { it.id == r0.id }
        // Durum değiştiyse (ya da yeni kayıtsa) durum günü bugün
        val r = if (i < 0 || repairs[i].st != r0.st) r0.copy(stDate = today()) else r0.copy(stDate = r0.stDate.ifEmpty { repairs[i].stDate })
        applyParts(if (i >= 0) repairs[i].parts else emptyList(), r)
        syncDeposit(r)
        if (i >= 0) repairs[i] = r else repairs.add(r)
        if (r.imei.length >= 8 && r.model.isNotBlank()) tac[r.imei.take(8)] = r.model
        save()
    }
    /** Ön ödemenin kasa kaydını tamirle aynı tutar (yoksa siler) */
    private fun syncDeposit(r: Repair) {
        val id = depositTxId(r.id); val k = tx.indexOfFirst { it.id == id }
        if (r.deposit > 0) {
            val t = Tx(id, "in", r.deposit, "Tamir", if (k >= 0) tx[k].date else today(), "Ön ödeme: " + r.model + " - " + r.name, r.id)
            if (k >= 0) { if (tx[k] != t) tx[k] = t } else tx.add(t)
        } else if (k >= 0) tx.removeAt(k)
    }
    /** Aynı cihazın (IMEI ya da telefon + model) garantisi süren önceki tamiri */
    fun warrantyFor(r: Repair, on: String = today()): Repair? = repairs.filter { p ->
        p.id != r.id && p.st == ST_DELIVERED && (p.warrantyUntil ?: "") >= on &&
            ((r.imei.length >= 14 && p.imei == r.imei) ||
                (r.phone.filter(Char::isDigit).takeLast(10).let { d -> d.length == 10 && p.phone.filter(Char::isDigit).takeLast(10) == d } && r.model.isNotBlank() && p.model.equals(r.model.trim(), true)))
    }.maxByOrNull { it.doneDate }
    /** Aynı telefon numarasıyla önceki kayıtlar (yeniden eskiye) */
    fun upsertContact(c: Contact) { val i = contacts.indexOfFirst { it.id == c.id }; if (i >= 0) contacts[i] = c else contacts.add(c); save() }
    fun deleteContact(id: String) { contacts.removeAll { it.id == id }; save() }

    /** Müşteriler: elle eklenenler, tamir, alım-satım ve veresiye kayıtlarından; aynı telefon numarası (yoksa aynı ad) tek müşteri sayılır. Son işlem en üstte. */
    fun customers(): List<Customer> {
        class Acc(val key: String) {
            val names = mutableListOf<Pair<String, String>>(); var phone = ""
            val repairs = mutableListOf<Repair>(); val soldUs = mutableListOf<Phone>(); val bought = mutableListOf<Phone>(); var cari: Cari? = null; var contact: Contact? = null
            fun see(name: String, ph: String, date: String) { if (name.isNotBlank()) names.add(date to name.trim()); if (phone.isBlank() && ph.isNotBlank()) phone = ph }
        }
        val m = LinkedHashMap<String, Acc>()
        fun acc(name: String, ph: String) = customerKey(name, ph)?.let { k -> m.getOrPut(k) { Acc(k) } }
        repairs.forEach { r -> acc(r.name, r.phone)?.apply { see(r.name, r.phone, r.date); repairs.add(r) } }
        phones.forEach { p ->
            acc(p.seller, p.sellerPhone)?.apply { see(p.seller, p.sellerPhone, p.buyDate); soldUs.add(p) }
            if (p.sold) acc(p.buyer, p.buyerPhone)?.apply { see(p.buyer, p.buyerPhone, p.saleDate); bought.add(p) }
        }
        cari.filter { it.kind == CARI_CUSTOMER }.forEach { c -> acc(c.name, c.phone)?.apply { see(c.name, c.phone, ""); cari = c } }
        // Elle girilen ad, kayıtlardaki addan önce gelir
        contacts.forEach { c -> acc(c.name, c.phone)?.apply { see(c.name, c.phone, "9999"); if (c.phone.isNotBlank()) phone = c.phone; contact = c } }
        return m.values.map { a ->
            val dates = a.repairs.map { it.date } + a.soldUs.map { it.buyDate } + a.bought.map { it.saleDate }
            // En eksiksiz ad (en çok kelimeli; eşitse en yeni)
            Customer(a.key, (a.contact?.name?.takeIf { it.isNotBlank() } ?: a.names.maxWithOrNull(compareBy<Pair<String, String>>({ it.second.split(" ").size }, { it.first }))?.second) ?: a.phone, a.phone,
                a.repairs.sortedByDescending { it.date }, a.soldUs.sortedByDescending { it.buyDate }, a.bought.sortedByDescending { it.saleDate },
                a.cari, dates.maxOrNull() ?: "", a.contact)
        }.sortedByDescending { it.last }
    }

    fun historyFor(phone: String, exceptId: String?): List<Repair> {
        val d = phone.filter(Char::isDigit).takeLast(10)
        if (d.length < 10) return emptyList()
        return repairs.filter { it.id != exceptId && it.phone.filter(Char::isDigit).takeLast(10) == d }.sortedByDescending { it.date }
    }

    /** Silinen cihaza takılı parçalar stoğa döner; kasadaki gelir-giderleri ve cari hesaba yazılan borcu da silinir */
    fun deleteRepair(id: String) {
        repairs.firstOrNull { it.id == id }?.let { applyParts(it.parts, it.copy(parts = emptyList()), "Cihaz kaydı silindi, stoğa döndü"); syncDeposit(it.copy(deposit = 0.0)) }
        repairs.removeAll { it.id == id }
        tx.removeAll { it.rid == id }; cariLog.removeAll { it.rid == id }
        save()
    }
    /** Silinmiş tamir/telefon kayıtlarından kalan kasa ve cari hareketleri (bu değişiklikten önce silinenler) */
    private fun liveIds() = (repairs.map { it.id } + phones.map { it.id } + stock.map { it.id }).toHashSet()
    // Yalnızca tamir ve telefon hareketleri; silinen stok ürününün alış-satış kayıtları kasada kalır ("Parça" alışı "3 × Ekran" biçiminde)
    private fun repairOrPhoneTx(t: Tx) = t.cat in setOf("Tamir", CAT_SERVICE, CAT_PHONE_BUY, CAT_PHONE_SALE) || (t.cat == CAT_PART && !STOCK_NOTE.containsMatchIn(t.note))
    fun orphanTx(): List<Tx> { val ids = liveIds(); return tx.filter { !it.rid.isNullOrEmpty() && it.rid !in ids && repairOrPhoneTx(it) } }
    fun orphanCari(): List<CariMove> { val ids = liveIds(); return cariLog.filter { it.rid.isNotEmpty() && it.rid !in ids } }
    fun cleanOrphans() { val t = orphanTx().map { it.id }.toHashSet(); val m = orphanCari().map { it.id }.toHashSet()
        tx.removeAll { it.id in t }; cariLog.removeAll { it.id in m }; save() }

    /** Cihazdaki parça listesi değişince farkı stoktan düşer / stoğa geri koyar ve geçmişe yazar */
    private fun applyParts(old: List<UsedPart>, r: Repair, returnNote: String = "Cihazdan çıkarıldı, stoğa döndü") {
        val before = old.groupBy { it.stockId }.mapValues { e -> e.value.sumOf { it.qty } }
        val after = r.parts.groupBy { it.stockId }.mapValues { e -> e.value.sumOf { it.qty } }
        val dev = listOf(r.model, r.name).filter { it.isNotBlank() }.joinToString(" · ")
        for (sid in before.keys + after.keys) {
            val used = (after[sid] ?: 0) - (before[sid] ?: 0)
            if (used == 0) continue
            val k = stock.indexOfFirst { it.id == sid }
            if (k >= 0) stock[k] = stock[k].copy(qty = (stock[k].qty - used).coerceAtLeast(0))
            stockLog.add(StockMove(uid(), sid, today(), -used, if (used > 0) "tak" else "iade", if (used > 0) dev else returnNote + if (dev.isNotEmpty()) " ($dev)" else "", r.id))
        }
    }
    fun upsertTx(t: Tx) { val i = tx.indexOfFirst { it.id == t.id }; if (i >= 0) tx[i] = t else tx.add(t); save() }
    fun deleteTx(id: String) { tx.removeAll { it.id == id }; save() }

    // ---- Alım-satım ----
    fun upsertPhone(p: Phone) {
        val i = phones.indexOfFirst { it.id == p.id }
        if (i >= 0) phones[i] = p else phones.add(p)
        if (p.imei.length >= 8 && p.model.isNotBlank()) tac[p.imei.take(8)] = p.model
        save()
    }
    /** Yeni alış: telefonu stoğa ekler; toCash ise alış fiyatını kasaya gider yazar */
    fun buyPhone(p: Phone, toCash: Boolean) {
        upsertPhone(p)
        if (toCash && p.buyPrice > 0) { tx.add(Tx(uid(), "out", p.buyPrice, CAT_PHONE_BUY, p.buyDate, p.model + if (p.seller.isNotBlank()) " - " + p.seller else "", p.id)); save() }
    }
    /** Satış: telefonu satıldı yapar, satış fiyatını kasaya gelir yazar */
    fun sellPhone(p: Phone, price: Double, buyer: String, buyerPhone: String, warranty: Int, date: String = today()) {
        val s = p.copy(sold = true, saleDate = date, salePrice = price, buyer = buyer, buyerPhone = buyerPhone, warranty = warranty)
        upsertPhone(s)
        if (price > 0) tx.add(Tx(uid(), "in", price, CAT_PHONE_SALE, date, p.model + if (buyer.isNotBlank()) " - " + buyer else "", p.id))
        save()
    }
    /** Satışı geri al: telefon stoğa döner, kasadaki satış geliri silinir */
    fun undoSale(p: Phone) {
        upsertPhone(p.copy(sold = false, saleDate = "", salePrice = 0.0, buyer = "", buyerPhone = "", warranty = 0))
        tx.removeAll { it.rid == p.id && it.cat == CAT_PHONE_SALE }
        save()
    }
    /** Başka programdan aktarılan telefonlar: kasaya yazılmaz, tek seferde kaydedilir */
    fun importPhones(list: List<Phone>) {
        list.forEach { p -> phones.add(p); if (p.imei.length >= 8 && p.model.isNotBlank()) tac[p.imei.take(8)] = p.model }
        save()
    }
    /** Telefon silinince alış gideri ve satış geliri de kasadan silinir */
    fun deletePhone(id: String) { phones.removeAll { it.id == id }; tx.removeAll { it.rid == id }; save() }
    /** Toplu silme (listeden seçilenler); tek tek silmeyle aynı sonuç, tek kayıt */
    fun deleteRepairs(ids: Collection<String>) = batch { ids.forEach(::deleteRepair) }
    fun deletePhones(ids: Collection<String>) = batch { ids.forEach(::deletePhone) }
    fun deleteStocks(ids: Collection<String>) = batch { ids.forEach(::deleteStock) }

    // ---- Stok ----
    fun upsertStock(s: StockItem) {
        val i = stock.indexOfFirst { it.id == s.id }
        if (i >= 0) {
            val d = s.qty - stock[i].qty
            if (d != 0) stockLog.add(StockMove(uid(), s.id, today(), d, "duzelt", "Adet düzeltildi"))
            stock[i] = s
        } else stock.add(s)
        save()
    }
    /** Yeni kalem; toCash ise adet × alış fiyatı kasaya gider yazılır */
    fun addStock(s: StockItem, toCash: Boolean, date: String = today()) {
        upsertStock(s)
        if (s.qty > 0) stockLog.add(StockMove(uid(), s.id, date, s.qty, "ekle", "Stoğa eklendi"))
        val total = s.qty * s.cost
        if (toCash && total > 0) { tx.add(Tx(uid(), "out", total, if (s.kind == STOCK_PART) CAT_PART else CAT_ACC_BUY, date, "${s.qty} × ${s.name}", s.id)); save() }
    }
    /** Adedi artırır/azaltır (0'ın altına inmez) */
    fun adjustStock(id: String, delta: Int) {
        val i = stock.indexOfFirst { it.id == id }; if (i < 0) return
        val q = (stock[i].qty + delta).coerceAtLeast(0); val d = q - stock[i].qty
        stock[i] = stock[i].copy(qty = q)
        if (d != 0) {
            // Aynı gün art arda −/+ tek satırda toplanır
            val last = stockLog.indexOfLast { it.stockId == id }
            if (last >= 0 && stockLog[last].kind == "elle" && stockLog[last].date == today()) {
                val t = stockLog[last].delta + d
                if (t == 0) stockLog.removeAt(last) else stockLog[last] = stockLog[last].copy(delta = t)
            } else stockLog.add(StockMove(uid(), id, today(), d, "elle", "Elle değiştirildi"))
        }
        save()
    }
    /** Satış: adetten düşer, tutarı kasaya "Aksesuar satışı" geliri yazar */
    fun sellStock(id: String, n: Int, unitPrice: Double, date: String = today()) {
        val i = stock.indexOfFirst { it.id == id }; if (i < 0 || n <= 0) return
        val s = stock[i]
        stock[i] = s.copy(qty = (s.qty - n).coerceAtLeast(0))
        stockLog.add(StockMove(uid(), id, date, -n, "sat", "Satıldı"))
        if (unitPrice > 0) tx.add(Tx(uid(), "in", n * unitPrice, CAT_ACC_SALE, date, "$n × ${s.name}", s.id))
        save()
    }
    fun deleteStock(id: String) { stock.removeAll { it.id == id }; stockLog.removeAll { it.stockId == id }; save() }

    /** Teslim: durumu "Teslim edildi" yapar; ücreti gelir, parça maliyetini gider olarak kasaya yazar. */
    /** credit: kalan tutar kasaya gelir yazılmaz, müşterinin cari hesabına borç yazılır (veresiye) */
    fun deliver(r: Repair, credit: Boolean = false) {
        val d = r.copy(st = ST_DELIVERED, stDate = today(), doneDate = today(), svcBack = if (r.svc.isNotEmpty() && r.svcBack.isEmpty()) today() else r.svcBack)
        val i = repairs.indexOfFirst { it.id == r.id }
        applyParts(if (i >= 0) repairs[i].parts else emptyList(), d)
        syncDeposit(d)
        if (i >= 0) repairs[i] = d else repairs.add(d)
        // Ön ödeme alındıysa teslimde yalnızca kalanı tahsil edilir
        if (credit && d.left > 0) {
            val c = customerCari(r.name, r.phone)
            cariLog.add(CariMove(uid(), c.id, today(), CARI_DEBT, d.left, "Tamir: " + r.model, r.id))
        } else if (d.left > 0) tx.add(Tx(uid(), "in", d.left, "Tamir", today(), r.model + " - " + r.name + if (d.deposit > 0) " (kalan)" else "", r.id))
        // Stoktan takılan parçanın gideri stoğa eklenirken yazılır; burada yalnızca toptancıdan alınan parça gider olur
        if (r.cost > 0 && r.parts.isEmpty()) tx.add(Tx(uid(), "out", r.cost, "Parça", today(), r.model + if (r.sup.isNotBlank()) " - " + r.sup else "", r.id))
        if (r.svcCost > 0) tx.add(Tx(uid(), "out", r.svcCost, CAT_SERVICE, today(), r.model + if (r.svcName.isNotBlank()) " - " + r.svcName else "", r.id))
        save()
    }

    companion object {
        fun Repair.toJson() = JSONObject().apply {
            put("id", id); put("date", date); put("name", name); put("phone", phone); put("model", model)
            put("issue", issue); put("imei", imei); put("sup", sup); put("price", price); put("cost", cost); put("st", st)
            if (lockType.isNotEmpty()) { put("lockType", lockType); put("lock", lock) }
            if (stDate.isNotEmpty()) put("stDate", stDate)
            if (deposit > 0) put("deposit", deposit)
            if (warranty > 0) put("warranty", warranty)
            if (doneDate.isNotEmpty()) put("doneDate", doneDate)
            if (by.isNotEmpty()) put("by", by)
            if (photos.isNotEmpty()) put("photos", JSONArray(photos))
            if (changed.isNotEmpty()) put("changed", JSONArray(changed))
            if (pub.isNotEmpty()) put("pub", pub)
            if (signIn.isNotEmpty()) put("signIn", signIn); if (signOut.isNotEmpty()) put("signOut", signOut)
            if (tests.isNotEmpty()) put("tests", JSONArray().apply { tests.forEach { put(it.toJson()) } })
            if (svc.isNotEmpty()) { put("svc", svc); put("svcName", svcName); put("svcOut", svcOut); if (svcBack.isNotEmpty()) put("svcBack", svcBack) }
            if (svcCost > 0) put("svcCost", svcCost)
            if (tech.isNotEmpty()) put("tech", tech)
            if (parts.isNotEmpty()) put("parts", JSONArray().apply { parts.forEach { u -> put(JSONObject().put("id", u.stockId).put("name", u.name).put("qty", u.qty).put("cost", u.cost)) } })
            edv?.let { e -> put("edv", JSONObject().apply {
                put("imei", e.imei); put("durum", e.durum); put("sinif", e.sinif); put("kaynak", e.kaynak); put("tarih", e.tarih); put("model", e.model)
            }) }
        }
        fun Edv.toJson() = JSONObject().apply {
            put("imei", imei); put("durum", durum); put("sinif", sinif); put("kaynak", kaynak); put("tarih", tarih); put("model", model)
        }
        fun edvOf(e: JSONObject) = Edv(e.optString("imei"), e.optString("durum"), e.optString("sinif", "bilinmiyor"), e.optString("kaynak"), e.optString("tarih"), e.optString("model"))
        fun Phone.toJson() = JSONObject().apply {
            put("id", id); put("model", model); put("imei", imei); put("specs", specs); put("condition", condition)
            put("buyDate", buyDate); put("buyPrice", buyPrice); put("seller", seller); put("sellerPhone", sellerPhone); put("sellerId", sellerId)
            put("note", note); edv?.let { put("edv", it.toJson()) }
            put("sold", sold); put("saleDate", saleDate); put("salePrice", salePrice); put("buyer", buyer); put("buyerPhone", buyerPhone); put("warranty", warranty)
            put("askPrice", askPrice)
            if (tests.isNotEmpty()) put("tests", JSONArray().apply { tests.forEach { put(it.toJson()) } })
            if (idFront.isNotEmpty()) put("idFront", idFront); if (idBack.isNotEmpty()) put("idBack", idBack)
            if (sellerSign.isNotEmpty()) put("sellerSign", sellerSign); if (buyerSign.isNotEmpty()) put("buyerSign", buyerSign)
            if (ram.isNotEmpty()) put("ram", ram)
        }
        private fun num(o: JSONObject, k: String) = o.optDouble(k, 0.0).let { if (it.isNaN()) 0.0 else it }
        fun phoneOf(o: JSONObject) = Phone(
            id = o.optString("id").ifEmpty { uid() }, model = o.optString("model"), imei = o.optString("imei"), specs = o.optString("specs"),
            condition = normCond(o.optString("condition")), buyDate = o.optString("buyDate").ifEmpty { today() }, buyPrice = num(o, "buyPrice"),
            seller = o.optString("seller"), sellerPhone = o.optString("sellerPhone"), sellerId = o.optString("sellerId"), note = o.optString("note"),
            edv = o.optJSONObject("edv")?.let { edvOf(it) },
            sold = o.optBoolean("sold"), saleDate = o.optString("saleDate"), salePrice = num(o, "salePrice"),
            buyer = o.optString("buyer"), buyerPhone = o.optString("buyerPhone"), warranty = o.optInt("warranty"),
            askPrice = num(o, "askPrice"),
            tests = o.optJSONArray("tests")?.let { a -> (0 until a.length()).mapNotNull { k -> a.optJSONObject(k)?.let { deviceTestOf(it) } } } ?: emptyList(),
            idFront = o.optString("idFront"), idBack = o.optString("idBack"),
            sellerSign = o.optString("sellerSign"), buyerSign = o.optString("buyerSign"),
            ram = o.optString("ram"),
        )
        fun PriceItem.toJson() = JSONObject().put("id", id).put("model", model).put("job", job).put("price", price)
        fun priceOf(o: JSONObject) = PriceItem(o.optString("id").ifEmpty { uid() }, o.optString("model"), o.optString("job"), num(o, "price"))
        fun ExtService.toJson() = JSONObject().put("id", id).put("name", name).put("phone", phone).put("note", note)
        fun serviceOf(o: JSONObject) = ExtService(o.optString("id").ifEmpty { uid() }, o.optString("name"), o.optString("phone"), o.optString("note"))
        fun Tech.toJson() = JSONObject().put("id", id).put("name", name).put("phone", phone).put("uid", uid)
        fun techOf(o: JSONObject) = Tech(o.optString("id").ifEmpty { uid() }, o.optString("name"), o.optString("phone"), o.optString("uid"))
        fun Contact.toJson() = JSONObject().put("id", id).put("name", name).put("phone", phone).put("note", note)
        fun contactOf(o: JSONObject) = Contact(o.optString("id").ifEmpty { uid() }, o.optString("name"), o.optString("phone"), o.optString("note"))
        fun Cari.toJson() = JSONObject().put("id", id).put("kind", kind).put("name", name).put("phone", phone).put("note", note)
        fun cariOf(o: JSONObject) = Cari(o.optString("id").ifEmpty { uid() }, if (o.optString("kind") == CARI_SUPPLIER) CARI_SUPPLIER else CARI_CUSTOMER,
            o.optString("name"), o.optString("phone"), o.optString("note"))
        fun CariMove.toJson() = JSONObject().put("id", id).put("cid", cid).put("date", date).put("kind", kind).put("amt", amt).put("note", note).put("rid", rid)
        fun cariMoveOf(o: JSONObject) = CariMove(o.optString("id").ifEmpty { uid() }, o.optString("cid"), o.optString("date").ifEmpty { today() },
            if (o.optString("kind") == CARI_PAY) CARI_PAY else CARI_DEBT, num(o, "amt"), o.optString("note"), o.optString("rid"))
        fun StockItem.toJson() = JSONObject().apply {
            put("id", id); put("kind", kind); put("name", name); put("qty", qty); put("cost", cost); put("price", price); put("min", min); put("note", note)
            if (barcode.isNotEmpty()) put("barcode", barcode)
        }
        fun stockOf(o: JSONObject) = StockItem(o.optString("id").ifEmpty { uid() }, if (o.optString("kind") == STOCK_SALE) STOCK_SALE else STOCK_PART,
            o.optString("name"), o.optInt("qty"), num(o, "cost"), num(o, "price"), o.optInt("min"), o.optString("note"), o.optString("barcode"))
        fun StockMove.toJson() = JSONObject().put("id", id).put("sid", stockId).put("date", date).put("delta", delta).put("kind", kind).put("note", note).put("rid", rid)
        fun moveOf(o: JSONObject) = StockMove(o.optString("id").ifEmpty { uid() }, o.optString("sid"), o.optString("date").ifEmpty { today() },
            o.optInt("delta"), o.optString("kind"), o.optString("note"), o.optString("rid"))
        fun Tx.toJson() = JSONObject().apply {
            put("id", id); put("type", type); put("amt", amt); put("cat", cat); put("date", date); put("note", note); rid?.let { put("rid", it) }
        }
        fun repairOf(o: JSONObject) = Repair(
            id = o.optString("id").ifEmpty { uid() }, date = o.optString("date").ifEmpty { today() },
            name = o.optString("name"), phone = o.optString("phone"), model = o.optString("model"),
            issue = o.optString("issue"), imei = o.optString("imei"), sup = o.optString("sup"),
            price = o.optDouble("price", 0.0).let { if (it.isNaN()) 0.0 else it },
            cost = o.optDouble("cost", 0.0).let { if (it.isNaN()) 0.0 else it },
            st = o.optInt("st", 0).coerceIn(0, STATUSES.lastIndex),
            lockType = o.optString("lockType").takeIf { t -> LOCK_TYPES.any { it.first == t } } ?: "", lock = o.optString("lock"),
            stDate = o.optString("stDate"), deposit = o.optDouble("deposit", 0.0).let { if (it.isNaN()) 0.0 else it },
            warranty = o.optInt("warranty"), doneDate = o.optString("doneDate"), by = o.optString("by"),
            photos = o.optJSONArray("photos")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            signIn = o.optString("signIn"), signOut = o.optString("signOut"),
            pub = o.optString("pub").takeIf { Regex("^[0-9a-f]{16,32}$").matches(it) } ?: "",
            changed = o.optJSONArray("changed")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
            tests = o.optJSONArray("tests")?.let { a -> (0 until a.length()).mapNotNull { k -> a.optJSONObject(k)?.let { deviceTestOf(it) } } } ?: emptyList(),
            svc = o.optString("svc"), svcName = o.optString("svcName"), svcOut = o.optString("svcOut"), svcBack = o.optString("svcBack"), svcCost = num(o, "svcCost"),
            tech = o.optString("tech"),
            parts = o.optJSONArray("parts")?.let { a -> (0 until a.length()).map { k -> a.getJSONObject(k).let { u ->
                UsedPart(u.optString("id"), u.optString("name"), u.optInt("qty", 1), u.optDouble("cost", 0.0).let { c -> if (c.isNaN()) 0.0 else c })
            } }.filter { it.stockId.isNotEmpty() && it.qty > 0 } } ?: emptyList(),
            edv = o.optJSONObject("edv")?.let { e ->
                Edv(e.optString("imei"), e.optString("durum"), e.optString("sinif", "bilinmiyor"), e.optString("kaynak"), e.optString("tarih"), e.optString("model"))
            },
        )
        fun txOf(o: JSONObject) = Tx(
            id = o.optString("id").ifEmpty { uid() }, type = if (o.optString("type") == "out") "out" else "in",
            amt = o.optDouble("amt", 0.0).let { if (it.isNaN()) 0.0 else it }, cat = o.optString("cat"),
            date = o.optString("date").ifEmpty { today() }, note = o.optString("note"),
            rid = if (o.has("rid")) o.optString("rid") else null,
        )
    }
}

/** RAM yazımı: yalnızca sayı yazıldıysa "GB" eklenir ("8" → "8 GB") */
fun ramText(v: String): String { val t = v.trim(); return if (t.isNotEmpty() && t.all(Char::isDigit)) "$t GB" else t }
