package com.cepatolyesi.app

import java.time.LocalDate
import java.util.Locale

/**
 * Başka programlardan (Vanta vb.) telefon listesi aktarma: Excel (.xlsx) ya da CSV.
 * Sütunlar başlıklarından tanınır; tanınmayan sütunlar kaybolmasın diye nota "Başlık: değer" olarak yazılır.
 * Kasaya bir şey yazılmaz; kayıtlı IMEI'ler (ve dosyada ikinci kez geçenler) atlanır.
 */
object PhoneImport {
    private val TR = Locale("tr", "TR")

    data class Preview(
        val phones: List<Phone>,
        /** Zaten kayıtlı olduğu için atlanan IMEI'ler */
        val existing: Int,
        /** Dosyada ikinci kez geçen IMEI'ler */
        val repeated: Int,
        /** Ne model ne IMEI olan satırlar */
        val empty: Int,
        /** Tanınan sütunlar: "Cihaz Adı → Model, kondisyon, özellik" gibi */
        val columns: List<String>,
    )

    /** Dosya baytlarından tablo (xlsx'in ilk sayfası ya da CSV); okunamazsa null */
    fun table(bytes: ByteArray): List<List<String>>? = runCatching {
        if (bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            val files = unzipTexts(bytes) ?: return null
            val wbRels = files["xl/_rels/workbook.xml.rels"].orEmpty()
            val wb = files["xl/workbook.xml"].orEmpty()
            // İlk sayfanın dosyası: workbook.xml'deki ilk <sheet r:id> -> rels'teki Target
            val rid = Regex("<sheet\\b[^>]*\\br:id=\"([^\"]+)\"").find(wb)?.groupValues?.get(1)
            val target = rid?.let { r -> Regex("<Relationship\\b[^>]*>").findAll(wbRels).map { it.value }
                .firstOrNull { it.contains("Id=\"$r\"") }?.let { Regex("Target=\"([^\"]+)\"").find(it)?.groupValues?.get(1) } }
            val path = target?.let { if (it.startsWith("/")) it.drop(1) else "xl/" + it.removePrefix("./") }
            val sheet = path?.let { files[it] } ?: files.keys.filter { it.startsWith("xl/worksheets/sheet") }.minOrNull()?.let { files[it] } ?: return null
            xlsxRows(files["xl/sharedStrings.xml"], sheet)
        } else csvRows(bytes.decodeToString().removePrefix("\uFEFF"))
    }.getOrNull()

    private fun unxml(s: String) = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'")
        .replace(Regex("&#(x?)([0-9a-fA-F]+);")) { m -> m.groupValues[2].toIntOrNull(if (m.groupValues[1].isEmpty()) 10 else 16)?.let { Char(it).toString() } ?: m.value }
        .replace("&amp;", "&")

    private fun texts(xml: String) = Regex("<t\\b[^>]*>(.*?)</t>|<t\\b[^>]*/>", RegexOption.DOT_MATCHES_ALL).findAll(xml).joinToString("") { unxml(it.groupValues[1]) }

    private fun colIndex(ref: String): Int {
        var n = 0
        for (ch in ref) { if (!ch.isLetter()) break; n = n * 26 + (ch.uppercaseChar() - 'A' + 1) }
        return n - 1
    }

