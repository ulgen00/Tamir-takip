package com.cepatolyesi.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.Edv
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun AppCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onLongClick: (() -> Unit)? = null, selected: Boolean? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalColors.current
    val colors = CardDefaults.cardColors(containerColor = c.surf, contentColor = c.ink)
    val border = if (selected == true) BorderStroke(2.dp, c.acc) else BorderStroke(1.dp, c.line)
    val shape = RoundedCornerShape(12.dp)
    // Uzun basma (toplu seçim) varsa: kart dokunuşu ve uzun basmayı birlikte dinler; seçimdeyse solda işaret kutusu
    if (onLongClick != null) {
        @OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
        Card(modifier = modifier.fillMaxWidth().clip(shape).combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick), shape = shape, colors = colors, border = border) {
            if (selected == null) Column(Modifier.padding(12.dp), content = content)
            else Row(Modifier.padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Checkbox(selected, onCheckedChange = null, modifier = Modifier.padding(start = 8.dp),
                    colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = c.acc, checkmarkColor = c.onAcc))
                Column(Modifier.weight(1f).padding(12.dp), content = content)
            }
        }
        return
    }
    if (onClick != null) Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) { Column(Modifier.padding(12.dp), content = content) }
    else Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border) { Column(Modifier.padding(12.dp), content = content) }
}

/** Renkli küçük etiket (durum, Kayıtlı/Kapalı vb.) */
@Composable
fun Pill(text: String, fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color) {
    Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(bg, RoundedCornerShape(99.dp)).padding(horizontal = 9.dp, vertical = 2.dp))
}

@Composable
fun StatusPill(st: Int) { val (fg, bg) = LocalColors.current.st[st.coerceIn(0, LocalColors.current.st.lastIndex)]; Pill(com.cepatolyesi.app.statusName(st), fg, bg) }
/** Kaydın durumu; dış serviste ise "Dış serviste" */
@Composable
fun StatusPill(r: com.cepatolyesi.app.Repair) { if (r.atService) LocalColors.current.st[4].let { (fg, bg) -> Pill("Dış serviste", fg, bg) } else StatusPill(r.st) }

@Composable
fun EdvPill(e: Edv) {
    val c = LocalColors.current
    when (e.sinif) {
        "kayitli" -> if (e.warnings.isNotEmpty()) Pill("Dikkat", c.out, c.badBg) else Pill("Kayıtlı", c.st[2].first, c.st[2].second)
        "kayitsiz" -> Pill("Kayıtsız", c.out, c.badBg)
        "kapali" -> Pill("Kapalı", c.out, c.badBg)
        else -> Pill("Durum", c.st[3].first, c.st[3].second)
    }
}

/** ‹ Kasım 2026 › */
@Composable
fun MonthBar(month: YearMonth, onChange: (YearMonth) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        OutlinedIconButton(onClick = { onChange(month.minusMonths(1)) }, border = BorderStroke(1.dp, LocalColors.current.line)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Önceki ay")
        }
        val tr = Locale("tr", "TR")
        Text(month.month.getDisplayName(TextStyle.FULL_STANDALONE, tr).replaceFirstChar { it.titlecase(tr) } + " " + month.year, fontWeight = FontWeight.Bold)
        OutlinedIconButton(onClick = { onChange(month.plusMonths(1)) }, border = BorderStroke(1.dp, LocalColors.current.line)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sonraki ay")
        }
    }
}

/** Ortada açılan onay/uyarı kutusu. onNo null ise sadece "Tamam" düğmesi. */
@Composable
fun AskDialog(text: String, onYes: () -> Unit, onNo: (() -> Unit)?, yes: String = if (onNo == null) "Tamam" else "Evet") {
    AlertDialog(
        onDismissRequest = { (onNo ?: onYes)() },
        text = { Text(text, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { Button(onClick = onYes) { Text(yes) } },
        dismissButton = onNo?.let { { TextButton(onClick = it) { Text("Vazgeç") } } },
        containerColor = LocalColors.current.bg,
    )
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = LocalColors.current.surf, unfocusedContainerColor = LocalColors.current.surf,
    unfocusedBorderColor = LocalColors.current.line,
)

@Composable
fun Label(text: String, required: Boolean = false) {
    Row(Modifier.padding(top = 10.dp, bottom = 4.dp)) {
        Text(text, style = mutStyle)
        if (required) Text(" *", color = LocalColors.current.out, fontSize = 14.sp)
    }
}


/**
 * Alttan açılan formlarda içerik kaydırılırken artan çekme hareketi panele geçmesin: içerik en üstteyken aşağı
 * kaydırmak paneli kapatmaz. Panel yine başlıktan aşağı çekilerek, × ya da geri tuşuyla kapanır.
 */
object KeepSheetOpen : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
    override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset,
                              source: androidx.compose.ui.input.nestedscroll.NestedScrollSource) = available.copy(x = 0f)
    override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity) = available
}
