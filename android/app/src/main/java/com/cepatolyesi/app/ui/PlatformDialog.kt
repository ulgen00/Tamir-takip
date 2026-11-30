package com.cepatolyesi.app.ui

import androidx.compose.ui.window.DialogProperties

/** Genişliği ve boyu kendimiz verdiğimiz pencereler (masaüstü sürümünde bu dosyanın kendi karşılığı var) */
fun wideDialogProps() = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
