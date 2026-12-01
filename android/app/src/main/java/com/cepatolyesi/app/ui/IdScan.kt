package com.cepatolyesi.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.IdCard
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors

/**
 * Kimlik kartı çekimi: kamera açılır, kart görülünce (yazılarından tanınır) kendiliğinden çekilir;
 * önce ön yüz, sonra arka yüz. Kart tanınmazsa "Elle çek" ile çekilebilir.
 * onDone: ön ve arka yüz fotoğraf kimlikleri (çekilmediyse boş) ve kimlikten okunan TC no / ad.
 */
@Composable
fun IdScanDialog(vm: AppViewModel, onDone: (front: String, back: String, info: IdCard.Info) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var denied by remember { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> allowed = ok; denied = !ok }
    LaunchedEffect(Unit) { if (!allowed) runCatching { permission.launch(Manifest.permission.CAMERA) }.onFailure { denied = true } }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (allowed) IdCamera(vm, onDone, onClose)
            else Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (denied) "Kimliği çekmek için kamera izni gerekiyor." else "Kamera izni bekleniyor…", color = Color.White, textAlign = TextAlign.Center)
                Button(onClick = onClose, Modifier.padding(top = 16.dp)) { Text("Kapat") }
            }
        }
    }
}

@Composable
private fun IdCamera(vm: AppViewModel, onDone: (String, String, IdCard.Info) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var side by remember { mutableStateOf(IdCard.Side.FRONT) }
    var front by remember { mutableStateOf("") }
    var back by remember { mutableStateOf("") }
    var info by remember { mutableStateOf(IdCard.Info()) }
    var busy by remember { mutableStateOf(false) }
    var seen by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val main = remember { ContextCompat.getMainExecutor(ctx) }

    fun finish() = onDone(front, back, info)
    // Çekilen kareyi kaydet ve sıradaki yüze geç
    fun shoot(text: String) {
        if (busy) return
        busy = true; hint = "Çekiliyor, kıpırdatmayın…"
        capture.takePicture(main, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bmp = runCatching { image.toBitmap().rotated(image.imageInfo.rotationDegrees) }.getOrNull()
                image.close()
                val id = bmp?.let { runCatching { vm.photos.save(it) }.getOrNull() }
                if (id == null) { busy = false; hint = "Fotoğraf kaydedilemedi, tekrar deneyin."; return }
                val r = IdCard.read(text)
                info = IdCard.Info(info.tc.ifEmpty { r.tc }, info.name.ifEmpty { r.name })
                if (side == IdCard.Side.FRONT) {
                    if (front.isNotEmpty()) vm.photos.remove(front, null, null)
                    front = id; side = IdCard.Side.BACK; hint = "Ön yüz çekildi ✓  Şimdi kartı çevirin."
                    seen = false; busy = false
                } else {
                    if (back.isNotEmpty()) vm.photos.remove(back, null, null)
                    back = id; busy = false; finish()
                }
            }
            override fun onError(e: ImageCaptureException) { busy = false; hint = "Çekilemedi, tekrar deneyin." }
        })
    }
    val shootNow by rememberUpdatedState(::shoot)
    val want by rememberUpdatedState(side)
    var lastText by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val exec = Executors.newSingleThreadExecutor()
        var stop = false
        var streak = 0
        var provider: ProcessCameraProvider? = null
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            val p = runCatching { future.get() }.getOrNull() ?: run { hint = "Kamera açılamadı."; return@addListener }
            provider = p
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(exec, @OptIn(ExperimentalGetImage::class) { proxy ->
                val media = proxy.image
                if (media == null || stop || busy) { proxy.close(); return@setAnalyzer }
                reader.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                    .addOnSuccessListener { t ->
                        val s = IdCard.side(t.text)
                        lastText = t.text
                        // Aynı yüz art arda birkaç karede görülünce (kart sabit ve net) çek
                        streak = if (s == want) streak + 1 else 0
                        seen = streak > 0
                        if (s != null && s != want && !busy) hint = if (want == IdCard.Side.BACK) "Bu ön yüz; kartı çevirin." else "Önce ön yüzü gösterin."
                        if (streak >= 3 && !busy && !stop) { streak = 0; shootNow(t.text) }
                    }
                    .addOnCompleteListener { proxy.close() }
            })
            runCatching { p.unbindAll(); p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis, capture) }
                .onFailure { hint = "Kamera açılamadı." }
        }, main)
        onDispose { stop = true; provider?.unbindAll(); reader.close(); exec.shutdown() }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (side == IdCard.Side.FRONT) "Kimlik kartı: ön yüz" else "Kimlik kartı: arka yüz", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Kartı çerçeveye yerleştirin; tanınınca kendiliğinden çekilir.", color = Color.White.copy(alpha = .75f), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().aspectRatio(85.6f / 54f)
            .border(3.dp, if (seen) Color(0xFF69F0AE) else Color.White.copy(alpha = .7f), RoundedCornerShape(14.dp))) {
            AndroidView({ previewView }, Modifier.fillMaxSize().padding(3.dp))
        }
        Text(hint.ifEmpty { if (seen) "Kart görüldü, sabit tutun…" else "Kart aranıyor…" }, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { shoot(lastText) }, enabled = !busy) { Text("Elle çek", color = Color.White) }
            if (side == IdCard.Side.BACK) OutlinedButton(onClick = { finish() }, enabled = !busy) { Text("Arkayı atla", color = Color.White) }
            Button(onClick = { if (front.isNotEmpty()) finish() else onClose() }) { Text(if (front.isNotEmpty()) "Bitti" else "Kapat") }
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun Bitmap.rotated(deg: Int): Bitmap = if (deg == 0) this else Bitmap.createBitmap(this, 0, 0, width, height, Matrix().apply { postRotate(deg.toFloat()) }, true)
