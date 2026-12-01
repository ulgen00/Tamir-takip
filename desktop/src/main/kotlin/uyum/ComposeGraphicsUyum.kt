@file:Suppress("unused", "PackageDirectoryMismatch")
package androidx.compose.ui.graphics

/** Android Bitmap'in Compose resmi (etiket önizlemesi, fotoğraflar, doğrulama kodu resmi) */
fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap = image.toComposeImageBitmap()
