package com.cepatolyesi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cepatolyesi.app.AppViewModel
import kotlinx.coroutines.launch

/** Giriş / dükkan hesabı oluşturma ekranı */
@Composable
fun LoginScreen(vm: AppViewModel) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    // Giriş bitip ekran kapanınca klavye ve imleç açık kalmasın
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { focus.clearFocus(force = true) } }
    var registering by rememberSaveable { mutableStateOf(false) }
    var shop by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var user by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var pass2 by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(false) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf("") }

    fun submit() {
        error = when {
            registering && shop.isBlank() -> "Dükkan adını yazın."
            user.isBlank() -> "Kullanıcı adını yazın."
            pass.isEmpty() -> "Şifreyi yazın."
            registering && pass.length < 6 -> "Şifre en az 6 karakter olmalı."
            registering && pass != pass2 -> "Şifreler aynı değil."
            else -> ""
        }
        if (error.isNotEmpty()) return
        focus.clearFocus(force = true)
        busy = true
        scope.launch {
            error = (if (registering) vm.register(shop.trim(), user.trim(), pass, name.trim()) else vm.login(user.trim(), pass)) ?: ""
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().background(c.bg).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(top = 40.dp, bottom = 24.dp)) {
            Text(vm.shopTitle, color = c.acc, fontWeight = FontWeight.Bold, fontSize = 30.sp)
            Text(if (registering) "Dükkan hesabı oluşturun. Çalışanlarınızı sonra Ayarlar’dan eklersiniz." else "Kullanıcı adınız ve şifrenizle giriş yapın.",
                style = mutStyle, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
            if (vm.loginNotice.isNotEmpty()) Text(vm.loginNotice, color = c.out, modifier = Modifier.padding(bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FChip("Giriş", !registering) { registering = false; error = "" }
                FChip("Hesap oluştur", registering) { registering = true; error = "" }
            }
            if (registering) {
                Label("Dükkan adı", true)
                OutlinedTextField(shop, { shop = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next))
                Label("Adınız")
                OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next))
            }
            Label("Kullanıcı adı", true)
            OutlinedTextField(user, { user = it.filter { ch -> !ch.isWhitespace() }.take(32) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                placeholder = { Text(if (registering) "Örn. ahmet" else "") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Next))
            if (registering) Text("Harf, rakam, nokta, tire; en az 3 karakter. Türkçe harfler kullanılamaz.", style = mutStyle)
            Label("Şifre", true)
            OutlinedTextField(pass, { pass = it.take(128) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (registering) ImeAction.Next else ImeAction.Done),
                trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (show) "Şifreyi gizle" else "Şifreyi göster") } })
            if (registering) {
                Label("Şifre (tekrar)", true)
                OutlinedTextField(pass2, { pass2 = it.take(128) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done))
            }
            if (error.isNotEmpty()) Text(error, color = c.out, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
            Button(onClick = { submit() }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Text(if (busy) "Bekleyin…" else if (registering) "Hesabı oluştur" else "Giriş yap", fontWeight = FontWeight.Bold)
            }
            Text(if (registering) "Bu telefonda daha önce girilmiş kayıtlar yeni dükkan hesabına yüklenir."
                else "Şifrenizi unuttuysanız dükkan sahibi Ayarlar > Hesap > Çalışanlar’dan yenisini verebilir.",
                style = mutStyle, modifier = Modifier.padding(top = 12.dp))
        }
    }

    // Telefonda başka kayıt varken var olan bir dükkana girildi: ne yapılsın?
    vm.needsChoice?.let { a ->
        val n = vm.store.repairs.size + vm.store.phones.size + vm.store.tx.size + vm.store.stock.size
        AlertDialog(onDismissRequest = { vm.cancelChoice() },
            title = { Text("Telefondaki kayıtlar") },
            text = { Text("Bu telefonda daha önce girilmiş $n kayıt var. “${a.shopName}” dükkanına eklensin mi, yoksa bu telefondan silinip dükkanın kayıtları mı indirilsin?") },
            confirmButton = { TextButton(onClick = { scope.launch { vm.finishLogin(a, keepLocal = true) } }) { Text("Dükkana ekle") } },
            dismissButton = { TextButton(onClick = { scope.launch { vm.finishLogin(a, keepLocal = false) } }) { Text("Telefondan sil", color = c.out) } },
            containerColor = c.surf)
    }
}

/** Ayarlar'daki şifre alanı */
@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String) {
    var show by rememberSaveable { mutableStateOf(false) }
    Label(label)
    OutlinedTextField(value, { onChange(it.take(128)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (show) "Şifreyi gizle" else "Şifreyi göster") } })
}

