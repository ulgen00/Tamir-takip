@file:Suppress("unused", "PackageDirectoryMismatch")
package java.lang

/**
 * java.lang.Long.toString(sayı, taban).
 * Objective-C'ye açılmaz: Kotlin'in kendi Long kutusu çerçevede zaten "CihazioKitLong" adını kullanıyor,
 * ikisi aynı adı alınca Xcode bağlamada "symbol multiply defined" hatası veriyordu.
 */
@OptIn(kotlin.experimental.ExperimentalObjCRefinement::class)
@kotlin.native.HiddenFromObjC
object Long { fun toString(v: kotlin.Long, radix: Int): String = v.toString(radix) }
