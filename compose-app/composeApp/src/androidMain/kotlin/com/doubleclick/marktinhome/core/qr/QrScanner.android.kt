package com.doubleclick.marktinhome.core.qr

import android.content.pm.PackageManager
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * A CameraX [PreviewView] bound to the screen's lifecycle, with an [ImageAnalysis] (latest frame only)
 * read by ML Kit for QR codes. Codes reach [onCode] on the main thread; everything is unbound when the
 * view leaves the composition.
 */
@Composable
actual fun QrScannerView(modifier: Modifier, onCode: (String) -> Unit, onUnavailable: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnCode by rememberUpdatedState(onCode)
    val latestOnUnavailable by rememberUpdatedState(onUnavailable)
    val previewView = remember(context) {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }

    AndroidView(factory = { previewView }, modifier = modifier)

    DisposableEffect(lifecycleOwner, previewView) {
        var disposed = false
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val analysisExecutor = Executors.newSingleThreadExecutor()
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
        val preview = Preview.Builder().build()
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        var provider: ProcessCameraProvider? = null

        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            latestOnUnavailable()
        } else {
            val providerFuture = ProcessCameraProvider.getInstance(context)
            providerFuture.addListener({
                if (disposed) return@addListener
                try {
                    val cameraProvider = providerFuture.get()
                    val selector = when {
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> null
                    }
                    if (selector == null) {
                        latestOnUnavailable()
                        return@addListener
                    }
                    preview.setSurfaceProvider(previewView.surfaceProvider)
                    analysis.setAnalyzer(analysisExecutor) { image ->
                        readQr(scanner, image, mainExecutor) { code -> if (!disposed) latestOnCode(code) }
                    }
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                    provider = cameraProvider
                } catch (_: Exception) {
                    // No camera service, the camera is in use, or the binding was refused.
                    if (!disposed) latestOnUnavailable()
                }
            }, mainExecutor)
        }

        onDispose {
            disposed = true
            analysis.clearAnalyzer()
            provider?.unbind(preview, analysis)
            analysisExecutor.shutdown()
            scanner.close()
        }
    }
}

/** Reads one frame; the frame is closed when ML Kit is done, so the next one can come. */
@OptIn(ExperimentalGetImage::class)
private fun readQr(scanner: BarcodeScanner, image: ImageProxy, mainExecutor: Executor, onCode: (String) -> Unit) {
    val mediaImage = image.image
    if (mediaImage == null) {
        image.close()
        return
    }
    try {
        scanner.process(InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees))
            .addOnSuccessListener(mainExecutor) { codes ->
                codes.firstNotNullOfOrNull { it.rawValue }?.let(onCode)
            }
            .addOnCompleteListener { image.close() }
    } catch (_: Exception) {
        // The scanner was closed while the frame was on its way.
        image.close()
    }
}
