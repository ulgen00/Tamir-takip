package com.cepatolyesi.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/**
 * Uygulama menüsündeki simge: manifest'teki 8 takma addan (Simge0..Simge7) yalnızca biri açıktır.
 * Android uygulama menüsündeki adın uygulama içinden değiştirilmesine izin vermez; istenen ad, ana ekrana eklenen
 * kısayolda kullanılır.
 */
object AppIcons {
    val NAMES = listOf("Klasik", "Telefon", "Mikroskop", "Havya", "Cımbız", "Şarj", "Çip", "Kalkan")
    val COUNT = NAMES.size

    private fun component(ctx: Context, n: Int) = ComponentName(ctx.packageName, "com.cepatolyesi.app.Simge$n")
    fun mipmap(n: Int) = if (n == 0) R.mipmap.ic_launcher else when (n) {
        1 -> R.mipmap.simge_1; 2 -> R.mipmap.simge_2; 3 -> R.mipmap.simge_3; 4 -> R.mipmap.simge_4
        5 -> R.mipmap.simge_5; 6 -> R.mipmap.simge_6; else -> R.mipmap.simge_7
    }
    fun foreground(n: Int) = when (n) {
        0 -> R.mipmap.ic_launcher_foreground; 1 -> R.drawable.simge_on_1; 2 -> R.drawable.simge_on_2; 3 -> R.drawable.simge_on_3
        4 -> R.drawable.simge_on_4; 5 -> R.drawable.simge_on_5; 6 -> R.drawable.simge_on_6; else -> R.drawable.simge_on_7
    }
    fun background(n: Int) = when (n) {
        0 -> R.color.simge_bg_0; 1 -> R.color.simge_bg_1; 2 -> R.color.simge_bg_2; 3 -> R.color.simge_bg_3
        4 -> R.color.simge_bg_4; 5 -> R.color.simge_bg_5; 6 -> R.color.simge_bg_6; else -> R.color.simge_bg_7
    }

    /** Şu an uygulama menüsünde görünen simge (manifest'te yalnızca Simge0 açık gelir) */
    fun current(ctx: Context): Int = (0 until COUNT).firstOrNull { n ->
        when (ctx.packageManager.getComponentEnabledSetting(component(ctx, n))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> n == 0
            else -> false
        }
    } ?: 0

    /** Seçileni açar, diğerlerini kapatır (önce açıp sonra kapatır; arada uygulama menüden kaybolmasın) */
    fun select(ctx: Context, n: Int) {
        val pm = ctx.packageManager
        pm.setComponentEnabledSetting(component(ctx, n), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        for (k in 0 until COUNT) if (k != n) pm.setComponentEnabledSetting(component(ctx, k), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }

    /** Ana ekrana istenen ad ve seçili simgeyle kısayol; launcher desteklemiyorsa false */
    fun pinShortcut(ctx: Context, name: String, n: Int): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)) return false
        val intent = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val info = ShortcutInfoCompat.Builder(ctx, "ana-ekran-$n-${name.hashCode()}")
            .setShortLabel(name.take(25)).setLongLabel(name.take(60))
            .setIcon(IconCompat.createWithResource(ctx, mipmap(n)))
            .setIntent(intent).build()
        return ShortcutManagerCompat.requestPinShortcut(ctx, info, null)
    }
}
