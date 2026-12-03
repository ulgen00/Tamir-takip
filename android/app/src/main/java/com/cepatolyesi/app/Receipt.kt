package com.cepatolyesi.app

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File

/**
 * Teslim alma / teslim fişi ve telefon alış / satış belgesi.
 * Belge önce düz bir yapıya (Doc) çevrilir, sonra PDF'e (ya da testte bitmap'e) çizilir.
 * İmzalar "x,y x,y;x,y …" biçiminde çizgilerdir (0-999 arası, 3:1 kutu), kayıtla eşitlenir.
 */
object Receipt {
    data class Doc(val title: String, val shop: String, val no: String, val date: String,
                   val rows: List<Pair<String, String>>, val note: String, val signs: List<Pair<String, String>>)

    const val DEFAULT_TERMS = "Cihaz yukarıda yazılı arızayla teslim alınmıştır. Tamir sırasında veri kaybı olabilir; yedek almak müşterinin sorumluluğundadır. " +
        "Hazır olduğu bildirilen ve 90 gün içinde alınmayan cihazlardan işletme sorumlu değildir. Fiyat teklifi müşteri onayıyla kesinleşir."
    const val DEFAULT_PHONE_TERMS = "Satıcı, cihazın kendisine ait olduğunu, çalıntı ya da kayıp olmadığını ve üzerinde hak iddia edilmediğini beyan eder. " +
        "Kimlik bilgileri yasal yükümlülük için saklanır."

    private fun recNo(id: String) = id.takeLast(6).uppercase()

    /** online: işletme hesabı açık (kayıt sunucuda) → müşteri cihazio.com/takip'ten kayıt no + telefonla sorgulayabilir */
    fun repairIntake(shop: String, r: Repair, terms: String, online: Boolean = false) = Doc(
        "Teslim alma fişi", shop, recNo(r.id), dfmt(r.date),
        listOfNotNull(
            "Müşteri" to r.name, "Telefon" to fmtPhone(r.phone), "Cihaz" to r.model,
            r.imei.takeIf { it.isNotBlank() }?.let { "IMEI" to it },
            "Arıza" to r.issue,
            if (r.price > 0) "Tahmini ücret" to money(r.price) else null,
            if (r.deposit > 0) "Ön ödeme" to money(r.deposit) else null,
            if (online && r.phone.isNotBlank()) "Durum sorgulama" to "cihazio.com/takip (kayıt no + telefon numaranız)" else null,
        ).filter { it.second.isNotBlank() },
        terms, listOf("Teslim eden (müşteri)" to r.signIn),
    )

    fun repairDelivery(shop: String, r: Repair, showChanged: Boolean = true) = Doc(
        "Teslim fişi", shop, recNo(r.id), dfmt(r.doneDate.ifEmpty { today() }),
        listOfNotNull(
            "Müşteri" to r.name, "Telefon" to fmtPhone(r.phone), "Cihaz" to r.model,
            r.imei.takeIf { it.isNotBlank() }?.let { "IMEI" to it },
            "Arıza" to r.issue,
            if (showChanged && r.changed.isNotEmpty()) "Değişen parçalar" to r.changed.joinToString(", ") else null,
            "Tamir ücreti" to money(r.price),
            if (r.deposit > 0) "Ön ödeme" to money(r.deposit) else null,
            if (r.deposit > 0) "Teslimde alınan" to money(r.left) else null,
            if (r.warranty > 0) "Garanti" to "${r.warranty} ay (${dfmt(addMonths(r.doneDate.ifEmpty { today() }, r.warranty))} tarihine kadar)" else null,
        ).filter { it.second.isNotBlank() },
        "Cihazımı çalışır durumda, eksiksiz teslim aldım.", listOf("Teslim alan (müşteri)" to r.signOut),
    )

    fun phoneBuy(shop: String, p: Phone, terms: String) = Doc(
        "Telefon alış belgesi", shop, recNo(p.id), dfmt(p.buyDate),
        listOfNotNull(
            "Satan" to p.seller, "T.C. kimlik no" to p.sellerId, "Telefon" to fmtPhone(p.sellerPhone),
            "Cihaz" to p.model, "IMEI" to p.imei, "Özellikler" to p.specs, "Durumu" to p.condition,
            p.edv?.let { "e-Devlet kaydı" to it.durum },
            "Alış fiyatı" to money(p.buyPrice),
        ).filter { it.second.isNotBlank() },
        terms, listOf("Satan" to p.sellerSign),
    )

