import org.junit.Assert.assertEquals
import org.junit.Test

/** Tarih ve para biçimi karşılıkları Java'nın kendisiyle aynı sonucu vermeli */
class TimeTextTest {
    private val tr = java.util.Locale("tr", "TR")
    @Test fun numberFormat() {
        val a = java.text.NumberFormat.getNumberInstance(tr).apply { maximumFractionDigits = 2 }
        val b = esdeger.java.text.NumberFormat.getNumberInstance(esdeger.java.util.Locale("tr", "TR")).apply { maximumFractionDigits = 2 }
        val r = java.util.Random(7)
        val vals = listOf(0.0, -0.0, 1500.0, 12.5, -10250.0, 0.125, 0.135, 2.675, 1.005, 999999.995, 1234567.891, 0.1 + 0.2, 1e-7, 123456789012.0, -0.004, 7.0, 45.555) +
            List(3000) { (r.nextDouble() - 0.3) * Math.pow(10.0, r.nextInt(8).toDouble()) } + List(500) { r.nextInt(2_000_000) / 100.0 }
        for (v in vals) assertEquals("$v", a.format(v), b.format(v))
    }
    @Test fun dates() {
        for (s in listOf("2026-01-31", "2024-02-29", "2026-11-30", "2025-12-31")) {
            val a = java.time.LocalDate.parse(s); val b = esdeger.java.time.LocalDate.parse(s)
            for (m in 0L..14L) assertEquals(a.plusMonths(m).toString(), b.plusMonths(m).toString())
            assertEquals(a.atStartOfDay().toInstant(java.time.ZoneOffset.UTC).toEpochMilli(), b.atStartOfDay().toInstant(esdeger.java.time.ZoneOffset.UTC).toEpochMilli())
            val ms = a.atStartOfDay().toInstant(java.time.ZoneOffset.UTC).toEpochMilli() + 5 * 3600_000
            assertEquals(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString(),
                esdeger.java.time.Instant.ofEpochMilli(ms).atZone(esdeger.java.time.ZoneOffset.UTC).toLocalDate().toString())
            assertEquals(java.time.temporal.ChronoUnit.DAYS.between(a, java.time.LocalDate.parse("2026-12-25")),
                esdeger.java.time.temporal.ChronoUnit.DAYS.between(b, esdeger.java.time.LocalDate.parse("2026-12-25")))
        }
        var ya = java.time.YearMonth.parse("2026-11"); var yb = esdeger.java.time.YearMonth.parse("2026-11")
        repeat(30) {
            assertEquals(ya.toString(), yb.toString())
            for (st in listOf(java.time.format.TextStyle.FULL, java.time.format.TextStyle.SHORT, java.time.format.TextStyle.FULL_STANDALONE))
                assertEquals(ya.month.getDisplayName(st, tr), yb.month.getDisplayName(esdeger.java.time.format.TextStyle.valueOf(st.name), esdeger.java.util.Locale("tr", "TR")))
            ya = ya.minusMonths(1); yb = yb.minusMonths(1)
        }
        assertEquals(java.time.YearMonth.parse("2026-11").plusMonths(14).toString(), esdeger.java.time.YearMonth.parse("2026-11").plusMonths(14).toString())
        val t = 1764500000000L
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Istanbul"))
        assertEquals(java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", tr).format(java.util.Date(t)),
            esdeger.java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", esdeger.java.util.Locale("tr", "TR")).format(esdeger.java.util.Date(t)))
    }
}
