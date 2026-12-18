package com.cepatolyesi.app.cihaz

import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** İş bitince bilgisayardan bildirim sesi: Windows'un kendi sesi, yoksa programın ürettiği kısa melodi */
object Ses {
    fun cal(basarili: Boolean) {
        Thread {
            runCatching { if (!windowsSesi(basarili)) melodi(basarili) }.onFailure { runCatching { java.awt.Toolkit.getDefaultToolkit().beep() } }
        }.apply { isDaemon = true; start() }
    }

    private fun windowsSesi(basarili: Boolean): Boolean {
        if (!Araclar.windows) return false
        val media = File(System.getenv("SystemRoot") ?: "C:\\Windows", "Media")
        val adaylar = if (basarili) listOf("tada.wav", "Windows Notify System Generic.wav", "Windows Notify.wav") else listOf("Windows Critical Stop.wav", "Windows Error.wav", "chord.wav")
        val f = adaylar.map { File(media, it) }.firstOrNull { it.isFile } ?: return false
        AudioSystem.getAudioInputStream(f).use { ais ->
            val clip = AudioSystem.getClip(); clip.open(ais); clip.start()
            Thread.sleep((clip.microsecondLength / 1000).coerceIn(300, 6000) + 200); clip.close()
        }
        return true
    }

    /** Başarı: yükselen üç nota; hata: alçalan iki nota */
    fun melodi(basarili: Boolean) {
        val notalar = if (basarili) listOf(659.25 to 0.16, 783.99 to 0.16, 1046.5 to 0.38) else listOf(392.0 to 0.25, 261.63 to 0.45)
        val rate = 44100f
        val pcm = java.io.ByteArrayOutputStream()
        for ((f, sure) in notalar) {
            val n = (rate * sure).toInt()
            for (i in 0 until n) {
                val t = i / rate
                val v = (sin(2 * PI * f * t) + 0.3 * sin(4 * PI * f * t)) * exp(-3.0 * t) * 0.45 * minOf(1.0, i / 200.0)
                val s = (v * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767)
                pcm.write(s and 0xff); pcm.write((s shr 8) and 0xff)
            }
        }
        val fmt = AudioFormat(rate, 16, 1, true, false)
        AudioSystem.getSourceDataLine(fmt).apply { open(fmt); start(); val b = pcm.toByteArray(); write(b, 0, b.size); drain(); close() }
    }
}
