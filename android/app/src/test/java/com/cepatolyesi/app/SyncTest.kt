package com.cepatolyesi.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.coroutines.EmptyCoroutineContext

/** İki telefon gibi iki kayıt deposu, gerçek sunucu koduyla eşitlenir */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SyncTest {
    private val api = Api(TestServer.base)
    private fun device(): Pair<Store, SyncEngine> {
        val s = Store(null)
        return s to SyncEngine(s, File.createTempFile("esitleme", ".json").also { it.delete() }, EmptyCoroutineContext)
    }
    private fun repair(id: String, name: String) = Repair(id, "2026-11-28", name, "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null)

    @Test fun twoDevices() = runBlocking {
        val owner = TestServer.owner("Test İşletme")
        val staff = TestServer.staff(owner)
        assertEquals(owner.shopId, staff.shopId); assertEquals("staff", staff.role)

        val (a, ea) = device(); val (b, eb) = device()
        ea.bind(owner.shopId); eb.bind(staff.shopId)
        // A: tamir, kasa, telefon, stok (parça takılınca stok düşer)
        a.addStock(StockItem("s1", STOCK_PART, "iPhone 13 ekran", 5, 900.0), toCash = false)
        a.upsertRepair(repair("r1", "Ali").copy(parts = listOf(UsedPart("s1", "iPhone 13 ekran", 1, 900.0))))
        a.upsertTx(Tx("t1", "in", 500.0, "Diğer gelir", "2026-11-28", "", ""))
        a.buyPhone(Phone("p1", "Galaxy S21", "", "", "İkinci el (İyi)", "2026-11-28", 7000.0, "Veli", "", "", "", null), toCash = true)
        assertEquals(4, a.stock.single().qty)
        assertTrue(ea.pending().isNotEmpty())
        ea.run(api, owner.token)
        assertEquals(0, ea.pending().size)

        // B indirir; stok bir kez daha düşmez
        eb.run(api, staff.token)
        assertEquals(a.repairs.toList(), b.repairs.toList()); assertEquals(a.phones.toList(), b.phones.toList())
        assertEquals(4, b.stock.single().qty); assertEquals(a.tx.toSet(), b.tx.toSet()); assertEquals(a.stockLog.toSet(), b.stockLog.toSet())
        assertEquals(0, eb.pending().size)

        // B değiştirir ve siler; A alır
        b.upsertRepair(b.repairs.single().copy(st = 1, name = "Ali Veli"))
        b.deleteTx("t1")
        eb.run(api, staff.token)
        val got = ea.run(api, owner.token)
        assertEquals(2, got)
        assertEquals("Ali Veli", a.repairs.single().name); assertEquals(1, a.repairs.single().st)
        assertTrue(a.tx.none { it.id == "t1" })
        assertEquals(0, ea.pending().size)
        ea.run(api, owner.token); assertEquals(0, ea.pending().size)   // gidip gelme yok
    }

    @Test fun offlineQueue() = runBlocking {
        val owner = TestServer.owner("Çevrimdışı")
        val (a, ea) = device(); ea.bind(owner.shopId)
        a.upsertRepair(repair("r1", "İnternetsiz"))
        // İnternet yok: hata, değişiklik telefonda bekler
        val dead = Api("http://127.0.0.1:1")
        val err = runCatching { ea.run(dead, owner.token) }.exceptionOrNull()
        assertTrue(err is ApiError && err.code == 0)
        assertEquals(1, ea.pending().size)
        a.upsertRepair(a.repairs.single().copy(issue = "Batarya"))
        assertEquals(1, ea.pending().size)
        // Bağlantı gelince gider
        ea.run(api, owner.token)
        assertEquals(0, ea.pending().size)
        val (b, eb) = device(); eb.bind(owner.shopId); eb.run(api, owner.token)
        assertEquals("Batarya", b.repairs.single().issue)
    }

    @Test fun bigUploadAndState() = runBlocking {
        val owner = TestServer.owner("Büyük")
        val stateFile = File.createTempFile("esitleme", ".json").also { it.delete() }
        val a = Store(null); val ea = SyncEngine(a, stateFile, EmptyCoroutineContext); ea.bind(owner.shopId)
        repeat(1000) { a.repairs.add(repair("r$it", "Müşteri $it")) }
        a.tac["35601506"] = "Samsung Galaxy Alpha"
        ea.run(api, owner.token)
        assertEquals(0, ea.pending().size)
        // Uygulama yeniden açıldı: eşitleme bilgisi dosyadan okunur, bir şey gönderilmez
        val again = SyncEngine(a, stateFile, EmptyCoroutineContext)
        assertEquals(0, again.pending().size); assertEquals(ea.since, again.since)
        // Yeni telefon hepsini parça parça indirir
        val (b, eb) = device(); eb.bind(owner.shopId); eb.run(api, owner.token)
        assertEquals(1000, b.repairs.size); assertEquals("Samsung Galaxy Alpha", b.tac["35601506"])
        // Başka işletmeye bağlanınca sıfırdan başlar
        again.bind("baska"); assertEquals(1001, again.pending().size); assertEquals(0L, again.since)
    }

    @Test fun wrongToken() = runBlocking {
        val (_, e) = device(); e.bind("x")
        val err = runCatching { e.run(api, "0".repeat(64)) }.exceptionOrNull()
        assertTrue(err is ApiError && err.code == 401)
        val bad = runCatching { api.login("yokboylebiri@ornek.com", "123456", "A") }.exceptionOrNull()
        assertEquals("E-posta ya da şifre hatalı.", bad?.message)
        // Doğrulanmamış hesap: giriş yerine doğrulama istenir
        val em = TestServer.email("dogrulanmamis"); api.register("D", em, "123456", "")
        val nv = runCatching { api.login(em, "123456", "A") }.exceptionOrNull() as ApiError
        assertEquals(403, nv.code); assertTrue(nv.needVerify)
    }
}
