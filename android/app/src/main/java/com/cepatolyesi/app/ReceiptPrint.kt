package com.cepatolyesi.app

import java.io.File

/** Android yazdırma ekranı (yazıcı ya da "PDF olarak kaydet"). iPhone'da ayrı karşılığı var (AirPrint). */
fun Receipt.print(ctx: android.content.Context, f: File, name: String) {
    val pm = ctx.getSystemService(android.content.Context.PRINT_SERVICE) as? android.print.PrintManager ?: return
    pm.print(name, object : android.print.PrintDocumentAdapter() {
        override fun onLayout(o: android.print.PrintAttributes?, n: android.print.PrintAttributes?, c: android.os.CancellationSignal?,
                              cb: LayoutResultCallback, extras: android.os.Bundle?) {
            cb.onLayoutFinished(android.print.PrintDocumentInfo.Builder(name).setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).setPageCount(1).build(), true)
        }
        override fun onWrite(pages: Array<out android.print.PageRange>?, dest: android.os.ParcelFileDescriptor, c: android.os.CancellationSignal?, cb: WriteResultCallback) {
            runCatching { f.inputStream().use { i -> java.io.FileOutputStream(dest.fileDescriptor).use { o -> i.copyTo(o) } } }
                .onSuccess { cb.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES)) }.onFailure { cb.onWriteFailed(it.message) }
        }
    }, null)
}
