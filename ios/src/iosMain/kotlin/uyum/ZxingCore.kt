// zxing karşılığı (iPhone): yalnızca etiket çizimindeki barkod (Code 128) ve QR kodlayıcı.
@file:Suppress("unused", "PackageDirectoryMismatch")
package com.google.zxing

enum class BarcodeFormat { AZTEC, CODABAR, CODE_39, CODE_93, CODE_128, DATA_MATRIX, EAN_8, EAN_13, ITF, MAXICODE, PDF_417, QR_CODE, RSS_14, RSS_EXPANDED, UPC_A, UPC_E, UPC_EAN_EXTENSION }
enum class EncodeHintType { ERROR_CORRECTION, CHARACTER_SET, MARGIN, QR_VERSION }
class WriterException(m: String) : Exception(m)
