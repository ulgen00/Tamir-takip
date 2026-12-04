import org.junit.Assert.assertArrayEquals
import org.junit.Test

/** Web panelinin deflate açıcısı, Java'nın sıkıştırdığı veriyi (her seviyede) aynen açar */
class InflateTest {
    @Test fun matchesJavaDeflater() {
        val r = java.util.Random(1)
        for (t in 0 until 30) {
            val n = r.nextInt(200000)
            val sb = StringBuilder()
            while (sb.length < n) sb.append(listOf("<row r=\"", "abc", "İşçi ğüş", "1234", "</c>", "\n")[r.nextInt(6)]).append(r.nextInt(if (t % 3 == 0) 1000000 else 50))
            val data = sb.toString().encodeToByteArray()
            for (lvl in listOf(0, 1, 6, 9)) {
                val d = java.util.zip.Deflater(lvl, true); d.setInput(data); d.finish()
                val buf = java.io.ByteArrayOutputStream(); val b = ByteArray(65536)
                while (!d.finished()) buf.write(b, 0, d.deflate(b))
                assertArrayEquals("deneme $t seviye $lvl", data, esdeger.zip.Inflate.raw(buf.toByteArray(), data.size))
            }
        }
    }
}
