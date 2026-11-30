@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.activity.result

fun interface ActivityResultLauncher<I> { fun launch(input: I) }
fun ActivityResultLauncher<PickVisualMediaRequest>.launch() = launch(PickVisualMediaRequest())
class PickVisualMediaRequest(val type: Any? = null)
