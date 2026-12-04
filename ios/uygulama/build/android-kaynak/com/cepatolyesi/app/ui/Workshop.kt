package com.cepatolyesi.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.ApiError
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.ExtService
import com.cepatolyesi.app.Perm
import com.cepatolyesi.app.Tech
import com.cepatolyesi.app.TeamUser
import com.cepatolyesi.app.fmtPhone
import com.cepatolyesi.app.trNorm
import com.cepatolyesi.app.uid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dış servis seçimi (tamir formunun içinde açılır): arama, kayıtlı servisler, yeni servis ekleme.
 * Formun üstünde ayrı pencere açmak yerine satır içinde; alttan açılan form içinde yazı alanlı pencere sorun çıkarıyor.
 */
@Composable
fun ServicePicker(vm: AppViewModel, onPick: (ExtService) -> Unit, onCancel: () -> Unit) {
    val st = vm.store
    val c = LocalColors.current
    var q by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    val list = st.services.filter { q.isBlank() || trNorm(it.name).contains(trNorm(q)) }.sortedBy { trNorm(it.name) }
    val exact = st.services.any { trNorm(it.name) == trNorm(q) }
    AppCard(Modifier.padding(top = 6.dp)) {
        Text("Hangi dış servise gitti?", fontWeight = FontWeight.Bold)
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, colors = fieldColors(),
            label = { Text(if (st.services.isEmpty()) "Servis adı" else "Ara ya da yeni servis adı") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        list.forEach { s ->
            val here = st.repairs.count { it.svc == s.id && it.atService }
            Row(Modifier.fillMaxWidth().clickable { onPick(s) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocalShipping, null, tint = c.mut, modifier = Modifier.padding(end = 10.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontWeight = FontWeight.Bold)
                    Text(listOfNotNull(s.phone.takeIf { it.isNotBlank() }?.let { fmtPhone(it) }, if (here > 0) "şu an $here cihaz orada" else null).joinToString(" · ").ifEmpty { "Seçmek için dokunun" }, style = mutStyle)
                }
            }
        }
        if (q.isNotBlank() && !exact) {
            OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, colors = fieldColors(),
                label = { Text("Servisin telefonu (isteğe bağlı)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            Button(onClick = { onPick(st.serviceNamed(q, phone)) }, modifier = Modifier.padding(top = 6.dp)) { Text("“${q.trim()}” ekle ve seç") }
        } else if (st.services.isEmpty()) Text("Servisin adını yazın; bir kez eklenen servis sonra listeden seçilir.", style = mutStyle, modifier = Modifier.padding(top = 4.dp))
        TextButton(onClick = onCancel) { Text("Vazgeç") }
    }
}

/** Tamir formunda dış servis bilgisi: nerede, ne zamandan beri, ücret; geri geldi / değiştir / kaldır */
@Composable
fun ServiceInfo(name: String, phone: String, out: String, back: String, cost: String, canPrice: Boolean, enabled: Boolean,
                onCost: (String) -> Unit, onBack: () -> Unit, onChange: () -> Unit, onRemove: () -> Unit) {
    val ctx = LocalContext.current
    AppCard(Modifier.padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.LocalShipping, null, tint = LocalColors.current.st[4].first, modifier = Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Text("Dış servis: $name", fontWeight = FontWeight.Bold)
                Text("Gönderildi: ${com.cepatolyesi.app.dfmt(out)}" + if (back.isNotEmpty()) " · Geri geldi: ${com.cepatolyesi.app.dfmt(back)}"
                    else daysSince(out).takeIf { it >= 1 }?.let { " · $it gündür serviste" }.orEmpty(), style = mutStyle)
            }
        }
        OutlinedTextField(cost, onCost, Modifier.fillMaxWidth().padding(top = 6.dp), enabled = canPrice, singleLine = true, colors = fieldColors(),
            label = { Text("Dış servis ücreti (₺)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Text("Teslimde kasaya “Dış servis” gideri olarak yazılır ve kârdan düşülür.", style = mutStyle)
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (enabled && back.isEmpty()) OutlinedButton(onClick = onBack) { Text("Geri geldi") }
            if (phone.isNotBlank()) TextButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' }))) } }) { Text("Ara") }
            if (enabled) TextButton(onClick = onChange) { Text("Değiştir") }
            if (enabled) TextButton(onClick = onRemove) { Text("Kaldır", color = LocalColors.current.out) }
        }
    }
}

/** Teknisyen seçimi (yalnızca işletmede teknisyen varsa gösterilir) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TechField(techs: List<Tech>, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val name = techs.firstOrNull { it.id == value }?.name ?: "Atanmadı"
    ExposedDropdownMenuBox(expanded = open && enabled, onExpandedChange = { if (enabled) open = it }) {
        OutlinedTextField(name, {}, Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable), readOnly = true, enabled = enabled, colors = fieldColors(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) })
        ExposedDropdownMenu(expanded = open && enabled, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Atanmadı") }, onClick = { onChange(""); open = false })
            techs.sortedBy { trNorm(it.name) }.forEach { t -> DropdownMenuItem(text = { Text(t.name) }, onClick = { onChange(t.id); open = false }) }
        }
    }
}

/** Ayarlar > Dış servisler: liste, ad/telefon düzeltme, silme */
@Composable
fun ServicesSection(vm: AppViewModel) {
    val st = vm.store
    val c = LocalColors.current
    ExpandRow("Dış servisler", if (st.services.isEmpty()) "Cihaz gönderdiğiniz servisler" else "${st.services.size} servis", Icons.Filled.LocalShipping, "servisler") {
        Text("Tamir formunda durumu “Dış serviste” yapınca bu listeden seçersiniz ya da yeni servis eklersiniz.", style = mutStyle)
        var edit by remember { mutableStateOf<ExtService?>(null) }
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, colors = fieldColors(), label = { Text("Servis adı") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, colors = fieldColors(), label = { Text("Telefon") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = name.isNotBlank(), onClick = {
                st.upsertService((edit ?: ExtService(uid(), "")).copy(name = name.trim(), phone = phone.trim())); edit = null; name = ""; phone = ""
            }) { Text(if (edit == null) "Servis ekle" else "Kaydet") }
            if (edit != null) TextButton(onClick = { edit = null; name = ""; phone = "" }) { Text("Vazgeç") }
        }
        st.services.sortedBy { trNorm(it.name) }.forEach { s ->
            val here = st.repairs.count { it.svc == s.id && it.atService }
            val total = st.repairs.count { it.svc == s.id }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, fontWeight = FontWeight.Bold)
                    Text(listOfNotNull(s.phone.takeIf { it.isNotBlank() }?.let { fmtPhone(it) }, "$total cihaz gönderildi", if (here > 0) "$here cihaz şu an orada" else null).joinToString(" · "), style = mutStyle)
                }
                IconButton(onClick = { edit = s; name = s.name; phone = s.phone }) { Icon(Icons.Filled.Edit, "${s.name} düzenle", tint = c.mut) }
                IconButton(onClick = { st.deleteService(s.id) }) { Icon(Icons.Filled.Delete, "${s.name} sil", tint = c.mut) }
            }
        }
    }
}

