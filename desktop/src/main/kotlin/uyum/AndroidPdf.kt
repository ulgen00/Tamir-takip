// android.graphics.pdf karşılığı (masaüstü): yok; fiş bunu yakalayıp sayfa resmini PDF'e gömer (Receipt.imagePdf)
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.graphics.pdf

import android.graphics.Canvas
import java.io.OutputStream

class PdfDocument {
    init { throw UnsupportedOperationException("Masaüstünde sayfa resmi PDF'e gömülür") }
    class PageInfo { class Builder(w: Int, h: Int, n: Int) { fun create() = PageInfo() } }
    class Page { val canvas: Canvas get() = error("yok") }
    fun startPage(i: PageInfo): Page = error("yok")
    fun finishPage(p: Page) {}
    fun writeTo(o: OutputStream) {}
    fun close() {}
}
