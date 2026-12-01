@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.activity.compose

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Geri tuşu masaüstünde yok (pencerede geri düğmeleri var) */
@Composable fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {}

/** Dosya seçme/kaydetme gibi işlemler masaüstü pencereleriyle hemen yapılır */
@Composable
fun <I, O> rememberLauncherForActivityResult(contract: ActivityResultContract<I, O>, onResult: (O) -> Unit): ActivityResultLauncher<I> {
    val cb = rememberUpdatedState(onResult)
    return remember(contract) { ActivityResultLauncher { input -> cb.value(contract.run(input)) } }
}
