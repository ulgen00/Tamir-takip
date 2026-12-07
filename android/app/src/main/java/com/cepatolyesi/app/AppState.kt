package com.cepatolyesi.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.YearMonth

enum class ThemeMode { AUTO, LIGHT, DARK }
enum class NavMode { DRAWER, BOTTOM }
/** Hangi bölümler açık: ikisi, yalnızca teknik servis (tamir), yalnızca alım-satım */
enum class ShopMode { BOTH, TECH, SALES }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("ayarlar", Context.MODE_PRIVATE)
    private val dir = app.filesDir
    /** Seçili mağaza: her mağazanın kayıtları ayrı dosyada (Merkez eskisi gibi tamir-defteri.json) */
    var branch by mutableStateOf(prefs.getString("sube", "ana") ?: "ana"); private set
    private fun storeFile(b: String) = File(dir, if (b == "ana") "tamir-defteri.json" else "tamir-defteri-$b.json")
    private fun syncFile(b: String) = File(dir, if (b == "ana") "esitleme.json" else "esitleme-$b.json")
    val store = Store(storeFile(branch)).also { it.load() }
    init { store.onChange = { scheduleSync() } }
    /** Cihaz fotoğrafları (telefonda dosya; eşitlemede sunucuya) */
    val photos = PhotoStore(dir, prefs)
    val tacDb = TacDb(app)

    var theme by mutableStateOf(runCatching { ThemeMode.valueOf(prefs.getString("tema", "AUTO")!!) }.getOrDefault(ThemeMode.AUTO))
        private set
    var nav by mutableStateOf(runCatching { NavMode.valueOf(prefs.getString("gezinme", "DRAWER")!!) }.getOrDefault(NavMode.DRAWER))
        private set
    var mode by mutableStateOf(runCatching { ShopMode.valueOf(prefs.getString("bolumler", "BOTH")!!) }.getOrDefault(ShopMode.BOTH))
        private set
    fun updateMode(m: ShopMode) { mode = m; prefs.edit().putString("bolumler", m.name).apply() }
    /** Sekmelerin sırası (alt çubukta basılı tutup sürükleyerek değişir); boşsa varsayılan sıra */
    var tabOrder by mutableStateOf(prefs.getString("sekme_sirasi", "")!!.split(",").filter { it.isNotBlank() }); private set
    fun updateTabOrder(names: List<String>) { tabOrder = names; prefs.edit().putString("sekme_sirasi", names.joinToString(",")).apply() }
    /** Açılıp kapanabilen tamir özellikleri (kapalıyken formda ve listede görünmez; kayıtlı bilgiler silinmez) */
    var featPhotos by mutableStateOf(prefs.getBoolean("ozellik_foto", true)); private set
    var featDeposit by mutableStateOf(prefs.getBoolean("ozellik_onodeme", true)); private set
    var featWarranty by mutableStateOf(prefs.getBoolean("ozellik_garanti", true)); private set
    fun updateFeatPhotos(on: Boolean) { featPhotos = on; prefs.edit().putBoolean("ozellik_foto", on).apply() }
    fun updateFeatDeposit(on: Boolean) { featDeposit = on; prefs.edit().putBoolean("ozellik_onodeme", on).apply() }
    fun updateFeatWarranty(on: Boolean) { featWarranty = on; prefs.edit().putBoolean("ozellik_garanti", on).apply() }
    /** Tamir formunda değişen parçalar listesi */
    var featChanged by mutableStateOf(prefs.getBoolean("ozellik_degisen", true)); private set
    /** Değişen parça seçenekleri (Ayarlar'dan düzenlenir; boşsa varsayılan) */
    var changeParts by mutableStateOf(prefs.getString("degisen_parcalar", null)?.split('\n')?.filter { it.isNotBlank() } ?: CHANGE_PARTS); private set
    fun updateChangeParts(l: List<String>) { changeParts = l.map { it.trim() }.filter { it.isNotEmpty() }.distinct(); prefs.edit().putString("degisen_parcalar", changeParts.joinToString("\n")).apply() }
    fun updateFeatChanged(on: Boolean) { featChanged = on; prefs.edit().putBoolean("ozellik_degisen", on).apply() }
    /** Cari hesap sekmesinde gösterilen tür (müşteri / toptancı) */
    var cariKind by mutableStateOf(CARI_CUSTOMER)
    /** Cari hesap sekmesi */
    var featCari by mutableStateOf(prefs.getBoolean("ozellik_cari", true)); private set
    fun updateFeatCari(on: Boolean) { featCari = on; prefs.edit().putBoolean("ozellik_cari", on).apply() }
    /** Teslim alma fişi ve alış belgesindeki koşullar metni */
    var receiptTerms by mutableStateOf(prefs.getString("fis_kosullari", null) ?: Receipt.DEFAULT_TERMS); private set
    var phoneTerms by mutableStateOf(prefs.getString("alis_beyani", null) ?: Receipt.DEFAULT_PHONE_TERMS); private set
    fun updateReceiptTerms(t: String) { receiptTerms = t; prefs.edit().putString("fis_kosullari", t).apply() }
    fun updatePhoneTerms(t: String) { phoneTerms = t; prefs.edit().putString("alis_beyani", t).apply() }
    /** Müşteri durum sayfası (cihazio.com/d/...): WhatsApp mesajında bağlantı, formda QR */
    var featStatus by mutableStateOf(prefs.getBoolean("ozellik_durum", true)); private set
    fun updateFeatStatus(on: Boolean) { featStatus = on; prefs.edit().putBoolean("ozellik_durum", on).apply() }
    /** Durum bağlantısı (çevrimiçi hesap ve özellik açıksa) */
    fun statusLink(r: Repair): String? = if (featStatus && account != null && r.pub.isNotEmpty()) statusUrl(r.pub) else null
    /** Alım-satımda satanın kimlik kartı fotoğrafı */
    var featIdPhoto by mutableStateOf(prefs.getBoolean("ozellik_kimlik", true)); private set
    fun updateFeatIdPhoto(on: Boolean) { featIdPhoto = on; prefs.edit().putBoolean("ozellik_kimlik", on).apply() }
    // ---- Online hesap ve eşitleme ----
    /** Testlerde giriş ekranını atlamak için (build.gradle: cep.girisSiz=1) */
    var loginRequired by mutableStateOf(System.getProperty("cep.girisSiz") != "1")
    /** Sunucu adresi (testlerde sahte sunucu) */
    var apiBase = prefs.getString("api_url", null) ?: API_BASE
    val api get() = Api(apiBase)
    var account by mutableStateOf(loadAccount()); private set
    var sync = SyncEngine(store, syncFile(branch), branch = branch); private set
    /** Eşitleme durumu: çalışıyor mu, son başarılı zaman, hata, bekleyen değişiklik */
    var syncBusy by mutableStateOf(false); private set
    var syncLast by mutableStateOf(prefs.getLong("esitleme_son", 0L)); private set
    var syncError by mutableStateOf(""); private set
    var syncPending by mutableStateOf(0); private set
    /** Oturum sunucuda kapandıysa giriş ekranında gösterilir */
    var loginNotice by mutableStateOf(""); private set
    private val syncLock = kotlinx.coroutines.sync.Mutex()
    private var syncJob: Job? = null
    private var loopJob: Job? = null

    private fun loadAccount(): Account? = runCatching {
        val o = org.json.JSONObject(prefs.getString("hesap", null) ?: return null)
        Account(o.getString("token"), o.getString("userId"), o.optString("email", o.optString("username")), o.optString("name"), o.getString("role"), o.getString("shopId"), o.getString("shopName"),
            permsOf(o.optJSONObject("perms")), branchesOf(o.optJSONArray("branches")))
    }.getOrNull()
    private fun saveAccount(a: Account?) {
        account = a
        prefs.edit().apply {
            if (a == null) remove("hesap") else putString("hesap", org.json.JSONObject().put("token", a.token).put("userId", a.userId).put("email", a.email)
                .put("name", a.name).put("role", a.role).put("shopId", a.shopId).put("shopName", a.shopName).put("perms", permsJson(a.perms)).put("branches", branchesJson(a.branches)).toString())
        }.apply()
    }

    /** Değişiklikten kısa süre sonra eşitle (art arda kayıtlar tek seferde gider) */
    fun scheduleSync(delayMs: Long = 1500) {
        if (account == null) return
        syncPending = runCatching { sync.pending().size }.getOrDefault(syncPending)
        syncJob?.cancel()
        syncJob = viewModelScope.launch { kotlinx.coroutines.delay(delayMs); syncNow() }
    }
    /** Kaydedilmeden kapatılan yeni tamir / alım formu: sonraki açılışta yazılanlar geri gelir ("Temizle" ile silinir) */
    var repairDraft: Repair? = null
    var phoneDraft: Phone? = null

    /** Üst çubuktaki dolar kuru; alınamazsa son bilinen değer kalır */
    var kur by mutableStateOf<Kur?>(null)
    var kurError by mutableStateOf(false)
    /** Kur kaynağı (testlerde sahtesi verilir) */
    var kurSource: () -> Kur = { kurOverride?.invoke() ?: api.kur() }
    private var kurJob: Job? = null
    /** Dakikada bir kuru yeniler (bir kez başlatılır) */
    fun startKurLoop() {
        if (kurJob?.isActive == true) return
        // Testlerde (sabit kur) döngü yok: test saati beklemeleri atladığından durmadan dönerdi
        kurJob = viewModelScope.launch { do { refreshKur(); if (kurOverride == null) kotlinx.coroutines.delay(60_000) } while (kurOverride == null) }
    }
    suspend fun refreshKur() {
        val k = runCatching { withContext(kotlinx.coroutines.Dispatchers.IO) { kurSource() } }.getOrNull()
        if (k != null) { kur = k; kurError = false } else kurError = true
    }

    /** Hemen eşitler; hata mesajını döner (yoksa null) */
    suspend fun syncNow(): String? {
        val a = account ?: return null
        return syncLock.withLock {
            syncBusy = true
            try {
                sync.bind(a.shopId)
                sync.run(api, a.token)
                // Bekleyen fotoğraflar (hata olursa sonraki eşitlemede yeniden denenir)
                runCatching { withContext(kotlinx.coroutines.Dispatchers.IO) { photos.upload(api, a.token) } }
                // Sahip yetkileri değiştirdiyse burada güncellenir
                sync.lastMe?.let { me -> account?.let { cur ->
                    if (cur.role != me.role || cur.perms != me.perms || cur.branches != me.branches) saveAccount(cur.copy(role = me.role, perms = me.perms, branches = me.branches))
                } }
                // Bu mağazaya erişim kaldırıldıysa erişilebilen ilk mağazaya geç
                if (account?.branches?.let { l -> l.isNotEmpty() && l.none { it.id == branch } } == true) { ensureBranch(); sync.bind(a.shopId); sync.run(api, a.token) }
                syncLast = System.currentTimeMillis(); prefs.edit().putLong("esitleme_son", syncLast).apply()
                syncError = ""; null
            } catch (e: ApiError) {
                if (e.code == 401) sessionExpired()
                syncError = e.message ?: "Eşitlenemedi."; syncError
            } finally {
                syncBusy = false
                syncPending = runCatching { sync.pending().size }.getOrDefault(0)
            }
        }
    }
    /** Uygulama öndeyken dakikada bir eşitler (başka telefonlardaki değişiklikler gelsin) */
    fun foreground(on: Boolean) {
        loopJob?.cancel(); loopJob = null
        // Testlerde saat yapay ilerlediği için döngü durmadan döner; orada kapalı
        if (on && System.getProperty("cep.girisSiz") != "1") loopJob = viewModelScope.launch { while (true) { syncNow(); kotlinx.coroutines.delay(60_000) } }
    }
    private fun sessionExpired() {
        saveAccount(null)
        loginNotice = "Oturumunuz kapandı. Lütfen tekrar giriş yapın. Telefondaki kayıtlar silinmedi."
    }

    /** Bu kişi bu işi yapabilir mi? Sahip her şeyi; girişsiz (yerel) kullanımda da her şey serbest. */
    fun can(p: Perm): Boolean { val a = account ?: return true; return a.isOwner || p in Perm.resolve(a.perms) }
    /** Giriş yapan kişi teknisyen olarak bağlıysa onun kaydı */
    val myTech: Tech? get() = account?.let { a -> store.techs.firstOrNull { it.uid.isNotEmpty() && it.uid == a.userId } }
    /** Teknisyen yalnızca kendisine atanan cihazları görür (yetkisi kapalıysa) */
    val onlyOwnRepairs: Boolean get() = myTech != null && !can(Perm.TECH_ALL)
    /** Tamir listesinde görünen kayıtlar */
    val visibleRepairs: List<Repair> get() = myTech?.takeIf { onlyOwnRepairs }?.let { t -> store.repairs.filter { it.tech == t.id } } ?: store.repairs

    private val device get() = android.os.Build.MODEL ?: "Android"
    /** Doğrulama kodu beklenen e-posta (giriş ekranında kod alanı açılır) */
    var pendingVerify by mutableStateOf<String?>(null)

    /** Kayıt ol: hesap açılır, e-postaya kod gider; kod girilince giriş yapılır */
    suspend fun register(shopName: String, email: String, password: String, name: String): String? = try {
        pendingVerify = withContext(kotlinx.coroutines.Dispatchers.IO) { api.register(shopName, email, password, name) }
        null
    } catch (e: ApiError) { e.message }

    /** Doğrulama kodu: yeni işletme açılmış olur; telefondaki kayıtlar işletmeye yüklenir */
    suspend fun verify(code: String): String? = try {
        val email = pendingVerify ?: return "Önce kayıt olun."
        val a = withContext(kotlinx.coroutines.Dispatchers.IO) { api.verify(email, code, device) }
        pendingVerify = null
        clearBranchFiles(); if (branch != "ana") { val keep = store.toJson(); useBranch("ana"); store.fromJson(keep) }
        sync.reset(); sync.bind(a.shopId)
        updateShopName(a.shopName)
        // Giriş ekranı kapanınca onun işleri iptal olur; eşitleme ViewModel'de sürer
        loginNotice = ""; saveAccount(a); scheduleSync(0); null
    } catch (e: ApiError) { e.message }
    suspend fun resendVerify(): String = try {
        withContext(kotlinx.coroutines.Dispatchers.IO) { api.sendCode(pendingVerify ?: "", "verify") }
        "Yeni kod gönderildi."
    } catch (e: ApiError) { e.message ?: "Gönderilemedi." }

    /** Şifremi unuttum: e-postaya kod */
    suspend fun requestReset(email: String): String = try {
        withContext(kotlinx.coroutines.Dispatchers.IO) { api.sendCode(email, "reset") }
        "Bu e-postayla bir hesap varsa kod gönderildi. Gelmediyse gereksiz (spam) klasörüne bakın."
    } catch (e: ApiError) { e.message ?: "Gönderilemedi." }
    /** Kodla (şifremi unuttum ya da çalışan daveti) yeni şifre belirleyip giriş */
    suspend fun resetPassword(email: String, code: String, password: String): String? = try {
        val a = withContext(kotlinx.coroutines.Dispatchers.IO) { api.reset(email, code, password, device) }
        enter(a); null
    } catch (e: ApiError) { e.message }

    /** Giriş: telefonda başka bir işletmeye ait olmayan kayıt varsa ne yapılacağı sorulur (needsChoice) */
    var needsChoice by mutableStateOf<Account?>(null); private set
    suspend fun login(email: String, password: String): String? = try {
        val a = withContext(kotlinx.coroutines.Dispatchers.IO) { api.login(email, password, device) }
        enter(a); null
    } catch (e: ApiError) {
        // Doğrulanmamış hesap: kod ekranı açılır (sunucu yeni kod gönderir)
        if (e.needVerify) { pendingVerify = email.trim().lowercase(); null } else e.message
    }
    private suspend fun enter(a: Account) {
        if (sync.boundShop() == a.shopId || store.isEmptyData()) finishLogin(a, keepLocal = true) else needsChoice = a
    }
    /** keepLocal: telefondaki kayıtlar işletmeye eklenir; değilse silinir ve işletmeninkiler indirilir */
    suspend fun finishLogin(a: Account, keepLocal: Boolean) {
        needsChoice = null
        val target = a.branches.firstOrNull { it.id == branch }?.id ?: a.branches.firstOrNull()?.id ?: "ana"
        if (sync.boundShop() != a.shopId) {
            sync.reset()
            if (!keepLocal) store.fromJson("{}")
            // Başka işletmenin mağaza dosyaları kalmasın; telefondaki kayıtlar (eklenecekse) ilk erişilen mağazaya gider
            clearBranchFiles(alsoMain = branch != "ana")
            if (target != branch) { val keep = store.toJson(); useBranch(target); if (keepLocal) store.fromJson(keep) }
            sync.reset(); sync.bind(a.shopId)
            updateShopName(a.shopName)   // başka işletmeye geçildi: sol üstte o işletmenin adı
        } else {
            if (target != branch) useBranch(target)
            if (shopName == DEFAULT_SHOP) updateShopName(a.shopName)
        }
        loginNotice = ""; saveAccount(a); scheduleSync(0)
    }
    fun cancelChoice() { needsChoice = null }

    /** Çıkış: önce eşitler; gönderilemeyen değişiklik varsa ve force değilse uyarı metni döner */
    suspend fun logout(force: Boolean = false): String? {
        val a = account ?: return null
        syncNow()
        val left = runCatching { sync.pending().size }.getOrDefault(0)
        if (left > 0 && !force) return "$left değişiklik henüz sunucuya gönderilemedi. Çıkarsanız bu değişiklikler kaybolur. Yine de çıkılsın mı?"
        runCatching { withContext(kotlinx.coroutines.Dispatchers.IO) { api.logout(a.token) } }
        clearLocal()
        return null
    }

    /** Hesabı sunucudan kalıcı olarak siler ve bu telefondaki kayıtları temizler; hata metni ya da null */
    suspend fun deleteAccount(password: String): String? {
        val a = account ?: return null
        return try {
            val msg = withContext(kotlinx.coroutines.Dispatchers.IO) { api.deleteAccount(a.token, password) }
            clearLocal(); loginNotice = msg; null
        } catch (e: ApiError) { e.message ?: "Hesap silinemedi." }
    }

    private fun clearLocal() {
        foreground(false)
        saveAccount(null); sync.reset()
        store.fromJson("{}"); store.save()
        clearBranchFiles(alsoMain = true); useBranch("ana"); store.load(); sync.reset()
        syncPending = 0; syncError = ""
    }

    // ---- Mağazalar ----
    val branchName: String get() = account?.branches?.firstOrNull { it.id == branch }?.name ?: ""
    val multiBranch: Boolean get() = (account?.branches?.size ?: 0) > 1
    /** Etikete basılan işletme adı: birden çok mağaza varsa "İşletme - Mağaza" */
    val labelShop: String get() = if (multiBranch && branchName.isNotEmpty()) "$shopTitle - $branchName" else shopTitle

    /** Mağaza dosyalarına geçer (eşitlemeden); kayıtlar o mağazanın dosyasından okunur */
    private fun useBranch(b: String) {
        if (b == branch && store.file == storeFile(b)) return
        branch = b; prefs.edit().putString("sube", b).apply()
        store.file = storeFile(b); store.load()
        sync = SyncEngine(store, syncFile(b), branch = b)
    }
    /** Merkez dışındaki mağaza dosyalarını siler (çıkışta ya da başka işletmeye girişte) */
    private fun clearBranchFiles(alsoMain: Boolean = false) {
        if (alsoMain && branch != "ana") { storeFile("ana").delete(); syncFile("ana").delete() }
        dir.listFiles()?.filter { Regex("^(tamir-defteri|esitleme)-[a-z0-9]+\\.json$").matches(it.name) }?.forEach { it.delete() }
    }
    /** Mağaza değiştir: önce bu mağazadaki değişiklikler gönderilir, sonra diğer mağazanın kayıtları açılır ve indirilir */
    suspend fun switchBranch(b: String): String? {
        if (b == branch) return null
        syncNow()
        val left = runCatching { sync.pending().size }.getOrDefault(0)
        store.save()
        useBranch(b)
        return syncNow() ?: if (left > 0) "$left değişiklik önceki mağazada gönderilmeyi bekliyor; o mağazaya dönünce gönderilir." else null
    }
    /** Hesaptaki mağaza listesinde seçili mağaza yoksa ilkine geç (ör. sahip çalışanın mağazasını değiştirdi) */
    private fun ensureBranch() {
        val list = account?.branches ?: return
        if (list.isNotEmpty() && list.none { it.id == branch }) useBranch(list.first().id)
    }
    /** Eklenen mağaza sunucunun cevabıyla hemen listeye girer (tam liste ardından sunucudan tazelenir) */
    fun branchAdded(b: Branch) { account?.let { a -> if (a.branches.none { it.id == b.id }) saveAccount(a.copy(branches = a.branches + b)) } }
    /** Sahip mağaza ekleyip silince hesaptaki listeyi tazele */
    suspend fun refreshBranches(): String? = try {
        val a = account ?: return null
        val list = withContext(kotlinx.coroutines.Dispatchers.IO) { api.branches(a.token) }
        saveAccount(a.copy(branches = list)); ensureBranch(); null
    } catch (e: ApiError) { e.message }
    /** Stoktaki ürünü başka mağazaya gönder (yalnızca sahip) */
    suspend fun transferStock(stockId: String, to: String, qty: Int): String? = try {
        val a = account ?: return "Giriş yapın."
        syncNow()?.let { return it }
        withContext(kotlinx.coroutines.Dispatchers.IO) { api.transfer(a.token, branch, to, stockId, qty) }
        syncNow(); null
    } catch (e: ApiError) { e.message }

    val showTech get() = mode != ShopMode.SALES
    val showSales get() = mode != ShopMode.TECH
    // Google Drive yedeği kaldırıldı (4.4): eski sürümden kalan günlük görev ve ayarlar bir kez temizlenir
    init {
        if (!prefs.getBoolean("drive_temizlendi", false)) {
            runCatching { (app.getSystemService(Context.JOB_SCHEDULER_SERVICE) as android.app.job.JobScheduler).cancelAll() }
            runCatching { app.deleteSharedPreferences("drive") }
            runCatching { app.deleteDatabase("androidx.work.workdb") }
            prefs.edit().putBoolean("drive_temizlendi", true).apply()
        }
    }

    /** Renk paleti (Ayarlar > Renk paleti): hazır palet kimliği ya da "ozel"; ozel için ton (0-360) */
    var palette by mutableStateOf(prefs.getString("palet", "kahve") ?: "kahve")
        private set
    var customHue by mutableStateOf(prefs.getFloat("palet_ton", 200f))
        private set
    fun updatePalette(id: String, hue: Float = customHue) {
        palette = id; customHue = hue
        prefs.edit().putString("palet", id).putFloat("palet_ton", hue).apply()
    }

    /** Sol üstte ve etiketlerde görünen işletme adı (Ayarlar'dan değiştirilir) */
    var shopName by mutableStateOf(prefs.getString("dukkan", DEFAULT_SHOP) ?: DEFAULT_SHOP)
        private set
    fun updateShopName(n: String) { shopName = n; prefs.edit().putString("dukkan", n).apply() }
    /** Boş bırakılırsa varsayılan ad */
    val shopTitle: String get() = shopName.trim().ifEmpty { DEFAULT_SHOP }

    /** Kasa ve Özet'te gösterilen ay */
    var month by mutableStateOf(YearMonth.now())
    /** Mağaza seçicideki "Tüm mağazalar": bütün işletmenin özeti açık mı */
    var showOverview by mutableStateOf(false)

    /** Ağdaki etiket yazıcısı */
    var printer by mutableStateOf(
        PrinterCfg(
            ip = prefs.getString("yz_ip", "") ?: "", port = prefs.getInt("yz_port", 9100),
            widthMm = prefs.getInt("yz_gen", 60), heightMm = prefs.getInt("yz_yuk", 30), gapMm = prefs.getInt("yz_bosluk", 2),
            rotate = prefs.getBoolean("yz_cevir", false), invert = prefs.getBoolean("yz_ters", false), autoPrint = prefs.getBoolean("yz_oto", false),
            lang = prefs.getString("yz_dil", "TSPL") ?: "TSPL",
        )
    )
        private set

    fun updatePrinter(c: PrinterCfg) {
        printer = c
        prefs.edit().putString("yz_ip", c.ip.trim()).putInt("yz_port", c.port).putInt("yz_gen", c.widthMm).putInt("yz_yuk", c.heightMm)
            .putInt("yz_bosluk", c.gapMm).putBoolean("yz_cevir", c.rotate).putBoolean("yz_ters", c.invert).putBoolean("yz_oto", c.autoPrint).putString("yz_dil", c.lang).apply()
    }

    /** Kullanıcının etiket tasarımı; null ise hazır tasarım (etiket boyuna göre) */
    var labelTemplate by mutableStateOf(prefs.getString("etiket_sablon", null)?.let { runCatching { LabelTemplate.fromJson(it) }.getOrNull() })
        private set
    fun updateTemplate(t: LabelTemplate?) {
        labelTemplate = t
        prefs.edit().apply { if (t == null) remove("etiket_sablon") else putString("etiket_sablon", t.toJson()) }.apply()
    }
    /** Düzenlenecek/basılacak şablon */
    fun currentTemplate(): LabelTemplate = labelTemplate ?: LabelTemplate.default(printer.widthMm, printer.heightMm)
    /** Satış etiketi şablonu (null = hazır tasarım) */
    var saleTemplate by mutableStateOf(prefs.getString("etiket_sablon_satis", null)?.let { runCatching { LabelTemplate.fromJson(it) }.getOrNull() })
        private set
    fun customTemplate(k: LabelKind) = if (k == LabelKind.SALE) saleTemplate else labelTemplate
    fun templateFor(k: LabelKind): LabelTemplate = customTemplate(k) ?: LabelTemplate.defaultFor(k, printer.widthMm, printer.heightMm)
    fun updateTemplate(k: LabelKind, t: LabelTemplate?) {
        if (k == LabelKind.REPAIR) return updateTemplate(t)
        saleTemplate = t
        prefs.edit().apply { if (t == null) remove("etiket_sablon_satis") else putString("etiket_sablon_satis", t.toJson()) }.apply()
    }
    /** Satış etiketinde IMEI'nin orta haneleri sansürlensin mi */
    var maskSaleImei by mutableStateOf(prefs.getBoolean("satis_imei_sansur", false))
        private set
    fun updateMaskSaleImei(v: Boolean) { maskSaleImei = v; prefs.edit().putBoolean("satis_imei_sansur", v).apply() }
    /** Satış etiketini yazıcıya gönderir */
    fun printSaleLabel(p: Phone, onDone: (String) -> Unit) {
        val cfg = printer; val tpl = templateFor(LabelKind.SALE); val d = LabelTemplate.phoneData(p, labelShop, maskSaleImei)
        viewModelScope.launch { onDone(LabelPrinter.print(d, cfg, tpl) ?: "Etiket yazıcıya gönderildi.") }
    }

    /** Etiketi yazıcıya gönderir; sonuç mesajı ana iş parçacığında döner. Form kapansa da devam eder. */
    fun printLabel(r: Repair, onDone: (String) -> Unit) {
        val cfg = printer
        val tpl = currentTemplate(); val shop = labelShop
        viewModelScope.launch { onDone(LabelPrinter.print(r, cfg, tpl, shop) ?: "Etiket yazıcıya gönderildi.") }
    }

    fun updateTheme(t: ThemeMode) { theme = t; prefs.edit().putString("tema", t.name).apply() }
    fun updateNav(n: NavMode) { nav = n; prefs.edit().putString("gezinme", n.name).apply() }
}

