package com.cepatolyesi.app

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import java.io.File

/**
 * Cihaz fotoğrafları: telefonda filesDir/fotolar/<kimlik>.jpg; sunucuya eşitlemede yüklenir (internet yokken bekler).
 * Başka telefonda açılan kayıttaki fotoğraf sunucudan indirilip saklanır. Fotoğraflar uzun kenarı 1280 piksel JPEG.
 */
class PhotoStore(dir: File, private val prefs: SharedPreferences) {
    private val folder = File(dir, "fotolar").apply { mkdirs() }
    fun file(id: String) = File(folder, "$id.jpg")

    private fun pending(): MutableSet<String> = prefs.getStringSet("foto_bekleyen", emptySet())!!.toMutableSet()
    private fun setPending(s: Set<String>) = prefs.edit().putStringSet("foto_bekleyen", s).apply()
    val pendingCount get() = pending().size

    /** Galeriden ya da kameradan gelen resmi küçültüp kaydeder; kimliğini döner */
    fun add(ctx: Context, uri: Uri): String? = runCatching {
        val bmp = decode(ctx, uri) ?: return null
        save(bmp)
    }.getOrNull()

    fun save(bmp: Bitmap): String {
        val id = uid().lowercase().filter { it.isLetterOrDigit() }.padEnd(8, '0')
        val s = MAX / maxOf(bmp.width, bmp.height).toFloat()
        val out = if (s < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt(), (bmp.height * s).toInt(), true) else bmp
        file(id).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 75, it) }
        setPending(pending() + id)
        return id
    }

    private fun decode(ctx: Context, uri: Uri): Bitmap? =
        if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
            // Büyük resmi okurken küçült (fotoğrafın yönü de doğru gelir)
            val w = info.size.width; val h = info.size.height; val s = MAX / maxOf(w, h).toFloat()
            if (s < 1f) d.setTargetSize((w * s).toInt().coerceAtLeast(1), (h * s).toInt().coerceAtLeast(1))
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        } else ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }

    /** Bekleyen fotoğrafları yükler; yüklenemeyen bekler */
    fun upload(api: Api, token: String) {
        val left = pending()
        for (id in left.toList()) {
            val f = file(id)
            if (!f.exists()) { left.remove(id); continue }
            api.putPhoto(token, id, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
            left.remove(id); setPending(left)
        }
        setPending(left)
    }

    /** Telefondaki dosya; yoksa sunucudan indirir (api null ise yalnızca telefondaki) */
    fun load(id: String, api: Api?, token: String?): Bitmap? {
        val f = file(id)
        if (!f.exists() && api != null && token != null) runCatching { f.writeBytes(Base64.decode(api.getPhoto(token, id), Base64.DEFAULT)) }
        return if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    }

    fun remove(id: String, api: Api?, token: String?) {
        file(id).delete(); setPending(pending() - id)
        if (api != null && token != null) runCatching { api.deletePhoto(token, id) }
    }

    companion object { const val MAX = 1280f }
}