    fun phoneSale(shop: String, p: Phone) = Doc(
        "Telefon satış belgesi", shop, recNo(p.id), dfmt(p.saleDate.ifEmpty { today() }),
        listOfNotNull(
            "Alan" to p.buyer, "Telefon" to fmtPhone(p.buyerPhone),
            "Cihaz" to p.model, "IMEI" to p.imei, "Özellikler" to p.specs, "Durumu" to p.condition,
            "Satış fiyatı" to money(p.salePrice),
            if (p.warranty > 0) "Garanti" to "${p.warranty} ay (${dfmt(addMonths(p.saleDate.ifEmpty { today() }, p.warranty))} tarihine kadar)" else null,
        ).filter { it.second.isNotBlank() },
        "Cihazı çalışır durumda, kutu ve aksesuarlarıyla birlikte teslim aldım.", listOf("Alan" to p.buyerSign),
    )

    private fun addMonths(d: String, n: Int) = runCatching { java.time.LocalDate.parse(d).plusMonths(n.toLong()).toString() }.getOrDefault(d)

    // ---- çizim ----
    const val W = 420; const val H = 595   // A5, nokta

    /** İmza çizgileri: "x,y x,y;x,y …" → nokta listeleri (0-999) */
    fun strokes(s: String): List<List<Pair<Float, Float>>> = s.split(";").map { st ->
        st.trim().split(" ").mapNotNull { pt -> pt.split(",").takeIf { it.size == 2 }?.let { (x, y) -> x.toFloatOrNull()?.let { a -> y.toFloatOrNull()?.let { b -> a to b } } } }
    }.filter { it.isNotEmpty() }

    fun encode(strokes: List<List<Pair<Float, Float>>>): String = strokes.filter { it.isNotEmpty() }.joinToString(";") { s ->
        s.joinToString(" ") { (x, y) -> "${x.toInt().coerceIn(0, 999)},${y.toInt().coerceIn(0, 999)}" }
    }

