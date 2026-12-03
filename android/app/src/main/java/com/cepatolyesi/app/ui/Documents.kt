package com.cepatolyesi.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.Receipt
import com.cepatolyesi.app.print

/** Bir belge seçeneği: belgeyi o anki imzayla kurar; imza alınınca onSign ile kayda yazılır */
class DocChoice(val label: String, val signLabel: String, val sign: String, val phone: String, val fileName: String,
                val onSign: (String) -> Unit, val build: (String) -> Receipt.Doc)

/** Fiş / belge: imza al, WhatsApp ile gönder, paylaş, yazdır */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentsDialog(choices: List<DocChoice>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val signs = remember { mutableStateListOf(*choices.map { it.sign }.toTypedArray()) }
    var signing by remember { mutableStateOf<Int?>(null) }
    AlertDialog(onDismissRequest = onClose, title = { Text("Fiş ve belgeler") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            choices.forEachIndexed { i, d ->
                if (i > 0) HorizontalDivider(Modifier.padding(vertical = 10.dp))
                Text(d.label, fontWeight = FontWeight.Bold)
                Text(if (signs[i].isEmpty()) "${d.signLabel} imzası alınmadı" else "${d.signLabel} imzası alındı", style = mutStyle)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { signing = i }) { Text(if (signs[i].isEmpty()) "İmza al" else "İmzayı yenile") }
                    val file = { Receipt.pdf(ctx, d.build(signs[i]), d.fileName) }
                    if (d.phone.isNotBlank()) OutlinedButton(onClick = { Receipt.share(ctx, file(), "application/pdf", d.phone) }) { Text("WhatsApp") }
                    OutlinedButton(onClick = { Receipt.share(ctx, file(), "application/pdf") }) { Text("Paylaş") }
                    OutlinedButton(onClick = { Receipt.print(ctx, file(), d.fileName.removeSuffix(".pdf")) }) { Text("Yazdır") }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = onClose) { Text("Kapat") } })
    signing?.let { i ->
        SignatureDialog(choices[i].signLabel) { s -> if (s != null) { signs[i] = s; choices[i].onSign(s) }; signing = null }
    }
}

/** İmza alanı: parmakla imza; sonuç Receipt.encode biçiminde (0-999, 3:1) */
@Composable
fun SignatureDialog(who: String, onDone: (String?) -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var cur by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var w by remember { mutableStateOf(1f) }
    AlertDialog(onDismissRequest = { onDone(null) }, title = { Text("$who imzası") }, text = {
        Column {
            Text("Kutunun içine parmakla imza atın.", style = mutStyle)
            Canvas(Modifier.padding(top = 8.dp).fillMaxWidth().aspectRatio(3f).background(Color.White, RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFFBBAA99), RoundedCornerShape(8.dp)).testTag("imza")
                .pointerInput(Unit) {
                    detectDragGestures(onDragStart = { cur = listOf(it) }, onDragEnd = { strokes.add(cur); cur = emptyList() },
                        onDragCancel = { strokes.add(cur); cur = emptyList() }) { ch, _ -> cur = cur + ch.position }
                }) {
                w = size.width
                for (s in strokes + listOf(cur)) if (s.isNotEmpty()) {
                    val p = Path().apply { moveTo(s[0].x, s[0].y); s.drop(1).forEach { lineTo(it.x, it.y) } }
                    drawPath(p, Color(0xFF28211B), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }, confirmButton = {
        TextButton(enabled = strokes.isNotEmpty(), onClick = {
            val k = 1000f / w
            onDone(Receipt.encode(strokes.map { s -> s.map { it.x * k to it.y * k } }))
        }) { Text("Tamam") }
    }, dismissButton = {
        Column { TextButton(onClick = { strokes.clear() }) { Text("Temizle") }; TextButton(onClick = { onDone(null) }) { Text("Vazgeç") } }
    })
}
