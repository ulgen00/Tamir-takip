package com.cepatolyesi.app

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Google Drive'a günlük yedek. Kullanıcı Ayarlar'dan Google hesabını bağlar (drive.file izni);
 * her gün internet varken kayıtlar Drive'daki "Cep Atölyesi Yedekleri" klasörüne yüklenir.
 */
object DriveBackup {
    private const val SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val WORK = "drive-gunluk-yedek"
    const val PREFS = "drive"

    /** Testlerde gerçek Google yerine kullanılır */
    @Volatile var tokenOverride: (suspend (Context) -> String?)? = null
    @Volatile var clientFactory: (String) -> DriveClient = { DriveClient(it) }

    fun request(): AuthorizationRequest = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(SCOPE))).build()

    /** İzin ister; daha önce verildiyse ekran açmadan döner. Kullanıcı onayı gerekiyorsa hasResolution() true olur. */
    suspend fun authorize(ctx: Context): AuthorizationResult = Identity.getAuthorizationClient(ctx).authorize(request()).await()

    /** Arka planda (ekran açmadan) erişim anahtarı; kullanıcıdan yeniden izin gerekiyorsa null */
    suspend fun silentToken(ctx: Context): String? {
        tokenOverride?.let { return it(ctx) }
        val r = authorize(ctx)
        return if (r.hasResolution()) null else r.accessToken
    }

    /** Her zaman uygulama bağlamı: ekran ve arka plan görevi aynı ayarları ve dosyayı görsün */
    fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Google'ın hata kodunu kullanıcıya anlaşılır açıklamaya çevirir */
    fun explain(e: Throwable): String = when {
        e is ApiException && e.statusCode == CommonStatusCodes.DEVELOPER_ERROR ->
            "Google bu uygulamayı tanımıyor: Google Cloud kaydı eksik ya da uygulamanın parmak izi (SHA-1) eşleşmiyor. Kurulum adımlarını kontrol edin."
        e is ApiException && e.statusCode == CommonStatusCodes.NETWORK_ERROR -> "İnternete bağlanılamadı. Bağlantıyı kontrol edip tekrar deneyin."
        e is ApiException && (e.statusCode == CommonStatusCodes.CANCELED || e.statusCode == 12501) -> "Google hesabı seçilmedi."
        e is DriveClient.DriveException && (e.code == 401 || e.code == 403) -> "Google Drive erişimi reddedildi. Hesabı kaldırıp yeniden bağlayın; Google Cloud'da Drive API'nin açık olduğunu kontrol edin."
        e is IOException -> "Google Drive'a ulaşılamadı. İnternet bağlantısını kontrol edin."
        else -> "Yedekleme yapılamadı: ${e.message ?: e.javaClass.simpleName}"
    }

    /** Kayıtları Drive'a yükler (aynı gün tekrar yüklenirse o günün dosyası güncellenir), eski yedekleri siler. */
    /** liveJson: uygulama açıkken eldeki kayıtlar; verilmezse (arka plan görevi) kayıt dosyası okunur */
    suspend fun backup(ctx: Context, token: String, liveJson: String? = null): String = withContext(Dispatchers.IO) {
        val store = Store(File(ctx.applicationContext.filesDir, "tamir-defteri.json")).also { if (liveJson != null) it.fromJson(liveJson) else it.load() }
        val client = clientFactory(token)
        val folder = client.folderId()
        client.uploadOrUpdate(folder, DriveClient.fileName(today()), store.toJson().toByteArray())
        client.prune(folder, DriveClient.KEEP)
        val msg = "${store.repairs.size} cihaz, ${store.tx.size} kasa kaydı yedeklendi."
        prefs(ctx).edit().putLong("son", System.currentTimeMillis()).putString("durum", msg).putBoolean("hata", false).commit()
        msg
    }

    fun recordError(ctx: Context, msg: String) = prefs(ctx).edit().putString("durum", msg).putBoolean("hata", true).commit()

    /** Günlük görevi açar/kapatır (internet varken, yaklaşık 24 saatte bir) */
    fun schedule(ctx: Context, on: Boolean) {
        val wm = WorkManager.getInstance(ctx)
        if (!on) { wm.cancelUniqueWork(WORK); return }
        val req = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS, 3, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}

/** Günlük yedek görevi */
class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val p = DriveBackup.prefs(ctx)
        if (p.getString("eposta", null) == null || !p.getBoolean("oto", true)) return Result.success()
        return try {
            val token = DriveBackup.silentToken(ctx)
            if (token == null) {
                DriveBackup.recordError(ctx, "Otomatik yedek alınamadı: Google hesabına yeniden izin verin (Ayarlar > Google Drive yedekleme > Şimdi yedekle).")
                Result.success()
            } else { DriveBackup.backup(ctx, token); Result.success() }
        } catch (e: Exception) {
            DriveBackup.recordError(ctx, "Otomatik yedek alınamadı: " + DriveBackup.explain(e))
            if (e is IOException && runAttemptCount < 3) Result.retry() else Result.success()
        }
    }
}
