package com.cepatolyesi.app

import android.content.Context

/** Uygulama simgesi seçimi yalnızca Android'de; masaüstünde bölüm gizlenir (COUNT = 0) */
object AppIcons {
    val NAMES = emptyList<String>()
    val COUNT = 0
    fun mipmap(n: Int) = 0
    fun foreground(n: Int) = 0
    fun background(n: Int) = 0
    fun current(ctx: Context): Int = 0
    fun select(ctx: Context, n: Int) {}
    fun pinShortcut(ctx: Context, name: String, n: Int): Boolean = false
}
