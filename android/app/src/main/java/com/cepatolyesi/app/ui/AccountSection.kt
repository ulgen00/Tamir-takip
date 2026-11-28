package com.cepatolyesi.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import com.cepatolyesi.app.ApiError
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.TeamUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ayarlar > Hesap: kim girdi, eşitleme durumu, şifre, çalışanlar (dükkan sahibi), çıkış */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSection(vm: AppViewModel, say: (String) -> Unit) {
    val a = vm.account ?: return
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<String?>(null) }        // "sifre", "ekle"
    var team by remember { mutableStateOf<List<TeamUser>?>(null) }
    var teamError by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf<Triple<String, () -> Unit, (() -> Unit)?>?>(null) }
    val tr = java.util.Locale("tr", "TR")

    suspend fun loadTeam() {
        try { team = withContext(Dispatchers.IO) { vm.api.users(a.token) }; teamError = "" } catch (e: ApiError) { teamError = e.message ?: "" }
    }
    /** Sunucu işlemi: hata varsa gösterir, yoksa ok mesajı */
    fun act(okMsg: String?, block: suspend () -> Unit) = scope.launch {
        try { block(); okMsg?.let(say) } catch (e: ApiError) { say(e.message ?: "İşlem yapılamadı.") }
    }

    ExpandRow("Hesap", "${a.email} · ${a.shopName}", Icons.Filled.AccountCircle, "hesap") {
        LaunchedEffect(a.token) { if (a.isOwner) loadTeam() }
        Text(listOf(a.name, a.email).filter { it.isNotBlank() }.distinct().joinToString(" · ") + " — " + if (a.isOwner) "Dükkan sahibi" else "Çalışan", fontWeight = FontWeight.Bold)
        Text("Dükkan: ${a.shopName}", style = mutStyle)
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

        if (a.isOwner) {
            Text("Çalışanlar", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            Text("Davet ettiğiniz kişinin e-postasına kod gider; uygulamada “Davet kodum var” ile kendi şifresini belirler, dükkanın kayıtlarını görür ve ekler.", style = mutStyle)
            if (teamError.isNotEmpty()) Text(teamError, color = c.out)
            team?.forEach { u ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(u.name.ifBlank { u.email }, fontWeight = FontWeight.Bold)
                        Text(u.email + " · " + (if (u.role == "owner") "Dükkan sahibi" else if (u.verified) "Çalışan" else "Davet bekliyor") + if (u.id == a.userId) " (siz)" else "", style = mutStyle)
                    }
                    if (u.id != a.userId) {
                        if (!u.verified) TextButton(onClick = {
                            act("${u.email} adresine davet tekrar gönderildi.") { withContext(Dispatchers.IO) { vm.api.reinvite(a.token, u.id) } }
                        }) { Text("Tekrar gönder") }
                        TextButton(onClick = {
                            ask = Triple("${u.email} silinsin mi? Bu kişi artık giriş yapamaz; girdiği kayıtlar silinmez.", {
                                ask = null; act("${u.email} silindi.") { withContext(Dispatchers.IO) { vm.api.deleteUser(a.token, u.id) }; loadTeam() }
                            }, { ask = null })
                        }) { Text("Sil", color = c.out) }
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
    }

    when (dialog) {
        "sifre" -> FormDialog("Şifre değiştir", listOf("Şu anki şifre" to true, "Yeni şifre" to true, "Yeni şifre (tekrar)" to true), "Değiştir", { dialog = null }) { v ->
            when {
                v[1].length < 6 -> "Yeni şifre en az 6 karakter olmalı."
                v[1] != v[2] -> "Yeni şifreler aynı değil."
                else -> try { withContext(Dispatchers.IO) { vm.api.changePassword(a.token, v[0], v[1]) }; dialog = null; say("Şifre değişti. Diğer telefonlardaki oturumlar kapandı."); null } catch (e: ApiError) { e.message }
            }
        }
        "ekle" -> FormDialog("Çalışan davet et", listOf("Adı" to false, "E-posta" to false), "Davet et", { dialog = null }) { v ->
            val email = v[1].trim().lowercase()
            if (!Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$").matches(email)) "Geçerli bir e-posta adresi yazın."
            else try {
                withContext(Dispatchers.IO) { vm.api.addUser(a.token, email, v[0].trim()) }
                dialog = null; loadTeam(); say("$email adresine davet gönderildi. Çalışan uygulamada “Şifremi unuttum / Davet kodum var” ile kodu girip şifresini belirler."); null
            } catch (e: ApiError) { e.message }
        }
        else -> {}
    }
    ask?.let { (t, yes, no) -> AskDialog(t, yes, no) }
}

/** Birkaç alanlı küçük form penceresi; onSubmit hata metni döner (null = tamam) */
@Composable
private fun FormDialog(title: String, fields: List<Pair<String, Boolean>>, okText: String, onClose: () -> Unit, onSubmit: suspend (List<String>) -> String?) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val values = remember { androidx.compose.runtime.mutableStateListOf(*Array(fields.size) { "" }) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // Etiket tasarım ekranındaki gibi pencere boyunu kendimiz veriyoruz (platform varsayılanı ölçümü döngüye sokabiliyor)
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.padding(24.dp).widthIn(max = 440.dp).fillMaxWidth().background(c.surf, RoundedCornerShape(20.dp)).padding(20.dp)) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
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
