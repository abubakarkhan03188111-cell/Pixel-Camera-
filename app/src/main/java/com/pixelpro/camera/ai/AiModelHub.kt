package com.pixelpro.camera.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

data class BundledAssetStatus(
    val tfliteModels: List<String>,
    val lutFiles: List<String>,
    val totalAssetBytes: Long,
    val openCvReady: Boolean
)

object AiModelHub {

    fun inspectBundledAssets(context: Context): BundledAssetStatus {
        val am = context.assets
        val models = mutableListOf<String>()
        val luts = mutableListOf<String>()
        var totalBytes = 0L

        try {
            am.list("models")?.forEach { name ->
                if (name.endsWith(".tflite")) {
                    models.add(name)
                    runCatching { am.openFd("models/$name").use { totalBytes += it.length } }
                }
            }
            am.list("models/lut_pack_cinema")?.forEach { name ->
                if (name.endsWith(".cube")) {
                    luts.add(name)
                    runCatching { am.openFd("models/lut_pack_cinema/$name").use { totalBytes += it.length } }
                }
            }
        } catch (_: Throwable) {
        }

        return BundledAssetStatus(
            tfliteModels = models.sorted(),
            lutFiles = luts.sorted(),
            totalAssetBytes = totalBytes,
            openCvReady = OpenCvVisionProcessor.ensureInitialized()
        )
    }

    fun loadTfliteInterpreter(context: Context, assetPath: String): Interpreter? {
        return try {
            val afd = context.assets.openFd(assetPath)
            val buffer: MappedByteBuffer = FileInputStream(afd.fileDescriptor).channel.map(
                FileChannel.MapMode.READ_ONLY,
                afd.startOffset,
                afd.declaredLength
            )
            afd.close()
            Interpreter(buffer, Interpreter.Options().apply { setNumThreads(4) })
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Synchronous helper (called on camera background executor) using bundled ML Kit Face Detection
     * to locate the primary face rectangle for OpenCV Portrait Bokeh protection.
     */
    fun detectPrimaryFaceRectSync(bitmap: Bitmap): Rect? {
        var found: Rect? = null
        val latch = CountDownLatch(1)
        try {
            val opts = FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .build()
            val detector = FaceDetection.getClient(opts)
            detector.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { faces ->
                    found = faces.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }?.boundingBox
                    latch.countDown()
                }
                .addOnFailureListener { latch.countDown() }
            latch.await(1200, TimeUnit.MILLISECONDS)
            detector.close()
        } catch (_: Throwable) {
        }
        return found
    }

    /**
     * Synchronous helper (called on background executor) using bundled ML Kit Barcode/QR Scanner.
     */
    fun scanQrOrBarcodeSync(bitmap: Bitmap): String? {
        var qrValue: String? = null
        val latch = CountDownLatch(1)
        try {
            val scanner = BarcodeScanning.getClient()
            scanner.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { barcodes ->
                    qrValue = barcodes.firstOrNull()?.rawValue
                    latch.countDown()
                }
                .addOnFailureListener { latch.countDown() }
            latch.await(1200, TimeUnit.MILLISECONDS)
            scanner.close()
        } catch (_: Throwable) {
        }
        return qrValue
    }
}
