package com.cepatolyesi.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Sahte Google Drive sunucusu: Drive v3'ün uygulamanın kullandığı uçlarını taklit eder
 * (about, dosya listeleme/arama, klasör oluşturma, multipart yükleme/güncelleme, silme, indirme).
 */
class FakeDrive {
    data class F(val id: String, var name: String, val mime: String, val parent: String?, var content: ByteArray, val created: String)
    val files = mutableListOf<F>()
    var seq = 0
    private val server = MockWebServer()
    val base: String get() = server.url("/").toString().removeSuffix("/")

    init {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(req: RecordedRequest): MockResponse = synchronized(this@FakeDrive) { handle(req) }
        }
        server.start()
    }

    private fun handle(req: RecordedRequest): MockResponse {
        val method = req.getHeader("X-HTTP-Method-Override") ?: req.method!!
        val url = req.requestUrl!!
        val path = url.encodedPath
        val body = req.body.readByteArray()
        fun send(code: Int, s: String) = MockResponse().setResponseCode(code).setBody(s)
        if (req.getHeader("Authorization") != "Bearer tok") return send(401, """{"error":"yetkisiz"}""")
        fun js(f: F) = JSONObject().put("id", f.id).put("name", f.name).put("createdTime", f.created).put("size", f.content.size.toString())
        fun multipart(): Pair<JSONObject, ByteArray> {
            val boundary = req.getHeader("Content-Type")!!.substringAfter("boundary=")
            val text = String(body, Charsets.ISO_8859_1)
            val parts = text.split("--$boundary").filter { it.contains("\r\n\r\n") }
            val meta = JSONObject(String(parts[0].substringAfter("\r\n\r\n").removeSuffix("\r\n").toByteArray(Charsets.ISO_8859_1), Charsets.UTF_8))
            val content = parts[1].substringAfter("\r\n\r\n").removeSuffix("\r\n").toByteArray(Charsets.ISO_8859_1)
            return meta to content
        }
        return when {
            method == "GET" && path == "/drive/v3/about" -> send(200, """{"user":{"emailAddress":"dukkan@gmail.com"}}""")
            method == "GET" && path == "/drive/v3/files" -> {
                val q = url.queryParameter("q").orEmpty()
                val list = if (q.contains("vnd.google-apps.folder")) files.filter { it.mime.endsWith("folder") && q.contains("name='${it.name}'") }
                    else { val parent = Regex("'([^']+)' in parents").find(q)!!.groupValues[1]; files.filter { it.parent == parent }.sortedByDescending { it.created } }
                send(200, JSONObject().put("files", JSONArray(list.map { js(it) })).toString())
            }
            method == "POST" && path == "/drive/v3/files" -> {
                val m = JSONObject(String(body)); val f = F("d${++seq}", m.getString("name"), m.getString("mimeType"), null, ByteArray(0), "2026-01-01T00:00:%02d.000Z".format(seq))
                files += f; send(200, JSONObject().put("id", f.id).toString())
            }
            method == "POST" && path == "/upload/drive/v3/files" -> {
                val (meta, content) = multipart()
                val f = F("d${++seq}", meta.getString("name"), "application/json", meta.getJSONArray("parents").getString(0), content, "2026-01-01T%02d:%02d:00.000Z".format(seq / 60, seq % 60))
                files += f; send(200, JSONObject().put("id", f.id).toString())
            }
            method == "PATCH" && path.startsWith("/upload/drive/v3/files/") -> {
                val f = files.first { it.id == path.substringAfterLast("/") }; val (meta, content) = multipart()
                f.name = meta.getString("name"); f.content = content; send(200, JSONObject().put("id", f.id).toString())
            }
            method == "DELETE" && path.startsWith("/drive/v3/files/") -> { files.removeAll { it.id == path.substringAfterLast("/") }; MockResponse().setResponseCode(204) }
            method == "GET" && path.startsWith("/drive/v3/files/") && url.queryParameter("alt") == "media" ->
                MockResponse().setResponseCode(200).setBody(okio.Buffer().write(files.first { it.id == path.substringAfterLast("/") }.content))
            else -> send(404, """{"error":"yok: $method $path"}""")
        }
    }
    fun client(token: String = "tok") = DriveClient(token, "$base/drive/v3", "$base/upload/drive/v3")
    fun stop() = server.shutdown()
}

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class DriveTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private lateinit var drive: FakeDrive

    @Before fun setUp() {
        drive = FakeDrive()
        DriveBackup.clientFactory = { drive.client(it) }
        DriveBackup.tokenOverride = { "tok" }
    }
    @After fun tearDown() { drive.stop(); DriveBackup.clientFactory = { DriveClient(it) }; DriveBackup.tokenOverride = null }

    @Test fun clientOperations() {
        val c = drive.client()
        assertEquals("dukkan@gmail.com", c.email())
        val folder = c.folderId(); assertEquals(folder, c.folderId())            // ikinci kez yeni klasör açmaz
        assertEquals(1, drive.files.count { it.mime.endsWith("folder") })
        c.uploadOrUpdate(folder, "a.json", "{\"x\":1}".toByteArray())
        c.uploadOrUpdate(folder, "a.json", "{\"x\":2, \"ş\":\"ğüİ\"}".toByteArray())      // aynı ad: güncellenir
        assertEquals(1, c.list(folder).size)
        assertEquals("{\"x\":2, \"ş\":\"ğüİ\"}", String(c.download(c.list(folder)[0].id), Charsets.UTF_8))
        repeat(34) { c.uploadOrUpdate(folder, "y$it.json", "{}".toByteArray()) }
        assertEquals(35, c.list(folder).size)
        assertEquals(5, c.prune(folder, 30)); assertEquals(30, c.list(folder).size)
        // Yetkisiz anahtar anlaşılır hataya çevrilir
        val e = runCatching { drive.client("yanlis").email() }.exceptionOrNull()!!
        assertTrue(DriveBackup.explain(e).contains("erişimi reddedildi"))
    }

    @Test fun workerBacksUpDaily() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val st = Store(File(ctx.filesDir, "tamir-defteri.json"))
        st.upsertRepair(Repair("r1", "2026-11-28", "Ali", "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null))
        DriveBackup.prefs(ctx).edit().putString("eposta", "dukkan@gmail.com").putBoolean("oto", true).apply()

        // Günlük görev kuruluyor: internet şartıyla, tekrarlayan
        DriveBackup.schedule(ctx, true)
        val info = WorkManager.getInstance(ctx).getWorkInfosForUniqueWork(DriveBackup.WORK).get().single()
        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertTrue(info.periodicityInfo!!.repeatIntervalMillis == 24 * 3600 * 1000L)
        assertEquals(androidx.work.NetworkType.CONNECTED, info.constraints.requiredNetworkType)

        // Görev çalışınca Drive'a o günün dosyası yüklenir
        val w = TestListenableWorkerBuilder<BackupWorker>(ctx).build()
        assertEquals(ListenableWorker.Result.success(), w.doWork())
        val up = drive.files.single { it.name == DriveClient.fileName(today()) }
        assertTrue(String(up.content).contains("iPhone 13"))
        assertTrue(DriveBackup.prefs(ctx).getLong("son", 0) > 0)
        // İkinci çalışma aynı dosyayı günceller
        w.doWork(); assertEquals(1, drive.files.count { it.name.startsWith("cep-atolyesi-yedek") })

        // İzin gerekiyorsa sessizce başarısız olmaz, kullanıcıya not bırakır
        DriveBackup.tokenOverride = { null }
        assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<BackupWorker>(ctx).build().doWork())
        assertTrue(DriveBackup.prefs(ctx).getString("durum", "")!!.contains("yeniden izin"))

        DriveBackup.schedule(ctx, false)
        assertTrue(WorkManager.getInstance(ctx).getWorkInfosForUniqueWork(DriveBackup.WORK).get().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test fun connectBackupRestoreInSettings() {
        val ctx = rule.activity.applicationContext
        WorkManagerTestInitHelper.initializeTestWorkManager(ctx)
        val vm = androidx.lifecycle.ViewModelProvider(rule.activity)[AppViewModel::class.java]
        rule.runOnUiThread {
            vm.updateNav(NavMode.DRAWER); vm.driveDisconnect(); vm.store.fromJson("{}")
            vm.store.upsertRepair(Repair("r1", "2026-11-28", "Ali", "05321234567", "iPhone 13", "Ekran", "", "", 1500.0, 0.0, 0, null))
        }
        rule.onNodeWithContentDescription("Seçenekler").performClick(); rule.onNodeWithText("Ayarlar").performClick()
        rule.onNodeWithText("Bağlı değil").performScrollTo().assertExists()
        rule.onNodeWithText("Google Drive yedekleme").performScrollTo().performClick(); rule.waitForIdle()
        captureScreenRoboImage("build/ekranlar/60-drive-bagli-degil.png")
        rule.onNodeWithText("Google hesabını bağla").performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Google hesabı bağlandı", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Tamam").performClick(); rule.waitForIdle()
        assertEquals("dukkan@gmail.com", vm.driveEmail)
        assertEquals(1, drive.files.count { it.name.startsWith("cep-atolyesi-yedek") })   // bağlanınca ilk yedek alındı
        rule.onNodeWithText("Hesap: dukkan@gmail.com").performScrollTo(); rule.waitForIdle()
        assertTrue("son yedek zamanı ekranda", vm.driveLast > 0)
        rule.onNodeWithText("Son yedek: henüz yok").assertDoesNotExist()
        captureScreenRoboImage("build/ekranlar/61-drive-bagli.png")

        // Telefondaki kayıtlar değişsin, sonra Drive'dan geri yüklensin
        rule.runOnUiThread { vm.store.deleteRepair("r1") }
        assertEquals(0, vm.store.repairs.size)
        rule.onNodeWithText("Drive’dan geri yükle").performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Hangi yedek yüklensin?")).fetchSemanticsNodes().isNotEmpty() }
        captureScreenRoboImage("build/ekranlar/62-drive-yedek-sec.png")
        rule.onNodeWithText(DriveClient.fileName(today()), substring = true).performClick()
        rule.onNodeWithText("Evet").performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Yedek yüklendi", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
        assertEquals(listOf("iPhone 13"), vm.store.repairs.map { it.model })
        rule.onNodeWithText("Tamam").performClick()

        // Hesabı kaldır
        rule.onNodeWithText("Hesabı kaldır").performScrollTo().performClick(); rule.waitForIdle()
        assertEquals(null, vm.driveEmail)
        rule.runOnUiThread { vm.store.fromJson("{}"); vm.store.save() }
    }
}
