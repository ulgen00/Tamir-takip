@file:Suppress("unused", "PackageDirectoryMismatch")
package androidx.activity.result

fun interface ActivityResultLauncher<I> { fun launch(input: I) }
class PickVisualMediaRequest(val type: Any? = null)
