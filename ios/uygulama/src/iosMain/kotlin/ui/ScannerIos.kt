@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
package com.cepatolyesi.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.cepatolyesi.app.IosUi
import com.cepatolyesi.app.imeiFromAll
import kotlinx.cinterop.ObjCAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.Vision.VNBarcodeObservation
import platform.Vision.VNDetectBarcodesRequest
import platform.Vision.VNImageRequestHandler
import kotlinx.cinterop.useContents
import platform.AVFoundation.AVAuthorizationStatusAuthorized
import platform.AVFoundation.AVAuthorizationStatusNotDetermined
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureTorchModeOff
import platform.AVFoundation.AVCaptureTorchModeOn
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeCode128Code
import platform.AVFoundation.AVMetadataObjectTypeCode39Code
import platform.AVFoundation.AVMetadataObjectTypeDataMatrixCode
import platform.AVFoundation.AVMetadataObjectTypeEAN13Code
import platform.AVFoundation.AVMetadataObjectTypeEAN8Code
import platform.AVFoundation.AVMetadataObjectTypeITF14Code
import platform.AVFoundation.AVMetadataObjectTypeInterleaved2of5Code
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.AVFoundation.AVMetadataObjectTypeUPCECode
import platform.AVFoundation.authorizationStatusForMediaType
import platform.AVFoundation.hasTorch
import platform.AVFoundation.requestAccessForMediaType
import platform.AVFoundation.torchMode
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSSelectorFromString
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.NSTextAlignmentCenter
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIButton
import platform.UIKit.UIButtonTypeSystem
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIControlStateNormal
import platform.UIKit.UIFont
import platform.UIKit.UILabel
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue
import platform.darwin.dispatch_get_main_queue

/** Fotoğraftaki barkodlar (iPhone'un Vision okuyucusu); fotoğraf açılamazsa null */
suspend fun scanPhoto(ctx: Context, uri: Uri): List<String>? = withContext(Dispatchers.IO) {
    runCatching {
        val url = NSURL.fileURLWithPath(uri.path ?: return@runCatching null)
        val req = VNDetectBarcodesRequest()
        val ok = VNImageRequestHandler(uRL = url, options = emptyMap<Any?, Any>()).performRequests(listOf(req), null)
        if (!ok) null else req.results.orEmpty().mapNotNull { (it as? VNBarcodeObservation)?.payloadStringValue }
    }.getOrNull()
}

/** Kamera: IMEI barkodu görülünce onImei çağrılır ve kapanır (Android'deki ScannerDialog) */
@Composable
fun ScannerDialog(onImei: (String) -> Unit, onClose: () -> Unit) =
    BarcodeScanDialog("IMEI barkodunu çerçeveye getirin", "Barkod görüldü ama IMEI değil. IMEI barkodunu çerçeveye getirin.",
        pick = { imeiFromAll(it) }, continuous = false, onCode = onImei, onClose = onClose)

/**
 * Genel barkod okuyucu (Android'deki BarcodeScanDialog): iPhone'un kendi barkod okuyucusu (AVFoundation), tam ekran.
 * pick: okunan barkodlardan uygun olanı seçer (null: uygun değil). continuous: okudukça kapanmaz (stok sayımı); aynı barkod 1,5 sn içinde tekrar sayılmaz.
 */
@Composable
fun BarcodeScanDialog(startHint: String, wrongHint: String = startHint, pick: (List<String>) -> String? = { it.firstOrNull() },
                      continuous: Boolean = false, status: String = "", onCode: (String) -> Unit, onClose: () -> Unit) {
    val code by rememberUpdatedState(onCode)
    val close by rememberUpdatedState(onClose)
    val choose by rememberUpdatedState(pick)
    val vc = remember { ScanController(startHint, wrongHint, continuous, { choose(it) }, { code(it) }, { close() }) }
    DisposableEffect(Unit) {
        IosUi.top()?.presentViewController(vc, animated = true, completion = null)
        onDispose { vc.finish() }
    }
    LaunchedEffect(status) { vc.setStatus(status) }
}

