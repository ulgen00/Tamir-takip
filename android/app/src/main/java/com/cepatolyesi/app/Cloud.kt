package com.cepatolyesi.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.CoroutineContext

/** Online sistemin adresi (Cloudflare Worker + D1, worker/api) */
const val API_BASE = "https://api.cihazio.com"
const val SITE_URL = "https://cihazio.com"
const val PRIVACY_URL = "$SITE_URL/gizlilik"
const val DELETE_ACCOUNT_URL = "$SITE_URL/hesap-sil"
/** Müşterinin cihaz durumu sayfası */
fun statusUrl(pub: String) = "$SITE_URL/d/$pub"

/** Giriş yapmış kullanıcı */
data class Account(
    val token: String, val userId: String, val email: String, val name: String, val role: String,
    val shopId: String, val shopName: String,
    /** Çalışan yetkileri (sunucudaki hali; eksik anahtar = varsayılan) */
    val perms: Map<String, Boolean> = emptyMap(),
    /** Erişebildiği mağazalar (sahip: hepsi) */
    val branches: List<Branch> = emptyList(),
) {
    val isOwner get() = role == "owner"
}

data class Branch(val id: String, val name: String)
/** Toplu özette bir mağaza: ay içindeki gelir, gider, açık tamir sayısı */
data class BranchSummary(val id: String, val name: String, val income: Double, val expense: Double, val open: Int)

/** Bütün işletme özeti (yalnızca sahip): mağazalar, kategoriler, kasa hareketleri, birleşik stok, stok giriş-çıkışları */
data class Overview(val month: String, val branches: List<OvBranch>, val cats: List<OvCat>, val tx: List<OvTx>, val stock: List<OvStock>, val moves: List<OvMove>)
data class OvBranch(val id: String, val name: String, val income: Double, val expense: Double, val open: Int,
    val stockQty: Int, val stockValue: Double, val low: Int, val phones: Int, val phonesValue: Double)
data class OvCat(val type: String, val cat: String, val total: Double)
data class OvTx(val branch: String, val type: String, val amt: Double, val cat: String, val date: String, val note: String)
data class OvStock(val name: String, val kind: String, val qty: Int, val value: Double, val low: Boolean, val per: List<Pair<String, Int>>)
data class OvMove(val branch: String, val date: String, val delta: Int, val kind: String, val note: String, val name: String)

fun overviewOf(o: JSONObject): Overview {
    fun <T> list(k: String, f: (JSONObject) -> T): List<T> = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } } ?: emptyList()
    return Overview(o.optString("month"),
        list("branches") { OvBranch(it.getString("id"), it.getString("name"), it.optDouble("income", 0.0), it.optDouble("expense", 0.0), it.optInt("open"),
            it.optInt("stockQty"), it.optDouble("stockValue", 0.0), it.optInt("low"), it.optInt("phones"), it.optDouble("phonesValue", 0.0)) },
        list("cats") { OvCat(it.optString("type"), it.optString("cat"), it.optDouble("total", 0.0)) },
        list("tx") { OvTx(it.optString("b"), it.optString("type"), it.optDouble("amt", 0.0), it.optString("cat"), it.optString("date"), it.optString("note")) },
        list("stock") { s -> OvStock(s.optString("name"), s.optString("kind"), s.optInt("qty"), s.optDouble("value", 0.0), s.optBoolean("low"),
            s.optJSONArray("per")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).let { p -> p.optString("b") to p.optInt("qty") } } } ?: emptyList()) },
        list("moves") { OvMove(it.optString("b"), it.optString("date"), it.optInt("delta"), it.optString("kind"), it.optString("note"), it.optString("name")) })
}

fun branchesOf(a: JSONArray?): List<Branch> = a?.let { (0 until it.length()).map { k -> it.getJSONObject(k).let { b -> Branch(b.getString("id"), b.getString("name")) } } } ?: emptyList()
fun branchesJson(l: List<Branch>) = JSONArray().apply { l.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) } }

