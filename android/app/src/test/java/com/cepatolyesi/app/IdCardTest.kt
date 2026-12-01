package com.cepatolyesi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kimlik kartı yazısından ön/arka yüz tanıma, TC no ve ad okuma; e-Devlet uyarıları */
class IdCardTest {
    // Yazı tanımanın yeni kimlik kartında okuduğu metne benzer (satır satır)
    private val front = """
        TÜRKİYE CUMHURİYETİ KİMLİK KARTI
        REPUBLIC OF TÜRKİYE IDENTITY CARD
        T.C. Kimlik No / TR Identity No
        10000000146
        Soyadı / Surname
        ÖZTÜRK
        Adı / Given Name(s)
        AYŞE GÜL
        Doğum Tarihi / Date of Birth
        01.02.1990
        Seri No / Document No
        A12B34567
    """.trimIndent()
    private val back = """
        Anne Adı / Mother's Name
        FATMA
        I<TURA12B345673<10000000146<<<
        9002010F3201015TUR<<<<<<<<<<<6
        OZTURK<<AYSE<GUL<<<<<<<<<<<<<<
    """.trimIndent()

    @Test fun tcCheck() {
        assertTrue(IdCard.validTc("10000000146"))
        assertTrue(!IdCard.validTc("10000000147"))
        assertTrue(!IdCard.validTc("01234567890"))
    }

    @Test fun sides() {
        assertEquals(IdCard.Side.FRONT, IdCard.side(front))
        assertEquals(IdCard.Side.BACK, IdCard.side(back))
        // Kart dışı yazılar (fatura, ekran) tanınmaz; numara geçersizse ön yüz sayılmaz
        assertNull(IdCard.side("Fatura No 12345678901\nToplam 1.250 TL"))
        assertNull(IdCard.side("KİMLİK KARTI\n12345678901"))
        // Yazı tanıma Türkçe harfleri kaçırsa da tanınır
        assertEquals(IdCard.Side.FRONT, IdCard.side(front.replace("İ", "I").replace("Ü", "U")))
    }

    @Test fun readFrontAndBack() {
        assertEquals(IdCard.Info("10000000146", "Ayşe Gül Öztürk"), IdCard.read(front))
        assertEquals(IdCard.Info("10000000146", "Ayse Gul Ozturk"), IdCard.read(back))
    }

    @Test fun edvWarnings() {
        fun w(durum: String, sinif: String, kaynak: String = "") = Edv("1", durum, sinif, kaynak, "", "").warnings
        assertEquals(listOf("Çalıntı / kayıp bildirimi var"), w("KAYIP-ÇALINTI BİLDİRİMİ NEDENİYLE KAPATILMIŞTIR", "kapali"))
        assertEquals(listOf("Bir kararla haberleşmeye kapatılmış"), w("Mahkeme kararıyla haberleşmeye kapatılmıştır", "kapali"))
        assertEquals(listOf("Bir kararla haberleşmeye kapatılmış"), w("BTK KARARI İLE KAPATILMIŞTIR", "kapali"))
        assertEquals(listOf("Haberleşmeye kapatılmış"), w("Haberleşmeye kapalıdır", "kapali"))
        assertEquals(listOf("Yurt dışı kaydı (süresi dolunca kapanabilir)"), w("Yurt dışından getirilen cihaz olarak kayıtlıdır", "kayitli"))
        assertEquals(listOf("Yenilenmiş cihaz"), w("IMEI numarası kayıtlıdır", "kayitli", "YENİLENMİŞ CİHAZ"))
        assertEquals(listOf("Kaçak / klon cihaz kaydı"), w("Kaçak cihaz olarak kapatılmıştır", "kapali"))
        assertEquals(listOf("e-Devlet'te kayıtsız"), w("Kayıtlı değildir", "kayitsiz"))
        assertEquals(emptyList<String>(), w("IMEI NUMARASI KAYITLIDIR", "kayitli", "İthalat"))
    }
}