    fun draw(cv: Canvas, d: Doc) {
        cv.drawColor(Color.WHITE)
        val m = 28f
        val ink = Color.rgb(40, 33, 27); val soft = Color.rgb(110, 95, 85); val brand = Color.rgb(122, 74, 42)
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 10f }
        val bold = TextPaint(p).apply { typeface = Typeface.DEFAULT_BOLD }
        var y = m + 14f
        cv.drawText(d.shop, m, y, TextPaint(bold).apply { textSize = 15f; color = brand })
        val right = TextPaint(p).apply { textAlign = Paint.Align.RIGHT; color = soft }
        cv.drawText("Kayıt no: ${d.no}", W - m, y - 4, right); cv.drawText("Tarih: ${d.date}", W - m, y + 9, right)
        y += 26f
        cv.drawText(d.title, m, y, TextPaint(bold).apply { textSize = 17f })
        y += 8f
        cv.drawLine(m, y, W - m, y, Paint().apply { color = Color.rgb(226, 214, 196); strokeWidth = 1f })
        y += 10f
        val labelW = 105f; val valueW = (W - 2 * m - labelW).toInt()
        for ((k, v) in d.rows) {
            val lay = layout(v, TextPaint(p).apply { textSize = 11f }, valueW)
            cv.drawText(k, m, y + 10f, TextPaint(p).apply { color = soft })
            cv.save(); cv.translate(m + labelW, y); lay.draw(cv); cv.restore()
            y += maxOf(lay.height.toFloat(), 13f) + 6f
        }
        y += 6f
        if (d.note.isNotBlank()) {
            val lay = layout(d.note, TextPaint(p).apply { textSize = 8.5f; color = soft }, (W - 2 * m).toInt())
            cv.save(); cv.translate(m, y); lay.draw(cv); cv.restore(); y += lay.height + 10f
        }
        // İmza kutuları sayfanın altında
        val n = d.signs.size.coerceAtLeast(1)
        val gap = 14f; val bw = (W - 2 * m - gap * (n - 1)) / n; val bh = minOf(bw / 3f, 80f)
        val top = maxOf(y + 8f, H - m - bh - 16f)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; strokeWidth = 1.6f; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        d.signs.forEachIndexed { i, (label, sig) ->
            val x0 = m + i * (bw + gap)
            cv.drawText(label, x0, top + 10f, TextPaint(p).apply { color = soft })
            val by = top + 14f
            val sc = minOf(bw / 1000f, bh / 333f)
            strokes(sig).forEach { s ->
                val path = Path(); s.forEachIndexed { k, (x, yy) -> val px = x0 + x * sc; val py = by + yy * sc; if (k == 0) path.moveTo(px, py) else path.lineTo(px, py) }
                if (s.size == 1) path.lineTo(x0 + s[0].first * sc + 0.5f, by + s[0].second * sc)
                cv.drawPath(path, line)
            }
            cv.drawLine(x0, by + bh, x0 + bw, by + bh, Paint().apply { color = soft; strokeWidth = 0.7f })
        }
        cv.drawText("Cihazio ile hazırlandı", W / 2f, H - 10f, TextPaint(p).apply { textSize = 7f; color = soft; textAlign = Paint.Align.CENTER })
    }

    private fun layout(t: String, p: TextPaint, w: Int) = StaticLayout.Builder.obtain(t, 0, t.length, p, w).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

    /** PDF dosyası (önbellekte; paylaşma/yazdırma için) */
    fun pdf(ctx: Context, d: Doc, fileName: String): File {
        val f = File(File(ctx.cacheDir, "belgeler").apply { mkdirs() }, fileName)
        runCatching {
            val doc = PdfDocument()
            try {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, 1).create())
                draw(page.canvas, d); doc.finishPage(page)
                f.outputStream().use { doc.writeTo(it) }
            } finally { runCatching { doc.close() } }
        }.onFailure { f.writeBytes(imagePdf(d)) }   // PDF motoru yoksa (ör. test ortamı) sayfa resmi PDF'e gömülür
        return f
    }

    /** Sayfayı 2x çözünürlükte JPEG olarak tek sayfalık PDF'e gömer */
    fun imagePdf(d: Doc): ByteArray {
        val b = android.graphics.Bitmap.createBitmap(W * 2, H * 2, android.graphics.Bitmap.Config.ARGB_8888)
        Canvas(b).apply { scale(2f, 2f); draw(this, d) }
        val jpg = java.io.ByteArrayOutputStream().also { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
        val out = java.io.ByteArrayOutputStream(); val offs = mutableListOf<Int>()
        fun w(s: String) = out.write(s.toByteArray(Charsets.ISO_8859_1))
        fun obj(body: () -> Unit) { offs += out.size(); w("${offs.size} 0 obj\n"); body(); w("\nendobj\n") }
        val content = "q $W 0 0 $H 0 0 cm /I Do Q"
        w("%PDF-1.4\n")
        obj { w("<< /Type /Catalog /Pages 2 0 R >>") }
        obj { w("<< /Type /Pages /Kids [3 0 R] /Count 1 >>") }
        obj { w("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $W $H] /Resources << /XObject << /I 4 0 R >> >> /Contents 5 0 R >>") }
        obj { w("<< /Type /XObject /Subtype /Image /Width ${W * 2} /Height ${H * 2} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${jpg.size} >>\nstream\n"); out.write(jpg); w("\nendstream") }
        obj { w("<< /Length ${content.length} >>\nstream\n$content\nendstream") }
        val xref = out.size()
        w("xref\n0 ${offs.size + 1}\n0000000000 65535 f \n"); offs.forEach { w("%010d 00000 n \n".format(it)) }
        w("trailer\n<< /Size ${offs.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return out.toByteArray()
    }

    fun uri(ctx: Context, f: File) = FileProvider.getUriForFile(ctx, ctx.packageName + ".dosyalar", f)

    /** Dosyayı müşterinin WhatsApp'ına (numara biliniyorsa) ya da paylaşma menüsüne gönderir */
    fun share(ctx: Context, f: File, mime: String, phone: String = "", text: String = "") {
        val u = uri(ctx, f)
        val base = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (text.isNotEmpty()) base.putExtra(Intent.EXTRA_TEXT, text)
        val n = WhatsApp.number(phone)
        if (n != null) for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val i = Intent(base).setPackage(pkg).putExtra("jid", "$n@s.whatsapp.net")
            if (runCatching { ctx.startActivity(i) }.isSuccess) return
        }
        runCatching { ctx.startActivity(Intent.createChooser(base, "Gönder")) }
    }

    /** Android yazdırma ekranı (yazıcı ya da "PDF olarak kaydet") */
    fun print(ctx: Context, f: File, name: String) {
        val pm = ctx.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager ?: return
        pm.print(name, object : android.print.PrintDocumentAdapter() {
            override fun onLayout(o: android.print.PrintAttributes?, n: android.print.PrintAttributes?, c: android.os.CancellationSignal?,
                                  cb: LayoutResultCallback, extras: android.os.Bundle?) {
                cb.onLayoutFinished(android.print.PrintDocumentInfo.Builder(name).setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), true)
            }
            override fun onWrite(pages: Array<out android.print.PageRange>?, dest: android.os.ParcelFileDescriptor, c: android.os.CancellationSignal?, cb: WriteResultCallback) {
                runCatching { f.inputStream().use { i -> java.io.FileOutputStream(dest.fileDescriptor).use { o -> i.copyTo(o) } } }
                    .onSuccess { cb.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES)) }.onFailure { cb.onWriteFailed(it.message) }
            }
        }, null)
    }
}
