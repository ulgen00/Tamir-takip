package com.cepatolyesi.app.cihaz

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.TrayState

/**
 * İş bitince ekranda bildirim: Windows bildirimi (sağ altta, görev çubuğu simgesinden) ve
 * program içinde açılan pencere. Programın penceresi başka pencerelerin arkasındaysa öne getirmek için de istek gönderilir.
 */
object Bildirim {
    val tray = TrayState()
    /** Program içi bildirim penceresi: (başarılı mı, başlık, metin) */
    var acik by mutableStateOf<Triple<Boolean, String, String>?>(null)
    /** Ana pencere (öne getirmek / görev çubuğunda yanıp sönmek için) */
    var pencere: java.awt.Window? = null

    /** Yalnızca Windows bildirimi (program içi pencere açmadan) */
    fun windows(baslik: String, metin: String) { runCatching { tray.sendNotification(Notification(baslik, metin, Notification.Type.Warning)) }; dikkat() }

    private fun dikkat() = runCatching {
        pencere?.let { w ->
            java.awt.EventQueue.invokeLater {
                (w as? java.awt.Frame)?.let { f -> if (f.extendedState and java.awt.Frame.ICONIFIED != 0) f.extendedState = f.extendedState and java.awt.Frame.ICONIFIED.inv() }
                w.toFront()
                // Görev çubuğunda dikkat çekme (Windows: simge yanıp söner)
                runCatching { java.awt.Taskbar.getTaskbar().requestWindowUserAttention(w) }
            }
        }
    }

    fun goster(basarili: Boolean, baslik: String, metin: String) {
        acik = Triple(basarili, baslik, metin)
        runCatching { tray.sendNotification(Notification(baslik, metin, if (basarili) Notification.Type.Info else Notification.Type.Error)) }
        dikkat()
    }
}
