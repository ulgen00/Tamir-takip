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
        val line = p.inputStream.bufferedReader().readLine()
        check(line?.startsWith("hazır") == true) { "Sunucu açılmadı: $line" }
        "http://127.0.0.1:$port"
    }
    private var n = 0
    /** Her testte farklı kullanıcı adı */
    fun user(prefix: String) = "$prefix${System.nanoTime() % 100000}${n++}"
    @Suppress("unused") private val keep = TimeUnit.SECONDS
}
