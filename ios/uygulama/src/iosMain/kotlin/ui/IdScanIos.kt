@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.cepatolyesi.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.cepatolyesi.app.AppViewModel
import com.cepatolyesi.app.IdCard
import com.cepatolyesi.app.IosApp
import com.cepatolyesi.app.IosPickers
import com.cepatolyesi.app.IosUi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureSessionPresetHigh
import platform.AVFoundation.AVCaptureVideoDataOutput
import platform.AVFoundation.AVCaptureVideoDataOutputSampleBufferDelegateProtocol
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGImageRelease
import platform.CoreGraphics.CGRectMake
import platform.CoreImage.CIContext
import platform.CoreImage.CIImage
import platform.CoreImage.createCGImage
import platform.CoreMedia.CMSampleBufferGetImageBuffer
import platform.CoreMedia.CMSampleBufferRef
import platform.CoreVideo.CVPixelBufferRef
import platform.Foundation.NSDate
import platform.Foundation.NSSelectorFromString
import platform.Foundation.timeIntervalSince1970
import platform.ImageIO.kCGImagePropertyOrientationRight
import platform.UIKit.NSTextAlignmentCenter
import platform.UIKit.UIButton
import platform.UIKit.UIButtonTypeSystem
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIControlStateNormal
import platform.UIKit.UIFont
import platform.UIKit.UIImage
import platform.UIKit.UILabel
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.Vision.VNImageRequestHandler
import platform.Vision.VNRecognizeTextRequest
import platform.Vision.VNRequestTextRecognitionLevelAccurate
import platform.Vision.VNRecognizedText
import platform.Vision.VNRecognizedTextObservation
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/**
 * Kimlik kartı çekimi (Android'deki IdScanDialog karşılığı): kamera açılır, kartın yazıları iPhone'un Vision
 * okuyucusuyla okunur; kart tanınınca kendiliğinden çekilir. Önce ön yüz, sonra arka yüz; tanınmazsa "Elle çek".
 * onDone: ön ve arka yüz fotoğraf kimlikleri (çekilmediyse boş) ve kimlikten okunan TC no / ad.
 */
@Composable
fun IdScanDialog(vm: AppViewModel, onDone: (front: String, back: String, info: IdCard.Info) -> Unit, onClose: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val close by rememberUpdatedState(onClose)
    val vc = remember { IdController(vm, { f, b, i -> done(f, b, i) }, { close() }) }
    DisposableEffect(Unit) {
        IosUi.top()?.presentViewController(vc, animated = true, completion = null)
        onDispose { vc.finish() }
    }
}

/** Kameradan gelen kareler: yazı okuma ve "Elle çek" için son kare */
private class FrameDelegate(val onFrame: (CIImage, CVPixelBufferRef) -> Unit) : NSObject(), AVCaptureVideoDataOutputSampleBufferDelegateProtocol {
    override fun captureOutput(output: AVCaptureOutput, didOutputSampleBuffer: CMSampleBufferRef?, fromConnection: AVCaptureConnection) {
        val sb = didOutputSampleBuffer ?: return
        val pb = CMSampleBufferGetImageBuffer(sb) ?: return
        onFrame(CIImage.imageWithCVPixelBuffer(pb), pb)
    }
}

