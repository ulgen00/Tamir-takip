package com.cepatolyesi.app.cihaz

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Telefonla kablolu konuşan komut satırı araçları: iPhone için libimobiledevice (idevice*, irecovery, idevicerestore),
 * Android için Google'ın adb aracı. Windows paketinde uygulama klasöründeki "araclar" içinde gelir;
 * Mac/Linux'ta sistemde kuruluysa (PATH) kullanılır.
 */
object Araclar {
    val windows = System.getProperty("os.name").lowercase().contains("win")
    /** Paketteki araç klasörü: başlatıcının verdiği yol, yoksa jar'ın yanındaki "araclar" */
    val dir: File? by lazy {
        System.getProperty("cihazio.araclar")?.let(::File)?.takeIf { it.isDirectory }
            ?: runCatching { File(Araclar::class.java.protectionDomain.codeSource.location.toURI()).parentFile?.parentFile?.let { File(it, "araclar") } }.getOrNull()?.takeIf { it.isDirectory }
    }
    fun path(name: String): String {
        val exe = if (windows) "$name.exe" else name
        dir?.let { d -> listOf(File(d, exe), File(d, "platform-tools/$exe")).firstOrNull { it.isFile }?.let { return it.path } }
        return exe
    }
    fun has(name: String): Boolean = dir?.let { d -> File(d, if (windows) "$name.exe" else name).isFile || File(d, "platform-tools/" + (if (windows) "$name.exe" else name)).isFile } == true ||
        System.getenv("PATH").orEmpty().split(File.pathSeparator).any { File(it, if (windows) "$name.exe" else name).isFile }

    class Sonuc(val kod: Int, val cikti: String, val hata: String) { val ok get() = kod == 0 }

    /** Komutu çalıştırır, çıktısını döner (zaman aşımında süreç kapatılır) */
    fun run(name: String, vararg args: String, timeoutSec: Long = 30, env: Map<String, String> = emptyMap()): Sonuc = runCatching {
        val p = ProcessBuilder(listOf(path(name)) + args).apply { dir?.let { directory(it) }; environment().putAll(env) }.start()
        runCatching { p.outputStream.close() }   // araç bir şey sorarsa beklemesin
        val out = StringBuilder(); val err = StringBuilder()
        val t1 = Thread { p.inputStream.bufferedReader().forEachLine { out.appendLine(it) } }.apply { isDaemon = true; start() }
        val t2 = Thread { p.errorStream.bufferedReader().forEachLine { err.appendLine(it) } }.apply { isDaemon = true; start() }
        if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) { p.destroyForcibly(); return Sonuc(-2, out.toString(), "Zaman aşımı") }
        t1.join(2000); t2.join(2000)
        Sonuc(p.exitValue(), out.toString(), err.toString())
    }.getOrElse { Sonuc(-1, "", it.message ?: "Çalıştırılamadı") }

    /** Uzun süren işler (yazılım yükleme): her satır onLine'a gelir; süreç iptal için geri döner */
    fun start(name: String, args: List<String>, onLine: (String) -> Unit): Process {
        val p = ProcessBuilder(listOf(path(name)) + args).redirectErrorStream(true).apply { dir?.let { directory(it) } }.start()
        Thread {
            // idevicerestore ilerlemeyi \r ile aynı satıra yazar: \r ve \n ikisi de satır sonu sayılır
            val r = p.inputStream.reader(); val sb = StringBuilder(); val buf = CharArray(4096)
            while (true) {
                val n = r.read(buf); if (n < 0) break
                for (i in 0 until n) { val ch = buf[i]; if (ch == '\n' || ch == '\r') { if (sb.isNotBlank()) onLine(sb.toString()); sb.clear() } else sb.append(ch) }
            }
            if (sb.isNotBlank()) onLine(sb.toString())
        }.apply { isDaemon = true; start() }
        return p
    }
}
