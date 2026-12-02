package com.cepatolyesi.app

import java.io.File
import java.net.ServerSocket
import java.util.concurrent.TimeUnit

/** Gerçek sunucu kodunu (worker/api) bilgisayarda, bellekteki veritabanıyla çalıştırır. Testler boyunca bir kez açılır. */
object TestServer {
    val base: String by lazy {
        val port = ServerSocket(0).use { it.localPort }
        val script = listOf("../../worker/api/dev-server.mjs", "../worker/api/dev-server.mjs").map(::File).first { it.exists() }
        val p = ProcessBuilder("node", "--no-warnings", script.path, port.toString()).redirectErrorStream(true).start()
        Runtime.getRuntime().addShutdownHook(Thread { p.destroy() })
        val out = p.inputStream.bufferedReader()
        val line = out.readLine()
        check(line?.startsWith("hazır") == true) { "Sunucu açılmadı: $line" }
        // Sunucunun sonraki çıktısı (hata kayıtları) okunmazsa boru dolar ve sunucu donar: arka planda boşalt
        Thread { runCatching { while (out.readLine() != null) Unit } }.apply { isDaemon = true; start() }
        "http://127.0.0.1:$port"
    }
    private var n = 0
    /** Her testte farklı e-posta */
    fun email(prefix: String) = "$prefix${System.nanoTime() % 100000}${n++}@ornek.com"
    /** Sunucunun "gönderdiği" son kod (mail gerçekte gitmez) */
    fun code(email: String, purpose: String? = null): String =
        java.net.URL("$base/__kod?email=" + java.net.URLEncoder.encode(email, "UTF-8") + (purpose?.let { "&purpose=$it" } ?: "")).readText()
    /** Kayıt + e-posta doğrulama: hazır işletme sahibi hesabı */
    fun owner(shop: String, email: String = email("sahip"), password: String = "gizli123"): Account {
        val api = Api(base); api.register(shop, email, password, "")
        return api.verify(email, code(email, "verify"), "test")
    }
    /** Çalışan daveti ve davet koduyla şifre belirleme */
    fun staff(owner: Account, email: String = email("usta"), password: String = "usta1234"): Account {
        val api = Api(base); api.addUser(owner.token, email, "Usta")
        return api.reset(email, code(email, "invite"), password, "test")
    }
    @Suppress("unused") private val keep = TimeUnit.SECONDS
}
