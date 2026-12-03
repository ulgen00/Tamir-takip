package com.cepatolyesi.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.COND_NEW
import com.cepatolyesi.app.COND_USED
import com.cepatolyesi.app.PhoneImport
import com.cepatolyesi.app.condMain
import com.cepatolyesi.app.prettyModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ayarlar > Başka programdan aktar: Excel/CSV telefon listesi (Vanta vb.), önce önizleme, sonra stoğa ekleme */
@Composable
fun ImportSection(vm: AppViewModel) {
    val ctx = LocalContext.current
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf<PhoneImport.Preview?>(null) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; msg = "Dosya okunuyor…"; preview = null
        scope.launch {
            val p = withContext(Dispatchers.Default) {
                val bytes = runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }.getOrNull()
                bytes?.let { PhoneImport.table(it) }?.let { PhoneImport.preview(it, vm.store) }
            }
            if (p == null) { msg = "Bu dosyada telefon listesi bulunamadı. IMEI ya da cihaz/model sütunu olan bir Excel (.xlsx) veya CSV dosyası seçin."; busy = false; return@launch }
            // Modeli yazılmamış telefonlar ("Diğer marka") IMEI'den bulunur
            val filled = p.phones.map { ph ->
                if (ph.model.isNotEmpty()) ph
                else ph.copy(model = vm.store.tac[ph.imei.take(8)] ?: (if (ph.imei.length >= 8) vm.tacDb.lookup(ph.imei.take(8))?.let { prettyModel(it) } else null) ?: "Diğer")
            }
            preview = p.copy(phones = filled); msg = ""; busy = false
        }
    }
    ExpandRow("Başka programdan aktar", "Excel/CSV telefon listesi (Vanta vb.)", Icons.Filled.MoveToInbox, "aktar") {
        Text("Başka bir programdan aldığınız telefon listesini (Excel ya da CSV) Alım-Satım stoğuna ekler. Sütunlar başlıklarından tanınır; tanınmayan bilgiler telefonun notuna yazılır, kaybolmaz. Kasaya bir şey yazılmaz, zaten kayıtlı IMEI'ler atlanır.", style = mutStyle)
        if (preview == null) OutlinedButton(onClick = { msg = ""; pick.launch(arrayOf("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")) },
            enabled = !busy, modifier = Modifier.padding(top = 6.dp)) { Text("Dosya seç") }
        if (msg.isNotEmpty()) Text(msg, color = if (busy) c.mut else c.out, modifier = Modifier.padding(top = 6.dp))
        preview?.let { p ->
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().background(c.bg, RoundedCornerShape(10.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${p.phones.size} telefon eklenecek", fontWeight = FontWeight.Bold)
                val used = p.phones.count { condMain(it.condition) == COND_USED }; val new = p.phones.count { it.condition == COND_NEW }
                Text(listOfNotNull(
                    "$new sıfır".takeIf { new > 0 }, "$used ikinci el".takeIf { used > 0 },
                    "${p.phones.size - new - used} kondisyonu belirsiz".takeIf { p.phones.size - new - used > 0 },
                ).joinToString(", "), style = mutStyle)
                if (p.existing > 0) Text("${p.existing} telefon zaten kayıtlı (aynı IMEI), atlanacak.", style = mutStyle)
                if (p.repeated > 0) Text("${p.repeated} IMEI dosyada iki kez geçiyor, bir kez eklenecek.", style = mutStyle)
                if (p.empty > 0) Text("${p.empty} satırda model ve IMEI yok, atlanacak.", style = mutStyle)
                val noPrice = p.phones.count { it.buyPrice == 0.0 }
                if (noPrice > 0) Text("$noPrice telefonun alış fiyatı dosyada yok: 0 ₺ ile eklenir, sonra düzenleyebilirsiniz.", style = mutStyle)
                val noModel = p.phones.count { it.model == "Diğer" }
                if (noModel > 0) Text("$noModel telefonun modeli bulunamadı, “Diğer” yazılacak.", style = mutStyle)
                Text("Sütunlar", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                p.columns.forEach { Text(it, style = mutStyle) }
                Text("Örnek", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                p.phones.take(4).forEach { ph -> Text(listOf(ph.model, ph.condition, ph.specs, ph.imei).filter { it.isNotBlank() }.joinToString(" · "), style = mutStyle) }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    vm.store.importPhones(p.phones)
                    preview = null
                    msg = "${p.phones.size} telefon Alım-Satım stoğuna eklendi."
                }, enabled = p.phones.isNotEmpty()) { Text("Stoğa ekle") }
                OutlinedButton(onClick = { preview = null; msg = "" }) { Text("Vazgeç") }
            }
        }
    }
}
