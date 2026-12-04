package com.cepatolyesi.app.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Boş bir yere dokununca klavye kapanır ve imleç bırakılır.
 * Düğme, yazı alanı, liste kaydırma gibi dokunuşu kendisi kullanan öğelerde bir şey yapmaz:
 * dokunuş en son aşamada (Final) dinlenir, alttaki öğelerden biri kullandıysa atlanır.
 */
fun Modifier.tapHidesKeyboard(): Modifier = composed {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
            if (down.isConsumed) return@awaitEachGesture
            val slop = viewConfiguration.touchSlop
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Final)
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                // Başka bir öğe dokunuşu aldıysa (düğme, kaydırma, yazı alanı) karışma
                if (ch.isConsumed) return@awaitEachGesture
                if ((ch.position - down.position).getDistance() > slop) return@awaitEachGesture
                if (!ch.pressed) break
            }
            focus.clearFocus(force = true)
            keyboard?.hide()
        }
    }
}
