// Etiket çizimi ve fotoğraflar için android.graphics karşılığı (Java 2D ile).
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.graphics

import java.awt.BasicStroke
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.FontRenderContext
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam

class Bitmap(val image: BufferedImage) {
    enum class Config { ARGB_8888, RGB_565 }
    enum class CompressFormat { JPEG, PNG }
    val width get() = image.width
    val height get() = image.height
    fun getPixel(x: Int, y: Int): Int = image.getRGB(x, y)
    fun getPixels(px: IntArray, offset: Int, stride: Int, x: Int, y: Int, w: Int, h: Int) { image.getRGB(x, y, w, h, px, offset, stride) }
    fun compress(f: CompressFormat, quality: Int, out: OutputStream): Boolean = runCatching {
        if (f == CompressFormat.PNG) return ImageIO.write(image, "png", out)
        // JPEG saydamlık taşımaz: beyaz zemine çizilir
        val rgb = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        rgb.createGraphics().apply { color = java.awt.Color.WHITE; fillRect(0, 0, width, height); drawImage(image, 0, 0, null); dispose() }
        val w = ImageIO.getImageWritersByFormatName("jpeg").next()
        ImageIO.createImageOutputStream(out).use { ios ->
            w.output = ios
            val p = w.defaultWriteParam.apply { compressionMode = ImageWriteParam.MODE_EXPLICIT; compressionQuality = quality / 100f }
            w.write(null, IIOImage(rgb, null, null), p); w.dispose()
        }
        true
    }.getOrDefault(false)
    companion object {
        fun createBitmap(w: Int, h: Int, c: Config) = Bitmap(BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB))
        fun createScaledBitmap(src: Bitmap, w: Int, h: Int, filter: Boolean): Bitmap {
            val out = BufferedImage(w.coerceAtLeast(1), h.coerceAtLeast(1), BufferedImage.TYPE_INT_ARGB)
            out.createGraphics().apply {
                setRenderingHint(RenderingHints.KEY_INTERPOLATION, if (filter) RenderingHints.VALUE_INTERPOLATION_BILINEAR else RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR)
                drawImage(src.image, 0, 0, out.width, out.height, null); dispose()
            }
            return Bitmap(out)
        }
    }
}

object BitmapFactory {
    private fun wrap(b: BufferedImage?) = b?.let { Bitmap(it) }
    fun decodeByteArray(b: ByteArray, off: Int, len: Int): Bitmap? = runCatching { wrap(ImageIO.read(b.inputStream(off, len))) }.getOrNull()
    fun decodeFile(path: String): Bitmap? = runCatching { wrap(ImageIO.read(File(path))) }.getOrNull()
    fun decodeStream(s: InputStream): Bitmap? = runCatching { wrap(ImageIO.read(s)) }.getOrNull()
}

object Color {
    const val BLACK = 0xFF000000.toInt(); const val WHITE = 0xFFFFFFFF.toInt(); const val TRANSPARENT = 0
    fun red(c: Int) = (c shr 16) and 0xFF
    fun green(c: Int) = (c shr 8) and 0xFF
    fun blue(c: Int) = c and 0xFF
    fun alpha(c: Int) = (c ushr 24) and 0xFF
    fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
}

/** Çizgi yolu (imzalar) */
class Path {
    internal val p = java.awt.geom.Path2D.Float()
    fun moveTo(x: Float, y: Float) { p.moveTo(x, y) }
    fun lineTo(x: Float, y: Float) { if (p.currentPoint == null) p.moveTo(x, y) else p.lineTo(x, y) }
}

class Typeface private constructor(val bold: Boolean) {
    companion object { val DEFAULT = Typeface(false); val DEFAULT_BOLD = Typeface(true) }
}

open class Paint() {
    companion object { const val ANTI_ALIAS_FLAG = 1 }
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

