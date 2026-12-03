package com.cepatolyesi.app

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Basit Excel (.xlsx) yazıcı: her sayfa başlık satırı + satırlar; hücre metin ya da sayı */
object Xlsx {
    class Sheet(val name: String, val header: List<String>, val rows: List<List<Any?>>)

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .filter { it == '\t' || it == '\n' || it == '\r' || it >= ' ' }

    fun col(i: Int): String {
        var n = i + 1; var s = ""
        while (n > 0) { val m = (n - 1) % 26; s = ('A' + m) + s; n = (n - 1) / 26 }
        return s
    }

    private fun cell(ref: String, v: Any?, header: Boolean = false): String = when (v) {
        null -> ""
        is Number -> if (v.toDouble().isFinite()) "<c r=\"$ref\" s=\"2\"><v>$v</v></c>" else ""
        else -> v.toString().let { t ->
            if (t.isEmpty()) "" else "<c r=\"$ref\" t=\"inlineStr\"${if (header) " s=\"1\"" else ""}><is><t xml:space=\"preserve\">${esc(t)}</t></is></c>"
        }
    }

    private fun sheetXml(s: Sheet): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n")
        append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
        append("<cols>")
        s.header.indices.forEach { i ->
            val longest = (listOf(s.header[i]) + s.rows.map { r -> r.getOrNull(i)?.toString().orEmpty() }).maxOf { it.length }
            append("<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"${longest.coerceIn(8, 40) + 2}\" customWidth=\"1\"/>")
        }
        append("</cols><sheetData>")
        append("<row r=\"1\">"); s.header.forEachIndexed { i, h -> append(cell("${col(i)}1", h, header = true)) }; append("</row>")
        s.rows.forEachIndexed { k, r ->
            val n = k + 2
            append("<row r=\"$n\">"); r.forEachIndexed { i, v -> append(cell("${col(i)}$n", v)) }; append("</row>")
        }
        append("</sheetData>")
        if (s.rows.isNotEmpty()) append("<autoFilter ref=\"A1:${col(s.header.size - 1)}${s.rows.size + 1}\"/>")
        append("</worksheet>")
    }

    private const val HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
    private const val PKG_REL = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val DOC_REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    private const val CT = "application/vnd.openxmlformats-officedocument.spreadsheetml"

    fun write(sheets: List<Sheet>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            fun put(name: String, text: String) { z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", HEAD + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"$CT.sheet.main+xml\"/>" +
                "<Override PartName=\"/xl/styles.xml\" ContentType=\"$CT.styles+xml\"/>" +
                sheets.indices.joinToString("") { "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"$CT.worksheet+xml\"/>" } +
                "</Types>")
            put("_rels/.rels", HEAD + "<Relationships xmlns=\"$PKG_REL\">" +
                "<Relationship Id=\"rId1\" Type=\"$DOC_REL/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")
            val names = sheets.map { esc(it.name.take(31)) }
            val filters = sheets.mapIndexedNotNull { i, s ->
                if (s.rows.isEmpty()) null
                else "<definedName name=\"_xlnm._FilterDatabase\" localSheetId=\"$i\" hidden=\"1\">'${names[i]}'!\$A\$1:\$${col(s.header.size - 1)}\$${s.rows.size + 1}</definedName>"
            }
            put("xl/workbook.xml", HEAD + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"$DOC_REL\"><sheets>" +
                names.mapIndexed { i, n -> "<sheet name=\"$n\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("") + "</sheets>" +
                (if (filters.isEmpty()) "" else "<definedNames>${filters.joinToString("")}</definedNames>") + "</workbook>")
            put("xl/_rels/workbook.xml.rels", HEAD + "<Relationships xmlns=\"$PKG_REL\">" +
                sheets.indices.joinToString("") { "<Relationship Id=\"rId${it + 1}\" Type=\"$DOC_REL/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>" } +
                "<Relationship Id=\"rId${sheets.size + 1}\" Type=\"$DOC_REL/styles\" Target=\"styles.xml\"/></Relationships>")
            // Stil 0 normal, 1 kalın başlık (açık zemin), 2 sayı (#.##0,##)
            put("xl/styles.xml", HEAD + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.##\"/></numFmts>" +
                "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font><font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
                "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill>" +
                "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFF3EBDD\"/></patternFill></fill></fills>" +
                "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
                "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
                "<cellXfs count=\"3\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
                "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>" +
                "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/></cellXfs>" +
                "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles></styleSheet>")
            sheets.forEachIndexed { i, s -> put("xl/worksheets/sheet${i + 1}.xml", sheetXml(s)) }
        }
        return out.toByteArray()
    }

    /** Bütün kayıtlar: tamirler, kasa, stok, telefonlar, cari hesap */
    fun export(st: Store, showTech: Boolean = true, showSales: Boolean = true): ByteArray {
        val sheets = mutableListOf<Sheet>()
        if (showTech) sheets += Sheet("Tamirler",
            listOf("Kayıt no", "Tarih", "Müşteri", "Telefon", "Model", "IMEI", "Arıza", "Durum", "Ücret", "Ön ödeme", "Parça maliyeti", "Değişen parçalar", "Teslim tarihi", "Garanti (ay)", "Kaydeden", "Teknisyen", "Dış servis", "Dış servis ücreti"),
            st.repairs.sortedByDescending { it.date }.map { r ->
                listOf(r.id.takeLast(6).uppercase(), dfmt(r.date), r.name, r.phone, r.model, r.imei, r.issue.replace("\n", " "), r.stName, r.price, r.deposit,
                    r.cost + r.parts.sumOf { it.cost * it.qty }, r.changed.joinToString(", "), dfmt(r.doneDate), r.warranty.takeIf { it > 0 }, r.by,
                    st.techName(r.tech), r.svcName, r.svcCost.takeIf { it > 0 })
            })
        sheets += Sheet("Kasa", listOf("Tarih", "Tür", "Kategori", "Tutar", "Açıklama"),
            st.tx.sortedByDescending { it.date }.map { t -> listOf(dfmt(t.date), if (t.type == "in") "Gelir" else "Gider", t.cat, if (t.type == "in") t.amt else -t.amt, t.note) })
        sheets += Sheet("Stok", listOf("Ad", "Tür", "Adet", "Alış fiyatı", "Satış fiyatı", "Stok değeri", "En az", "Barkod", "Not"),
            st.stock.sortedBy { it.name }.map { s ->
                listOf(s.name, if (s.kind == STOCK_SALE) "Satılık ürün" else "Parça", s.qty, s.cost, s.price.takeIf { it > 0 }, s.cost * s.qty, s.min.takeIf { it > 0 }, s.barcode, s.note)
            })
        if (showSales) sheets += Sheet("Telefonlar",
            listOf("Model", "IMEI", "Özellikler", "Durumu", "Alış tarihi", "Alış fiyatı", "Satan", "Satanın telefonu", "Satıldı", "Satış tarihi", "Satış fiyatı", "Kâr", "Alan"),
            st.phones.sortedByDescending { it.buyDate }.map { p ->
                listOf(p.model, p.imei, p.specs, p.condition, dfmt(p.buyDate), p.buyPrice, p.seller, p.sellerPhone, if (p.sold) "Evet" else "Hayır",
                    dfmt(p.saleDate), p.salePrice.takeIf { p.sold }, p.profit.takeIf { p.sold }, p.buyer)
            })
        if (st.cari.isNotEmpty()) sheets += Sheet("Cari hesap", listOf("Ad", "Tür", "Telefon", "Bakiye", "Not"),
            st.cari.sortedBy { it.name }.map { c -> listOf(c.name, if (c.kind == CARI_CUSTOMER) "Veresiye müşteri" else "Toptancı", c.phone, st.balance(c.id), c.note) })
        return write(sheets)
    }
}
