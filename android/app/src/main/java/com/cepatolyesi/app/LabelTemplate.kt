package com.cepatolyesi.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.oned.Code128Writer
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

const val DEFAULT_SHOP = "Cihazio"

/** Etiket türü: tamire alınan cihaz ya da satılık/satılan telefon */
enum class LabelKind { REPAIR, SALE }

/** Etikete basılacak bilgi: {alan} değerleri ve (varsa) ekran kilidi */
data class LabelData(val values: Map<String, String>, val lockType: String = "", val lock: String = "")

enum class ItemKind(val title: String) { TEXT("Yazı"), BARCODE("Barkod"), QR("QR kod"), LINE("Çizgi"), BOX("Kutu"), LOCK("Kilit") }

/**
 * Etiketteki bir öğe. Tüm ölçüler milimetre; (x, y) sol üst köşe.
 * text: yazı / barkod / QR içeriği; {ad}, {telefon} gibi alanlar kayıttaki bilgiyle doldurulur.
 * size: yazı boyu (mm). align: 0 sol, 1 orta, 2 sağ. LINE/BOX için h kalınlık/yükseklik.
 * LOCK: cihazın ekran kilidi; desen w×h alanına küçük 3×3 çizim olarak, PIN/şifre yazı olarak basılır.
 */
data class LabelItem(
    val id: String = uid(),
    val kind: ItemKind,
    val text: String = "",
    val x: Float, val y: Float, val w: Float, val h: Float = 0f,
    val size: Float = 3f, val bold: Boolean = false, val align: Int = 0,
) {
    /** Ekranda seçim ve sürükleme için kaplanan yükseklik (mm) */
    fun boxH(): Float = if (kind == ItemKind.TEXT) size * 1.2f else max(h, 0.3f)
    fun boxW(): Float = if (kind == ItemKind.QR) min(w, h) else w
}

data class LabelTemplate(val items: List<LabelItem>) {
    fun toJson(): String = JSONObject().put("items", JSONArray().apply {
        items.forEach { i ->
            put(JSONObject().put("id", i.id).put("kind", i.kind.name).put("text", i.text).put("x", i.x.toDouble()).put("y", i.y.toDouble())
                .put("w", i.w.toDouble()).put("h", i.h.toDouble()).put("size", i.size.toDouble()).put("bold", i.bold).put("align", i.align))
        }
    }).toString()

