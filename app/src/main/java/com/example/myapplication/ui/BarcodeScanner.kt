package com.example.myapplication.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import android.view.ViewGroup
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

@Composable
fun BarcodeScannerView(
    triggerFlash: Boolean = false,
    showCloseButton: Boolean = true,
    recognizeText: Boolean = false,
    onTextDetected: (String) -> Unit = {},
    captureRequestId: Int = 0,
    onProductImageCaptured: (Bitmap) -> Unit = {},
    onCaptureError: (String) -> Unit = {},
    onBarcodeDetected: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { ContextCompat.getMainExecutor(context) }

    val scannerOptions = remember {
        BarcodeScannerOptions.Builder()
            // Formats des produits en magasin : plus rapide et moins de faux positifs que FORMAT_ALL_FORMATS
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_QR_CODE
            )
            .build()
    }
    val barcodeScanner = remember { BarcodeScanning.getClient(scannerOptions) }
    val textRecognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    var textDelivered by remember(recognizeText) { mutableStateOf(false) }

    val cameraController = remember {
        LifecycleCameraController(context)
    }

    androidx.compose.runtime.LaunchedEffect(captureRequestId) {
        if (captureRequestId > 0) {
            cameraController.takePicture(
                executor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        try {
                            val source = image.toBitmap()
                            val rotation = image.imageInfo.rotationDegrees.toFloat()
                            val bitmap = if (rotation == 0f) source else {
                                val matrix = Matrix().apply { postRotate(rotation) }
                                Bitmap.createBitmap(
                                    source, 0, 0, source.width, source.height, matrix, true
                                )
                            }
                            onProductImageCaptured(bitmap)
                        } catch (error: Exception) {
                            onCaptureError(error.message ?: "Photo impossible")
                        } finally {
                            image.close()
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        onCaptureError(exception.message ?: "Photo impossible")
                    }
                }
            )
        }
    }

    androidx.compose.runtime.LaunchedEffect(triggerFlash) {
        if (triggerFlash) {
            cameraController.enableTorch(true)
            kotlinx.coroutines.delay(50)
            cameraController.enableTorch(false)
        }
    }

    DisposableEffect(lifecycleOwner, recognizeText) {
        val detectors = if (recognizeText) {
            listOf(barcodeScanner, textRecognizer)
        } else {
            listOf(barcodeScanner)
        }
        cameraController.setImageAnalysisAnalyzer(
            executor,
            MlKitAnalyzer(
                detectors,
                COORDINATE_SYSTEM_VIEW_REFERENCED,
                executor
            ) { result: MlKitAnalyzer.Result? ->
                try {
                    val barcodes = result?.getValue(barcodeScanner)
                    if (!barcodes.isNullOrEmpty()) {
                        val firstBarcode = barcodes[0].rawValue
                        if (firstBarcode != null) {
                            onBarcodeDetected(firstBarcode)
                        }
                    }

                    if (recognizeText && !textDelivered) {
                        val recognizedText = result?.getValue(textRecognizer)?.text
                        if (!recognizedText.isNullOrBlank()) {
                            textDelivered = true
                            onTextDetected(recognizedText)
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("BarcodeScanner", "ML Kit Error", e)
                }
            }
        )
        cameraController.bindToLifecycle(lifecycleOwner)
        onDispose {
            cameraController.unbind()
        }
    }

    DisposableEffect(barcodeScanner, textRecognizer) {
        onDispose {
            barcodeScanner.close()
            textRecognizer.close()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    controller = cameraController
                }
            }
        )

        if (showCloseButton) {
            Button(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            ) {
                Text("Fermer le scanner")
            }
        }
    }
}
