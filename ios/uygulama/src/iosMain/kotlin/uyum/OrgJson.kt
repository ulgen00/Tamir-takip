// org.json karşılığı (iPhone): Android'deki org.json ile aynı davranır.
// Anahtar sırası korunur, "/" kaçışlı yazılır, tam sayıya eşit Double ondalıksız yazılır (Android'deki gibi),
// böylece telefon ile iPhone aynı kaydı aynı metinle eşitler.
@file:Suppress("unused", "PackageDirectoryMismatch", "MemberVisibilityCanBePrivate")
package org.json

class JSONException(msg: String) : RuntimeException(msg)

class JSONObject() {
    internal val map = LinkedHashMap<String, Any>()

    constructor(text: String) : this() {
        val v = Parser(text).value()
        if (v !is JSONObject) throw JSONException("Not a JSON object")
        map.putAll(v.map)
    }
    constructor(m: Map<*, *>) : this() { m.forEach { (k, v) -> if (k != null && v != null) map[k.toString()] = wrap(v)!! } }

    fun put(name: String, value: Any?): JSONObject { if (value == null) map.remove(name) else map[name] = wrap(value)!!; return this }
    fun put(name: String, value: Boolean) = put(name, value as Any?)
    fun put(name: String, value: Int) = put(name, value as Any?)
    fun put(name: String, value: Long) = put(name, value as Any?)
    fun put(name: String, value: Double): JSONObject { if (value.isNaN() || value.isInfinite()) throw JSONException("Forbidden numeric value: $value"); return put(name, value as Any?) }
    fun putOpt(name: String?, value: Any?) = if (name == null || value == null) this else put(name, value)

    fun remove(name: String): Any? = map.remove(name)
    fun has(name: String) = map.containsKey(name)
    fun isNull(name: String) = map[name].let { it == null || it === NULL }
    fun length() = map.size
    fun keys(): Iterator<String> = map.keys.toList().iterator()
    fun keySet(): Set<String> = map.keys
    fun names(): JSONArray? = if (map.isEmpty()) null else JSONArray(map.keys.toList())
    fun opt(name: String): Any? = map[name]
    fun get(name: String): Any = map[name] ?: throw JSONException("No value for $name")

    fun optString(name: String) = optString(name, "")
    fun optString(name: String, fallback: String): String = map[name]?.let { str(it) } ?: fallback
    fun getString(name: String): String = str(get(name))
    fun optInt(name: String) = optInt(name, 0)
    fun optInt(name: String, fallback: Int): Int = toInt(map[name]) ?: fallback
    fun getInt(name: String): Int = toInt(get(name)) ?: throw JSONException("$name is not an int")
    fun optLong(name: String) = optLong(name, 0L)
    fun optLong(name: String, fallback: Long): Long = map[name].let { v -> if (v is Long) v else if (v is Int) v.toLong() else toDouble(v)?.toLong() ?: fallback }
    fun getLong(name: String): Long = get(name).let { v -> if (v is Long) v else if (v is Int) v.toLong() else toDouble(v)?.toLong() ?: throw JSONException("$name is not a long") }
    fun optDouble(name: String) = optDouble(name, Double.NaN)
    fun optDouble(name: String, fallback: Double): Double = toDouble(map[name]) ?: fallback
    fun getDouble(name: String): Double = toDouble(get(name)) ?: throw JSONException("$name is not a number")
    fun optBoolean(name: String) = optBoolean(name, false)
    fun optBoolean(name: String, fallback: Boolean): Boolean = toBool(map[name]) ?: fallback
    fun getBoolean(name: String): Boolean = toBool(get(name)) ?: throw JSONException("$name is not a boolean")
    fun optJSONObject(name: String): JSONObject? = map[name] as? JSONObject
    fun getJSONObject(name: String): JSONObject = get(name) as? JSONObject ?: throw JSONException("$name is not a JSONObject")
    fun optJSONArray(name: String): JSONArray? = map[name] as? JSONArray
    fun getJSONArray(name: String): JSONArray = get(name) as? JSONArray ?: throw JSONException("$name is not a JSONArray")

    override fun toString(): String = StringBuilder().also { write(it) }.toString()
    fun toString(indent: Int): String = toString()
    internal fun write(sb: StringBuilder) {
        sb.append('{'); var first = true
        for ((k, v) in map) { if (!first) sb.append(','); first = false; quote(k, sb); sb.append(':'); writeValue(v, sb) }
        sb.append('}')
    }
    override fun equals(other: Any?) = other is JSONObject && other.map == map
    override fun hashCode() = map.hashCode()

