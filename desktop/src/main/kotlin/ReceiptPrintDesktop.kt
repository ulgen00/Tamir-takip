package com.cepatolyesi.app

import java.io.File

/** Masaüstünde yazdırma: belge sistemin yazdırma komutuyla gönderilir; olmazsa PDF görüntüleyicide açılır (oradan Yazdır) */
fun Receipt.print(ctx: android.content.Context, f: File, name: String) {
    val d = runCatching { java.awt.Desktop.getDesktop() }.getOrNull()
    if (d != null && runCatching { d.print(f) }.isSuccess) { android.widget.Toast.makeText(ctx, "$name yazıcıya gönderildi", 0).show(); return }
    if (d != null && runCatching { d.open(f) }.isSuccess) { android.widget.Toast.makeText(ctx, "$name açıldı; açılan pencereden yazdırın", 1).show(); return }
    android.widget.Toast.makeText(ctx, "Belge kaydedildi: ${f.path}", 1).show()
}
