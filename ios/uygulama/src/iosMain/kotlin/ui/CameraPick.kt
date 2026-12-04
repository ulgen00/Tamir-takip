@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
package com.cepatolyesi.app.ui

import platform.AVFoundation.AVCaptureAutoFocusRangeRestrictionNear
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceDiscoverySession
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInDualCamera
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInDualWideCamera
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInTripleCamera
import platform.AVFoundation.AVCaptureDeviceTypeBuiltInWideAngleCamera
import platform.AVFoundation.AVCaptureFocusModeContinuousAutoFocus
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.autoFocusRangeRestriction
import platform.AVFoundation.deviceType
import platform.AVFoundation.autoFocusRangeRestrictionSupported
import platform.AVFoundation.focusMode
import platform.AVFoundation.isFocusModeSupported
import platform.AVFoundation.virtualDeviceSwitchOverVideoZoomFactors
import platform.AVFoundation.videoZoomFactor
import platform.Foundation.NSNumber

/**
 * Yakından okumak için arka kamera: iPhone'da birden çok kamera varsa (Pro: üçlü, diğerleri: ikili geniş) birleşik kamera
 * seçilir; telefon barkoda yaklaşınca iPhone kendiliğinden ultra geniş (yakın odaklı, "makro") kameraya geçer.
 * Görüntü normal (geniş) kameranınki gibi başlar; odak yakına öncelik verir.
 */
fun closeUpCamera(): AVCaptureDevice? {
    val types = listOf(AVCaptureDeviceTypeBuiltInTripleCamera, AVCaptureDeviceTypeBuiltInDualWideCamera, AVCaptureDeviceTypeBuiltInDualCamera, AVCaptureDeviceTypeBuiltInWideAngleCamera)
    val found = AVCaptureDeviceDiscoverySession.discoverySessionWithDeviceTypes(types, AVMediaTypeVideo, AVCaptureDevicePositionBack).devices
        .filterIsInstance<AVCaptureDevice>()
    // Listede sıra korunmaz: tercih sırasına göre seç
    return types.firstNotNullOfOrNull { t -> found.firstOrNull { it.deviceType == t } } ?: AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo)
}

/** Kamera açıldıktan sonra: birleşik kamerada geniş açı görüntüsüyle başla, yakına odaklan */
fun setUpCloseUp(dev: AVCaptureDevice) {
    if (!dev.lockForConfiguration(null)) return
    runCatching {
        // Üçlü/ikili geniş kamerada 1x = ultra geniş; ilk geçiş noktası (genelde 2) normal kameranın görüntüsü
        val wide = dev.deviceType == AVCaptureDeviceTypeBuiltInTripleCamera || dev.deviceType == AVCaptureDeviceTypeBuiltInDualWideCamera
        if (wide) (dev.virtualDeviceSwitchOverVideoZoomFactors.firstOrNull() as? NSNumber)?.doubleValue?.let { dev.videoZoomFactor = it }
        if (dev.isFocusModeSupported(AVCaptureFocusModeContinuousAutoFocus)) dev.focusMode = AVCaptureFocusModeContinuousAutoFocus
        if (dev.autoFocusRangeRestrictionSupported) dev.autoFocusRangeRestriction = AVCaptureAutoFocusRangeRestrictionNear
    }
    dev.unlockForConfiguration()
}
