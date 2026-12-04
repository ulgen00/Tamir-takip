package com.cepatolyesi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.ApiError
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.TeamUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ayarlar > Hesap: kim girdi, eşitleme durumu, şifre, çalışanlar (işletme sahibi), çıkış */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSection(vm: AppViewModel, say: (String) -> Unit) {
    val a = vm.account ?: return
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<String?>(null) }        // "sifre", "ekle"
    var team by remember { mutableStateOf<List<TeamUser>?>(null) }
    var permsFor by remember { mutableStateOf<TeamUser?>(null) }
    var branchesFor by remember { mutableStateOf<TeamUser?>(null) }
    var teamError by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    val tr = java.util.Locale("tr", "TR")

    suspend fun loadTeam() {
        try { team = withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.users(a.token) }; teamError = "" } catch (e: ApiError) { teamError = e.message ?: "" }
    }
    /** Sunucu işlemi: hata varsa gösterir, yoksa ok mesajı */
    fun act(okMsg: String?, block: suspend () -> Unit) = scope.launch {
        try { block(); okMsg?.let(say) } catch (e: ApiError) { say(e.message ?: "İşlem yapılamadı.") }
    }

    ExpandRow("Hesap", "${a.email} · ${a.shopName}", Icons.Filled.AccountCircle, "hesap") {
        // Mağaza listesi her açılışta sunucudan tazelenir (başka telefondan eklenen mağaza da görünsün)
        LaunchedEffect(a.token) { if (a.isOwner) { vm.refreshBranches(); loadTeam() } }
        Text(listOf(a.name, a.email).filter { it.isNotBlank() }.distinct().joinToString(" · ") + " — " + if (a.isOwner) "İşletme sahibi" else "Çalışan", fontWeight = FontWeight.Bold)
        Text("İşletme: ${a.shopName}", style = mutStyle)
        val status = when {
            vm.syncBusy -> "Eşitleniyor…"
            vm.syncError.isNotEmpty() -> "Eşitlenemedi: ${vm.syncError}"
            vm.syncPending > 0 -> "${vm.syncPending} değişiklik gönderilmeyi bekliyor."
            vm.syncLast > 0 -> "Son eşitleme: " + java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", tr).format(java.util.Date(vm.syncLast))
            else -> "Henüz eşitlenmedi."
        }
        Text(status, color = if (vm.syncError.isNotEmpty()) c.out else c.mut, modifier = Modifier.padding(top = 4.dp))
        Text("Kayıtlar internet varken kendiliğinden eşitlenir; internet yokken telefonda birikir, bağlantı gelince gönderilir.", style = mutStyle)
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { scope.launch { say(vm.syncNow() ?: "Eşitlendi.") } }, enabled = !vm.syncBusy) { Text("Şimdi eşitle") }
            OutlinedButton(onClick = { dialog = "sifre" }) { Text("Şifre değiştir") }
        }

        if (!a.isOwner) {
            val mine = com.cepatolyesi.app.Perm.resolve(a.perms)
            Text("Yetkileriniz", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            Text("İşletme sahibi değiştirebilir; değişiklik bir sonraki eşitlemede gelir.", style = mutStyle)
            com.cepatolyesi.app.Perm.shown(vm.store.techs.isNotEmpty()).forEach { p ->
                Text((if (p in mine) "✓ " else "✗ ") + p.title, color = if (p in mine) c.inc else c.mut, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (a.isOwner) {
            Text("Mağazalar", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            Text("Her mağazanın tamir, alım-satım, stok ve kasa kayıtları ayrıdır. Mağazayı üst çubuktaki mağaza adından değiştirirsiniz; çalışanların hangi mağazaları göreceğini aşağıdan seçersiniz.", style = mutStyle)
            a.branches.forEach { b ->
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(b.name + if (b.id == vm.branch) "  (açık)" else "", modifier = Modifier.weight(1f), fontWeight = if (b.id == vm.branch) FontWeight.Bold else null)
                    TextButton(onClick = { dialog = "sube-ad:" + b.id }) { Text("Adı") }
                    if (b.id != "ana") TextButton(onClick = {
                        ask = Triple("“${b.name}” mağazası silinsin mi? Yalnızca kaydı olmayan mağaza silinebilir.", {
                            ask = null
                            act("“${b.name}” silindi.") {
                                if (vm.branch == b.id) vm.switchBranch("ana")
                                withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.deleteBranch(a.token, b.id) }; vm.refreshBranches(); loadTeam()
                            }
                        }, { ask = null })
                    }) { Text("Sil", color = c.out) }
                }
            }
            OutlinedButton(onClick = { dialog = "sube-ekle" }, modifier = Modifier.padding(top = 4.dp)) { Text("Mağaza ekle") }
        }
        if (a.isOwner) {
            Text("Çalışanlar", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            Text("Davet ettiğiniz kişinin e-postasına kod gider; uygulamada “Davet kodum var” ile kendi şifresini belirler, işletmenin kayıtlarını görür ve ekler.", style = mutStyle)
            if (teamError.isNotEmpty()) Text(teamError, color = c.out)
            team?.forEach { u ->
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Text(u.name.ifBlank { u.email }, fontWeight = FontWeight.Bold)
                    Text(u.email + " · " + (if (u.role == "owner") "İşletme sahibi" else if (u.verified) "Çalışan" else "Davet bekliyor") + if (u.id == a.userId) " (siz)" else "", style = mutStyle)
                    if (u.role != "owner") {
                        val shown = com.cepatolyesi.app.Perm.shown(vm.store.techs.isNotEmpty())
                        val n = com.cepatolyesi.app.Perm.resolve(u.perms).count { it in shown }
                        Text("$n / ${shown.size} yetki açık" + if (a.branches.size > 1) " · " + a.branches.filter { it.id in u.branches }.joinToString(", ") { it.name } else "", style = mutStyle)
                        Row {
                            TextButton(onClick = { permsFor = u }) { Text("Yetkiler") }
                            if (a.branches.size > 1) TextButton(onClick = { branchesFor = u }) { Text("Mağazalar") }
                            if (!u.verified) TextButton(onClick = {
                                act("${u.email} adresine davet tekrar gönderildi.") { withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.reinvite(a.token, u.id) } }
                            }) { Text("Daveti gönder") }
                            TextButton(onClick = {
                                ask = Triple("${u.email} silinsin mi? Bu kişi artık giriş yapamaz; girdiği kayıtlar silinmez.", {
                                    ask = null; act("${u.email} silindi.") { withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.deleteUser(a.token, u.id) }; loadTeam() }
                                }, { ask = null })
                            }) { Text("Sil", color = c.out) }
                        }
                    }
                }
            }
            OutlinedButton(onClick = { dialog = "ekle" }, modifier = Modifier.padding(top = 8.dp)) { Text("Çalışan davet et") }
        }

        OutlinedButton(modifier = Modifier.padding(top = 16.dp), onClick = {
            ask = Triple("Çıkış yapılsın mı? Bu telefondaki kayıtlar silinir; tekrar giriş yapınca sunucudan iner.", {
                ask = null
                scope.launch {
                    vm.logout()?.let { warn -> ask = Triple(warn, { ask = null; scope.launch { vm.logout(force = true) } }, { ask = null }) }
                }
            }, { ask = null })
        }) { Text("Çıkış yap", color = c.out) }
        TextButton(onClick = { dialog = "hesap-sil" }) { Text("Hesabı sil", color = c.out) }
    }

    when (dialog) {
        "sifre" -> FormDialog("Şifre değiştir", listOf("Şu anki şifre" to true, "Yeni şifre" to true, "Yeni şifre (tekrar)" to true), "Değiştir", { dialog = null }) { v ->
            when {
                v[1].length < 6 -> "Yeni şifre en az 6 karakter olmalı."
                v[1] != v[2] -> "Yeni şifreler aynı değil."
                else -> try { withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.changePassword(a.token, v[0], v[1]) }; dialog = null; say("Şifre değişti. Diğer telefonlardaki oturumlar kapandı."); null } catch (e: ApiError) { e.message }
            }
        }
        "hesap-sil" -> FormDialog("Hesabı sil", listOf("Şifreniz" to true), "Kalıcı olarak sil", { dialog = null },
            note = if (a.isOwner) "İşletme sahibisiniz: işletmenin bütün kayıtları (tamir, alım-satım, stok, kasa, fotoğraflar, mağazalar) ve çalışan hesapları da kalıcı olarak silinir. Bu işlem geri alınamaz. Önce Ayarlar › Yedeği kaydet ile yedek almak isteyebilirsiniz."
                else "Yalnızca sizin hesabınız silinir; işletmenin kayıtları kalır. Bu işlem geri alınamaz.") { v ->
            if (v[0].isEmpty()) "Şifrenizi yazın." else vm.deleteAccount(v[0]).also { if (it == null) dialog = null }
        }
        "ekle" -> InviteDialog(vm.store.techs.isNotEmpty(), a.branches, vm.branch, { dialog = null }) { name, email, perms, branches ->
            try {
                withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.addUser(a.token, email, name, com.cepatolyesi.app.Perm.toMap(perms), branches) }
                loadTeam(); dialog = null; say("$email adresine davet gönderildi. Çalışan uygulamada “Şifremi unuttum / Davet kodum var” ile kodu girip şifresini belirler; seçtiğiniz yetkilerle başlar."); null
            } catch (e: ApiError) { e.message }
        }
        "sube-ekle" -> FormDialog("Mağaza ekle", listOf("Mağaza adı" to false), "Ekle", { dialog = null }) { v ->
            if (v[0].isBlank()) "Mağaza adını yazın."
            else try {
                val nb = withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.addBranch(a.token, v[0].trim()) }
                vm.branchAdded(nb); vm.refreshBranches(); dialog = null; say("“${v[0].trim()}” mağazası eklendi. Üst çubuktaki mağaza adından geçebilirsiniz; çalışanlara “Mağazalar” ile açın."); null
            } catch (e: ApiError) { e.message }
        }
        else -> if (dialog?.startsWith("sube-ad:") == true) {
            val id = dialog!!.removePrefix("sube-ad:"); val old = a.branches.firstOrNull { it.id == id }?.name ?: ""
            FormDialog("“$old” için yeni ad", listOf("Mağaza adı" to false), "Kaydet", { dialog = null }) { v ->
                if (v[0].isBlank()) "Mağaza adını yazın."
                else try { withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.renameBranch(a.token, id, v[0].trim()) }; vm.refreshBranches(); dialog = null; null } catch (e: ApiError) { e.message }
            }
        }
    }
    branchesFor?.let { u ->
        BranchDialog(u, a.branches, { branchesFor = null }) { ids ->
            try {
                withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.setUserBranches(a.token, u.id, ids) }
                loadTeam(); branchesFor = null; say("${u.name.ifBlank { u.email }} için mağazalar kaydedildi."); null
            } catch (e: ApiError) { e.message }
        }
    }
    permsFor?.let { u ->
        PermDialog(u, { permsFor = null }, techs = vm.store.techs.isNotEmpty()) { set ->
            try {
                withContext(com.cepatolyesi.app.IosDispatchers.IO) { vm.api.setPerms(a.token, u.id, com.cepatolyesi.app.Perm.toMap(set)) }
                loadTeam(); permsFor = null; say("${u.name.ifBlank { u.email }} için yetkiler kaydedildi. Çalışanın telefonunda bir sonraki eşitlemede geçerli olur."); null
            } catch (e: ApiError) { e.message }
        }
    }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

