@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.activity.result.contract

import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest

abstract class ActivityResultContract<I, O> { abstract fun start(input: I, done: (O) -> Unit) }

/** iPhone pencereleri (IosPickers.kt) */
object ActivityResultContracts {
    /** Kamera izni iPhone'da kamera açılırken sorulur */
    class RequestPermission : ActivityResultContract<String, Boolean>() { override fun start(input: String, done: (Boolean) -> Unit) = done(true) }
    class PickVisualMedia : ActivityResultContract<PickVisualMediaRequest, Uri?>() {
        object ImageOnly
        override fun start(input: PickVisualMediaRequest, done: (Uri?) -> Unit) = com.cepatolyesi.app.IosPickers.pickImages(1) { done(it.firstOrNull()) }
    }
    class PickMultipleVisualMedia(val max: Int = 6) : ActivityResultContract<PickVisualMediaRequest, List<Uri>>() {
        override fun start(input: PickVisualMediaRequest, done: (List<Uri>) -> Unit) = com.cepatolyesi.app.IosPickers.pickImages(max, done)
    }
    class CreateDocument(val mime: String) : ActivityResultContract<String, Uri?>() {
        override fun start(input: String, done: (Uri?) -> Unit) = com.cepatolyesi.app.IosPickers.saveFile(input, done)
    }
    class OpenDocument : ActivityResultContract<Array<String>, Uri?>() {
        override fun start(input: Array<String>, done: (Uri?) -> Unit) = com.cepatolyesi.app.IosPickers.openFile(done)
    }
}
