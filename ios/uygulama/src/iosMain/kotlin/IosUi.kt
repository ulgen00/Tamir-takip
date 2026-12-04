package com.cepatolyesi.app

import java.io.File
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIPrintInfo
import platform.UIKit.UIPrintInfoOutputType
import platform.UIKit.UIPrintInteractionController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** iPhone'un kendi pencereleri: paylaşma menüsü ve AirPrint yazdırma */
object IosUi {
    /** En üstteki ekran (açık pencere varsa o) */
    fun top(): UIViewController? {
        var vc = UIApplication.sharedApplication.keyWindow?.rootViewController
        while (vc?.presentedViewController != null) vc = vc.presentedViewController
        return vc
    }
    /** Paylaşma menüsü (WhatsApp, Mail, Dosyalar'a kaydet, AirDrop...) */
    fun share(items: List<Any>) = dispatch_async(dispatch_get_main_queue()) {
        val top = top() ?: return@dispatch_async
        val a = UIActivityViewController(activityItems = items, applicationActivities = null)
        // iPad'de pencere bir noktaya bağlanmalı
        a.popoverPresentationController?.sourceView = top.view
        top.presentViewController(a, animated = true, completion = null)
    }
    /** Yazdırma (AirPrint yazıcılar; "PDF olarak kaydet" de paylaşmadan yapılır) */
    fun print(f: File, name: String) = dispatch_async(dispatch_get_main_queue()) {
        val pc = UIPrintInteractionController.sharedPrintController
        pc.printInfo = UIPrintInfo.printInfo().apply { jobName = name; outputType = UIPrintInfoOutputType.UIPrintInfoOutputGeneral }
        pc.printingItem = NSURL.fileURLWithPath(f.path)
        pc.presentAnimated(true, completionHandler = null)
    }
}

/** Fişi yazdır (Android'deki ReceiptPrint.kt karşılığı) */
@Suppress("UNUSED_PARAMETER")
fun Receipt.print(ctx: android.content.Context, f: File, name: String) = IosUi.print(f, name)