fun permsOf(o: JSONObject?): Map<String, Boolean> = o?.keys()?.asSequence()?.associateWith { o.optBoolean(it) } ?: emptyMap()
fun permsJson(m: Map<String, Boolean>) = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }

/** verified=false: davet edildi, şifresini henüz belirlemedi */
data class TeamUser(val id: String, val email: String, val name: String, val role: String, val verified: Boolean, val perms: Map<String, Boolean> = emptyMap(),
    val branches: List<String> = emptyList())

/** Dolar kuru (USD/TRY). source: "harem" (Harem Altın, anlık) ya da "tcmb" (Merkez Bankası, günlük) */
data class Kur(val buy: Double, val sell: Double, val source: String, val time: String, val prevClose: Double = 0.0) {
    /** Önceki kapanışa göre değişim yüzdesi (bilinmiyorsa null) */
    val change: Double? get() = if (prevClose > 0) (sell - prevClose) / prevClose * 100 else null
    val sourceName get() = if (source == "tcmb") "TCMB" else "Harem Altın"
}
/** Testler için sabit kur (null: sunucudan alınır) */
var kurOverride: (() -> Kur)? = null
fun kurOf(o: JSONObject) = Kur(o.optDouble("buy", 0.0), o.optDouble("sell", 0.0), o.optString("source"), o.optString("time"), o.optDouble("prevClose", 0.0).let { if (it.isNaN()) 0.0 else it })

/** Sunucunun Türkçe hata mesajı; code 0 = internete ulaşılamadı; needVerify: e-posta doğrulanmamış */
class ApiError(message: String, val code: Int, val needVerify: Boolean = false) : Exception(message)