    companion object {
        /** JSON null değeri */
        val NULL: Any = object { override fun toString() = "null"; override fun equals(other: Any?) = other === this || other == null; override fun hashCode() = 0 }
        fun quote(s: String?): String = if (s == null) "\"\"" else StringBuilder().also { quote(s, it) }.toString()
        fun wrap(o: Any?): Any? = when (o) {
            null -> NULL
            is JSONObject, is JSONArray, NULL, is String, is Boolean, is Long, is Double -> o
            is Int -> o; is Short -> o.toInt(); is Byte -> o.toInt(); is Float -> o.toDouble()
            is Map<*, *> -> JSONObject(o)
            is Collection<*> -> JSONArray(o)
            is Array<*> -> JSONArray(o.toList())
            else -> o.toString()
        }
        fun numberToString(n: Number): String {
            val d = n.toDouble()
            if (n is Int || n is Long) return n.toString()
            if (d == d.toLong().toDouble() && kotlin.math.abs(d) < 9.0E15) return d.toLong().toString()
            return d.toString()
        }
    }
}

/** Tek bir JSON değeri okur (nesne, dizi, metin, sayı...) */
class JSONTokener(private val text: String) { fun nextValue(): Any = Parser(text).value() }

class JSONArray() {
    internal val list = ArrayList<Any>()
    constructor(text: String) : this() {
        val v = Parser(text).value()
        if (v !is JSONArray) throw JSONException("Not a JSON array")
        list.addAll(v.list)
    }
    constructor(c: Collection<*>) : this() { c.forEach { list.add(JSONObject.wrap(it)!!) } }

    fun length() = list.size
    fun put(value: Any?): JSONArray { list.add(JSONObject.wrap(value)!!); return this }
    fun put(value: Int) = put(value as Any?)
    fun put(value: Long) = put(value as Any?)
    fun put(value: Double) = put(value as Any?)
    fun put(value: Boolean) = put(value as Any?)
    fun put(index: Int, value: Any?): JSONArray { val w = JSONObject.wrap(value)!!; while (list.size <= index) list.add(JSONObject.NULL); list[index] = w; return this }
    fun remove(index: Int): Any? = if (index in list.indices) list.removeAt(index) else null
    fun opt(i: Int): Any? = list.getOrNull(i)
    fun get(i: Int): Any = list.getOrNull(i) ?: throw JSONException("Index $i out of range [0..${list.size})")
    fun isNull(i: Int) = opt(i).let { it == null || it === JSONObject.NULL }
    fun getString(i: Int): String = str(get(i))
    fun optString(i: Int) = optString(i, "")
    fun optString(i: Int, fallback: String): String = opt(i)?.let { str(it) } ?: fallback
    fun getInt(i: Int): Int = toInt(get(i)) ?: throw JSONException("not an int")
    fun optInt(i: Int, fallback: Int = 0): Int = toInt(opt(i)) ?: fallback
    fun getLong(i: Int): Long = get(i).let { if (it is Long) it else toDouble(it)?.toLong() ?: throw JSONException("not a long") }
    fun optLong(i: Int, fallback: Long = 0L): Long = opt(i).let { if (it is Long) it else toDouble(it)?.toLong() ?: fallback }
    fun getDouble(i: Int): Double = toDouble(get(i)) ?: throw JSONException("not a number")
    fun optDouble(i: Int, fallback: Double = Double.NaN): Double = toDouble(opt(i)) ?: fallback
    fun getBoolean(i: Int): Boolean = toBool(get(i)) ?: throw JSONException("not a boolean")
    fun optBoolean(i: Int, fallback: Boolean = false): Boolean = toBool(opt(i)) ?: fallback
    fun getJSONObject(i: Int): JSONObject = get(i) as? JSONObject ?: throw JSONException("not a JSONObject")
    fun optJSONObject(i: Int): JSONObject? = opt(i) as? JSONObject
    fun getJSONArray(i: Int): JSONArray = get(i) as? JSONArray ?: throw JSONException("not a JSONArray")
    fun optJSONArray(i: Int): JSONArray? = opt(i) as? JSONArray

    override fun toString(): String = StringBuilder().also { write(it) }.toString()
    fun toString(indent: Int): String = toString()
    internal fun write(sb: StringBuilder) {
        sb.append('['); list.forEachIndexed { i, v -> if (i > 0) sb.append(','); writeValue(v, sb) }; sb.append(']')
    }
    override fun equals(other: Any?) = other is JSONArray && other.list == list
    override fun hashCode() = list.hashCode()
}

// ---- yardımcılar (Android'deki org.json JSON sınıfının karşılığı) ----

