package com.cepatolyesi.app

import android.net.Uri
import java.io.File

/** Tarayıcı pencereleri: fotoğraf çekme/seçme, dosya seçme, dosya indirme (iPhone'daki IosPickers karşılığı) */
object WebPickers {
    private const val MAX = 1280
    /** Geçici dosyalar (tarayıcı veritabanına kaydedilmez) */
    private val tempDir get() = File("/gecici").apply { mkdirs() }
    private var n = 0
    private fun temp(ext: String) = File(tempDir, "dosya-${System.currentTimeMillis()}-${n++}.$ext")

    /** Fotoğraf seçme (bilgisayarda dosya, telefonda galeri); küçültülüp JPEG yapılır */
    fun pickImages(max: Int, done: (List<Uri>) -> Unit) = pickPhotos(max > 1, false) { done(it.take(max)) }
    /** Telefonda kamera açılır, bilgisayarda dosya seçilir */
    fun takePhoto(done: (Uri?) -> Unit) = pickPhotos(false, true) { done(it.firstOrNull()) }

    private fun pickPhotos(multiple: Boolean, camera: Boolean, done: (List<Uri>) -> Unit) {
        val raw = ArrayList<String>()
        jsPickFiles("image/*", multiple, camera) { name, data ->
            if (name != null && data != null) raw.add(data)
            else shrinkAll(raw, ArrayList(), done)
        }
    }
    private fun shrinkAll(raw: List<String>, out: ArrayList<Uri>, done: (List<Uri>) -> Unit) {
        if (out.size + skipped >= raw.size) { skipped = 0; done(out); return }
        val i = out.size + skipped
        jsShrinkImage(raw[i], MAX) { jpg ->
            if (jpg == null) skipped++ else { val f = temp("jpg"); jsFsPut(f.path, jpg); out.add(Uri.fromFile(f)) }
            shrinkAll(raw, out, done)
        }
    }
    private var skipped = 0

    /** Dışa aktarılan dosyalar bu klasöre yazılır; yazma bitince (ContentResolver) indirilir */
    const val exportDir = "/disari"
    fun saveFile(name: String, done: (Uri?) -> Unit) {
        val f = File(File(exportDir).apply { mkdirs() }, name.replace('/', '-').ifBlank { "cihazio" })
        f.delete()
        done(Uri.fromFile(f))
    }
    /** Dosya seçme (yedek, Excel listesi) */
    fun openFile(done: (Uri?) -> Unit) {
        var got: Uri? = null
        jsPickFiles("", false, false) { name, data ->
            if (name != null && data != null) { val f = File(tempDir, name.replace('/', '-')); jsFsPut(f.path, data); got = Uri.fromFile(f) }
            else done(got)
        }
    }
    /** Dosyayı bilgisayara/telefona indirir */
    fun download(f: File) {
        val mime = when (f.name.substringAfterLast('.').lowercase()) {
            "pdf" -> "application/pdf"; "json" -> "application/json"; "csv" -> "text/csv"; "jpg", "jpeg" -> "image/jpeg"; "png" -> "image/png"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"; else -> "application/octet-stream"
        }
        jsDownload(f.name, mime, jsFsGet(f.path) ?: return)
    }
}

/** Fişi yazdır: PDF yeni sekmede açılır, tarayıcının yazdır düğmesiyle yazdırılır */
@Suppress("UNUSED_PARAMETER")
fun Receipt.print(ctx: android.content.Context, f: File, name: String) { jsOpenPdf(f.name, jsFsGet(f.path) ?: return) }