/** Sunucu istemcisi. Hatalarda ApiError atar (mesaj kullanıcıya gösterilebilir). */
class Api(private val base: String) {
    private fun call(method: String, path: String, body: JSONObject?, token: String?): JSONObject {
        val c = try { URL(base.trimEnd('/') + path).openConnection() as HttpURLConnection } catch (e: Exception) { throw ApiError("Sunucu adresi hatalı.", 0) }
        try {
            c.requestMethod = method
            c.connectTimeout = 15000; c.readTimeout = 30000
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("User-Agent", "CepAtolyesi-Android")
            token?.let { c.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toString().toByteArray()) } }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() } ?: ""
            val o = runCatching { JSONObject(text) }.getOrNull()
            if (code !in 200..299) throw ApiError(o?.optString("error")?.ifEmpty { null } ?: "Sunucu hatası ($code).", code, o?.optBoolean("needVerify") == true)
            return o ?: throw ApiError("Sunucudan beklenmeyen yanıt.", code)
        } catch (e: IOException) {
            throw ApiError("İnternete bağlanılamadı. Bağlantıyı kontrol edin.", 0)
        } finally { c.disconnect() }
    }

    private fun account(o: JSONObject, token: String? = null): Account {
        val u = o.getJSONObject("user"); val s = o.getJSONObject("shop")
        return Account(token ?: o.getString("token"), u.getString("id"), u.getString("email"), u.optString("name"), u.getString("role"), s.getString("id"), s.getString("name"), permsOf(u.optJSONObject("perms")), branchesOf(u.optJSONArray("branches")))
    }

    /** Kayıt: hesap açılır, e-postaya doğrulama kodu gider; giriş verify ile olur. Kodun gittiği adresi döner. */
    fun register(shopName: String, email: String, password: String, name: String): String =
        call("POST", "/api/register", JSONObject().put("shopName", shopName).put("email", email).put("password", password).put("name", name), null).getString("email")
    fun verify(email: String, code: String, device: String) =
        account(call("POST", "/api/verify", JSONObject().put("email", email).put("code", code).put("device", device), null))
    /** purpose: "verify" (doğrulama kodunu tekrar gönder) ya da "reset" (şifremi unuttum) */
    fun sendCode(email: String, purpose: String) { call("POST", "/api/code", JSONObject().put("email", email).put("purpose", purpose), null) }
    /** Şifremi unuttum ya da davet kodu ile yeni şifre ve giriş */
    fun reset(email: String, code: String, password: String, device: String) =
        account(call("POST", "/api/reset", JSONObject().put("email", email).put("code", code).put("password", password).put("device", device), null))
    fun login(email: String, password: String, device: String) =
        account(call("POST", "/api/login", JSONObject().put("email", email).put("password", password).put("device", device), null))
    /** Anlık dolar kuru (giriş gerekmez; sunucu Harem Altın'dan, olmazsa TCMB'den alır) */
    fun kur(): Kur = kurOf(call("GET", "/api/kur", null, null)).also { if (it.sell <= 0) throw ApiError("Kur alınamadı.", 0) }
    fun me(token: String) = account(call("GET", "/api/me", null, token), token)
    fun logout(token: String) { call("POST", "/api/logout", null, token) }
    fun changePassword(token: String, old: String, new: String) { call("POST", "/api/password", JSONObject().put("old", old).put("new", new), token) }
    /** Hesabı kalıcı olarak siler (sahipse bütün işletmeyi); sunucunun mesajını döner */
    fun deleteAccount(token: String, password: String): String =
        call("POST", "/api/account/delete", JSONObject().put("password", password), token).optString("message", "Hesabınız silindi.")
    fun users(token: String): List<TeamUser> = call("GET", "/api/users", null, token).getJSONArray("users").let { a ->
        (0 until a.length()).map { a.getJSONObject(it).let { u -> TeamUser(u.getString("id"), u.getString("email"), u.optString("name"), u.getString("role"), u.optBoolean("verified"), permsOf(u.optJSONObject("perms")),
            u.optJSONArray("branches")?.let { b -> (0 until b.length()).map { b.getString(it) } } ?: emptyList()) } }
    }
    /** Çalışan daveti: e-postasına davet kodu gider */
    /** perms/branches verilirse çalışan katıldığı anda bunlarla başlar (yoksa varsayılan yetkiler ve Merkez) */
    fun addUser(token: String, email: String, name: String, perms: Map<String, Boolean>? = null, branches: List<String>? = null) {
        call("POST", "/api/users", JSONObject().put("email", email).put("name", name).apply {
            perms?.let { put("perms", permsJson(it)) }; branches?.let { put("branches", JSONArray(it)) }
        }, token)
    }
    fun reinvite(token: String, id: String) { call("POST", "/api/users/$id/invite", null, token) }
    fun deleteUser(token: String, id: String) { call("DELETE", "/api/users/$id", null, token) }
    // ---- Fotoğraflar (base64 JPEG) ----
    fun putPhoto(token: String, id: String, base64: String) { call("PUT", "/api/photos/$id", JSONObject().put("data", base64), token) }
    fun getPhoto(token: String, id: String): String = call("GET", "/api/photos/$id", null, token).getString("data")
    fun deletePhoto(token: String, id: String) { call("DELETE", "/api/photos/$id", null, token) }

    // ---- Mağazalar ----
    fun branches(token: String) = branchesOf(call("GET", "/api/branches", null, token).getJSONArray("branches"))
    fun addBranch(token: String, name: String) = call("POST", "/api/branches", JSONObject().put("name", name), token).getJSONObject("branch").let { Branch(it.getString("id"), it.getString("name")) }
    fun renameBranch(token: String, id: String, name: String) { call("POST", "/api/branches/$id", JSONObject().put("name", name), token) }
    fun deleteBranch(token: String, id: String) { call("DELETE", "/api/branches/$id", null, token) }
    fun setUserBranches(token: String, userId: String, ids: List<String>) { call("POST", "/api/users/$userId/branches", JSONObject().put("branches", JSONArray(ids)), token) }
    fun summary(token: String, month: String): List<BranchSummary> = call("GET", "/api/summary?month=$month", null, token).getJSONArray("branches").let { a ->
        (0 until a.length()).map { a.getJSONObject(it).let { b -> BranchSummary(b.getString("id"), b.getString("name"), b.optDouble("income"), b.optDouble("expense"), b.optInt("open")) } }
    }
    /** Cihaz testi oturumu: (kod, test sayfasının adresi) */
    fun createTest(token: String, recordId: String, branch: String, kind: String = "repairs", model: String = ""): Pair<String, String> =
        call("POST", "/api/tests", JSONObject().put("repair", recordId).put("branch", branch).put("kind", kind).put("model", model), token)
            .let { it.getString("token") to it.getString("url") }
    /** waiting | done | expired; tamamlandıysa sonuç */
    fun getTest(token: String, code: String): Pair<String, DeviceTest?> =
        call("GET", "/api/tests/$code", null, token).let { o -> o.optString("status") to o.optJSONObject("result")?.let { deviceTestOf(it) } }
    fun overview(token: String, month: String): Overview = overviewOf(call("GET", "/api/overview?month=$month", null, token))
    /** Stok transferi: kaynak mağazadaki üründen adet düşer, hedef mağazada aynı adlı ürüne eklenir */
    fun transfer(token: String, from: String, to: String, stockId: String, qty: Int) {
        call("POST", "/api/transfer", JSONObject().put("from", from).put("to", to).put("id", stockId).put("qty", qty).put("date", today()), token)
    }
    fun setPerms(token: String, id: String, perms: Map<String, Boolean>) { call("POST", "/api/users/$id/perms", JSONObject().put("perms", permsJson(perms)), token) }

    /** Sunucunun bildirdiği güncel rol, yetkiler ve mağazalar */
    data class Me(val role: String, val perms: Map<String, Boolean>, val branches: List<Branch>)
    data class SyncResult(val seq: Long, val changes: List<Triple<String, String, String?>>, val more: Boolean, val me: Me? = null)
    fun sync(token: String, since: Long, changes: List<Triple<String, String, String?>>, branch: String = "ana"): SyncResult {
        val o = call("POST", "/api/sync", JSONObject().put("since", since).put("branch", branch).put("changes", JSONArray().apply {
            changes.forEach { (c, i, d) -> put(JSONObject().put("c", c).put("i", i).put("d", d ?: JSONObject.NULL)) }
        }), token)
        val a = o.getJSONArray("changes")
        return SyncResult(o.getLong("seq"), (0 until a.length()).map { k ->
            a.getJSONObject(k).let { Triple(it.getString("c"), it.getString("i"), if (it.isNull("d")) null else it.getString("d")) }
        }, o.optBoolean("more"), o.optJSONObject("me")?.let { Me(it.optString("role"), permsOf(it.optJSONObject("perms")), branchesOf(it.optJSONArray("branches"))) })
    }
}