/**
 * Ayarlar > Teknisyenler. Teknisyen eklenince tamir formunda "Teknisyen" alanı, listede teknisyen filtresi ve raporda teknisyen dökümü açılır.
 * Çalışan hesabına bağlanan teknisyenin yetkileri buradan değiştirilir (sunucuda saklanır, onun telefonunda bir sonraki eşitlemede geçerli olur).
 */
@Composable
fun TechSection(vm: AppViewModel, say: (String) -> Unit) {
    val st = vm.store
    val c = LocalColors.current
    val a = vm.account
    ExpandRow("Teknisyenler", if (st.techs.isEmpty()) "Tamirleri teknisyenlere atayın" else st.techs.joinToString(", ") { it.name }, Icons.Filled.Engineering, "teknisyen") {
        var team by remember { mutableStateOf<List<TeamUser>>(emptyList()) }
        var permsFor by remember { mutableStateOf<TeamUser?>(null) }
        suspend fun loadTeam() { if (a?.isOwner == true) runCatching { team = withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.users(a.token) } } }
        LaunchedEffect(a?.token) { loadTeam() }
        Text("Teknisyen ekleyince tamir formunda “Teknisyen” alanı, cihaz listesinde teknisyene göre süzme ve raporlarda teknisyen dökümü açılır. Teknisyen yoksa bunlar görünmez.", style = mutStyle)
        if (a?.isOwner == true) Text("Teknisyeni çalışan hesabına bağlarsanız yetkilerini buradan değiştirebilirsiniz; “Bütün cihazları görme” kapalıysa yalnızca kendisine atanan cihazları görür.", style = mutStyle, modifier = Modifier.padding(top = 4.dp))
        var edit by remember { mutableStateOf<Tech?>(null) }
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var link by remember { mutableStateOf("") }
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, colors = fieldColors(), label = { Text("Teknisyen adı") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, colors = fieldColors(), label = { Text("Telefon (isteğe bağlı)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        val staff = team.filter { u -> u.verified || u.role == "owner" }
        if (staff.isNotEmpty()) {
            Text("Çalışan hesabı", style = mutStyle, modifier = Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { FChip("Bağlı değil", link.isEmpty()) { link = "" } }
                    items(staff.size) { i -> val u = staff[i]; FChip(u.name.ifBlank { u.email }, link == u.id) { link = u.id; if (name.isBlank()) name = u.name.ifBlank { u.email.substringBefore('@') } } }
                }
            }
        }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = name.isNotBlank(), onClick = {
                st.upsertTech((edit ?: Tech(uid(), "")).copy(name = name.trim(), phone = phone.trim(), uid = link))
                say(if (edit == null) "${name.trim()} teknisyen olarak eklendi." else "${name.trim()} kaydedildi.")
                edit = null; name = ""; phone = ""; link = ""
            }) { Text(if (edit == null) "Teknisyen ekle" else "Kaydet") }
            if (edit != null) TextButton(onClick = { edit = null; name = ""; phone = ""; link = "" }) { Text("Vazgeç") }
        }
        st.techs.sortedBy { trNorm(it.name) }.forEach { t ->
            val open = st.repairs.count { it.tech == t.id && com.cepatolyesi.app.isOpen(it.st) }
            val user = team.firstOrNull { it.id == t.uid }
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t.name, fontWeight = FontWeight.Bold)
                        val acc = when {
                            t.uid.isEmpty() -> "Çalışan hesabı bağlı değil"
                            user?.role == "owner" -> "İşletme sahibi"
                            user != null -> user.email
                            a?.userId == t.uid -> "Bu hesap"
                            else -> "Çalışan hesabına bağlı"
                        }
                        Text(listOfNotNull(t.phone.takeIf { it.isNotBlank() }?.let { fmtPhone(it) }, "$open açık iş", acc).joinToString(" · "), style = mutStyle)
                    }
                    IconButton(onClick = { edit = t; name = t.name; phone = t.phone; link = t.uid }) { Icon(Icons.Filled.Edit, "${t.name} düzenle", tint = c.mut) }
                    IconButton(onClick = { st.deleteTech(t.id); say("${t.name} silindi; atandığı cihazlar “Atanmadı” oldu.") }) { Icon(Icons.Filled.Delete, "${t.name} sil", tint = c.mut) }
                }
                if (user != null && user.role != "owner") TextButton(onClick = { permsFor = user }) { Text("Yetkiler") }
            }
        }
        permsFor?.let { u ->
            PermDialog(u, { permsFor = null }, techs = true) { set ->
                try {
                    withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.setPerms(a!!.token, u.id, Perm.toMap(set)) }
                    loadTeam(); permsFor = null; say("${u.name.ifBlank { u.email }} için yetkiler kaydedildi. Teknisyenin telefonunda bir sonraki eşitlemede geçerli olur."); null
                } catch (e: ApiError) { e.message }
            }
        }
    }
}
