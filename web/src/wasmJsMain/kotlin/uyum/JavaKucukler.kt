@file:Suppress("unused", "PackageDirectoryMismatch")
package java.util.concurrent.atomic

/** Tek iş parçacığı: düz sayaç yeter */
class AtomicInteger(private var v: Int = 0) {
    fun incrementAndGet(): Int = ++v
    fun get(): Int = v
}