    /** Sayfa XML'inden satırlar (paylaşılan yazılar, satır içi yazılar ve sayılar) */
    fun xlsxRows(shared: String?, sheet: String): List<List<String>> {
        val strings = shared?.let { s -> Regex("<si\\b[^>]*>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(s).map { texts(it.groupValues[1]) }.toList() }.orEmpty()
        val rows = mutableListOf<List<String>>()
        for (row in Regex("<row\\b[^>]*?(?:/>|>(.*?)</row>)", RegexOption.DOT_MATCHES_ALL).findAll(sheet)) {
            val cells = HashMap<Int, String>()
            var next = 0
            for (c in Regex("<c\\b([^>]*?)(?:/>|>(.*?)</c>)", RegexOption.DOT_MATCHES_ALL).findAll(row.groupValues[1])) {
                val attrs = c.groupValues[1]; val body = c.groupValues[2]
                val i = Regex("\\br=\"([A-Z]+)\\d*\"").find(attrs)?.groupValues?.get(1)?.let { colIndex(it) } ?: next
                next = i + 1
                val t = Regex("\\bt=\"([^\"]+)\"").find(attrs)?.groupValues?.get(1)
                val v = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL).find(body)?.groupValues?.get(1)?.let { unxml(it) }
                cells[i] = when (t) {
                    "s" -> v?.toIntOrNull()?.let { strings.getOrNull(it) }.orEmpty()
                    "inlineStr" -> texts(body)
                    else -> v.orEmpty()
                }
            }
            val last = cells.keys.maxOrNull() ?: -1
            rows += (0..last).map { cells[it].orEmpty().trim() }
        }
        return rows
    }

    /** CSV: ayırıcı ; , ya da sekme (ilk satıra bakılır), tırnaklı alanlar desteklenir */
    fun csvRows(text: String): List<List<String>> {
        val first = text.lineSequence().firstOrNull().orEmpty()
        val sep = listOf(';', '\t', ',').maxByOrNull { s -> first.count { it == s } } ?: ';'
        val rows = mutableListOf<List<String>>(); var row = mutableListOf<String>(); val f = StringBuilder()
        var q = false; var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                q && ch == '"' && text.getOrNull(i + 1) == '"' -> { f.append('"'); i++ }
                ch == '"' -> q = !q
                !q && ch == sep -> { row += f.toString().trim(); f.clear() }
                !q && (ch == '\n' || ch == '\r') -> {
                    if (ch == '\r' && text.getOrNull(i + 1) == '\n') i++
                    row += f.toString().trim(); f.clear(); rows += row; row = mutableListOf()
                }
                else -> f.append(ch)
            }
            i++
        }
        if (f.isNotEmpty() || row.isNotEmpty()) { row += f.toString().trim(); rows += row }
        return rows.filter { r -> r.any { it.isNotEmpty() } }
    }

    private enum class Col { MODEL, BRAND, IMEI, SPEC, COND, BUY, ASK, DATE, SELLER, PHONE, NOTE, BARCODE, COUNT, OTHER }

    /** Başlık anahtarı: küçük harf, ı -> i ("IMEI" Türkçede "ımeı" olur), harf ve rakam dışı boşluk */
    private fun key(h: String) = h.lowercase(TR).replace('ı', 'i').replace(Regex("[^a-zçğiöşü0-9]+"), " ").trim()

    private fun kind(h: String): Col {
        val k = key(h)
        return when {
            k.isEmpty() -> Col.OTHER
            k.startsWith("imei") && !Regex("imei ?2").containsMatchIn(k) -> Col.IMEI
            k.contains("barkod") || k.startsWith("qr") -> Col.BARCODE
            k == "marka" -> Col.BRAND
            k.contains("cihaz") || k.contains("model") || k.contains("ürün") || k.contains("urun") || k == "telefon adi" -> Col.MODEL
            k.contains("kondisyon") || k.contains("kozmetik") -> Col.COND
            k == "durum" -> Col.COUNT
            k.contains("renk") || k.contains("hafiza") || k.contains("kapasite") || k.contains("özellik") || k.contains("depolama") || k == "gb" -> Col.SPEC
            (k.contains("aliş") || k.contains("alis") || k.contains("maliyet")) && (k.contains("fiyat") || k.contains("tutar") || k.contains("maliyet")) -> Col.BUY
            k.contains("satiş fiyat") || k.contains("satis fiyat") || k.contains("etiket fiyat") -> Col.ASK
            k.contains("tarih") -> Col.DATE
            k.contains("satici") || k.contains("tedarikci") || k.contains("tedarikçi") || k.contains("kimden") || k.contains("alinan kişi") -> Col.SELLER
            k.contains("gsm") || k.contains("cep") || k == "telefon" || k.contains("telefon no") -> Col.PHONE
            k.contains("not") || k.contains("açiklama") || k.contains("aciklama") -> Col.NOTE
            else -> Col.OTHER
        }
    }

    private fun empty(v: String) = v.isBlank() || v == "-" || v == "—"

    /** "03.12.2026", "3.12.2026 19:17", "2026-12-03" ya da Excel gün sayısı -> "2026-12-03" */
    fun date(v: String): String? {
        val t = v.trim()
        Regex("^(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(t)?.let { m -> return runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()).toString() }.getOrNull() }
        Regex("^(\\d{1,2})[./](\\d{1,2})[./](\\d{4})").find(t)?.let { m -> return runCatching { LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt()).toString() }.getOrNull() }
        t.toDoubleOrNull()?.takeIf { it in 20000.0..80000.0 }?.let { return LocalDate.of(1899, 12, 30).plusDays(it.toLong()).toString() }
        return null
    }

    /** Excel'in sayı olarak sakladığı IMEI ("3.52918112175705E14") -> rakamlar */
    private fun imeiText(v: String): String {
        val t = v.trim()
        if (Regex("^[0-9.]+[eE][+]?\\d+$").matches(t)) t.toDoubleOrNull()?.let { return it.toLong().toString() }
        return t.removeSuffix(".0").filter { it.isDigit() }
    }

    /** "Apple iPhone 11 (İkinci El, Green)" -> model, kondisyon, özellikler */
    fun splitName(name: String): Triple<String, String, List<String>> {
        val m = Regex("^(.*?)\\s*\\(([^()]*)\\)\\s*$").find(name.trim()) ?: return Triple(cleanModel(name), "", emptyList())
        var cond = ""; val specs = mutableListOf<String>()
        for (p in m.groupValues[2].split(",").map { it.trim() }.filter { it.isNotEmpty() }) {
            val n = normCond(p)
            if (cond.isEmpty() && (n == COND_NEW || n.startsWith(COND_USED))) cond = n else specs += p
        }
        return Triple(cleanModel(m.groupValues[1]), cond, specs)
    }

    /** "-Diğer Marka -Diğer Model" gibi yer tutucular boş sayılır (IMEI'den bulunur) */
    private fun cleanModel(s: String) = s.replace(Regex("(?i)-?\\s*diğer\\s+(marka|model)"), " ").replace(Regex("\\s+"), " ").trim()

    fun preview(rows: List<List<String>>, store: Store): Preview? {
        val hi = rows.take(30).indexOfFirst { r -> r.map { kind(it) }.let { k -> Col.IMEI in k || (Col.MODEL in k && r.count { it.isNotBlank() } >= 2) } }
        if (hi < 0) return null
        val head = rows[hi]; val kinds = head.map { kind(it) }
        val known = store.phones.map { it.imei }.filter { it.isNotEmpty() }.toHashSet()
        val seen = HashSet<String>()
        var existing = 0; var repeated = 0; var emptyRows = 0
        val out = mutableListOf<Phone>()
        for (r in rows.drop(hi + 1)) {
            fun all(c: Col) = kinds.indices.filter { kinds[it] == c }.map { r.getOrElse(it) { "" } }.filterNot { empty(it) }
            val name = all(Col.MODEL).firstOrNull().orEmpty()
            val (m0, condFromName, specsFromName) = splitName(name)
            val brand = all(Col.BRAND).firstOrNull().orEmpty()
            val model = if (brand.isEmpty() || m0.lowercase(TR).startsWith(brand.lowercase(TR))) m0 else "$brand $m0".trim()
            val imei = all(Col.IMEI).firstOrNull()?.let { imeiText(it) }.orEmpty()
            if (model.isEmpty() && imei.isEmpty()) { if (r.any { !empty(it) }) emptyRows++; continue }
            if (imei.isNotEmpty() && imei in known) { existing++; continue }
            if (imei.isNotEmpty() && !seen.add(imei)) { repeated++; continue }
            val notes = mutableListOf<String>()
            all(Col.NOTE).forEach { notes += it }
            all(Col.BARCODE).forEach { notes += "Barkod: $it" }
            // Tanınmayan sütunlar kaybolmasın (sayım raporundaki "Durum" sütunu hariç)
            kinds.indices.filter { kinds[it] == Col.OTHER || (kinds[it] == Col.IMEI && it != kinds.indexOf(Col.IMEI)) }.forEach { i ->
                val v = r.getOrElse(i) { "" }
                if (!empty(v)) notes += "${head[i].ifBlank { "Sütun ${i + 1}" }}: $v"
            }
            if (name.isNotEmpty() && m0 != name.trim()) notes += "Önceki programdaki adı: $name"
            out += Phone(
                id = uid(), model = model, imei = imei,
                specs = (specsFromName + all(Col.SPEC)).joinToString(", "),
                condition = all(Col.COND).firstOrNull()?.let { normCond(it) } ?: condFromName,
                buyDate = all(Col.DATE).firstNotNullOfOrNull { date(it) } ?: today(),
                buyPrice = all(Col.BUY).firstOrNull()?.let { parseAmount(it.replace("₺", "").replace("TL", "")) } ?: 0.0,
                seller = all(Col.SELLER).firstOrNull().orEmpty(), sellerPhone = all(Col.PHONE).firstOrNull()?.filter { it.isDigit() }.orEmpty(),
                sellerId = "", note = notes.joinToString("\n"), edv = null,
                askPrice = all(Col.ASK).firstOrNull()?.let { parseAmount(it.replace("₺", "").replace("TL", "")) } ?: 0.0,
            )
        }
        val names = mapOf(Col.MODEL to "model, kondisyon, özellik", Col.BRAND to "marka", Col.IMEI to "IMEI", Col.SPEC to "özellik", Col.COND to "kondisyon",
            Col.BUY to "alış fiyatı", Col.ASK to "etiket fiyatı", Col.DATE to "alış tarihi", Col.SELLER to "satan", Col.PHONE to "satanın telefonu",
            Col.NOTE to "not", Col.BARCODE to "not (barkod)", Col.COUNT to "alınmadı (sayım durumu)", Col.OTHER to "not")
        val cols = head.indices.filter { head[it].isNotBlank() }.map { "${head[it]} → ${names[kinds[it]]}" }
        return Preview(out, existing, repeated, emptyRows, cols)
    }
}
