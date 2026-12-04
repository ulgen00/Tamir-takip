@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.cepatolyesi.app

import android.net.Uri
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.Foundation.writeToFile
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIGraphicsImageRendererFormat
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.UIKit.UIModalPresentationFullScreen
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** iPhone'un fotoğraf seçici, kamera ve dosya pencereleri (Android'deki ActivityResultContracts karşılığı) */
object IosPickers {
    private const val MAX = 1280.0
    // Pencere açıkken temsilci (delegate) silinmesin diye burada tutulur
    private var keep: NSObject? = null

    /** Galeriden en çok max fotoğraf; her biri küçültülüp geçici JPEG dosyası olarak döner */
    fun pickImages(max: Int, done: (List<Uri>) -> Unit) {
        val top = IosUi.top() ?: return done(emptyList())
        val conf = PHPickerConfiguration().apply { selectionLimit = max.toLong(); filter = PHPickerFilter.imagesFilter }
        val picker = PHPickerViewController(configuration = conf)
        val d = object : NSObject(), PHPickerViewControllerDelegateProtocol {
            override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
                picker.dismissViewControllerAnimated(true, completion = null)
                keep = null
                val results = didFinishPicking.filterIsInstance<PHPickerResult>()
                if (results.isEmpty()) return done(emptyList())
                val out = arrayOfNulls<Uri>(results.size)
                var left = results.size
                results.forEachIndexed { i, r ->
                    r.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { data, _ ->
                        val u = data?.let { UIImage.imageWithData(it) }?.let { save(it) }
                        dispatch_async(dispatch_get_main_queue()) {
                            out[i] = u
                            if (--left == 0) done(out.filterNotNull())
                        }
                    }
                }
            }
        }
        keep = d
        picker.delegate = d
        top.presentViewController(picker, animated = true, completion = null)
    }

    /** Kamerayla tek fotoğraf (izni iPhone kendisi sorar); iptal ya da hata: null */
    fun takePhoto(done: (Uri?) -> Unit) {
        val top = IosUi.top() ?: return done(null)
        val cam = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        if (!UIImagePickerController.isSourceTypeAvailable(cam)) return done(null)
        val picker = UIImagePickerController().apply { sourceType = cam; modalPresentationStyle = UIModalPresentationFullScreen }
        val d = object : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
            override fun imagePickerController(picker: UIImagePickerController, didFinishPickingMediaWithInfo: Map<Any?, *>) {
                picker.dismissViewControllerAnimated(true, completion = null)
                keep = null
                done((didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage)?.let { save(it) })
            }
            override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
                picker.dismissViewControllerAnimated(true, completion = null)
                keep = null
                done(null)
            }
        }
        keep = d
        picker.delegate = d
        top.presentViewController(picker, animated = true, completion = null)
    }

    /** Uzun kenarı en çok 1280 piksel, yönü düzeltilmiş JPEG (iPhone fotoğrafları yan kaydedilebilir) */
    private fun save(img: UIImage): Uri? = runCatching {
        val (w, h) = img.size.useContents { width to height }
        if (w <= 0.0 || h <= 0.0) return null
        val s = minOf(1.0, MAX / maxOf(w, h))
        val tw = maxOf(1.0, (w * s).toInt().toDouble()); val th = maxOf(1.0, (h * s).toInt().toDouble())
        val fmt = UIGraphicsImageRendererFormat.defaultFormat().apply { scale = 1.0; opaque = true }
        val r = UIGraphicsImageRenderer(size = CGSizeMake(tw, th), format = fmt)
        val norm = r.imageWithActions { _ -> img.drawInRect(CGRectMake(0.0, 0.0, tw, th)) }
        val data: NSData = UIImageJPEGRepresentation(norm, 0.85) ?: return null
        val path = NSTemporaryDirectory().trimEnd('/') + "/foto-" + NSUUID().UUIDString + ".jpg"
        if (!data.writeToFile(path, atomically = true)) return null
        Uri.fromFile(java.io.File(path))
    }.getOrNull()

    fun saveFile(name: String, done: (Uri?) -> Unit) { soon(); done(null) }
    fun openFile(done: (Uri?) -> Unit) { soon(); done(null) }
    private fun soon() = android.widget.Toast.makeText(IosApp, "Bu özellik iPhone sürümüne yakında eklenecek.", 1).show()
}
