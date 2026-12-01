package com.cepatolyesi.app

import android.net.Uri

/** iPhone'un fotoğraf seçici ve dosya pencereleri (Android'deki ActivityResultContracts karşılığı) */
object IosPickers {
    fun pickImages(max: Int, done: (List<Uri>) -> Unit) { soon(); done(emptyList()) }
    fun saveFile(name: String, done: (Uri?) -> Unit) { soon(); done(null) }
    fun openFile(done: (Uri?) -> Unit) { soon(); done(null) }
    private fun soon() = android.widget.Toast.makeText(IosApp, "Bu özellik iPhone sürümüne yakında eklenecek.", 1).show()
}