private class IdController(
    private val vm: AppViewModel,
    private val onDone: (String, String, IdCard.Info) -> Unit,
    private val onClose: () -> Unit,
) : UIViewController(nibName = null, bundle = null) {
    private val session = AVCaptureSession().apply { sessionPreset = AVCaptureSessionPresetHigh }
    private val preview = AVCaptureVideoPreviewLayer(session = session).apply { videoGravity = AVLayerVideoGravityResizeAspectFill }
    private val queue = dispatch_queue_create("cihazio.kimlik", null)
    private val ci = CIContext.contextWithOptions(null)
    private val heading = UILabel()
    private val sub = UILabel()
    private val hint = UILabel()
    private val frameBox = UIView()
    private val shootBtn = UIButton.buttonWithType(UIButtonTypeSystem)
    private val skipBtn = UIButton.buttonWithType(UIButtonTypeSystem)
    private val doneBtn = UIButton.buttonWithType(UIButtonTypeSystem)

    // Durum (ana iş parçacığında değişir; kamera kuyruğu yalnızca okur)
    private var side = IdCard.Side.FRONT
    private var front = ""
    private var back = ""
    private var info = IdCard.Info()
    private var busy = false
    private var closed = false
    // Kamera kuyruğundakiler
    private var lastFrame: CIImage? = null
    private var lastText = ""
    private var lastOcr = 0.0
    private var streak = 0
    private val delegate = FrameDelegate { img, pb -> frame(img, pb) }

    init { modalPresentationStyle = UIModalPresentationFullScreen }

    override fun viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.blackColor
        view.layer.addSublayer(preview)
        frameBox.layer.borderWidth = 3.0; frameBox.layer.cornerRadius = 14.0
        frameBox.layer.borderColor = UIColor.whiteColor.colorWithAlphaComponent(0.7).CGColor
        view.addSubview(frameBox)
        for (l in listOf(heading, sub, hint)) {
            l.textColor = UIColor.whiteColor; l.textAlignment = NSTextAlignmentCenter; l.numberOfLines = 0
            view.addSubview(l)
        }
        heading.font = UIFont.boldSystemFontOfSize(20.0)
        sub.font = UIFont.systemFontOfSize(15.0); sub.textColor = UIColor.whiteColor.colorWithAlphaComponent(0.75)
        sub.text = "Kartı çerçeveye yerleştirin; tanınınca kendiliğinden çekilir."
        hint.font = UIFont.systemFontOfSize(17.0)
        hint.backgroundColor = UIColor.blackColor.colorWithAlphaComponent(0.45); hint.layer.cornerRadius = 10.0; hint.clipsToBounds = true
        for ((b, t) in listOf(shootBtn to "Elle çek", skipBtn to "Arkayı atla", doneBtn to "Kapat")) {
            b.setTitle(t, forState = UIControlStateNormal)
            b.titleLabel?.font = UIFont.boldSystemFontOfSize(16.0)
            b.setTitleColor(UIColor.whiteColor, forState = UIControlStateNormal)
            b.backgroundColor = if (b == doneBtn) UIColor.colorWithRed(0.48, 0.29, 0.16, 1.0) else UIColor.whiteColor.colorWithAlphaComponent(0.18)
            b.layer.cornerRadius = 22.0
            view.addSubview(b)
        }
        shootBtn.addTarget(this, NSSelectorFromString("shootTapped"), UIControlEventTouchUpInside)
        skipBtn.addTarget(this, NSSelectorFromString("skipTapped"), UIControlEventTouchUpInside)
        doneBtn.addTarget(this, NSSelectorFromString("doneTapped"), UIControlEventTouchUpInside)
        refresh("Kart aranıyor…")
        askAndStart()
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        val (w, h) = view.bounds.useContents { size.width to size.height }
        val (top, bottom) = view.safeAreaInsets.useContents { this.top to this.bottom }
        preview.frame = view.bounds
        heading.setFrame(CGRectMake(16.0, top + 12, w - 32, 28.0))
        sub.setFrame(CGRectMake(16.0, top + 42, w - 32, 44.0))
        val bw = w - 32.0; val bh = bw * 54.0 / 85.6
        val by = (h - bh) / 2 - 20
        frameBox.setFrame(CGRectMake(16.0, by, bw, bh))
        hint.setFrame(CGRectMake(20.0, by + bh + 16, w - 40, 56.0))
        val y = h - bottom - 64
        val bw3 = (w - 48) / 3
        shootBtn.setFrame(CGRectMake(12.0, y, bw3, 46.0))
        skipBtn.setFrame(CGRectMake(24.0 + bw3, y, bw3, 46.0))
        doneBtn.setFrame(CGRectMake(36.0 + 2 * bw3, y, bw3, 46.0))
    }

    private fun refresh(h: String, seen: Boolean = false) {
        heading.text = if (side == IdCard.Side.FRONT) "Kimlik kartı: ön yüz" else "Kimlik kartı: arka yüz"
        hint.text = h
        skipBtn.hidden = side != IdCard.Side.BACK
        doneBtn.setTitle(if (front.isNotEmpty()) "Bitti" else "Kapat", forState = UIControlStateNormal)
        frameBox.layer.borderColor = (if (seen) UIColor.colorWithRed(0.41, 0.94, 0.68, 1.0) else UIColor.whiteColor.colorWithAlphaComponent(0.7)).CGColor
    }

    private fun askAndStart() {
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusAuthorized -> start()
            AVAuthorizationStatusNotDetermined -> AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { ok ->
                dispatch_async(dispatch_get_main_queue()) { if (ok) start() else refresh("Kimliği çekmek için kamera izni gerekiyor (Ayarlar › Cihazio › Kamera).") }
            }
            else -> refresh("Kimliği çekmek için kamera izni gerekiyor (Ayarlar › Cihazio › Kamera).")
        }
    }

    private fun start() {
        val dev = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return refresh("Kamera açılamadı.")
        val input = AVCaptureDeviceInput.deviceInputWithDevice(dev, null) as? AVCaptureDeviceInput ?: return refresh("Kamera açılamadı.")
        if (!session.canAddInput(input)) return refresh("Kamera açılamadı.")
        session.addInput(input)
        val out = AVCaptureVideoDataOutput().apply { alwaysDiscardsLateVideoFrames = true }
        if (!session.canAddOutput(out)) return refresh("Kamera açılamadı.")
        session.addOutput(out)
        out.setSampleBufferDelegate(delegate, queue)
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) { session.startRunning() }
    }

    /** Kamera kuyruğunda: yarım saniyede bir yazıyı oku; istenen yüz art arda 3 kez görülünce çek */
    private fun frame(img: CIImage, pb: CVPixelBufferRef) {
        lastFrame = img
        val now = NSDate().timeIntervalSince1970
        if (busy || closed || now - lastOcr < 0.5) return
        lastOcr = now
        val req = VNRecognizeTextRequest().apply { recognitionLevel = VNRequestTextRecognitionLevelAccurate; usesLanguageCorrection = false }
        val ok = VNImageRequestHandler(cVPixelBuffer = pb, orientation = kCGImagePropertyOrientationRight, options = emptyMap<Any?, Any>()).performRequests(listOf(req), null)
        if (!ok) return
        // Satırlar yukarıdan aşağı, soldan sağa (Vision'da y aşağıdan yukarı artar)
        val obs = req.results.orEmpty().filterIsInstance<VNRecognizedTextObservation>()
            .sortedWith(compareBy({ o -> -o.boundingBox.useContents { origin.y + size.height } }, { o -> o.boundingBox.useContents { origin.x } }))
        val text = obs.mapNotNull { (it.topCandidates(1u).firstOrNull() as? VNRecognizedText)?.string }.joinToString("\n")
        lastText = text
        val s = IdCard.side(text)
        val want = side
        streak = if (s == want) streak + 1 else 0
        val shoot = streak >= 3
        if (shoot) streak = 0
        val seen = s == want
        dispatch_async(dispatch_get_main_queue()) {
            if (busy || closed) return@dispatch_async
            when {
                shoot -> shoot(img, text)
                s != null && s != want -> refresh(if (want == IdCard.Side.BACK) "Bu ön yüz; kartı çevirin." else "Önce ön yüzü gösterin.")
                else -> refresh(if (seen) "Kart görüldü, sabit tutun…" else "Kart aranıyor…", seen)
            }
        }
    }

    /** Kareyi fotoğraf olarak kaydet ve sıradaki yüze geç (ana iş parçacığı) */
    private fun shoot(img: CIImage, text: String) {
        if (busy) return
        busy = true; refresh("Çekiliyor, kıpırdatmayın…", true)
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) {
            val id = runCatching {
                val up = img.imageByApplyingCGOrientation(kCGImagePropertyOrientationRight)
                val cg = ci.createCGImage(up, fromRect = up.extent) ?: return@runCatching null
                val ui = UIImage.imageWithCGImage(cg)
                CGImageRelease(cg)
                IosPickers.save(ui)?.let { vm.photos.add(IosApp, it) }
            }.getOrNull()
            dispatch_async(dispatch_get_main_queue()) {
                busy = false
                if (closed) return@dispatch_async
                if (id == null) return@dispatch_async refresh("Fotoğraf kaydedilemedi, tekrar deneyin.")
                val r = IdCard.read(text)
                info = IdCard.Info(info.tc.ifEmpty { r.tc }, info.name.ifEmpty { r.name })
                if (side == IdCard.Side.FRONT) {
                    if (front.isNotEmpty()) vm.photos.remove(front, null, null)
                    front = id; side = IdCard.Side.BACK; streak = 0
                    refresh("Ön yüz çekildi ✓  Şimdi kartı çevirin.")
                } else {
                    if (back.isNotEmpty()) vm.photos.remove(back, null, null)
                    back = id; onDone(front, back, info)
                }
            }
        }
    }

    @ObjCAction fun shootTapped() { lastFrame?.let { shoot(it, lastText) } ?: refresh("Kamera henüz hazır değil.") }
    @ObjCAction fun skipTapped() { if (!busy) onDone(front, back, info) }
    @ObjCAction fun doneTapped() { if (busy) return; if (front.isNotEmpty()) onDone(front, back, info) else onClose() }

    /** Kapanış (Compose tarafı pencereyi kaldırınca): kamera durur, ekran iner */
    fun finish() {
        if (closed) return
        closed = true
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) { session.stopRunning() }
        presentingViewController?.dismissViewControllerAnimated(true, completion = null)
    }
}