    companion object {
        /** Kayıttan doldurulabilen alanlar: (etiket, yer tutucu) */
        val FIELDS = listOf(
            "İşletme" to "{dukkan}", "Müşteri" to "{ad}", "Telefon" to "{telefon}", "Model" to "{model}", "Arıza" to "{ariza}", "IMEI" to "{imei}",
            "Tarih" to "{tarih}", "Kayıt no" to "{kayitno}", "Ücret" to "{ucret}", "Durum" to "{durum}", "Toptancı" to "{toptanci}",
            "Kilit" to "{sifre}", "Ön ödeme" to "{kapora}", "Kalan" to "{kalan}", "Garanti" to "{garanti}",
            "Değişen parçalar" to "{degisen}",
        )
        /** Satış etiketi alanları */
        val SALE_FIELDS = listOf(
            "İşletme" to "{dukkan}", "Model" to "{model}", "Özellikler" to "{ozellik}", "RAM" to "{ram}", "Kondisyon" to "{kondisyon}", "IMEI" to "{imei}",
            "Fiyat" to "{fiyat}", "Garanti" to "{garanti}", "e-Devlet" to "{edevlet}", "Tarih" to "{tarih}", "Kayıt no" to "{kayitno}", "Alan kişi" to "{alan}",
        )
        fun fields(k: LabelKind) = if (k == LabelKind.SALE) SALE_FIELDS else FIELDS

        fun repairData(r: Repair, shop: String = DEFAULT_SHOP) = LabelData(mapOf(
            "{dukkan}" to shop,
            "{ad}" to r.name, "{telefon}" to fmtPhone(r.phone), "{model}" to r.model, "{ariza}" to r.issue.replace('\n', ' '),
            "{imei}" to r.imei, "{tarih}" to dfmt(r.date), "{kayitno}" to LabelPrinter.jobNo(r.id),
            "{ucret}" to if (r.price > 0) money(r.price) else "", "{durum}" to statusName(r.st), "{toptanci}" to r.sup,
            "{sifre}" to lockText(r.lockType, r.lock),
            "{kapora}" to if (r.deposit > 0) money(r.deposit) else "", "{kalan}" to if (r.deposit > 0) money(r.left) else "",
            "{garanti}" to if (r.warranty > 0) "${r.warranty} ay garanti" else "",
            "{degisen}" to r.changed.joinToString(", "),
        ), r.lockType, r.lock)

        /** Satış etiketi: satıldıysa satış fiyatı/tarihi, stoktaysa etiket fiyatı/alış tarihi */
        /** IMEI'nin ilk 3 ve son 3 hanesi kalır, aradakiler * olur: 356*********519 */
        fun maskImei(v: String): String = if (v.length <= 6) v else v.take(3) + "*".repeat(v.length - 6) + v.takeLast(3)

        /** maskImei: Ayarlar'daki "IMEI'yi sansürle" (yazıda da barkodda da sansürlü değer kullanılır) */
        fun phoneData(p: Phone, shop: String = DEFAULT_SHOP, maskImei: Boolean = false): LabelData {
            val price = if (p.sold) p.salePrice else p.askPrice
            return LabelData(mapOf(
                "{dukkan}" to shop, "{model}" to p.model, "{ozellik}" to p.specs, "{ram}" to if (p.ram.isNotBlank()) "RAM ${p.ram}" else "", "{kondisyon}" to p.condition, "{imei}" to if (maskImei) maskImei(p.imei) else p.imei,
                "{fiyat}" to if (price > 0) money(price) else "", "{garanti}" to if (p.sold && p.warranty > 0) "${p.warranty} ay garanti" else "",
                "{edevlet}" to (p.edv?.durum ?: ""), "{tarih}" to dfmt(if (p.sold) p.saleDate else p.buyDate),
                "{kayitno}" to LabelPrinter.jobNo(p.id), "{alan}" to if (p.sold) p.buyer else "",
            ))
        }

        fun fromJson(s: String): LabelTemplate {
            val a = JSONObject(s).getJSONArray("items")
            return LabelTemplate((0 until a.length()).map { k ->
                val o = a.getJSONObject(k)
                LabelItem(
                    id = o.optString("id").ifEmpty { uid() },
                    kind = runCatching { ItemKind.valueOf(o.getString("kind")) }.getOrDefault(ItemKind.TEXT),
                    text = o.optString("text"), x = o.optDouble("x").toFloat(), y = o.optDouble("y").toFloat(),
                    w = o.optDouble("w", 20.0).toFloat(), h = o.optDouble("h", 0.0).toFloat(), size = o.optDouble("size", 3.0).toFloat(),
                    bold = o.optBoolean("bold"), align = o.optInt("align").coerceIn(0, 2),
                )
            })
        }

        /** Hazır tasarım (60x30 mm için çizildi, başka boylara orantılı uyarlanır) */
        fun default(widthMm: Int = 60, heightMm: Int = 30): LabelTemplate {
            val sx = widthMm / 60f; val sy = heightMm / 30f; val sz = min(sx, sy)
            fun t(text: String, x: Float, y: Float, w: Float, size: Float, bold: Boolean = false, align: Int = 0) =
                LabelItem(kind = ItemKind.TEXT, text = text, x = x * sx, y = y * sy, w = w * sx, size = size * sz, bold = bold, align = align)
            return LabelTemplate(listOf(
                t("{dukkan}", 1.5f, 0.9f, 34f, 2.5f, bold = true),
                t("{tarih}", 25f, 0.9f, 33.5f, 2.5f, align = 2),
                LabelItem(kind = ItemKind.LINE, x = 1.5f * sx, y = 4.1f * sy, w = 57f * sx, h = 0.25f),
                t("{ad}", 1.5f, 4.8f, 38f, 4f, bold = true),
                t("{ucret}", 40f, 5.3f, 18.5f, 3.5f, bold = true, align = 2),
                t("{telefon}", 1.5f, 9.3f, 45f, 3.25f),
                t("{model}", 1.5f, 13f, 45f, 3.25f, bold = true),
                t("{ariza}", 1.5f, 16.8f, 45f, 2.75f),
                // Ekran kilidi (sağda; kilit yoksa boş kalır)
                LabelItem(kind = ItemKind.LOCK, x = 47f * sx, y = 9.3f * sy, w = 11.5f * sx, h = 11f * sy),
                LabelItem(kind = ItemKind.BARCODE, text = "{kayitno}", x = 1.5f * sx, y = 20.75f * sy, w = 33f * sx, h = 7.75f * sy),
                t("Kayıt no", 36f, 20.6f, 22.5f, 2.25f, align = 2),
                t("{kayitno}", 36f, 23.6f, 22.5f, 4.25f, bold = true, align = 2),
            ))
        }

        /** Hazır satış etiketi (60x30 mm için çizildi, başka boylara orantılı uyarlanır) */
        fun defaultSale(widthMm: Int = 60, heightMm: Int = 30): LabelTemplate {
            val sx = widthMm / 60f; val sy = heightMm / 30f; val sz = min(sx, sy)
            fun t(text: String, x: Float, y: Float, w: Float, size: Float, bold: Boolean = false, align: Int = 0) =
                LabelItem(kind = ItemKind.TEXT, text = text, x = x * sx, y = y * sy, w = w * sx, size = size * sz, bold = bold, align = align)
            return LabelTemplate(listOf(
                t("{dukkan}", 1.5f, 0.9f, 34f, 2.5f, bold = true),
                t("{kondisyon}", 25f, 0.9f, 33.5f, 2.5f, align = 2),
                LabelItem(kind = ItemKind.LINE, x = 1.5f * sx, y = 4.1f * sy, w = 57f * sx, h = 0.25f),
                t("{model}", 1.5f, 4.8f, 57f, 4f, bold = true),
                t("{ozellik}", 1.5f, 9.6f, 57f, 3f),
                t("IMEI {imei}", 1.5f, 13.4f, 57f, 2.5f),
                LabelItem(kind = ItemKind.BARCODE, text = "{imei}", x = 1.5f * sx, y = 17f * sy, w = 29f * sx, h = 7.5f * sy),
                t("{fiyat}", 31f, 17.8f, 27.5f, 5.5f, bold = true, align = 2),
                t("{garanti}", 1.5f, 25.6f, 57f, 2.5f, align = 2),
            ))
        }
        fun defaultFor(k: LabelKind, w: Int, h: Int) = if (k == LabelKind.SALE) defaultSale(w, h) else default(w, h)

        /** {alan} yer tutucularını kayıttaki bilgiyle doldurur */
        /** shop: Ayarlar'daki işletme adı */
        fun fill(text: String, r: Repair, shop: String = DEFAULT_SHOP): String = fill(text, repairData(r, shop))
        /** Yazıdaki alanların hepsi boşsa ("IMEI {imei}" gibi) yazı hiç basılmaz */
        fun fill(text: String, d: LabelData): String {
            val used = d.values.keys.filter { text.contains(it) }
            if (used.isNotEmpty() && used.all { d.values[it].isNullOrBlank() }) return ""
            var s = text
            d.values.forEach { (k, x) -> s = s.replace(k, x) }
            return s.trim()
        }

        /** Şablonu verilen kayıtla resim olarak çizer (siyah-beyaz, yazıcının çözünürlüğünde) */
        fun render(t: LabelTemplate, r: Repair, cfg: PrinterCfg, shop: String = DEFAULT_SHOP): Bitmap = render(t, repairData(r, shop), cfg)
        fun render(t: LabelTemplate, r: LabelData, cfg: PrinterCfg): Bitmap {
            val d = cfg.dpi / 25.4f
            val bmp = Bitmap.createBitmap(max(8, (cfg.widthMm * d).roundToInt()), max(8, (cfg.heightMm * d).roundToInt()), Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.WHITE)
            val black = Paint().apply { color = Color.BLACK; isAntiAlias = false }
            for (it in t.items) {
                val x = it.x * d; val y = it.y * d; val w = it.w * d; val h = it.h * d
                when (it.kind) {
                    ItemKind.TEXT -> {
                        val s = fill(it.text, r); if (s.isEmpty()) continue
                        val p = Paint().apply {
                            color = Color.BLACK; textSize = it.size * d; isAntiAlias = false
                            typeface = if (it.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                        }
                        // Sığmayan yazı önce %70'e kadar küçülür, yine sığmazsa … ile kısalır
                        val min = p.textSize * 0.7f
                        while (w > 0 && p.measureText(s) > w && p.textSize > min) p.textSize -= 0.25f
                        val txt = fit(s, p, w)
                        val tw = p.measureText(txt)
                        val tx = when (it.align) { 1 -> x + (w - tw) / 2; 2 -> x + w - tw; else -> x }
                        c.drawText(txt, tx, y - p.ascent(), p)
                    }
                    ItemKind.BARCODE -> {
                        val s = barcodeText(fill(it.text, r)); if (s.isEmpty()) continue
                        val m = runCatching { Code128Writer().encode(s, BarcodeFormat.CODE_128, 0, 0) }.getOrNull() ?: continue
                        val mod = max(1, (w / m.width).toInt())
                        for (k in 0 until m.width) if (m.get(k, 0)) c.drawRect(x + k * mod, y, x + (k + 1) * mod, y + h, black)
                    }
                    ItemKind.QR -> {
                        val s = fill(it.text, r); if (s.isEmpty()) continue
                        val side = min(w, h).toInt(); if (side < 8) continue
                        val m = runCatching {
                            QRCodeWriter().encode(s, BarcodeFormat.QR_CODE, side, side, mapOf(EncodeHintType.MARGIN to 0, EncodeHintType.CHARACTER_SET to "UTF-8"))
                        }.getOrNull() ?: continue
                        for (yy in 0 until m.height) for (xx in 0 until m.width) if (m.get(xx, yy)) c.drawRect(x + xx, y + yy, x + xx + 1, y + yy + 1, black)
                    }
                    ItemKind.LOCK -> drawLock(c, r, x, y, w, h, d)
                    ItemKind.LINE -> c.drawRect(x, y, x + w, y + max(1f, h), black)
                    ItemKind.BOX -> {
                        val th = max(1f, 0.25f * d)
                        c.drawRect(x, y, x + w, y + th, black); c.drawRect(x, y + h - th, x + w, y + h, black)
                        c.drawRect(x, y, x + th, y + h, black); c.drawRect(x + w - th, y, x + w, y + h, black)
                    }
                }
            }
            return bmp
        }

        /** Kilit: desen ise 3×3 noktalı küçük çizim (başlangıç noktası halkalı), PIN/şifre ise başlık + değer */
        private fun drawLock(c: Canvas, r: LabelData, x: Float, y: Float, w: Float, h: Float, d: Float) {
            if (r.lockType.isEmpty() || r.lock.isEmpty()) return
            val black = Paint().apply { color = Color.BLACK; isAntiAlias = false }
            if (r.lockType == "desen") {
                val side = min(w, h); if (side < 6) return
                val ox = x + (w - side) / 2; val cell = side / 3f
                fun ctr(k: Int) = Pair(ox + cell * ((k - 1) % 3 + .5f), y + cell * ((k - 1) / 3 + .5f))
                val pts = r.lock.mapNotNull { it.digitToIntOrNull()?.takeIf { k -> k in 1..9 } }
                val line = Paint(black).apply { strokeWidth = max(2f, side * 0.07f); strokeCap = Paint.Cap.ROUND }
                for (i in 1 until pts.size) { val (ax, ay) = ctr(pts[i - 1]); val (bx, by) = ctr(pts[i]); c.drawLine(ax, ay, bx, by, line) }
                for (k in 1..9) { val (cx, cy) = ctr(k); c.drawCircle(cx, cy, if (k in pts) side * 0.06f else side * 0.035f, black) }
                pts.firstOrNull()?.let { val (cx, cy) = ctr(it); c.drawCircle(cx, cy, side * 0.13f, Paint(black).apply { style = Paint.Style.STROKE; strokeWidth = max(1.5f, side * 0.035f) }) }
                return
            }
            val title = if (r.lockType == "pin") "PIN" else "Şifre"
            val tp = Paint().apply { color = Color.BLACK; textSize = min(2.25f * d, h * 0.3f); isAntiAlias = false }
            c.drawText(title, x, y - tp.ascent(), tp)
            val top = y + tp.textSize * 1.25f
            // Değer sığana kadar küçülür (en az 1.8 mm), yine sığmazsa … ile kısalır
            val vp = Paint().apply { color = Color.BLACK; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = false; textSize = min(4f * d, (y + h - top) * 0.9f) }
            while (vp.measureText(r.lock) > w && vp.textSize > 1.8f * d) vp.textSize -= 0.1f * d
            c.drawText(fit(r.lock, vp, w), x, top - vp.ascent(), vp)
        }

        /**
         * Barkod (Code 128) yalnızca İngilizce harf, rakam ve işaretleri basabilir:
         * Türkçe harfler karşılığına (ç→c, İ→I…), ₺ "TL"ye çevrilir; diğer basılamayan karakterler atılır.
         * Böylece "1.500 ₺" gibi ücret ya da Türkçe isim barkoda da basılır.
         */
        fun barcodeText(s: String): String {
            val tr = mapOf('ç' to "c", 'Ç' to "C", 'ğ' to "g", 'Ğ' to "G", 'ı' to "i", 'İ' to "I", 'ö' to "o", 'Ö' to "O", 'ş' to "s", 'Ş' to "S", 'ü' to "u", 'Ü' to "U", '₺' to "TL")
            return buildString { for (c in s) { val t = tr[c]; if (t != null) append(t) else if (c.code in 32..126) append(c) } }.trim()
        }

        private fun fit(text: String, p: Paint, maxW: Float): String {
            if (maxW <= 0 || p.measureText(text) <= maxW) return text
            val n = p.breakText(text, true, maxW - p.measureText("…"), null)
            return text.take(max(0, n)).trimEnd() + "…"
        }
    }
}
