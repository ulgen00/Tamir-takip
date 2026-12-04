// android.graphics karşılığı (iPhone): etiket çizimi ve fotoğraflar Skia ile (Compose'un kendi çizim motoru).
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.graphics

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

class Bitmap internal constructor(val sk: org.jetbrains.skia.Bitmap) {
    enum class Config { ARGB_8888, RGB_565 }
    enum class CompressFormat { JPEG, PNG }
    val width get() = sk.width
    val height get() = sk.height
    fun getPixel(x: Int, y: Int): Int = sk.getColor(x, y)
    fun getPixels(px: IntArray, offset: Int, stride: Int, x: Int, y: Int, w: Int, h: Int) {
        for (yy in 0 until h) for (xx in 0 until w) px[offset + yy * stride + xx] = sk.getColor(x + xx, y + yy)
    }
    fun compress(f: CompressFormat, quality: Int, out: OutputStream): Boolean = runCatching {
        val data = Image.makeFromBitmap(sk).encodeToData(if (f == CompressFormat.PNG) EncodedImageFormat.PNG else EncodedImageFormat.JPEG, quality) ?: return false
        out.write(data.bytes); true
    }.getOrDefault(false)
    companion object {
        fun createBitmap(w: Int, h: Int, c: Config) = Bitmap(org.jetbrains.skia.Bitmap().apply { allocN32Pixels(w, h); erase(0) })
        fun createScaledBitmap(src: Bitmap, w: Int, h: Int, filter: Boolean): Bitmap {
            val s = Surface.makeRasterN32Premul(w.coerceAtLeast(1), h.coerceAtLeast(1))
            s.canvas.drawImageRect(Image.makeFromBitmap(src.sk), Rect.makeWH(src.width.toFloat(), src.height.toFloat()), Rect.makeWH(w.toFloat(), h.toFloat()),
                if (filter) SamplingMode.LINEAR else SamplingMode.DEFAULT, null, true)
            return Bitmap(org.jetbrains.skia.Bitmap.makeFromImage(s.makeImageSnapshot()))
        }
    }
}

object BitmapFactory {
    private fun wrap(b: ByteArray): Bitmap? = runCatching { Bitmap(org.jetbrains.skia.Bitmap.makeFromImage(Image.makeFromEncoded(b))) }.getOrNull()
    fun decodeByteArray(b: ByteArray, off: Int, len: Int): Bitmap? = wrap(b.copyOfRange(off, off + len))
    fun decodeFile(path: String): Bitmap? = runCatching { File(path).readBytes() }.getOrNull()?.let { wrap(it) }
    fun decodeStream(s: InputStream): Bitmap? = wrap(s.readBytes())
}

object Color {
    fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    const val BLACK = 0xFF000000.toInt(); const val WHITE = 0xFFFFFFFF.toInt(); const val TRANSPARENT = 0
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun alpha(c: Int) = (c ushr 24) and 0xFF
}

class Typeface private constructor(val bold: Boolean) {
    companion object {
        val DEFAULT = Typeface(false); val DEFAULT_BOLD = Typeface(true)
        /** iPhone'un sistem yazı tipi (Türkçe karakterli) */
        internal val sk: Map<Boolean, org.jetbrains.skia.Typeface?> by lazy {
            fun f(bold: Boolean) = listOf("Helvetica Neue", "Helvetica", "Arial").firstNotNullOfOrNull { FontMgr.default.matchFamilyStyle(it, if (bold) FontStyle.BOLD else FontStyle.NORMAL) }
            mapOf(false to f(false), true to f(true))
        }
    }
}

open class Paint() {
    companion object {
        const val ANTI_ALIAS_FLAG = 1
        private val widths = HashMap<String, Float>()
        private val widthsLock = platform.Foundation.NSLock()
    }
    enum class Cap { BUTT, ROUND, SQUARE }
    enum class Join { MITER, ROUND, BEVEL }
    enum class Align { LEFT, CENTER, RIGHT }
    enum class Style { FILL, STROKE, FILL_AND_STROKE }
    var textAlign = Align.LEFT
    var strokeJoin = Join.MITER
    constructor(flags: Int) : this() { isAntiAlias = flags and ANTI_ALIAS_FLAG != 0 }
    var color: Int = Color.BLACK
    var textSize: Float = 12f
    var isAntiAlias = false
    var typeface: Typeface? = Typeface.DEFAULT
    var strokeWidth = 0f
    var strokeCap = Cap.BUTT
    var style = Style.FILL
    constructor(o: Paint) : this() { color = o.color; textSize = o.textSize; isAntiAlias = o.isAntiAlias; typeface = o.typeface; strokeWidth = o.strokeWidth; strokeCap = o.strokeCap; style = o.style; textAlign = o.textAlign; strokeJoin = o.strokeJoin }

