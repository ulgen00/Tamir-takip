@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.cepatolyesi.app

import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSNotification
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSSelectorFromString
import platform.Foundation.NSValue
import platform.UIKit.CGRectValue
import platform.UIKit.UIApplication
import platform.UIKit.UIButton
import platform.UIKit.UIButtonTypeSystem
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIControlStateNormal
import platform.UIKit.UIFont
import platform.UIKit.UIKeyboardFrameEndUserInfoKey
import platform.UIKit.UIKeyboardWillHideNotification
import platform.UIKit.UIKeyboardWillShowNotification
import platform.UIKit.accessibilityLabel
import platform.UIKit.endEditing
import platform.darwin.NSObject

/**
 * Klavyenin hemen üstünde sağda "Klavyeyi kapat" düğmesi (iPhone'da sayı klavyesinde Enter yok, klavye kapanmıyordu).
 * iPhone'un kendi düğmesi pencerenin en üstüne konur; böylece alttan açılan formların üstünde de görünür.
 */
object KeyboardCloser {
    private var button: UIButton? = null
    private var installed = false

    private class Target : NSObject() {
        @ObjCAction fun close() {
            // Yazı alanı klavyeyi bırakır (Compose'un açık penceresi de dahil, bütün pencerede)
            UIApplication.sharedApplication.sendAction(NSSelectorFromString("resignFirstResponder"), to = null, from = null, forEvent = null)
            UIApplication.sharedApplication.keyWindow?.endEditing(true)
            button?.hidden = true
        }
    }
    private val target = Target()

    fun install() {
        if (installed) return
        installed = true
        val nc = NSNotificationCenter.defaultCenter
        nc.addObserverForName(UIKeyboardWillShowNotification, null, NSOperationQueue.mainQueue) { n -> show(n) }
        nc.addObserverForName(UIKeyboardWillHideNotification, null, NSOperationQueue.mainQueue) { _ -> button?.hidden = true }
    }

    private fun show(n: NSNotification?) {
        val window = UIApplication.sharedApplication.keyWindow ?: return
        val top = (n?.userInfo?.get(UIKeyboardFrameEndUserInfoKey) as? NSValue)?.CGRectValue()?.useContents { origin.y } ?: return
        val w = window.bounds.useContents { size.width }
        val b = button ?: UIButton.buttonWithType(UIButtonTypeSystem).apply {
            setTitle("Klavyeyi kapat  ⌄", forState = UIControlStateNormal)
            titleLabel?.font = UIFont.boldSystemFontOfSize(15.0)
            setTitleColor(UIColor.whiteColor, forState = UIControlStateNormal)
            backgroundColor = UIColor.colorWithRed(0.36, 0.22, 0.12, 0.92)
            layer.cornerRadius = 18.0
            accessibilityLabel = "Klavyeyi kapat"
            addTarget(target, NSSelectorFromString("close"), UIControlEventTouchUpInside)
        }.also { button = it }
        val bw = 160.0; val bh = 36.0
        b.setFrame(CGRectMake(w - bw - 10.0, top - bh - 8.0, bw, bh))
        if (b.superview != window) { b.removeFromSuperview(); window.addSubview(b) }
        window.bringSubviewToFront(b)
        b.hidden = false
    }
}