    internal fun font(): Font = Font(Font.SANS_SERIF, if (typeface?.bold == true) Font.BOLD else Font.PLAIN, 12).deriveFont(textSize)
    private fun frc() = FontRenderContext(null, isAntiAlias, true)
    fun measureText(s: String): Float = if (s.isEmpty()) 0f else font().getStringBounds(s, frc()).width.toFloat()
    /** Taban çizgisinden yukarı (negatif) */
    fun ascent(): Float = -font().getLineMetrics("Ağ", frc()).ascent
    fun descent(): Float = font().getLineMetrics("Ağ", frc()).descent
    /** maxWidth içine sığan karakter sayısı */
    fun breakText(text: String, forwards: Boolean, maxWidth: Float, measured: FloatArray?): Int {
        var n = 0
        while (n < text.length && measureText(text.substring(0, n + 1)) <= maxWidth) n++
        measured?.let { if (it.isNotEmpty()) it[0] = measureText(text.substring(0, n)) }
        return n
    }
}

class Canvas(private val bmp: Bitmap) {
    private val g: Graphics2D = bmp.image.createGraphics()
    private fun use(p: Paint) {
        g.color = java.awt.Color(p.color, true)
        val aa = if (p.isAntiAlias) RenderingHints.VALUE_ANTIALIAS_ON else RenderingHints.VALUE_ANTIALIAS_OFF
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, if (p.isAntiAlias) RenderingHints.VALUE_TEXT_ANTIALIAS_ON else RenderingHints.VALUE_TEXT_ANTIALIAS_OFF)
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON)
        g.stroke = BasicStroke(p.strokeWidth.coerceAtLeast(1f), when (p.strokeCap) { Paint.Cap.ROUND -> BasicStroke.CAP_ROUND; Paint.Cap.SQUARE -> BasicStroke.CAP_SQUARE; else -> BasicStroke.CAP_BUTT }, when (p.strokeJoin) { Paint.Join.ROUND -> BasicStroke.JOIN_ROUND; Paint.Join.BEVEL -> BasicStroke.JOIN_BEVEL; else -> BasicStroke.JOIN_MITER })
        g.font = p.font()
    }
    private fun paint(p: Paint, s: java.awt.Shape) { use(p); if (p.style == Paint.Style.STROKE) g.draw(s) else g.fill(s); if (p.style == Paint.Style.FILL_AND_STROKE) g.draw(s) }
    fun drawColor(c: Int) { g.color = java.awt.Color(c, true); g.fillRect(0, 0, bmp.width, bmp.height) }
    fun drawRect(l: Float, t: Float, r: Float, b: Float, p: Paint) = paint(p, Rectangle2D.Float(l, t, r - l, b - t))
    fun drawCircle(cx: Float, cy: Float, r: Float, p: Paint) = paint(p, Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2))
    fun drawLine(x1: Float, y1: Float, x2: Float, y2: Float, p: Paint) { use(p); g.draw(Line2D.Float(x1, y1, x2, y2)) }
    fun drawText(s: String, x: Float, y: Float, p: Paint) {
        use(p)
        val dx = when (p.textAlign) { Paint.Align.CENTER -> p.measureText(s) / 2; Paint.Align.RIGHT -> p.measureText(s); else -> 0f }
        g.drawString(s, x - dx, y)
    }
    fun drawPath(path: Path, p: Paint) = paint(p, path.p)
    private val saved = ArrayDeque<java.awt.geom.AffineTransform>()
    fun save(): Int { saved.addLast(g.transform); return saved.size }
    fun restore() { saved.removeLastOrNull()?.let { g.transform = it } }
    fun translate(x: Float, y: Float) = g.translate(x.toDouble(), y.toDouble())
    fun scale(x: Float, y: Float) = g.scale(x.toDouble(), y.toDouble())
    fun drawBitmap(b: Bitmap, x: Float, y: Float, p: Paint?) { g.drawImage(b.image, x.toInt(), y.toInt(), null) }
}

/** Fotoğraf çözme (Android 9+ yolu); masaüstünde Build.VERSION.SDK_INT = 0 olduğu için BitmapFactory kullanılır */
object ImageDecoder {
    const val ALLOCATOR_SOFTWARE = 1
    class Source
    class Size(val width: Int, val height: Int)
    class ImageInfo(val size: Size)
    class Decoder { var allocator = 0; fun setTargetSize(w: Int, h: Int) {} }
    fun createSource(r: android.content.ContentResolver, u: android.net.Uri) = Source()
    fun decodeBitmap(s: Source, l: (Decoder, ImageInfo, Source) -> Unit): Bitmap = error("Masaüstünde kullanılmaz")
}
