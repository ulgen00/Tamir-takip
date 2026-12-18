package com.cepatolyesi.app.cihaz

import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/** Apple XML plist çözücü: dict → Map, array → List, string/date/data → String, integer → Long, real → Double, true/false → Boolean */
object Plist {
    fun parse(xml: String): Any? = runCatching {
        val start = xml.indexOf("<?xml").takeIf { it >= 0 } ?: xml.indexOf("<plist").takeIf { it >= 0 } ?: return null
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false; setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", false) }
            setExpandEntityReferences(false)
        }
        val doc = f.newDocumentBuilder().parse(xml.substring(start).byteInputStream())
        val root = doc.documentElement
        children(root).firstOrNull()?.let(::value)
    }.getOrNull()

    private fun children(e: Element) = (0 until e.childNodes.length).map { e.childNodes.item(it) }.filterIsInstance<Element>()
    private fun value(e: Element): Any? = when (e.tagName) {
        "dict" -> { val c = children(e); LinkedHashMap<String, Any?>().apply { var i = 0; while (i + 1 < c.size) { put(c[i].textContent, value(c[i + 1])); i += 2 } } }
        "array" -> children(e).map(::value)
        "integer" -> e.textContent.trim().toLongOrNull() ?: e.textContent.trim().toBigIntegerOrNull()?.toLong()
        "real" -> e.textContent.trim().toDoubleOrNull()
        "true" -> true; "false" -> false
        else -> e.textContent
    }

    /** İç içe sözlüklerde anahtarı arar (ilk bulunan) */
    fun find(v: Any?, key: String): Any? {
        when (v) {
            is Map<*, *> -> { if (v.containsKey(key)) return v[key]; for (x in v.values) find(x, key)?.let { return it } }
            is List<*> -> for (x in v) find(x, key)?.let { return it }
        }
        return null
    }
}
