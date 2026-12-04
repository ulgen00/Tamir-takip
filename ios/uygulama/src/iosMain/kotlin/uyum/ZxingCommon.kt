@file:Suppress("unused", "PackageDirectoryMismatch")
package com.google.zxing.common

class BitMatrix(val width: Int, val height: Int = width) {
    private val bits = BooleanArray(width * height)
    fun get(x: Int, y: Int) = bits[y * width + x]
    fun set(x: Int, y: Int) { bits[y * width + x] = true }
    fun setRegion(left: Int, top: Int, w: Int, h: Int) { for (y in top until top + h) for (x in left until left + w) set(x, y) }
}
