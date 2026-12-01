import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** iPhone'daki barkod/QR kodlayıcı: Code 128 zxing ile bit bit aynı, QR zxing okuyucusuyla doğru okunur */
class BarcodeTest {
    private val samples = listOf("UQSOVG", "356015063215477", "R1", "0532 123 45 67", "A", "12", "123", "1234", "12345", "ABC123456", "123456ABC", "a1b2c3",
        "ÇIKIŞ-1/2", "https://cep-atolyesi-api.hvt8b9y5zt.workers.dev/gizlilik", "000000000000", "X0123456789", "tamir#42 (deneme)")
    @Test fun code128SameAsZxing() {
        val r = java.util.Random(3)
        val all = samples.filter { it.all { c -> c.code < 128 } } + List(400) { val n = 1 + r.nextInt(24); String(CharArray(n) { if (r.nextInt(3) == 0) ('A' + r.nextInt(26)) else ('0' + r.nextInt(10)) }) } +
            List(100) { val n = 1 + r.nextInt(20); String(CharArray(n) { (32 + r.nextInt(95)).toChar() }) }
        for (s in all) {
            val a = com.google.zxing.oned.Code128Writer().encode(s, com.google.zxing.BarcodeFormat.CODE_128, 0, 0)
            val b = esdeger.zxing.oned.Code128Writer().encode(s, esdeger.zxing.BarcodeFormat.CODE_128, 0, 0)
            assertEquals(s, a.width, b.width)
            assertEquals(s, (0 until a.width).map { a.get(it, 0) }, (0 until b.width).map { b.get(it, 0) })
        }
    }
    @Test fun qrDecodes() {
        val r = java.util.Random(5)
        val all = samples + List(60) { val n = 1 + r.nextInt(600); String(CharArray(n) { (32 + r.nextInt(95)).toChar() }) } +
            List(20) { val n = 1 + r.nextInt(80); String(CharArray(n) { "abcçğıöşüABCÇĞİÖŞÜ0123 -/".random(kotlin.random.Random(r.nextLong())) }) }
        for (s in all) {
            val m = esdeger.zxing.qrcode.QRCodeWriter().encode(s, esdeger.zxing.BarcodeFormat.QR_CODE, 0, 0, mapOf(esdeger.zxing.EncodeHintType.MARGIN to 4))
            val scale = 4
            val img = java.awt.image.BufferedImage(m.width * scale, m.height * scale, java.awt.image.BufferedImage.TYPE_INT_RGB)
            for (y in 0 until img.height) for (x in 0 until img.width) img.setRGB(x, y, if (m.get(x / scale, y / scale)) 0 else 0xFFFFFF)
            val bmp = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(com.google.zxing.client.j2se.BufferedImageLuminanceSource(img)))
            val text = com.google.zxing.qrcode.QRCodeReader().decode(bmp, mapOf(com.google.zxing.DecodeHintType.PURE_BARCODE to true)).text
            assertEquals("uzunluk ${s.length}", s, text)
        }
        // zxing gibi boyutlandırma: 120x120 içine tam katla, ortada
        val a = com.google.zxing.qrcode.QRCodeWriter().encode("UQSOVG", com.google.zxing.BarcodeFormat.QR_CODE, 120, 120, mapOf(com.google.zxing.EncodeHintType.MARGIN to 0))
        val b = esdeger.zxing.qrcode.QRCodeWriter().encode("UQSOVG", esdeger.zxing.BarcodeFormat.QR_CODE, 120, 120, mapOf(esdeger.zxing.EncodeHintType.MARGIN to 0))
        assertEquals(a.width, b.width); assertEquals(a.height, b.height)
        fun bbox(get: (Int, Int) -> Boolean, w: Int) = (0 until w).filter { x -> (0 until w).any { y -> get(x, y) } }.let { it.first() to it.last() }
        assertEquals(bbox(a::get, a.width), bbox(b::get, b.width))
        assertTrue(true)
    }
}