    internal fun font(): Font = Font(Typeface.sk[typeface?.bold == true], textSize).apply { edging = if (isAntiAlias) FontEdging.ANTI_ALIAS else FontEdging.ALIAS }
    internal fun sk(): org.jetbrains.skia.Paint = org.jetbrains.skia.Paint().also {
        it.color = color; it.isAntiAlias = isAntiAlias; it.strokeWidth = strokeWidth
        it.strokeCap = when (strokeCap) { Cap.ROUND -> PaintStrokeCap.ROUND; Cap.SQUARE -> PaintStrokeCap.SQUARE; else -> PaintStrokeCap.BUTT }
        it.strokeJoin = when (strokeJoin) { Join.ROUND -> org.jetbrains.skia.PaintStrokeJoin.ROUND; Join.BEVEL -> org.jetbrains.skia.PaintStrokeJoin.BEVEL; else -> org.jetbrains.skia.PaintStrokeJoin.MITER }
        it.mode = when (style) { Style.STROKE -> PaintMode.STROKE; Style.FILL_AND_STROKE -> PaintMode.STROKE_AND_FILL; else -> PaintMode.FILL }
    }
    /**
     * Yazının genişliği. iPhone'da Skia'nın ölçtüğü genişlik çizdiğinden dar çıkıyordu (sağa yaslı etiket öğeleri
     * kenardan taşıyordu); bu yüzden yazı bir kez gizlice çizilip mürekkebin bittiği yer de ölçülür, büyüğü alınır.
     */
    fun measureText(s: String): Float {
        if (s.isEmpty()) return 0f
        val key = "${typeface?.bold == true}|$textSize|$isAntiAlias|$s"
        widthsLock.lock(); val known = widths[key]; widthsLock.unlock()
        if (known != null) return known
        val f = font()
        val metric = f.measureTextWidth(s)
        val w = runCatching {
            val pad = textSize.toInt() + 4
            val bw = (maxOf(metric, textSize * s.length * 0.75f) * 2 + pad * 2).toInt().coerceIn(16, 8000)
            val bh = (textSize * 2.2f).toInt() + 8
            val bmp = org.jetbrains.skia.Bitmap().apply { allocN32Pixels(bw, bh); erase(Color.WHITE) }
            org.jetbrains.skia.Canvas(bmp).drawString(s, pad.toFloat(), textSize * 1.5f, f, org.jetbrains.skia.Paint().also { it.color = Color.BLACK; it.isAntiAlias = isAntiAlias })
            val px = bmp.readPixels() ?: return@runCatching metric
            var right = -1
            outer@ for (x in bw - 1 downTo 0) for (y in 0 until bh) if ((px[(y * bw + x) * 4].toInt() and 0xff) < 200) { right = x; break@outer }
            if (right < 0) metric else maxOf(metric, (right - pad + 1).toFloat())
        }.getOrDefault(metric)
        widthsLock.lock(); if (widths.size > 4000) widths.clear(); widths[key] = w; widthsLock.unlock()
        return w
    }
    /** Taban çizgisinden yukarı (negatif) */
    fun ascent(): Float = font().metrics.ascent
    fun descent(): Float = font().metrics.descent
    fun breakText(text: String, forwards: Boolean, maxWidth: Float, measured: FloatArray?): Int {
        // Sığan en uzun baş kısım (ikili arama; ölçüm pahalı)
        var lo = 0; var hi = text.length
        while (lo < hi) { val mid = (lo + hi + 1) / 2; if (measureText(text.substring(0, mid)) <= maxWidth) lo = mid else hi = mid - 1 }
        val n = lo
        measured?.let { if (it.isNotEmpty()) it[0] = measureText(text.substring(0, n)) }
        return n
    }
}

/** Çizgi yolu (imzalar) */
class Path {
    internal val sk = org.jetbrains.skia.Path()
    fun moveTo(x: Float, y: Float) { sk.moveTo(x, y) }
    fun lineTo(x: Float, y: Float) { sk.lineTo(x, y) }
}

class Canvas(private val bmp: Bitmap) {
    private val c = org.jetbrains.skia.Canvas(bmp.sk)
    fun save(): Int = c.save()
    fun restore() { c.restore() }
    fun translate(x: Float, y: Float) { c.translate(x, y) }
    fun scale(x: Float, y: Float) { c.scale(x, y) }
    fun drawPath(p: Path, paint: Paint) { c.drawPath(p.sk, paint.sk()) }
    fun drawColor(color: Int) { c.clear(color) }
    fun drawRect(l: Float, t: Float, r: Float, b: Float, p: Paint) { c.drawRect(Rect.makeLTRB(l, t, r, b), p.sk()) }
    fun drawCircle(cx: Float, cy: Float, r: Float, p: Paint) { c.drawCircle(cx, cy, r, p.sk()) }
    fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, p: Paint) { c.drawLine(x1, y1, x2, y2, p.sk().apply { mode = PaintMode.STROKE; if (strokeWidth < 1f) strokeWidth = 1f }) }
    fun drawText(s: String, x: Float, y: Float, p: Paint) {
        val dx = when (p.textAlign) { Paint.Align.CENTER -> -p.measureText(s) / 2f; Paint.Align.RIGHT -> -p.measureText(s); else -> 0f }
        c.drawString(s, x + dx, y, p.font(), p.sk())
    }
    fun drawBitmap(b: Bitmap, x: Float, y: Float, p: Paint?) { c.drawImage(Image.makeFromBitmap(b.sk), x, y) }
}

/** Fotoğraf çözme (Android 9+ yolu); iPhone'da Build.VERSION.SDK_INT = 0 olduğu için BitmapFactory kullanılır */
object ImageDecoder {
    const val ALLOCATOR_SOFTWARE = 1
    class Source
    class Size(val width: Int, val height: Int)
    class ImageInfo(val size: Size)
    class Decoder { var allocator = 0; fun setTargetSize(w: Int, h: Int) {} }
    fun createSource(r: android.content.ContentResolver, u: android.net.Uri) = Source()
    fun decodeBitmap(s: Source, l: (Decoder, ImageInfo, Source) -> Unit): Bitmap = error("iPhone'da kullanılmaz")
}
