package com.cepatolyesi.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Uygulama menüsündeki giriş. Eski sürümlerde 8 simgeden biri seçilebiliyordu (Simge0-7 takma adları);
 * seçim kaldırıldı. Açılışta Simge0 açılır, diğerleri kapanır: herkes aynı Cihazio logosunu görür.
 */
object AppIcons {
    private const val COUNT = 8
    private fun component(ctx: Context, n: Int) = ComponentName(ctx.packageName, "com.cepatolyesi.app.Simge$n")

    fun resetToDefault(ctx: Context) = runCatching {
        val pm = ctx.packageManager
        if (pm.getComponentEnabledSetting(component(ctx, 0)) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            pm.setComponentEnabledSetting(component(ctx, 0), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        for (k in 1 until COUNT) if (pm.getComponentEnabledSetting(component(ctx, k)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
            pm.setComponentEnabledSetting(component(ctx, k), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }
}