/**
 * IMEI kutusunun arkasındaki mantık (web sürümündeki fillTac + edvQuery):
 * 8 hane olunca marka/model aranır (önce işletmenin kendi kayıtları, sonra uygulama içindeki veritabanı),
 * 15 hane ve geçerli olunca e-Devlet kaydı sorgulanır.
 *
 * solo=true: IMEI Sorgula sayfası (model alanı yok, model mesajda gösterilir).
 * onModel: bulunan modeli forma yazmayı dener; yazdıysa true döner.
 */
class ImeiState(
    private val store: Store,
    private val tacDb: TacDb,
    private val scope: CoroutineScope,
    private val solo: Boolean,
    initImei: String = "",
    initEdv: Edv? = null,
    private val onModel: (model: String) -> Boolean = { false },
) {
    var imei by mutableStateOf(initImei); private set
    var msg by mutableStateOf(if (solo) HINT_SOLO else HINT_FORM)
    var edv by mutableStateOf(initEdv); private set
    var edvBusy by mutableStateOf(false); private set
    var edvErr by mutableStateOf<String?>(null); private set
    var captcha by mutableStateOf<EdvResult.Captcha?>(null); private set

    private var lastTac = ""
    private var edvFor = if (initEdv != null) initImei else ""
    private var tacJob: Job? = null
    private var edvJob: Job? = null

    /** Kutuya yazılan/yapıştırılan metin. Metinden IMEI ayıklanır, en fazla 15 rakam. */
    fun input(v: String) {
        val d = imeiFrom(v) ?: v.filter { it.isDigit() }.take(15)
        imei = d
        if (d.length >= 8 && (d.take(8) != lastTac || d.length == 15)) { lastTac = d.take(8); fillModel(d) }
        else if (d.length < 8) { lastTac = ""; tacJob?.cancel(); if (solo) msg = HINT_SOLO }
        if (edv != null && edv!!.imei != d || edvFor.isNotEmpty() && edvFor != d) {
            edv = null; edvFor = ""; captcha = null; edvErr = null; edvJob?.cancel(); edvBusy = false
        }
        if (d.length == 15 && luhn(d) && d != edvFor) queryEdv(d)
    }

    /** Barkoddan/fotoğraftan/panodan gelen IMEI */
    fun setFromScan(v: String, source: String) {
        input(v)
        if (!solo && imei.length == 15) msg = if (luhn(imei)) "IMEI $source." else "IMEI $source ancak doğrulama hanesi uyuşmuyor, lütfen kontrol edin."
    }

    private fun fillModel(d: String) {
        tacJob?.cancel()
        val tac = d.take(8)
        tacJob = scope.launch {
            var m = store.tac[tac]
            var spec = ""
            if (m == null) {
                msg = "IMEI’den marka/model aranıyor…"
                val s = tacDb.lookup(tac)
                if (imei.take(8) != tac) return@launch
                if (s == null) {
                    msg = if (solo) "Bu IMEI model veritabanında bulunamadı." else "Bu IMEI model veritabanında bulunamadı. Marka/modeli elle yazın; bir sonraki sefer otomatik dolar."
                    return@launch
                }
                spec = s; m = prettyModel(s)
            }
            val src = if (spec.isNotEmpty()) " ($spec)" else " (önceki kayıtlarınızdan)"
            msg = when {
                solo -> "Marka/model: $m$src."
                onModel(m) -> "Marka/model otomatik dolduruldu: $m$src."
                else -> "Bu IMEI için bulunan model: $m${if (spec.isNotEmpty()) " ($spec)" else ""}. Alan dolu olduğu için değiştirilmedi."
            }
            if (d.length == 15 && !luhn(d)) msg += " Uyarı: IMEI doğrulama hanesi uyuşmuyor, kontrol edin."
        }
    }

    fun queryEdv(d: String = imei, code: String? = null) {
        if (d.length != 15) { edvErr = "e-Devlet sorgusu için 15 haneli IMEI gerekli."; return }
        edvJob?.cancel()
        edvFor = d; edvBusy = true; edvErr = null
        val state = captcha?.state
        if (code == null) captcha = null
        edvJob = scope.launch {
            val r = Edevlet.query(d, if (code != null) state else null, code)
            if (edvFor != d) return@launch
            edvBusy = false
            when (r) {
                is EdvResult.Ok -> { edv = r.edv.copy(imei = d); captcha = null }
                is EdvResult.Captcha -> captcha = r
                is EdvResult.Err -> { edvErr = r.message; captcha = null }
            }
        }
    }

    fun refreshEdv() { edv = null; queryEdv(imei) }

    /** Formdaki IMEI değiştiyse eski e-Devlet sonucu kaydedilmez */
    fun edvFor(imeiNow: String): Edv? = edv?.takeIf { it.imei == imeiNow }

    companion object {
        const val HINT_FORM = "IMEI’yi öğrenmek için telefondan *#06# tuşlayın."
        const val HINT_SOLO = "IMEI’yi yazın, yapıştırın, barkodunu tarayın ya da galeriden fotoğraf seçin. Telefondan *#06# tuşlayarak öğrenebilirsiniz."
    }
}
