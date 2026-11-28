package com.cepatolyesi.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.LOCK_TYPES

/** Ekran kilidi: Yok / PIN / Şifre / Desen; seçilene göre altında kutu ya da desen alanı açılır */
@Composable
fun LockField(
    type: String, onType: (String) -> Unit,
    pin: String, onPin: (String) -> Unit,
    pass: String, onPass: (String) -> Unit,
    pattern: String, onPattern: (String) -> Unit,
) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { LOCK_TYPES.forEach { (k, n) -> FChip(n, type == k) { onType(k) } } }
        when (type) {
            "pin" -> OutlinedTextField(pin, { v -> onPin(v.filter(Char::isDigit).take(16)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                placeholder = { Text("Cihazın PIN kodu") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
            "sifre" -> OutlinedTextField(pass, { onPass(it.take(64)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                placeholder = { Text("Cihazın şifresi") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false))
            "desen" -> {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PatternPad(pattern, onPattern, Modifier.width(210.dp))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(if (pattern.isEmpty()) "Deseni parmağınızla çizin ya da noktalara sırayla dokunun." else "Desen: " + pattern.toList().joinToString("-"),
                            style = mutStyle, fontWeight = if (pattern.isEmpty()) null else FontWeight.Bold)
                        if (pattern.isNotEmpty()) TextButton(onClick = { onPattern("") }) { Text("Temizle") }
                    }
                }
            }
        }
    }
}

/**
 * 3×3 desen alanı. Noktalar 1..9 (soldan sağa, yukarıdan aşağı). Sürükleyerek çizilir; yeni bir çizim baştan başlar.
 * Tek tek dokunmak da noktayı sona ekler. readOnly ise yalnızca gösterir.
 */
@Composable
fun PatternPad(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, readOnly: Boolean = false) {
    val c = LocalColors.current
    val cur by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    var finger by remember { mutableStateOf<Offset?>(null) }
    Box(modifier.aspectRatio(1f).border(1.dp, c.line, RoundedCornerShape(14.dp)).background(c.surf, RoundedCornerShape(14.dp))
        .semantics { contentDescription = "Desen alanı" }
        .then(if (readOnly) Modifier else Modifier.pointerInput(Unit) {
            fun dotAt(p: Offset): Int? {
                val cell = size.width / 3f
                val col = (p.x / cell).toInt(); val row = (p.y / cell).toInt()
                if (col !in 0..2 || row !in 0..2) return null
                val center = Offset(cell * (col + .5f), cell * (row + .5f))
                return if ((p - center).getDistance() <= cell * 0.38f) row * 3 + col + 1 else null
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                var moved = false
                var s = cur
                val first = dotAt(down.position)
                // Dokunulan nokta desende yoksa sona eklenir; sürükleme başlarsa desen baştan çizilir
                if (first != null && first.toString() !in s) { s += first; change(s) }
                finger = down.position
                while (true) {
                    val ev = awaitPointerEvent()
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    if (!moved && (ch.position - down.position).getDistance() > 12f) {
                        moved = true
                        s = first?.toString() ?: ""; change(s)
                    }
                    if (moved) {
                        dotAt(ch.position)?.let { d -> if (d.toString() !in s) { s += d; change(s) } }
                        ch.consume()
                    }
                    finger = ch.position
                }
                finger = null
            }
        }), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f)) {
            val cell = size.width / 3f
            fun center(d: Int) = Offset(cell * ((d - 1) % 3 + .5f), cell * ((d - 1) / 3 + .5f))
            val pts = value.mapNotNull { it.digitToIntOrNull()?.takeIf { d -> d in 1..9 } }
            for (i in 1 until pts.size) drawLine(c.acc, center(pts[i - 1]), center(pts[i]), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            if (pts.isNotEmpty()) finger?.let { drawLine(c.acc.copy(alpha = .4f), center(pts.last()), it, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round) }
            for (d in 1..9) {
                val on = d in pts
                drawCircle(if (on) c.acc else c.mut, radius = if (on) 9.dp.toPx() else 6.dp.toPx(), center = center(d))
                if (on && pts.first() == d) drawCircle(c.acc, radius = 15.dp.toPx(), center = center(d), style = Stroke(2.dp.toPx()))
            }
        }
    }
}