/** Çalışanın yetkilerini açıp kapatma penceresi; onSave hata metni döner (null = tamam) */
@Composable
internal fun PermDialog(u: TeamUser, onClose: () -> Unit, techs: Boolean = false, onSave: suspend (Set<com.cepatolyesi.app.Perm>) -> String?) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val on = remember { androidx.compose.runtime.mutableStateListOf(*com.cepatolyesi.app.Perm.resolve(u.perms).toTypedArray()) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = wideDialogProps()) {
        Column(Modifier.padding(16.dp).widthIn(max = 480.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(18.dp)) {
            Text("Yetkiler", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Text(u.name.ifBlank { u.email } + " · " + u.email, style = mutStyle)
            Column(Modifier.weight(1f, fill = false).heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                com.cepatolyesi.app.Perm.GROUPS.filter { techs || it != com.cepatolyesi.app.TECH_GROUP }.forEach { g ->
                    Text(g, fontWeight = FontWeight.Bold, color = c.acc, modifier = Modifier.padding(top = 12.dp))
                    com.cepatolyesi.app.Perm.entries.filter { it.group == g }.forEach { p ->
                        val checked = p in on
                        Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { if (it) on.add(p) else on.remove(p) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.title)
                                if (p.desc.isNotEmpty()) Text(p.desc, style = mutStyle)
                            }
                            androidx.compose.material3.Switch(checked, null)
                        }
                    }
                }
            }
            if (error.isNotEmpty()) Text(error, color = c.out, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { on.clear(); on.addAll(com.cepatolyesi.app.Perm.entries) }) { Text("Hepsi") }
                TextButton(onClick = { on.clear(); on.addAll(com.cepatolyesi.app.Perm.entries.filter { it.default }) }) { Text("Varsayılan") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Vazgeç") }
                TextButton(enabled = !busy, onClick = { busy = true; scope.launch { error = onSave(on.toSet()) ?: ""; busy = false } }) { Text(if (busy) "…" else "Kaydet") }
            }
        }
    }
}

