package com.cepatolyesi.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext

/** Rehberden telefon numarası seçtirir; dönen adres yalnızca seçilen numaraya okuma izni verir (rehber izni gerekmez) */
class PickPhoneContact : ActivityResultContract<Unit, Uri?>() {
    override fun createIntent(context: Context, input: Unit) = Intent(Intent.ACTION_PICK).setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = if (resultCode == Activity.RESULT_OK) intent?.data else null
}

/** Seçilen kişinin adı ve numarası */
fun readPickedContact(ctx: Context, uri: Uri): Pair<String, String>? = runCatching {
    ctx.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
        if (!c.moveToFirst()) null else (c.getString(0) ?: "").trim() to normalizePhone(c.getString(1) ?: "")
    }
}.getOrNull()

/** Rehberdeki numarayı forma uygun yapar: +90 532…, 0090…, 532… → 0532 123 45 67; yabancı numara olduğu gibi kalır */
fun normalizePhone(raw: String): String {
    val d = raw.filter(Char::isDigit)
    val local = when {
        d.startsWith("0090") && d.length == 14 -> d.drop(4)
        d.startsWith("90") && d.length == 12 -> d.drop(2)
        d.startsWith("0") && d.length == 11 -> d.drop(1)
        d.length == 10 && !raw.trim().startsWith("+") -> d
        else -> null
    }
    return if (local != null) com.cepatolyesi.app.fmtPhone("0$local") else raw.trim()
}

/** İsim kutusunun sağındaki "Rehberden seç" düğmesi: seçilen kişinin adı ve numarası forma yazılır */
@Composable
fun ContactPickButton(onPicked: (name: String, phone: String) -> Unit) {
    val ctx = LocalContext.current
    val cb by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(PickPhoneContact()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val r = readPickedContact(ctx, uri)
        if (r == null) Toast.makeText(ctx, "Kişi okunamadı.", Toast.LENGTH_SHORT).show() else cb(r.first, r.second)
    }
    IconButton(onClick = {
        runCatching { launcher.launch(Unit) }.onFailure { Toast.makeText(ctx, "Rehber uygulaması bulunamadı.", Toast.LENGTH_SHORT).show() }
    }) { Icon(Icons.Filled.Contacts, "Rehberden seç") }
}