/**
 * Kayıt kayıt eşitleme. Telefondaki kayıtlar, sunucuyla en son eşit oldukları haliyle (base) karşılaştırılır:
 * farklı olanlar ve silinenler gönderilir, sunucudaki yeniler alınır. İnternet yokken değişiklikler telefonda
 * birikir, bağlantı gelince gönderilir. base ve son numara (since) dosyada tutulur; uygulama kapansa da kaybolmaz.
 */
class SyncEngine(private val store: Store, private val stateFile: File, private val ui: CoroutineContext = Dispatchers.Main, val branch: String = "ana") {
    private var shopId = ""
    var since = 0L; private set
    /** Son eşitlemede sunucunun bildirdiği rol ve yetkiler */
    var lastMe: Api.Me? = null; private set
    private var base = mutableMapOf<String, MutableMap<String, String>>()

    init { load() }

    private fun load() = runCatching {
        if (!stateFile.exists()) return@runCatching
        val o = JSONObject(stateFile.readText())
        shopId = o.optString("shop"); since = o.optLong("since")
        val b = o.getJSONObject("base")
        b.keys().forEach { c -> val m = b.getJSONObject(c); base[c] = m.keys().asSequence().associateWith { m.getString(it) }.toMutableMap() }
    }
    private fun persist() {
        val o = JSONObject().put("shop", shopId).put("since", since).put("base", JSONObject().apply {
            base.forEach { (c, m) -> put(c, JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }) }
        })
        val tmp = File(stateFile.parentFile, stateFile.name + ".tmp"); tmp.writeText(o.toString()); tmp.renameTo(stateFile)
    }

    /** Bu telefondaki eşitleme bilgisi başka bir işletmeye aitse (ya da hiç yoksa) sıfırdan başlar */
    fun bind(shop: String) { if (shop != shopId) { shopId = shop; since = 0; base.clear(); persist() } }
    fun boundShop() = shopId
    /** Çıkışta: eşitleme bilgisini siler */
    fun reset() { shopId = ""; since = 0; base.clear(); stateFile.delete() }

    /** Gönderilmeyi bekleyen değişiklikler */
    fun pending(snap: Map<String, Map<String, String>> = store.snapshot()): List<Triple<String, String, String?>> {
        val out = ArrayList<Triple<String, String, String?>>()
        for ((c, m) in snap) {
            val b = base[c] ?: emptyMap()
            for ((id, d) in m) if (b[id] != d) out.add(Triple(c, id, d))
            for (id in b.keys) if (id !in m) out.add(Triple(c, id, null))
        }
        return out
    }

    /** Bir eşitleme turu: bekleyenleri parça parça gönderir, sunucudaki yenileri alır. Hata ApiError olarak atılır. */
    suspend fun run(api: Api, token: String): Int {
        var received = 0
        lastMe = null   // yalnızca bu eşitlemenin cevabı kullanılır (eski cevap yeni eklenen mağazayı silmesin)
        var queue = withContext(ui) { pending() }
        var first = true
        while (true) {
            val chunk = queue.take(CHUNK); queue = queue.drop(CHUNK)
            val res = withContext(Dispatchers.IO) { api.sync(token, since, chunk, branch) }
            res.me?.let { lastMe = it }
            val waiting = queue.mapTo(HashSet()) { it.first + "\u0000" + it.second }
            withContext(ui) {
                for ((c, i, d) in chunk) setBase(c, i, d)
                // Henüz gönderilmemiş yerel değişikliğin üstüne yazılmaz; sıradaki parçada gönderilir
                val incoming = res.changes.filter { (c, i, _) -> c + "\u0000" + i !in waiting }
                val mine = chunk.associate { (c, i, d) -> c + "\u0000" + i to d }
                val foreign = incoming.filter { (c, i, d) -> !(mine.containsKey(c + "\u0000" + i) && mine[c + "\u0000" + i] == d) }
                if (foreign.isNotEmpty()) {
                    store.applyRemote(foreign)
                    received += foreign.size
                    // base, telefondaki halin kendi yazımıyla tutulur (gereksiz yeniden gönderim olmasın)
                    val snap = store.snapshot()
                    for ((c, i, _) in foreign) setBase(c, i, snap[c]?.get(i))
                }
                since = res.seq
                persist()
            }
            if (queue.isEmpty() && !res.more) {
                // Bu sırada telefonda yeni değişiklik olduysa bir tur daha
                val again = withContext(ui) { pending() }
                if (again.isEmpty() || !first) break
                queue = again; first = false
            }
        }
        return received
    }

    private fun setBase(c: String, i: String, d: String?) {
        if (d == null) base[c]?.remove(i) else base.getOrPut(c) { mutableMapOf() }[i] = d
    }

    companion object { const val CHUNK = 400 }
}