/** Birkaç alanlı küçük form penceresi; onSubmit hata metni döner (null = tamam) */
@Composable
private fun FormDialog(title: String, fields: List<Pair<String, Boolean>>, okText: String, onClose: () -> Unit, note: String = "", onSubmit: suspend (List<String>) -> String?) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val values = remember { androidx.compose.runtime.mutableStateListOf(*Array(fields.size) { "" }) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // Etiket tasarım ekranındaki gibi pencere boyunu kendimiz veriyoruz (platform varsayılanı ölçümü döngüye sokabiliyor)
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = wideDialogProps()) {
        Column(Modifier.padding(24.dp).widthIn(max = 440.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(20.dp)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            if (note.isNotEmpty()) Text(note, color = c.out, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            fields.forEachIndexed { i, (label, secret) ->
                if (secret) PasswordField(values[i], { values[i] = it }, label)
                else {
                    Label(label)
                    OutlinedTextField(values[i], { values[i] = if (label == "E-posta") it.filter { ch -> !ch.isWhitespace() }.take(120) else it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                        keyboardOptions = if (label == "E-posta") KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false)
                            else KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                }
            }
            if (error.isNotEmpty()) Text(error, color = c.out, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) { Text("Vazgeç") }
                TextButton(enabled = !busy, onClick = { busy = true; scope.launch { error = onSubmit(values.toList()) ?: ""; busy = false } }) { Text(if (busy) "Bekleyin…" else okText) }
            }
        }
    }
}

/** Çalışanın erişeceği mağazalar (en az biri) */
@Composable
private fun BranchDialog(u: TeamUser, all: List<com.cepatolyesi.app.Branch>, onClose: () -> Unit, onSave: suspend (List<String>) -> String?) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val on = remember { androidx.compose.runtime.mutableStateListOf(*u.branches.ifEmpty { listOf("ana") }.toTypedArray()) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = wideDialogProps()) {
        Column(Modifier.padding(16.dp).widthIn(max = 460.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(18.dp)) {
            Text("Mağazalar", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Text(u.name.ifBlank { u.email } + " hangi mağazaların kayıtlarını görsün?", style = mutStyle)
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                all.forEach { b ->
                    val checked = b.id in on
                    Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { if (it) on.add(b.id) else on.remove(b.id) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked, null)
                        Text(b.name, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            if (error.isNotEmpty()) Text(error, color = c.out, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) { Text("Vazgeç") }
                TextButton(enabled = !busy, onClick = {
                    if (on.isEmpty()) { error = "En az bir mağaza seçin."; return@TextButton }
                    busy = true; scope.launch { error = onSave(on.toList()) ?: ""; busy = false }
                }) { Text(if (busy) "…" else "Kaydet") }
            }
        }
    }
}

/** Çalışan daveti: ad, e-posta ve katıldığı andan geçerli yetkiler (birden çok mağaza varsa mağazalar de) */
@Composable
private fun InviteDialog(
    techs: Boolean,
    all: List<com.cepatolyesi.app.Branch>, current: String, onClose: () -> Unit,
    onSend: suspend (name: String, email: String, perms: Set<com.cepatolyesi.app.Perm>, branches: List<String>?) -> String?,
) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    val on = remember { androidx.compose.runtime.mutableStateListOf(*com.cepatolyesi.app.Perm.entries.filter { it.default }.toTypedArray()) }
    val br = remember { androidx.compose.runtime.mutableStateListOf(current) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = wideDialogProps()) {
        Column(Modifier.padding(16.dp).widthIn(max = 480.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(18.dp)) {
            Text("Çalışan davet et", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f, fill = false).heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
                Label("Adı")
                OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
                Label("E-posta", true)
                OutlinedTextField(email, { email = it.filter { ch -> !ch.isWhitespace() }.take(120) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false))
                if (all.size > 1) {
                    Text("Hangi mağazada çalışacak?", fontWeight = FontWeight.Bold, color = c.acc, modifier = Modifier.padding(top = 14.dp))
                    Text("Çalışan yalnızca seçtiğiniz mağazaların kayıtlarını görür; birden fazlasını seçebilirsiniz.", style = mutStyle)
                    all.forEach { b ->
                        val checked = b.id in br
                        Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { if (it) br.add(b.id) else br.remove(b.id) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(checked, null); Text(b.name, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Yetkiler", fontWeight = FontWeight.Bold, color = c.acc, modifier = Modifier.weight(1f))
                    TextButton(onClick = { on.clear(); on.addAll(com.cepatolyesi.app.Perm.entries) }) { Text("Hepsi") }
                    TextButton(onClick = { on.clear(); on.addAll(com.cepatolyesi.app.Perm.entries.filter { it.default }) }) { Text("Varsayılan") }
                }
                Text("Çalışan katıldığı anda bu yetkilerle başlar; sonra da değiştirebilirsiniz.", style = mutStyle)
                com.cepatolyesi.app.Perm.GROUPS.filter { techs || it != com.cepatolyesi.app.TECH_GROUP }.forEach { g ->
                    Text(g, style = mutStyle, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    com.cepatolyesi.app.Perm.entries.filter { it.group == g }.forEach { p ->
                        val checked = p in on
                        Row(Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch) { if (it) on.add(p) else on.remove(p) }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(p.title, modifier = Modifier.weight(1f))
                            androidx.compose.material3.Switch(checked, null)
                        }
                    }
                }
            }
            if (error.isNotEmpty()) Text(error, color = c.out, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) { Text("Vazgeç") }
                TextButton(enabled = !busy, onClick = {
                    val e = email.trim().lowercase()
                    error = when {
                        !Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$").matches(e) -> "Geçerli bir e-posta adresi yazın."
                        all.size > 1 && br.isEmpty() -> "En az bir mağaza seçin."
                        else -> ""
                    }
                    if (error.isNotEmpty()) return@TextButton
                    busy = true
                    scope.launch { error = onSend(name.trim(), e, on.toSet(), if (all.size > 1) br.toList() else null) ?: ""; busy = false }
                }) { Text(if (busy) "Gönderiliyor…" else "Davet et") }
            }
        }
    }
}
