// java.security karşılığı (iPhone): güvenli rastgele (durum sayfası kodu)
@file:Suppress("unused", "PackageDirectoryMismatch")
package java.security

class SecureRandom {
    fun nextBytes(b: ByteArray) { for (i in b.indices) b[i] = (platform.posix.arc4random() and 0xFFu).toByte() }
}
