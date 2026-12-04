package com.pixelpro.camera.ai

import android.graphics.Bitmap
import android.graphics.Rect
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

object OpenCvVisionProcessor {

    @Volatile
    var isInitialized: Boolean = false
        private set

    fun ensureInitialized(): Boolean {
        if (isInitialized) return true
        return try {
            isInitialized = OpenCVLoader.initLocal()
            isInitialized
        } catch (_: Throwable) {
            isInitialized = false
            false
        }
    }

    /**
     * Real OpenCV CLAHE (Contrast Limited Adaptive Histogram Equalization) in Lab color space
     * for authentic Ultra HDR local dynamic range tone-mapping.
     */
    fun applyUltraHdrClahe(src: Bitmap, clipLimit: Double = 2.6): Bitmap {
        if (!ensureInitialized()) return src
        return try {
            val rgba = Mat()
            Utils.bitmapToMat(src, rgba)
            val bgr = Mat()
            Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
            val lab = Mat()
            Imgproc.cvtColor(bgr, lab, Imgproc.COLOR_BGR2Lab)

            val channels = ArrayList<Mat>(3)
            Core.split(lab, channels)
            val clahe = Imgproc.createCLAHE(clipLimit, Size(8.0, 8.0))
            val lEnhanced = Mat()
            clahe.apply(channels[0], lEnhanced)
            channels[0].release()
            channels[0] = lEnhanced

            Core.merge(channels, lab)
            Imgproc.cvtColor(lab, bgr, Imgproc.COLOR_Lab2BGR)
            Imgproc.cvtColor(bgr, rgba, Imgproc.COLOR_BGR2RGBA)

            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rgba, out)

            channels.forEach { it.release() }
            lab.release()
            bgr.release()
            rgba.release()
            out
        } catch (_: Throwable) {
            src
        }
    }

    /**
     * Real OpenCV Bilateral Filter for Night Sight edge-preserving noise reduction.
     */
    fun applyNightDenoise(src: Bitmap): Bitmap {
        if (!ensureInitialized()) return src
        return try {
            val rgba = Mat()
            Utils.bitmapToMat(src, rgba)
            val rgb = Mat()
            Imgproc.cvtColor(rgba, rgb, Imgproc.COLOR_RGBA2RGB)
            val denoised = Mat()
            Imgproc.bilateralFilter(rgb, denoised, 7, 45.0, 45.0)
            Imgproc.cvtColor(denoised, rgba, Imgproc.COLOR_RGB2RGBA)

            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rgba, out)

            denoised.release()
            rgb.release()
            rgba.release()
            out
        } catch (_: Throwable) {
            src
        }
    }

    /**
     * Real OpenCV Adaptive Threshold + Sharpen for crisp Document Scan output.
     */
    fun applyDocumentScanEnhance(src: Bitmap): Bitmap {
        if (!ensureInitialized()) return src
        return try {
            val rgba = Mat()
            Utils.bitmapToMat(src, rgba)
            val gray = Mat()
            Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
            val enhanced = Mat()
            Imgproc.adaptiveThreshold(
                gray, enhanced, 255.0,
                Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C,
                Imgproc.THRESH_BINARY, 21, 10.0
            )
            Imgproc.cvtColor(enhanced, rgba, Imgproc.COLOR_GRAY2RGBA)

            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(rgba, out)

            enhanced.release()
            gray.release()
            rgba.release()
            out
        } catch (_: Throwable) {
            src
        }
    }

    /**
     * Real OpenCV Gaussian Portrait Bokeh preserving detected subject/face region sharp.
     */
    fun applyPortraitBokeh(src: Bitmap, focusRect: Rect?, blurKernel: Int = 31): Bitmap {
        if (!ensureInitialized()) return src
        return try {
            val k = if (blurKernel % 2 == 0) blurKernel + 1 else blurKernel.coerceIn(9, 51)
            val sharp = Mat()
            Utils.bitmapToMat(src, sharp)
            val blurred = Mat()
            Imgproc.GaussianBlur(sharp, blurred, Size(k.toDouble(), k.toDouble()), 0.0)

            // Create smooth elliptical mask around detected face or center portrait zone
            val mask = Mat.zeros(sharp.size(), CvType.CV_8UC1)
            val cx = focusRect?.exactCenterX()?.toDouble() ?: (src.width * 0.5)
            val cy = focusRect?.exactCenterY()?.toDouble() ?: (src.height * 0.45)
            val rx = focusRect?.width()?.toDouble()?.times(1.35) ?: (src.width * 0.32)
            val ry = focusRect?.height()?.toDouble()?.times(1.85) ?: (src.height * 0.38)

            Imgproc.ellipse(
                mask,
                Point(cx, cy),
                Size(rx.coerceAtLeast(80.0), ry.coerceAtLeast(100.0)),
                0.0, 0.0, 360.0,
                Scalar(255.0),
                -1
            )
            Imgproc.GaussianBlur(mask, mask, Size(61.0, 61.0), 0.0)

            val result = blurred.clone()
            sharp.copyTo(result, mask)

            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(result, out)

            mask.release()
            result.release()
            blurred.release()
            sharp.release()
            out
        } catch (_: Throwable) {
            src
        }
    }
}
