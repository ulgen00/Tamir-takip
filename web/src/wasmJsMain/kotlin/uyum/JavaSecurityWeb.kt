@file:Suppress("unused", "PackageDirectoryMismatch")
package java.security

/** Tarayıcının güvenli rastgele üreteci (crypto.getRandomValues) */
class SecureRandom {
    fun nextBytes(b: ByteArray) { for (i in b.indices) b[i] = com.cepatolyesi.app.jsRandomByte().toByte() }
}
