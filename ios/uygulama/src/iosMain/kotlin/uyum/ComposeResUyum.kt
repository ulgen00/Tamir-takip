@file:Suppress("unused", "UNUSED_PARAMETER", "PackageDirectoryMismatch")
package androidx.compose.ui.res

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter

/** Android kaynak kimlikleri iPhone'da yok (yalnızca uygulama simgesi bölümünde, o da gizli) */
@Composable fun painterResource(id: Int): Painter = ColorPainter(Color.Transparent)
@Composable fun colorResource(id: Int): Color = Color.Transparent
