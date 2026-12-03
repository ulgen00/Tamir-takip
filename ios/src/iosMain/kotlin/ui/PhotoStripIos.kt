// iPhone: kamerayla çekme (UIImagePickerController) ve galeriden seçme (PHPicker), IosPickers.kt
package com.cepatolyesi.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cepatolyesi.app.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

/** Cihaz fotoğrafları: küçük resimler, kamerayla çek, galeriden seç, büyüterek bak ve sil */
@Composable
fun PhotoStrip(vm: AppViewModel, ids: List<String>, enabled: Boolean, onChange: (List<String>) -> Unit) {
    val ctx = LocalContext.current
    val c = LocalColors.current
    var viewing by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    // Pencere kapanınca dönen sonuç, o sırada güncel olan listeye eklenir
    val currentIds by rememberUpdatedState(ids)
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        val added = uris.mapNotNull { vm.photos.add(ctx, it) }
        if (added.isNotEmpty()) onChange(currentIds + added) else if (uris.isNotEmpty()) error = "Fotoğraf okunamadı."
    }
    Column(Modifier.fillMaxWidth()) {
        Label("Fotoğraflar")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ids.forEach { id -> Thumb(vm, id) { viewing = id } }
        }
        if (enabled) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                error = ""
                com.cepatolyesi.app.IosPickers.takePhoto { u ->
                    if (u != null) vm.photos.add(ctx, u)?.let { onChange(currentIds + it) } ?: run { error = "Fotoğraf okunamadı." }
                }
            }) { Icon(Icons.Filled.AddAPhoto, null, Modifier.padding(end = 6.dp)); Text("Fotoğraf çek") }
            OutlinedButton(onClick = { error = ""; runCatching { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }) {
                Icon(Icons.Filled.PhotoLibrary, null, Modifier.padding(end = 6.dp)); Text("Galeriden")
            }
        }
        if (ids.isEmpty()) Text("Teslim alırken cihazın çizik, kırık gibi durumunu fotoğraflayın.", style = mutStyle)
        if (error.isNotEmpty()) Text(error, color = c.out)
    }
    viewing?.let { id ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { viewing = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
                val bmp = rememberPhoto(vm, id)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (bmp != null) Image(bmp.asImageBitmap(), "Fotoğraf", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    else Text("Yükleniyor…", color = Color.White)
                }
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (enabled) TextButton(onClick = {
                        val a = vm.account
                        vm.photos.remove(id, a?.let { vm.api }, a?.token)   // (çevrimdışıysa yalnızca telefondan silinir)
                        onChange(ids - id); viewing = null
                    }) { Text("Fotoğrafı sil", color = Color(0xFFFF8A80)) } else Box(Modifier)
                    TextButton(onClick = { viewing = null }) { Text("Kapat", color = Color.White) }
                }
            }
        }
    }
}

/** Telefonda yoksa sunucudan indirilen fotoğraf (arka planda) */
@Composable
fun rememberPhoto(vm: AppViewModel, id: String): Bitmap? = produceState<Bitmap?>(null, id) {
    val a = vm.account
    value = withContext(Dispatchers.IO) { runCatching { vm.photos.load(id, a?.let { vm.api }, a?.token) }.getOrNull() }
}.value

@Composable
private fun Thumb(vm: AppViewModel, id: String, onClick: () -> Unit) {
    val c = LocalColors.current
    val bmp = rememberPhoto(vm, id)
    Box(Modifier.size(76.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, c.line, RoundedCornerShape(10.dp)).background(c.surf).clickable(onClickLabel = "Fotoğrafı büyüt", onClick = onClick),
        contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp.asImageBitmap(), "Cihaz fotoğrafı", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text("…", style = mutStyle)
    }
}
