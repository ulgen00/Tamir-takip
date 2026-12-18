// android.text karşılığı (masaüstü): fişlerde satır kaydırmalı yazı
@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package android.text

import android.graphics.Canvas
import android.graphics.Paint

open class TextPaint : Paint {
    constructor() : super()
    constructor(flags: Int) : super(flags)
    constructor(p: Paint) : super(p)
}

open class Layout(internal val lines: List<String>, internal val paint: TextPaint) {
    enum class Alignment { ALIGN_NORMAL, ALIGN_CENTER, ALIGN_OPPOSITE }
    private val lh get() = paint.descent() - paint.ascent()
    val height: Int get() = kotlin.math.ceil(lines.size * lh).toInt()
    val lineCount get() = lines.size
    fun draw(cv: Canvas) { lines.forEachIndexed { i, l -> cv.drawText(l, 0f, -paint.ascent() + i * lh, paint) } }
}

/** Sözcük sözcük kaydırır; tek sözcük satıra sığmazsa harf harf böler */
class StaticLayout private constructor(lines: List<String>, paint: TextPaint) : Layout(lines, paint) {
    class Builder private constructor(private val t: String, private val p: TextPaint, private val w: Int) {
        fun setAlignment(a: Alignment) = this
        fun build(): StaticLayout {
            val out = mutableListOf<String>()
            for (para in t.split('\n')) {
                var line = ""
                for (word in para.split(' ')) {
                    val cand = if (line.isEmpty()) word else "$line $word"
                    if (p.measureText(cand) <= w || line.isEmpty() && p.measureText(word) <= w) { line = cand; continue }
                    if (line.isNotEmpty()) out += line
                    var rest = word
                    while (p.measureText(rest) > w && rest.length > 1) { val n = p.breakText(rest, true, w.toFloat(), null).coerceAtLeast(1); out += rest.take(n); rest = rest.drop(n) }
                    line = rest
                }
                out += line
            }
            return StaticLayout(out, p)
        }
        companion object { fun obtain(t: CharSequence, start: Int, end: Int, p: TextPaint, w: Int) = Builder(t.toString().substring(start, end), p, w) }
    }
}
