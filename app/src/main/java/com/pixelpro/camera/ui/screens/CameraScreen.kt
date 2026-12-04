package com.pixelpro.camera.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pixelpro.camera.camera.CameraEngine
import com.pixelpro.camera.camera.FilterProcessor
import com.pixelpro.camera.camera.OrientationTracker
import com.pixelpro.camera.model.CameraCategory
import com.pixelpro.camera.model.CameraFilter
import com.pixelpro.camera.model.CameraMode
import com.pixelpro.camera.model.ProManualState
import com.pixelpro.camera.ui.components.FilterStrip
import com.pixelpro.camera.ui.components.ProControlsPanel
import com.pixelpro.camera.ui.components.ViewfinderOverlays
import com.pixelpro.camera.ui.theme.PixelAmber
import com.pixelpro.camera.ui.theme.PixelBlack
import com.pixelpro.camera.ui.theme.PixelBlue
import com.pixelpro.camera.ui.theme.PixelGreen
import com.pixelpro.camera.ui.theme.PixelRed
import com.pixelpro.camera.ui.theme.PixelSurface
import com.pixelpro.camera.ui.theme.PixelSurfaceElevated
import com.pixelpro.camera.ui.theme.PixelTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("NewApi")
@Composable
fun CameraScreen(
    settingsMap: Map<String, String>,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val cameraEngine = remember { CameraEngine(context) }
    val orientationTracker = remember { OrientationTracker(context) }
    val orientation by orientationTracker.state.collectAsState()

    var selectedCategory by remember { mutableStateOf(CameraCategory.PHOTO) }
    var selectedMode by remember { mutableStateOf(CameraMode.PHOTO) }
    var selectedFilter by remember { mutableStateOf(CameraFilter.ORIGINAL) }
    var proState by remember { mutableStateOf(ProManualState()) }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_AUTO) }
    var timerSec by remember { mutableIntStateOf(0) }
    var countdownRemaining by remember { mutableIntStateOf(0) }

    var showFilters by remember { mutableStateOf(false) }
    var showProControls by remember { mutableStateOf(false) }

    var minZoom by remember { mutableFloatStateOf(1.0f) }
    var maxZoom by remember { mutableFloatStateOf(8.0f) }
    var currentZoom by remember { mutableFloatStateOf(1.0f) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSec by remember { mutableLongStateOf(0L) }
    var lastSavedUri by remember { mutableStateOf<Uri?>(null) }
    var statusBanner by remember { mutableStateOf("PixelPro HDR+ Ready") }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    val panoFrames = remember { mutableStateListOf<Bitmap>() }
    var sphereCapturedDots by remember { mutableIntStateOf(0) }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(Unit) {
        orientationTracker.start()
        onDispose {
            orientationTracker.stop()
            panoFrames.forEach { it.recycle() }
            panoFrames.clear()
            cameraEngine.shutdown()
        }
    }

    // Rebind CameraX whenever mode or lens changes
    LaunchedEffect(selectedMode, lensFacing) {
        if (isRecording) cameraEngine.stopVideoRecording()
        if (selectedMode == CameraMode.PRO_PHOTO || selectedMode == CameraMode.PRO_VIDEO) {
            showProControls = true
        }
        if (selectedMode == CameraMode.LOG_VIDEO) {
            selectedFilter = CameraFilter.LOG_FLAT
        }
        cameraEngine.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            mode = selectedMode,
            lensFacing = lensFacing,
            flashMode = flashMode,
            settings = settingsMap,
            onReady = { minZ, maxZ, badge ->
                minZoom = minZ
                maxZoom = maxZ
                currentZoom = when (selectedMode) {
                    CameraMode.WIDE_PHOTO, CameraMode.WIDE_VIDEO -> minZ
                    CameraMode.TELEPHOTO_VIDEO -> 3.0f.coerceAtMost(maxZ)
                    else -> 1.0f.coerceIn(minZ, maxZ)
                }
                statusBanner = "$badge • ${selectedMode.description}"
            },
            onError = { err -> statusBanner = err }
        )
    }

    // Apply live filter RenderEffect on Android 12+ (API 31+)
    LaunchedEffect(selectedFilter, proState.filterIntensity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (selectedFilter == CameraFilter.ORIGINAL) {
                previewView.setRenderEffect(null)
            } else {
                val m = FilterProcessor.blendMatrixWithIdentity(selectedFilter.matrix, proState.filterIntensity)
                previewView.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix(m))))
            }
        }
    }

    // Apply Pro manual controls to Camera2
    LaunchedEffect(proState, selectedMode) {
        cameraEngine.applyProControls(proState, selectedMode)
    }

    // Auto-clear focus ring after 2.5 seconds
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(2500)
            focusPoint = null
        }
    }

    // Auto-stop Short Video when countdown limit is reached
    LaunchedEffect(isRecording, recordingSec, selectedMode) {
        if (isRecording && selectedMode == CameraMode.SHORT_VIDEO && recordingSec >= proState.shortDurationSec) {
            cameraEngine.stopVideoRecording()
        }
    }

    fun triggerCapture() {
        val hasAudioPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        when {
            selectedMode == CameraMode.PANORAMA -> {
                cameraEngine.captureRawBitmapForPano { bmp ->
                    if (bmp != null) {
                        panoFrames.add(bmp)
                        statusBanner = "Pano frame ${panoFrames.size} captured • Sweep right or tap ✓"
                    }
                }
            }
            selectedMode == CameraMode.PHOTO_SPHERE -> {
                cameraEngine.takePhoto(selectedMode, selectedFilter, proState, settingsMap) { uri, msg ->
                    if (uri != null) {
                        lastSavedUri = uri
                        sphereCapturedDots = (sphereCapturedDots + 1).coerceAtMost(12)
                    }
                    statusBanner = "Sphere point $sphereCapturedDots/12 • $msg"
                }
            }
            selectedMode.isVideoCapture -> {
                if (isRecording) {
                    cameraEngine.stopVideoRecording()
                } else {
                    cameraEngine.startVideoRecording(selectedMode, settingsMap, hasAudioPerm) { rec, sec, uri, msg ->
                        isRecording = rec
                        recordingSec = sec
                        if (uri != null) lastSavedUri = uri
                        if (msg != null) statusBanner = msg
                    }
                }
            }
            else -> {
                scope.launch {
                    if (timerSec > 0) {
                        for (t in timerSec downTo 1) {
                            countdownRemaining = t
                            delay(1000)
                        }
                        countdownRemaining = 0
                    }
                    cameraEngine.takePhoto(selectedMode, selectedFilter, proState, settingsMap) { uri, msg ->
                        if (uri != null) lastSavedUri = uri
                        statusBanner = msg
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PixelBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // TOP PIXEL QUICK-SETTINGS BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(PixelBlack)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                flashMode = when (flashMode) {
                    ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                    ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_OFF
                    else -> ImageCapture.FLASH_MODE_AUTO
                }
                cameraEngine.setFlashMode(flashMode)
            }) {
                val icon = when (flashMode) {
                    ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                    ImageCapture.FLASH_MODE_OFF -> Icons.Rounded.FlashOff
                    else -> Icons.Rounded.FlashAuto
                }
                Icon(icon, contentDescription = "Flash", tint = if (flashMode == ImageCapture.FLASH_MODE_ON) PixelAmber else Color.White)
            }

            IconButton(onClick = {
                timerSec = when (timerSec) {
                    0 -> 3
                    3 -> 5
                    5 -> 10
                    else -> 0
                }
            }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Timer, contentDescription = "Timer", tint = if (timerSec > 0) PixelAmber else Color.White)
                    if (timerSec > 0) {
                        Text("${timerSec}s", color = PixelAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Mode Tech Badge Pill
            Text(
                text = "${selectedMode.title} • ${selectedMode.shortBadge}",
                color = PixelBlue,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(PixelSurfaceElevated)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )

            IconButton(onClick = {
                showFilters = !showFilters
                if (showFilters) showProControls = false
            }) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = "Filters",
                    tint = if (showFilters || selectedFilter != CameraFilter.ORIGINAL) PixelAmber else Color.White
                )
            }

            IconButton(onClick = {
                showProControls = !showProControls
                if (showProControls) showFilters = false
            }) {
                Icon(
                    Icons.Rounded.Tune,
                    contentDescription = "Pro Controls",
                    tint = if (showProControls) PixelAmber else Color.White
                )
            }

            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = Color.White)
            }
        }

        // LIVE VIEWFINDER CONTAINER
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(PixelSurface)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        focusPoint = offset
                        cameraEngine.tapToFocus(previewView, offset.x, offset.y)
                    }
                }
                .pointerInput(minZoom, maxZoom) {
                    detectTransformGestures { _, _, zoom, _ ->
                        val next = (currentZoom * zoom).coerceIn(minZoom, maxZoom)
                        currentZoom = next
                        cameraEngine.setZoomRatio(next)
                    }
                }
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Subtle filter tint preview on Android 8-11 devices where RenderEffect is unavailable
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && selectedFilter != CameraFilter.ORIGINAL) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(selectedFilter.accentHex).copy(alpha = 0.14f * proState.filterIntensity))
                )
            }

            ViewfinderOverlays(
                mode = selectedMode,
                orientation = orientation,
                settings = settingsMap,
                isRecording = isRecording,
                recordingSec = recordingSec,
                panoFrameCount = panoFrames.size,
                sphereCapturedDots = sphereCapturedDots,
                focusPoint = focusPoint
            )

            // Self-Timer Giant Countdown Overlay
            if (countdownRemaining > 0) {
                Text(
                    text = "$countdownRemaining",
                    color = Color.White,
                    fontSize = 84.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Live Telemetry + Status Pill
            if (settingsMap["gen_show_telemetry"] != "false") {
                Text(
                    text = statusBanner,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (showFilters || showProControls) 150.dp else 56.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // Zoom Quick Pills (0.6x / 1x / 2x / 5x)
            if (settingsMap["gen_show_zoom_pills"] != "false" && !showFilters && !showProControls) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val zoomStops = listOf(minZoom to "0.6x", 1.0f to "1x", 2.0f to "2x", 5.0f.coerceAtMost(maxZoom) to "5x")
                    zoomStops.forEach { (zVal, label) ->
                        val active = kotlin.math.abs(currentZoom - zVal) < 0.25f
                        Text(
                            text = if (active) String.format("%.1fx", currentZoom) else label,
                            color = if (active) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) PixelAmber else Color.Transparent)
                                .clickable {
                                    currentZoom = zVal.coerceIn(minZoom, maxZoom)
                                    cameraEngine.setZoomRatio(currentZoom)
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Expandable 20-Filter Strip
            if (showFilters) {
                FilterStrip(
                    selectedFilter = selectedFilter,
                    intensity = proState.filterIntensity,
                    onSelectFilter = { selectedFilter = it },
                    onIntensityChange = { proState = proState.copy(filterIntensity = it) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                )
            }

            // Expandable Pro Manual Controls Dock
            if (showProControls) {
                ProControlsPanel(
                    mode = selectedMode,
                    pro = proState,
                    onUpdate = { updated ->
                        proState = updated
                        currentZoom = updated.zoomRatio.coerceIn(minZoom, maxZoom)
                        cameraEngine.setZoomRatio(currentZoom)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // SUB-MODES CAROUSEL (10 Photo modes / 15 Video modes / 5 More modes)
        val subModes = remember(selectedCategory) { CameraMode.modesFor(selectedCategory) }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(subModes) { mode ->
                val isSelected = mode == selectedMode
                Text(
                    text = mode.title,
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) PixelBlue else PixelSurfaceElevated)
                        .clickable { selectedMode = mode }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // PRIMARY SHUTTER ROW (Gallery | Shutter/Record | Flip Camera / Stitch Pano)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Last Captured Gallery Button
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(PixelSurfaceElevated)
                    .border(1.5.dp, if (lastSavedUri != null) PixelBlue else Color.DarkGray, CircleShape)
                    .clickable {
                        val intent = if (lastSavedUri != null) {
                            Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(lastSavedUri, if (selectedMode.isVideoCapture) "video/*" else "image/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                        } else {
                            Intent(Intent.ACTION_VIEW, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                        }
                        try {
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            Toast.makeText(context, "Gallery app not available", Toast.LENGTH_SHORT).show()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
            }

            // Center Pixel Shutter / Video Record Button
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(4.dp, Color.White, CircleShape)
                    .padding(6.dp)
                    .clip(if (isRecording) RoundedCornerShape(14.dp) else CircleShape)
                    .background(
                        when {
                            isRecording -> PixelRed
                            selectedMode.isVideoCapture -> PixelRed
                            else -> Color.White
                        }
                    )
                    .clickable { triggerCapture() },
                contentAlignment = Alignment.Center
            ) {
                if (!isRecording && selectedMode == CameraMode.PANORAMA && panoFrames.isNotEmpty()) {
                    Text("${panoFrames.size}", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                }
            }

            // Right Action: Stitch Panorama (when Pano has frames) OR Flip Camera
            if (selectedMode == CameraMode.PANORAMA && panoFrames.size >= 2) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PixelGreen)
                        .clickable {
                            val framesCopy = panoFrames.toList()
                            panoFrames.clear()
                            val uri = FilterProcessor.stitchPanoramaAndSave(context, framesCopy, settingsMap)
                            if (uri != null) {
                                lastSavedUri = uri
                                statusBanner = "Panorama stitched & saved!"
                                Toast.makeText(context, "Panorama saved to Gallery!", Toast.LENGTH_SHORT).show()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Stitch Panorama", tint = Color.Black)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PixelSurfaceElevated)
                        .clickable {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch Camera", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // BOTTOM CATEGORY SWITCHER (Photo | Video | More)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CameraCategory.entries.forEach { category ->
                val active = category == selectedCategory
                Text(
                    text = category.label,
                    color = if (active) PixelAmber else PixelTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) PixelSurfaceElevated else Color.Transparent)
                        .clickable {
                            selectedCategory = category
                            selectedMode = CameraMode.modesFor(category).first()
                        }
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
    }
}
