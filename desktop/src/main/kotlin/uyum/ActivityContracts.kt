@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.activity.result.contract

import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

abstract class ActivityResultContract<I, O> { abstract fun run(input: I): O }

/** Mac/PC dosya penceresi (kaydet ya da aç) */
internal fun fileDialog(title: String, save: Boolean, name: String? = null, images: Boolean = false, multiple: Boolean = false): List<File> {
    val d = FileDialog(null as Frame?, title, if (save) FileDialog.SAVE else FileDialog.LOAD)
    name?.let { d.file = it }
    d.isMultipleMode = multiple
    if (images) d.setFilenameFilter { _, n -> n.lowercase().let { it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".heic") || it.endsWith(".webp") || it.endsWith(".bmp") } }
    d.isVisible = true
    return if (multiple) d.files.toList() else listOfNotNull(d.file?.let { File(d.directory, it) })
}

object ActivityResultContracts {
    /** Masaüstünde izin sorulmaz */
    class RequestPermission : ActivityResultContract<String, Boolean>() { override fun run(input: String) = true }
    class PickVisualMedia : ActivityResultContract<PickVisualMediaRequest, Uri?>() {
        object ImageOnly
        override fun run(input: PickVisualMediaRequest) = fileDialog("Fotoğraf seçin", false, images = true).firstOrNull()?.let { Uri.fromFile(it) }
    }
    class PickMultipleVisualMedia(val max: Int = 6) : ActivityResultContract<PickVisualMediaRequest, List<Uri>>() {
        override fun run(input: PickVisualMediaRequest) = fileDialog("Fotoğraf seçin", false, images = true, multiple = true).take(max).map { Uri.fromFile(it) }
    }
    class CreateDocument(val mime: String) : ActivityResultContract<String, Uri?>() {
        override fun run(input: String) = fileDialog("Kaydet", true, name = input).firstOrNull()?.let { Uri.fromFile(it) }
    }
    class OpenDocument : ActivityResultContract<Array<String>, Uri?>() {
        override fun run(input: Array<String>) = fileDialog("Dosya seçin", false).firstOrNull()?.let { Uri.fromFile(it) }
    }
}
