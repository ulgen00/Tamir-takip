@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.activity.compose

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Geri hareketi Compose'un kendi pencerelerinde; burada bir şey yapılmaz */
@Composable fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {}

/** Fotoğraf seçme, dosya kaydetme/açma iPhone'un kendi pencereleriyle (sonuç geri çağrıyla gelir) */
@Composable
fun <I, O> rememberLauncherForActivityResult(contract: ActivityResultContract<I, O>, onResult: (O) -> Unit): ActivityResultLauncher<I> {
    val cb = rememberUpdatedState(onResult)
    return remember(contract) { ActivityResultLauncher { input -> contract.start(input) { cb.value(it) } } }
}