private val CODE_TYPES = listOf(
    AVMetadataObjectTypeCode128Code, AVMetadataObjectTypeCode39Code, AVMetadataObjectTypeEAN13Code, AVMetadataObjectTypeEAN8Code,
    AVMetadataObjectTypeUPCECode, AVMetadataObjectTypeITF14Code, AVMetadataObjectTypeInterleaved2of5Code,
    AVMetadataObjectTypeQRCode, AVMetadataObjectTypeDataMatrixCode,
)

/** Okunan barkodları ana iş parçacığında bildirir */
private class CodeDelegate(val onCodes: (List<String>) -> Unit) : NSObject(), AVCaptureMetadataOutputObjectsDelegateProtocol {
    override fun captureOutput(output: AVCaptureOutput, didOutputMetadataObjects: List<*>, fromConnection: AVCaptureConnection) {
        val values = didOutputMetadataObjects.mapNotNull { (it as? AVMetadataMachineReadableCodeObject)?.stringValue }
        if (values.isNotEmpty()) onCodes(values)
    }
}

/** Tam ekran kamera: çerçeve, ipucu, sayım durumu, fener ve Kapat/Bitti */
private class ScanController(
    private val startHint: String, private val wrongHint: String, private val continuous: Boolean,
    private val pick: (List<String>) -> String?, private val onCode: (String) -> Unit, private val onClose: () -> Unit,
) : UIViewController(nibName = null, bundle = null) {
    private val session = AVCaptureSession()
    private val preview = AVCaptureVideoPreviewLayer(session = session).apply { videoGravity = AVLayerVideoGravityResizeAspectFill }
    private val hint = UILabel()
    private val statusLabel = UILabel()
    private val frameBox = UIView()
    private val closeButton = UIButton.buttonWithType(UIButtonTypeSystem)
    private val torchButton = UIButton.buttonWithType(UIButtonTypeSystem)
    private var done = false
    private var closed = false
    private var lastCode = ""
    private var lastAt = 0.0
    private val delegate = CodeDelegate { found(it) }

    init { modalPresentationStyle = UIModalPresentationFullScreen }

    override fun viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.blackColor
        view.layer.addSublayer(preview)
        frameBox.layer.borderColor = UIColor.whiteColor.colorWithAlphaComponent(0.7).CGColor
        frameBox.layer.borderWidth = 2.0; frameBox.layer.cornerRadius = 14.0
        view.addSubview(frameBox)
        for (l in listOf(hint, statusLabel)) {
            l.textColor = UIColor.whiteColor; l.textAlignment = NSTextAlignmentCenter; l.numberOfLines = 0
            l.backgroundColor = UIColor.blackColor.colorWithAlphaComponent(0.45); l.layer.cornerRadius = 10.0; l.clipsToBounds = true
            view.addSubview(l)
        }
        hint.font = UIFont.systemFontOfSize(17.0); hint.text = startHint
        statusLabel.font = UIFont.boldSystemFontOfSize(19.0); statusLabel.hidden = true
        closeButton.setTitle(if (continuous) "Bitti" else "Kapat", forState = UIControlStateNormal)
        torchButton.setTitle("Fener", forState = UIControlStateNormal)
        for (b in listOf(closeButton, torchButton)) {
            b.titleLabel?.font = UIFont.boldSystemFontOfSize(18.0)
            b.setTitleColor(UIColor.whiteColor, forState = UIControlStateNormal)
            b.backgroundColor = UIColor.colorWithRed(0.48, 0.29, 0.16, 1.0); b.layer.cornerRadius = 24.0
            view.addSubview(b)
        }
        closeButton.addTarget(this, NSSelectorFromString("closeTapped"), UIControlEventTouchUpInside)
        torchButton.addTarget(this, NSSelectorFromString("torchTapped"), UIControlEventTouchUpInside)
        askAndStart()
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        val (w, h) = view.bounds.useContents { size.width to size.height }
        val (top, bottom) = view.safeAreaInsets.useContents { this.top to this.bottom }
        preview.frame = view.bounds
        val bw = w - 48.0; val bh = bw * 0.6
        val by = (h - bh) / 2 - 40
        frameBox.setFrame(CGRectMake(24.0, by, bw, bh))
        hint.setFrame(CGRectMake(20.0, by + bh + 18, w - 40, 64.0))
        statusLabel.setFrame(CGRectMake(20.0, maxOf(top + 16, by - 70), w - 40, 50.0))
        val btnY = h - bottom - 72
        closeButton.setFrame(CGRectMake(w / 2 + 8, btnY, w / 2 - 32, 50.0))
        torchButton.setFrame(CGRectMake(24.0, btnY, w / 2 - 32, 50.0))
    }

    private fun askAndStart() {
        when (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo)) {
            AVAuthorizationStatusAuthorized -> start()
            AVAuthorizationStatusNotDetermined -> AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { ok ->
                dispatch_async(dispatch_get_main_queue()) { if (ok) start() else denied() }
            }
            else -> denied()
        }
    }

    private fun denied() {
        hint.text = "Kamera izni kapalı. Ayarlar › Cihazio › Kamera'yı açın."
        torchButton.setTitle("Ayarlar", forState = UIControlStateNormal)
    }

    private fun start() {
        val dev = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: run { hint.text = "Kamera açılamadı."; return }
        val input = AVCaptureDeviceInput.deviceInputWithDevice(dev, null) as? AVCaptureDeviceInput ?: run { hint.text = "Kamera açılamadı."; return }
        if (!session.canAddInput(input)) { hint.text = "Kamera açılamadı."; return }
        session.addInput(input)
        val out = AVCaptureMetadataOutput()
        if (!session.canAddOutput(out)) { hint.text = "Kamera açılamadı."; return }
        session.addOutput(out)
        out.setMetadataObjectsDelegate(delegate, dispatch_get_main_queue())
        out.metadataObjectTypes = CODE_TYPES.filter { t -> out.availableMetadataObjectTypes.contains(t) }
        torchButton.hidden = !dev.hasTorch
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) { session.startRunning() }
    }

    private fun found(values: List<String>) {
        if (done || closed) return
        val c = pick(values)
        val now = NSDate().timeIntervalSince1970
        if (c == null) { hint.text = wrongHint; return }
        if (!continuous) { done = true; onCode(c); return }
        if (c != lastCode || now - lastAt > 1.5) { lastCode = c; lastAt = now; onCode(c); hint.text = startHint } else lastAt = now
    }

    fun setStatus(s: String) { statusLabel.text = s; statusLabel.hidden = s.isEmpty() }

    @ObjCAction fun closeTapped() { onClose() }

    @ObjCAction fun torchTapped() {
        if (AVCaptureDevice.authorizationStatusForMediaType(AVMediaTypeVideo) != AVAuthorizationStatusAuthorized) {
            NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let { UIApplication.sharedApplication.openURL(it, options = emptyMap<Any?, Any>(), completionHandler = null) }
            return
        }
        val dev = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return
        if (!dev.hasTorch) return
        if (dev.lockForConfiguration(null)) {
            dev.torchMode = if (dev.torchMode == AVCaptureTorchModeOn) AVCaptureTorchModeOff else AVCaptureTorchModeOn
            dev.unlockForConfiguration()
        }
    }

    /** Kapanış (Compose tarafı pencereyi kaldırınca): kamera durur, ekran iner */
    fun finish() {
        if (closed) return
        closed = true
        AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)?.let { d ->
            if (d.hasTorch && d.torchMode == AVCaptureTorchModeOn && d.lockForConfiguration(null)) { d.torchMode = AVCaptureTorchModeOff; d.unlockForConfiguration() }
        }
        dispatch_async(dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)) { session.stopRunning() }
        presentingViewController?.dismissViewControllerAnimated(true, completion = null)
    }
}
