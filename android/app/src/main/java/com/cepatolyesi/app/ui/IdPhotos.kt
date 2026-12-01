package com.cepatolyesi.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.IdCard

/**
 * Alışta satanın kimlik kartı: ön ve arka yüz küçük resimleri, "Kimliği çek" (kamera kartı tanıyınca kendisi çeker).
 * onInfo: kimlikten okunan TC no ve ad (formda boş olan alanlar doldurulur).
 */
@Composable
fun IdPhotosSection(vm: AppViewModel, front: String, back: String, enabled: Boolean,
                    onChange: (front: String, back: String) -> Unit, onInfo: (IdCard.Info) -> Unit) {
    var scanning by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth()) {
        Label("Satanın kimliği")
        if (front.isNotEmpty() || back.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IdThumb(vm, front, "Ön yüz") { viewing = front }
            IdThumb(vm, back, "Arka yüz") { viewing = back }
        }
        if (enabled) OutlinedButton(onClick = { scanning = true }, Modifier.padding(top = 6.dp)) {
            Icon(Icons.Filled.Badge, null, Modifier.padding(end = 6.dp))
            Text(if (front.isEmpty()) "Kimliği çek" else "Kimliği yeniden çek")
        }
        if (front.isEmpty() && back.isEmpty()) Text("Kamera kimlik kartını görünce ön ve arka yüzü kendiliğinden çeker; TC no ve ad boşsa doldurulur.", style = mutStyle)
    }
    if (scanning) IdScanDialog(vm, onDone = { f, b, info ->
        scanning = false
        val a = vm.account
        // Yeniden çekilince eski fotoğraflar silinir
        if (f.isNotEmpty()) {
            listOf(front, back).filter { it.isNotEmpty() && it != f && it != b }.forEach { vm.photos.remove(it, a?.let { vm.api }, a?.token) }
            onChange(f, b)
        }
        onInfo(info)
    }) { scanning = false }
    viewing?.takeIf { it.isNotEmpty() }?.let { id ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { viewing = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
                val bmp = rememberPhoto(vm, id)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (bmp != null) Image(bmp.asImageBitmap(), "Kimlik fotoğrafı", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else Text("Yükleniyor…", color = Color.White)
                }
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (enabled) TextButton(onClick = {
                        val a = vm.account
                        vm.photos.remove(id, a?.let { vm.api }, a?.token)
                        onChange(if (id == front) "" else front, if (id == back) "" else back); viewing = null
                    }) { Text("Fotoğrafı sil", color = Color(0xFFFF8A80)) } else Box(Modifier)
                    TextButton(onClick = { viewing = null }) { Text("Kapat", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun IdThumb(vm: AppViewModel, id: String, label: String, onClick: () -> Unit) {
    val c = LocalColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.width(124.dp).height(78.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.line, RoundedCornerShape(10.dp)).background(c.surf)
            .clickable(enabled = id.isNotEmpty(), onClickLabel = "Büyüt", onClick = onClick), contentAlignment = Alignment.Center) {
            if (id.isEmpty()) Text("Yok", style = mutStyle)
            else { val bmp = rememberPhoto(vm, id); if (bmp != null) Image(bmp.asImageBitmap(), label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text("…", style = mutStyle) }
        }
        Text(label, style = mutStyle)
    }
}
