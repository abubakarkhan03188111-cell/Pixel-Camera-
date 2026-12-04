package com.pixelpro.camera.camera

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.pixelpro.camera.ai.AiModelHub
import com.pixelpro.camera.ai.OpenCvVisionProcessor
import com.pixelpro.camera.model.CameraFilter
import com.pixelpro.camera.model.CameraMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

object FilterProcessor {

    fun blendMatrixWithIdentity(target: FloatArray, intensity: Float): FloatArray {
        val t = intensity.coerceIn(0f, 1f)
        val identity = CameraFilter.ORIGINAL.matrix
        return FloatArray(20) { i ->
            identity[i] + (target[i] - identity[i]) * t
        }
    }

    fun processAndSavePhoto(
        context: Context,
        sourceFile: File,
        mode: CameraMode,
        filter: CameraFilter,
        filterIntensity: Float,
        settings: Map<String, String>,
        isoLabel: String,
        shutterLabel: String
    ): Pair<Uri?, String?> {
        val maxEdge = settings["dev_bitmap_max_px"]?.toFloatOrNull()?.toInt() ?: 4096
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)

        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxEdge || boundsOpts.outHeight / sampleSize > maxEdge) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null to null
        val oriented = applyExifOrientation(sourceFile, rawBitmap)
        if (oriented !== rawBitmap) rawBitmap.recycle()

        var extraNote: String? = null

        // Real OpenCV + ML Kit computational pass depending on active mode
        var working: Bitmap = when (mode) {
            CameraMode.ULTRA_HDR -> {
                if (settings["hdr_ultra_gain_map"] != "false") {
                    OpenCvVisionProcessor.applyUltraHdrClahe(oriented, clipLimit = 2.8)
                } else oriented
            }
            CameraMode.NIGHT_SIGHT, CameraMode.ASTRO -> {
                if (settings["ai_night_sight_neural"] != "false") {
                    OpenCvVisionProcessor.applyNightDenoise(oriented)
                } else oriented
            }
            CameraMode.DOCUMENT_SCAN -> {
                if (settings["flt_doc_auto_bw"] != "false") {
                    OpenCvVisionProcessor.applyDocumentScanEnhance(oriented)
                } else oriented
            }
            CameraMode.BOKEH -> {
                val faceRect = AiModelHub.detectPrimaryFaceRectSync(oriented)
                val blurPx = (settings["ai_bokeh_blur_max"]?.toFloatOrNull()?.toInt() ?: 27)
                OpenCvVisionProcessor.applyPortraitBokeh(oriented, faceRect, blurPx)
            }
            CameraMode.QR_LENS -> {
                val qr = AiModelHub.scanQrOrBarcodeSync(oriented)
                if (!qr.isNullOrBlank()) extraNote = "QR: $qr"
                oriented
            }
            else -> oriented
        }
        if (working !== oriented) oriented.recycle()

        val result = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val activeMatrix = ColorMatrix(blendMatrixWithIdentity(filter.matrix, filterIntensity))
        val globalSat = settings["lib_global_saturation"]?.toFloatOrNull() ?: 1.0f
        if (settings["lib_enable_patcher"] != "false" && kotlin.math.abs(globalSat - 1.0f) > 0.02f) {
            val satMatrix = ColorMatrix().apply { setSaturation(globalSat.coerceIn(0.4f, 1.8f)) }
            activeMatrix.postConcat(satMatrix)
        }

        paint.colorFilter = ColorMatrixColorFilter(activeMatrix)
        canvas.drawBitmap(working, 0f, 0f, paint)
        working.recycle()

        if (settings["flt_vignette"] == "true") {
            val strength = (settings["flt_vignette_strength"]?.toFloatOrNull() ?: 30f) / 100f
            drawVignette(canvas, result.width.toFloat(), result.height.toFloat(), strength)
        }

        val finalBitmap = if (settings["sto_watermark_enable"] == "true") {
            addPixelWatermark(result, mode, isoLabel, shutterLabel, settings)
        } else {
            result
        }
        if (finalBitmap !== result) result.recycle()

        val jpegQuality = (settings["sto_jpeg_quality"]?.toFloatOrNull()?.toInt() ?: 96).coerceIn(70, 100)
        val prefix = settings["sto_filename_prefix"] ?: "PXL_"
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val modeTag = if (settings["sto_mode_in_filename"] != "false") "_${mode.shortBadge.replace("/", "")}" else ""
        val filename = "$prefix$stamp$modeTag.jpg"
        val folder = settings["sto_folder_name"] ?: "PixelProCamera"

        val savedUri = saveBitmapToGallery(context, finalBitmap, filename, folder, jpegQuality)
        finalBitmap.recycle()
        return savedUri to extraNote
    }

    fun stitchPanoramaAndSave(
        context: Context,
        frames: List<Bitmap>,
        settings: Map<String, String>
    ): Uri? {
        if (frames.isEmpty()) return null
        val targetHeight = when (settings["pano_resolution"]) {
            "Standard (1080px)" -> 1080
            "Ultra (3072px)" -> 2400
            else -> 1600
        }
        val overlapFraction = ((settings["pano_overlap_pct"]?.toFloatOrNull() ?: 30f) / 100f).coerceIn(0.15f, 0.45f)

        val scaled = frames.map { bmp ->
            val ratio = targetHeight.toFloat() / bmp.height.toFloat()
            val w = (bmp.width * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(bmp, w, targetHeight, true)
        }

        val stepWidth = (scaled.first().width * (1f - overlapFraction)).toInt().coerceAtLeast(1)
        val totalWidth = (scaled.first().width + stepWidth * (scaled.size - 1)).coerceAtMost(12000)

        val stitched = Bitmap.createBitmap(totalWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(stitched)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        var xOffset = 0
        scaled.forEachIndexed { idx, frame ->
            if (idx == 0) {
                canvas.drawBitmap(frame, 0f, 0f, paint)
            } else {
                val blendWidth = (frame.width * overlapFraction).toInt().coerceAtLeast(24)
                val temp = Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888)
                val tc = Canvas(temp)
                tc.drawBitmap(frame, 0f, 0f, null)
                val gradPaint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, blendWidth.toFloat(), 0f,
                        Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP
                    )
                    xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
                }
                tc.drawRect(0f, 0f, blendWidth.toFloat(), frame.height.toFloat(), gradPaint)
                canvas.drawBitmap(temp, xOffset.toFloat(), 0f, paint)
                temp.recycle()
            }
            xOffset += stepWidth
            frame.recycle()
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val folder = settings["sto_folder_name"] ?: "PixelProCamera"
        val uri = saveBitmapToGallery(context, stitched, "PXL_PANO_$stamp.jpg", folder, 95)
        stitched.recycle()
        return uri
    }

    private fun drawVignette(canvas: Canvas, w: Float, h: Float, strength: Float) {
        val alpha = (strength * 180f).toInt().coerceIn(0, 200)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w / 2f, h / 2f, min(w, h) * 0.72f,
                intArrayOf(Color.TRANSPARENT, Color.argb(alpha, 0, 0, 0)),
                floatArrayOf(0.55f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun addPixelWatermark(
        src: Bitmap,
        mode: CameraMode,
        isoLabel: String,
        shutterLabel: String,
        settings: Map<String, String>
    ): Bitmap {
        val barHeight = (src.height * 0.085f).toInt().coerceAtLeast(96)
        val out = Bitmap.createBitmap(src.width, src.height + barHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val isWhite = settings["sto_watermark_style"] == "Classic White Frame"
        canvas.drawColor(if (isWhite) Color.WHITE else Color.parseColor("#111216"))
        canvas.drawBitmap(src, 0f, 0f, null)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.BLACK else Color.WHITE
            textSize = barHeight * 0.34f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isWhite) Color.DKGRAY else Color.LTGRAY
            textSize = barHeight * 0.24f
        }
        val pad = barHeight * 0.35f
        val yMain = src.height + barHeight * 0.48f
        val ySub = src.height + barHeight * 0.78f
        val deviceName = if (settings["sto_watermark_device"] != "false") "${Build.MANUFACTURER} ${Build.MODEL}" else "PixelPro Camera"
        canvas.drawText("PIXELPRO AI  |  ${mode.title.uppercase(Locale.US)}", pad, yMain, textPaint)
        canvas.drawText("$deviceName  •  $isoLabel  $shutterLabel", pad, ySub, subPaint)
        return out
    }

    private fun applyExifOrientation(file: File, bitmap: Bitmap): Bitmap {
        return try {
            val exif = ExifInterface(file.absolutePath)
            val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filename: String,
        folder: String,
        quality: Int
    ): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/$folder")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        return uri
    }
}
