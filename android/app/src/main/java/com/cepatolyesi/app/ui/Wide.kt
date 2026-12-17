package com.cepatolyesi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Geniş ekran (web paneli, masaüstü tarayıcı): yan menü, ortada açılan formlar, sütunlu listeler */
val LocalWide = compositionLocalOf { false }

/** Liste kartlarının kaç sütunda dizileceği (telefonda 1) */
val LocalGridCols = compositionLocalOf { 1 }

/** Geniş düzene geçilen pencere genişliği */
val WIDE_MIN = 1000.dp

/**
 * Telefonda alttan açılan form; geniş ekranda ortada açılan pencere.
 * Pencere dışına tıklamak formu kapatmaz (yazılanlar yanlışlıkla gitmesin); × ve Esc kapatır.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismissRequest: () -> Unit, sheetState: SheetState? = null, containerColor: Color, content: @Composable ColumnScope.() -> Unit) {
    if (!LocalWide.current) {
        ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState ?: rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = containerColor, content = content)
        return
    }
    val c = LocalColors.current
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(20.dp)
            Column(Modifier.padding(24.dp).widthIn(max = 720.dp).fillMaxWidth().heightIn(max = maxHeight - 48.dp)
                .shadow(24.dp, shape).clip(shape).border(1.dp, c.line, shape).background(containerColor).padding(top = 18.dp, bottom = 8.dp),
                content = content)
        }
    }
}

/** Kart listesi: telefonda tek sütun, geniş ekranda yan yana sütunlar */
fun <T> LazyListScope.gridItems(list: List<T>, cols: Int, key: (T) -> Any, content: @Composable (T) -> Unit) {
    if (cols <= 1) { items(list, key = key) { content(it) }; return }
    items(list.chunked(cols), key = { "g:" + key(it.first()) }) { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { Box(Modifier.weight(1f)) { content(it) } }
            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
