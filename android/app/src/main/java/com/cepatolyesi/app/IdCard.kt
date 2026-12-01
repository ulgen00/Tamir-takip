package com.cepatolyesi.app

/**
 * TC kimlik kartını kameradaki yazılardan tanıma (yazıyı ML Kit okur; buradaki mantık her platformda aynı).
 * Ön yüz: "KİMLİK KARTI / IDENTITY CARD" ya da "T.C. KİMLİK NO" yazısı ve geçerli bir TC kimlik numarası.
 * Arka yüz: makinede okunur bölge (MRZ): "I<TUR…" ve "<<" dolu satırlar.
 */
object IdCard {
    enum class Side { FRONT, BACK }

    /** Büyük harf, Türkçe harfler sadeleşmiş (yazı tanıma noktaları bazen kaçırır) */
    fun norm(s: String): String = s.uppercase(java.util.Locale("tr", "TR")).map {
        when (it) { 'İ' -> 'I'; 'Ş' -> 'S'; 'Ğ' -> 'G'; 'Ü' -> 'U'; 'Ö' -> 'O'; 'Ç' -> 'C'; else -> it }
    }.joinToString("")

    /** TC kimlik numarası denetimi (11 hane, ilk hane 0 değil, iki denetim hanesi) */
    fun validTc(t: String): Boolean {
        if (t.length != 11 || !t.all(Char::isDigit) || t[0] == '0') return false
        val d = t.map { it - '0' }
        val d10 = ((d[0] + d[2] + d[4] + d[6] + d[8]) * 7 - (d[1] + d[3] + d[5] + d[7])).mod(10)
        return d10 == d[9] && (d.take(10).sum() % 10) == d[10]
    }

    fun tcIn(text: String): String? = Regex("(?<!\\d)\\d{11}(?!\\d)").findAll(text.replace(" ", "")).map { it.value }.firstOrNull(::validTc)

    private fun mrzLines(text: String) = text.lines().map { it.replace(" ", "").uppercase() }.filter { it.count { c -> c == '<' } >= 3 && it.length >= 15 }

    fun side(text: String): Side? {
        val n = norm(text)
        val mrz = mrzLines(text)
        if (mrz.any { it.startsWith("I<TUR") || it.startsWith("ID<TUR") || it.startsWith("IDTUR") || it.startsWith("I<TR") } || mrz.size >= 2) return Side.BACK
        val title = listOf("KIMLIK KARTI", "IDENTITY CARD", "KIMLIK NO", "IDENTITY NO", "NUFUS CUZDANI", "CUMHURIYETI").any { it in n }
        if (title && tcIn(text) != null) return Side.FRONT
        return null
    }

    /** Kimlikten okunanlar: TC no ve ad soyad (bulunamazsa boş) */
    data class Info(val tc: String = "", val name: String = "")

    fun read(text: String): Info {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val tc = tcIn(text) ?: ""
        // Ön yüz: "Soyadı / Surname" ve "Adı / Given Name(s)" başlıklarının altındaki satırlar
        fun after(key: (String) -> Boolean): String {
            val i = lines.indexOfFirst { key(norm(it)) }
            if (i < 0) return ""
            return lines.drop(i + 1).firstOrNull { l -> val n = norm(l); n.any(Char::isLetter) && n.none(Char::isDigit) && "/" !in l && n.length >= 2 }?.trim() ?: ""
        }
        val sur = after { "SOYADI" in it || "SURNAME" in it }
        val giv = after { it.startsWith("ADI") || "GIVEN NAME" in it }
        var name = listOf(giv, sur).filter { it.isNotBlank() }.joinToString(" ")
        // Arka yüz: MRZ'nin son satırı SOYAD<<AD<IKINCI
        if (name.isBlank()) mrzLines(text).lastOrNull { Regex("^[A-Z]+<<[A-Z<]+$").matches(it) }?.let { l ->
            val (s, g) = l.split("<<", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            name = (g.split('<').filter { it.isNotBlank() } + s.split('<').filter { it.isNotBlank() }).joinToString(" ")
        }
        val tr = java.util.Locale("tr", "TR")
        name = name.split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" ") { w -> w.lowercase(tr).replaceFirstChar { it.titlecase(tr) } }
        return Info(tc, name)
    }
}
