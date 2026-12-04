package com.pixelpro.camera.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.pixelpro.camera.model.CameraFilter
import com.pixelpro.camera.model.CameraMode
import com.pixelpro.camera.model.ProManualState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CameraEngine(private val context: Context) {

    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        lensFacing: Int,
        flashMode: Int,
        settings: Map<String, String>,
        onReady: (minZoom: Float, maxZoom: Float, statusMsg: String) -> Unit,
        onError: (String) -> Unit
    ) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val extFuture = ExtensionsManager.getInstanceAsync(context, provider)
                extFuture.addListener({
                    try {
                        extensionsManager = extFuture.get()
                    } catch (_: Exception) {
                        extensionsManager = null
                    }
                    bindUseCasesInternal(
                        provider = provider,
                        lifecycleOwner = lifecycleOwner,
                        previewView = previewView,
                        mode = mode,
                        lensFacing = lensFacing,
                        flashMode = flashMode,
                        settings = settings,
                        onReady = onReady,
                        onError = onError
                    )
                }, ContextCompat.getMainExecutor(context))
            } catch (e: Exception) {
                onError("Camera init error: ${e.localizedMessage}")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindUseCasesInternal(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        lensFacing: Int,
        flashMode: Int,
        settings: Map<String, String>,
        onReady: (Float, Float, String) -> Unit,
        onError: (String) -> Unit
    ) {
        try {
            provider.unbindAll()
            val baseSelector = CameraSelector.Builder().requireLensFacing(lensFacing).build()

            // Try vendor CameraX Extension if supported on device; fallback smoothly otherwise
            val requestedExt = when (mode) {
                CameraMode.BOKEH -> ExtensionMode.BOKEH
                CameraMode.ULTRA_HDR -> ExtensionMode.HDR
                CameraMode.NIGHT_SIGHT, CameraMode.ASTRO -> ExtensionMode.NIGHT
                else -> ExtensionMode.NONE
            }

            val extMgr = extensionsManager
            val useExtension = !mode.isVideoCapture &&
                requestedExt != ExtensionMode.NONE &&
                settings["dev_extension_probe"] != "false" &&
                extMgr != null &&
                extMgr.isExtensionAvailable(baseSelector, requestedExt)

            val finalSelector = if (useExtension && extMgr != null) {
                extMgr.getExtensionEnabledCameraSelector(baseSelector, requestedExt)
            } else {
                baseSelector
            }

            val previewObj = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            preview = previewObj

            val capturePriority = when (settings["hdr_capture_priority"]) {
                "Min Latency" -> ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                else -> ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
            }

            val imgCapture = ImageCapture.Builder()
                .setCaptureMode(capturePriority)
                .setFlashMode(flashMode)
                .build()
            imageCapture = imgCapture

            val quality = when (settings["vid_resolution"]) {
                "4K UHD" -> Quality.UHD
                "720p HD" -> Quality.HD
                else -> Quality.FHD
            }
            val qualitySelector = QualitySelector.from(
                quality,
                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
            )
            val recorder = Recorder.Builder()
                .setQualitySelector(qualitySelector)
                .build()
            val vidCapture = VideoCapture.withOutput(recorder)
            videoCapture = vidCapture

            camera = if (mode.isVideoCapture || mode == CameraMode.LIVE_PHOTO) {
                provider.bindToLifecycle(lifecycleOwner, finalSelector, previewObj, imgCapture, vidCapture)
            } else {
                provider.bindToLifecycle(lifecycleOwner, finalSelector, previewObj, imgCapture)
            }

            val zoomState = camera?.cameraInfo?.zoomState?.value
            val minZoom = zoomState?.minZoomRatio ?: 1.0f
            val maxZoom = (zoomState?.maxZoomRatio ?: 8.0f).coerceAtMost(
                settings["lens_max_digital_zoom"]?.toFloatOrNull() ?: 10f
            )

            // Apply initial zoom for Wide / Telephoto / Macro modes
            when (mode) {
                CameraMode.WIDE_PHOTO, CameraMode.WIDE_VIDEO -> setZoomRatio(minZoom)
                CameraMode.TELEPHOTO_VIDEO -> setZoomRatio(3.0f.coerceAtMost(maxZoom))
                CameraMode.MACRO_PHOTO, CameraMode.MACRO_VIDEO -> setZoomRatio(2.0f.coerceAtMost(maxZoom))
                else -> setZoomRatio(1.0f.coerceIn(minZoom, maxZoom))
            }

            val badge = if (useExtension) "${mode.title} (HAL Ext)" else mode.title
            onReady(minZoom, maxZoom, badge)
        } catch (e: Exception) {
            onError("Camera bind failed: ${e.localizedMessage}")
        }
    }

    fun setZoomRatio(ratio: Float) {
        camera?.cameraControl?.setZoomRatio(ratio)
    }

    fun setTorch(enabled: Boolean) {
        camera?.cameraControl?.enableTorch(enabled)
    }

    fun setFlashMode(flashMode: Int) {
        imageCapture?.flashMode = flashMode
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        val cam = camera ?: return
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyProControls(pro: ProManualState, mode: CameraMode) {
        val cam = camera ?: return
        // Standard EV Compensation
        val evRange = cam.cameraInfo.exposureState.exposureCompensationRange
        val step = cam.cameraInfo.exposureState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f
        val evIndex = (pro.evCompensation / step).toInt().coerceIn(evRange.lower, evRange.upper)
        cam.cameraControl.setExposureCompensationIndex(evIndex)

        // Camera2Interop overrides for Pro / Slow-Mo / Cinematic / Log
        try {
            val c2 = Camera2CameraControl.from(cam.cameraControl)
            val builder = CaptureRequestOptions.Builder()

            if (!pro.autoIso || !pro.autoShutter) {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
                builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, pro.iso.coerceIn(50, 6400))
                val exposureNs = (1_000_000_000L / pro.shutterSpeedDenom.coerceAtLeast(1))
                builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, exposureNs)
            } else {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            }

            if (!pro.autoFocus) {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, (1f - pro.focusDistance) * 10f)
            }

            when (mode) {
                CameraMode.CINEMATIC -> {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(24, 24))
                }
                CameraMode.SLOW_MO -> {
                    builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(30, 60))
                }
                else -> Unit
            }

            c2.setCaptureRequestOptions(builder.build())
        } catch (_: Exception) {
            // Gracefully skip unsupported HAL keys on limited devices
        }
    }

    fun takePhoto(
        mode: CameraMode,
        filter: CameraFilter,
        pro: ProManualState,
        settings: Map<String, String>,
        onSaved: (Uri?, String) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onSaved(null, "ImageCapture not ready")
            return
        }
        val tmpFile = File(context.cacheDir, "pxl_tmp_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tmpFile).build()

        capture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val isoText = if (pro.autoIso) "AUTO ISO" else "ISO ${pro.iso}"
                    val shutterText = if (pro.autoShutter) "AUTO" else "1/${pro.shutterSpeedDenom}s"
                    val (uri, extraNote) = FilterProcessor.processAndSavePhoto(
                        context = context,
                        sourceFile = tmpFile,
                        mode = mode,
                        filter = filter,
                        filterIntensity = pro.filterIntensity,
                        settings = settings,
                        isoLabel = isoText,
                        shutterLabel = shutterText
                    )
                    tmpFile.delete()
                    ContextCompat.getMainExecutor(context).execute {
                        val msg = when {
                            extraNote != null -> extraNote
                            uri != null -> "Saved ${mode.title} photo"
                            else -> "Failed to save photo"
                        }
                        onSaved(uri, msg)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    tmpFile.delete()
                    ContextCompat.getMainExecutor(context).execute {
                        onSaved(null, "Capture error: ${exception.localizedMessage}")
                    }
                }
            }
        )
    }

    fun captureRawBitmapForPano(onFrame: (Bitmap?) -> Unit) {
        val capture = imageCapture ?: run {
            onFrame(null)
            return
        }
        val tmpFile = File(context.cacheDir, "pano_slice_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tmpFile).build()
        capture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    val bmp = BitmapFactory.decodeFile(tmpFile.absolutePath, opts)
                    tmpFile.delete()
                    ContextCompat.getMainExecutor(context).execute { onFrame(bmp) }
                }

                override fun onError(exception: ImageCaptureException) {
                    tmpFile.delete()
                    ContextCompat.getMainExecutor(context).execute { onFrame(null) }
                }
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun startVideoRecording(
        mode: CameraMode,
        settings: Map<String, String>,
        hasAudioPermission: Boolean,
        onEvent: (isRecording: Boolean, durationSec: Long, savedUri: Uri?, message: String?) -> Unit
    ) {
        val vc = videoCapture ?: run {
            onEvent(false, 0L, null, "VideoCapture not ready")
            return
        }
        activeRecording?.stop()
        activeRecording = null

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val folder = settings["sto_folder_name"] ?: "PixelProCamera"
        val filename = "PXL_VID_${mode.shortBadge}_$stamp.mp4"

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, filename)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/$folder")
            }
        }

        val mediaStoreOutput = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        var pending = vc.output.prepareRecording(context, mediaStoreOutput)
        val wantsAudio = settings["vid_audio_record"] != "false" &&
            (mode != CameraMode.SLOW_MO || settings["mot_slowmo_audio"] == "true") &&
            mode != CameraMode.TIME_LAPSE

        if (wantsAudio && hasAudioPermission) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { recordEvent ->
            when (recordEvent) {
                is VideoRecordEvent.Start -> {
                    onEvent(true, 0L, null, "Recording ${mode.title}...")
                }
                is VideoRecordEvent.Status -> {
                    val sec = TimeUnit.NANOSECONDS.toSeconds(recordEvent.recordingStats.recordedDurationNanos)
                    onEvent(true, sec, null, null)
                }
                is VideoRecordEvent.Finalize -> {
                    val uri = if (!recordEvent.hasError()) recordEvent.outputResults.outputUri else null
                    val msg = if (!recordEvent.hasError()) {
                        "Saved ${mode.title} video"
                    } else {
                        "Video stop error (${recordEvent.error})"
                    }
                    activeRecording = null
                    onEvent(false, 0L, uri, msg)
                }
            }
        }
    }

    fun stopVideoRecording() {
        activeRecording?.stop()
        activeRecording = null
    }

    fun shutdown() {
        activeRecording?.stop()
        cameraExecutor.shutdown()
    }
}