private fun str(v: Any): String = when (v) {
    is String -> v
    is Double, is Float -> JSONObject.numberToString(v as Number)
    else -> v.toString()
}
private fun toDouble(v: Any?): Double? = when (v) {
    is Number -> v.toDouble()
    is String -> v.trim().toDoubleOrNull()
    else -> null
}
/** Android gibi: Long taşarsa sarar (intValue), Double kesilir */
private fun toInt(v: Any?): Int? = when (v) {
    is Int -> v; is Long -> v.toInt()
    is Number -> v.toDouble().toInt()
    is String -> v.trim().toDoubleOrNull()?.toInt()
    else -> null
}
private fun toBool(v: Any?): Boolean? = when (v) {
    is Boolean -> v
    is String -> when (v.lowercase()) { "true" -> true; "false" -> false; else -> null }
    else -> null
}

private fun writeValue(v: Any, sb: StringBuilder) {
    when (v) {
        is JSONObject -> v.write(sb)
        is JSONArray -> v.write(sb)
        is String -> quote(v, sb)
        is Number -> sb.append(JSONObject.numberToString(v))
        is Boolean -> sb.append(v)
        else -> if (v === JSONObject.NULL) sb.append("null") else quote(v.toString(), sb)
    }
}

/** Android'deki gibi: " \ / ve kontrol karakterleri kaçışlı; diğer karakterler olduğu gibi */
private fun quote(s: String, sb: StringBuilder) {
    sb.append('"')
    for (ch in s) {
        when (ch) {
            '"' -> sb.append("\\\""); '\\' -> sb.append("\\\\"); '/' -> sb.append("\\/")
            '\t' -> sb.append("\\t"); '\b' -> sb.append("\\b"); '\n' -> sb.append("\\n"); '\r' -> sb.append("\\r"); '\u000C' -> sb.append("\\f")
            else -> if (ch.code < 0x20) { sb.append("\\u"); sb.append(ch.code.toString(16).padStart(4, '0')) } else sb.append(ch)
        }
    }
    sb.append('"')
}

private class Parser(private val s: String) {
    private var i = 0
    private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
    private fun err(m: String): Nothing = throw JSONException("$m at character $i")
    fun value(): Any {
        ws(); if (i >= s.length) err("End of input")
        return when (val c = s[i]) {
            '{' -> obj(); '[' -> arr(); '"', '\'' -> string(c)
            else -> literal()
        }
    }
    private fun obj(): JSONObject {
        val o = JSONObject(); i++; ws()
        if (i < s.length && s[i] == '}') { i++; return o }
        while (true) {
            ws()
            val k = when (val c = s.getOrNull(i)) { '"', '\'' -> string(c); null -> err("Unterminated object"); else -> literal().toString() }
            ws(); if (s.getOrNull(i) != ':') err("Expected ':'"); i++
            o.map[k] = value(); ws()
            when (s.getOrNull(i)) { ',' -> i++; '}' -> { i++; return o }; else -> err("Unterminated object") }
        }
    }
    private fun arr(): JSONArray {
        val a = JSONArray(); i++; ws()
        if (i < s.length && s[i] == ']') { i++; return a }
        while (true) {
            a.list.add(value()); ws()
            when (s.getOrNull(i)) { ',' -> i++; ']' -> { i++; return a }; else -> err("Unterminated array") }
        }
    }
    private fun string(q: Char): String {
        i++; val sb = StringBuilder()
        while (true) {
            if (i >= s.length) err("Unterminated string")
            val c = s[i++]
            when {
                c == q -> return sb.toString()
                c == '\\' -> {
                    when (val e = s.getOrNull(i++) ?: err("Unterminated escape")) {
                        'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r'); 'b' -> sb.append('\b'); 'f' -> sb.append('\u000C')
                        'u' -> { if (i + 4 > s.length) err("Bad escape"); sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                        else -> sb.append(e)
                    }
                }
                else -> sb.append(c)
            }
        }
    }
    private fun literal(): Any {
        val st = i
        while (i < s.length && s[i] !in ",:]}/\\\"[{;=# \t\n\r") i++
        val t = s.substring(st, i)
        if (t.isEmpty()) err("Expected literal value")
        when (t.lowercase()) { "null" -> return JSONObject.NULL; "true" -> return true; "false" -> return false }
        if (t[0].isDigit() || t[0] == '-' || t[0] == '.') {
            if (t.none { it == '.' || it == 'e' || it == 'E' }) t.toLongOrNull()?.let { l -> return if (l in Int.MIN_VALUE..Int.MAX_VALUE) l.toInt() else l }
            t.toDoubleOrNull()?.let { return it }
        }
        return t
    }
}
