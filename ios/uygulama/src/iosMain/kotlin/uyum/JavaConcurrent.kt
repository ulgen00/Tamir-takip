@file:Suppress("unused", "PackageDirectoryMismatch")
package java.util.concurrent.atomic

import kotlin.concurrent.AtomicInt

/** Yazıcı aramada aynı anda artan sayaç */
class AtomicInteger(v: Int = 0) {
    private val a = AtomicInt(v)
    fun incrementAndGet(): Int = a.incrementAndGet()
    fun get(): Int = a.value
}
