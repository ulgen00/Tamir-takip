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
import androidx.compose.material3.OutlinedButton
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

/** Giriş ekranının bölümleri */
private enum class LoginMode { LOGIN, REGISTER, RESET }

/** Giriş / işletme hesabı oluşturma / e-posta doğrulama / şifremi unuttum ve davet kodu */
@Composable
fun LoginScreen(vm: AppViewModel) {
    val c = LocalColors.current
    val scope = rememberCoroutineScope()
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    // Giriş bitip ekran kapanınca klavye ve imleç açık kalmasın
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { focus.clearFocus(force = true) } }
    var mode by rememberSaveable { mutableStateOf(LoginMode.LOGIN) }
    var shop by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var pass2 by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf("") }
    var info by rememberSaveable { mutableStateOf("") }

    /** Sunucu işi: önce kontrol, hata ya da bilgi metni gösterilir */
    fun run(check: () -> String, work: suspend () -> String?) {
        error = check(); info = ""
        if (error.isNotEmpty()) return
        focus.clearFocus(force = true)
        busy = true
        scope.launch { error = work() ?: ""; busy = false }
    }
    val emailOk = { e: String -> Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$").matches(e.trim()) }

    Column(Modifier.fillMaxSize().background(c.bg).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(top = 40.dp, bottom = 24.dp)) {
            Text(vm.shopTitle, color = c.acc, fontWeight = FontWeight.Bold, fontSize = 30.sp)
            if (vm.loginNotice.isNotEmpty()) Text(vm.loginNotice, color = c.out, modifier = Modifier.padding(top = 8.dp))
            val verifying = vm.pendingVerify
            when {
                // E-posta doğrulama kodu
                verifying != null -> {
                    Text("E-postanızı doğrulayın", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 10.dp))
                    Text("$verifying adresine 6 haneli bir kod gönderdik. Gelmediyse gereksiz (spam) klasörüne bakın.", style = mutStyle, modifier = Modifier.padding(top = 4.dp))
                    Label("Doğrulama kodu", true)
                    CodeField(code) { code = it }
                    Messages(error, info)
                    Button(onClick = { run({ if (code.length != 6) "6 haneli kodu yazın." else "" }) { vm.verify(code) } }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(if (busy) "Bekleyin…" else "Doğrula ve gir", fontWeight = FontWeight.Bold) }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { vm.pendingVerify = null; code = ""; error = ""; info = "" }) { Text("Geri") }
                        TextButton(enabled = !busy, onClick = { busy = true; error = ""; scope.launch { info = vm.resendVerify(); busy = false } }) { Text("Kodu tekrar gönder") }
                    }
                }
                // Şifremi unuttum / davet kodu
                mode == LoginMode.RESET -> {
                    Text("Şifre belirle", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 10.dp))
                    Text("Şifrenizi unuttuysanız e-postanızı yazıp kod isteyin. İşletme sahibi sizi davet ettiyse davet e-postasındaki kodu yazın.",
                        style = mutStyle, modifier = Modifier.padding(top = 4.dp))
                    EmailField(email) { email = it }
                    OutlinedButton(onClick = { run({ if (!emailOk(email)) "Geçerli bir e-posta adresi yazın." else "" }) { info = vm.requestReset(email.trim()); null } },
                        enabled = !busy, modifier = Modifier.padding(top = 8.dp)) { Text("Kod gönder") }
                    Label("E-postadaki kod", true)
                    CodeField(code) { code = it }
                    PasswordField(pass, { pass = it }, "Yeni şifre", required = true)
                    PasswordField(pass2, { pass2 = it }, "Yeni şifre (tekrar)", required = true)
                    Messages(error, info)
                    Button(onClick = {
                        run({
                            when {
                                !emailOk(email) -> "Geçerli bir e-posta adresi yazın."
                                code.length != 6 -> "6 haneli kodu yazın."
                                pass.length < 6 -> "Şifre en az 6 karakter olmalı."
                                pass != pass2 -> "Şifreler aynı değil."
                                else -> ""
                            }
                        }) { vm.resetPassword(email.trim(), code, pass) }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(if (busy) "Bekleyin…" else "Şifreyi kaydet ve gir", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { mode = LoginMode.LOGIN; error = ""; info = "" }, modifier = Modifier.padding(top = 6.dp)) { Text("Girişe dön") }
                }
                else -> {
                    val registering = mode == LoginMode.REGISTER
                    Text(if (registering) "İşletme hesabı oluşturun. E-postanıza gelen kodla doğrulayacaksınız; çalışanlarınızı sonra Ayarlar’dan davet edersiniz."
                        else "E-posta adresiniz ve şifrenizle giriş yapın.", style = mutStyle, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FChip("Giriş", !registering) { mode = LoginMode.LOGIN; error = "" }
                        FChip("Hesap oluştur", registering) { mode = LoginMode.REGISTER; error = "" }
                    }
                    if (registering) {
                        Label("İşletme adı", true)
                        OutlinedTextField(shop, { shop = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next))
                        Label("Adınız")
                        OutlinedTextField(name, { name = it.take(60) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next))
                    }
                    EmailField(email) { email = it }
                    PasswordField(pass, { pass = it }, "Şifre", required = true)
                    if (registering) PasswordField(pass2, { pass2 = it }, "Şifre (tekrar)", required = true)
                    Messages(error, info)
                    Button(onClick = {
                        run({
                            when {
                                registering && shop.isBlank() -> "İşletme adını yazın."
                                !emailOk(email) -> "Geçerli bir e-posta adresi yazın."
                                pass.isEmpty() -> "Şifreyi yazın."
                                registering && pass.length < 6 -> "Şifre en az 6 karakter olmalı."
                                registering && pass != pass2 -> "Şifreler aynı değil."
                                else -> ""
                            }
                        }) { if (registering) vm.register(shop.trim(), email.trim(), pass, name.trim()) else vm.login(email.trim(), pass) }
                    }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                        Text(if (busy) "Bekleyin…" else if (registering) "Hesabı oluştur" else "Giriş yap", fontWeight = FontWeight.Bold)
                    }
                    if (registering) Text("Bu telefonda daha önce girilmiş kayıtlar yeni işletme hesabına yüklenir.", style = mutStyle, modifier = Modifier.padding(top = 12.dp))
                    else TextButton(onClick = { mode = LoginMode.RESET; error = ""; info = "" }, modifier = Modifier.padding(top = 6.dp)) { Text("Şifremi unuttum / Davet kodum var") }
                }
            }
            val ctx = androidx.compose.ui.platform.LocalContext.current
            TextButton(onClick = { runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(com.cepatolyesi.app.PRIVACY_URL))) } },
                modifier = Modifier.padding(top = 18.dp)) { Text("Gizlilik politikası", fontSize = 13.sp) }
        }
    }

    // Telefonda başka kayıt varken var olan bir işletmeye girildi: ne yapılsın?
    vm.needsChoice?.let { a ->
        val n = vm.store.repairs.size + vm.store.phones.size + vm.store.tx.size + vm.store.stock.size
        AlertDialog(onDismissRequest = { vm.cancelChoice() },
            title = { Text("Telefondaki kayıtlar") },
            text = { Text("Bu telefonda daha önce girilmiş $n kayıt var. “${a.shopName}” işletmesine eklensin mi, yoksa bu telefondan silinip işletmenin kayıtları mı indirilsin?") },
            confirmButton = { TextButton(onClick = { scope.launch { vm.finishLogin(a, keepLocal = true) } }) { Text("İşletmeye ekle") } },
            dismissButton = { TextButton(onClick = { scope.launch { vm.finishLogin(a, keepLocal = false) } }) { Text("Telefondan sil", color = c.out) } },
            containerColor = c.surf)
    }
}

@Composable
private fun Messages(error: String, info: String) {
    val c = LocalColors.current
    if (error.isNotEmpty()) Text(error, color = c.out, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
    if (info.isNotEmpty()) Text(info, color = c.inc, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun EmailField(value: String, onChange: (String) -> Unit) {
    Label("E-posta", true)
    OutlinedTextField(value, { onChange(it.filter { ch -> !ch.isWhitespace() }.take(120)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
        placeholder = { Text("ornek@gmail.com") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false, imeAction = ImeAction.Next))
}

@Composable
private fun CodeField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.filter(Char::isDigit).take(6)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
        placeholder = { Text("6 haneli kod") }, textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, letterSpacing = 6.sp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done))
}

/** Şifre alanı (göster/gizle düğmeli) */
@Composable
fun PasswordField(value: String, onChange: (String) -> Unit, label: String, required: Boolean = false) {
    var show by rememberSaveable { mutableStateOf(false) }
    Label(label, required)
    OutlinedTextField(value, { onChange(it.take(128)) }, Modifier.fillMaxWidth(), singleLine = true, colors = fieldColors(),
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = { IconButton(onClick = { show = !show }) { Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (show) "Şifreyi gizle" else "Şifreyi göster") } })
}
