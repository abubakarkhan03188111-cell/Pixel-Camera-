package com.pixelpro.camera.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelpro.camera.camera.OrientationState
import com.pixelpro.camera.model.CameraMode
import com.pixelpro.camera.ui.theme.PixelAmber
import com.pixelpro.camera.ui.theme.PixelBlue
import com.pixelpro.camera.ui.theme.PixelGreen
import com.pixelpro.camera.ui.theme.PixelRed
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ViewfinderOverlays(
    mode: CameraMode,
    orientation: OrientationState,
    settings: Map<String, String>,
    isRecording: Boolean,
    recordingSec: Long,
    panoFrameCount: Int,
    sphereCapturedDots: Int,
    focusPoint: Offset?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        // 1. Grid Overlay (3x3, 4x4, Golden Ratio, Crosshair)
        val gridType = settings["gen_grid_type"] ?: "3x3"
        if (gridType != "Off") {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 1.dp.toPx()
                val lineColor = Color.White.copy(alpha = 0.28f)
                when (gridType) {
                    "3x3" -> {
                        for (i in 1..2) {
                            drawLine(lineColor, Offset(size.width * i / 3f, 0f), Offset(size.width * i / 3f, size.height), stroke)
                            drawLine(lineColor, Offset(0f, size.height * i / 3f), Offset(size.width, size.height * i / 3f), stroke)
                        }
                    }
                    "4x4" -> {
                        for (i in 1..3) {
                            drawLine(lineColor, Offset(size.width * i / 4f, 0f), Offset(size.width * i / 4f, size.height), stroke)
                            drawLine(lineColor, Offset(0f, size.height * i / 4f), Offset(size.width, size.height * i / 4f), stroke)
                        }
                    }
                    "Golden Ratio" -> {
                        val phi = 0.382f
                        val inv = 1f - phi
                        drawLine(lineColor, Offset(size.width * phi, 0f), Offset(size.width * phi, size.height), stroke)
                        drawLine(lineColor, Offset(size.width * inv, 0f), Offset(size.width * inv, size.height), stroke)
                        drawLine(lineColor, Offset(0f, size.height * phi), Offset(size.width, size.height * phi), stroke)
                        drawLine(lineColor, Offset(0f, size.height * inv), Offset(size.width, size.height * inv), stroke)
                    }
                    "Crosshair" -> {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        drawLine(lineColor, Offset(cx - 40f, cy), Offset(cx + 40f, cy), 2f)
                        drawLine(lineColor, Offset(cx, cy - 40f), Offset(cx, cy + 40f), 2f)
                    }
                }
            }
        }

        // 2. Horizon Leveler
        if (settings["gen_horizon_level"] != "false" && mode != CameraMode.PHOTO_SPHERE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val halfLen = 58.dp.toPx()
                val rad = Math.toRadians(orientation.rollDeg.toDouble())
                val dx = (cos(rad) * halfLen).toFloat()
                val dy = (sin(rad) * halfLen).toFloat()
                val levelColor = if (orientation.isLevel) PixelAmber else Color.White.copy(alpha = 0.65f)
                drawLine(levelColor, Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy), 2.5.dp.toPx())
                drawCircle(levelColor, radius = 4.dp.toPx(), center = Offset(cx, cy))
            }
        }

        // 3. Cinematic 2.39:1 Anamorphic Letterbox Bars
        if (mode == CameraMode.CINEMATIC) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(Color.Black.copy(alpha = 0.88f))
                    .align(Alignment.TopCenter)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(Color.Black.copy(alpha = 0.88f))
                    .align(Alignment.BottomCenter)
            )
        }

        // 4. Director Mode Broadcast Safe Zones + SMPTE Timecode
        if (mode == CameraMode.DIRECTOR_MODE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val marginX = size.width * 0.08f
                val marginY = size.height * 0.08f
                drawRect(
                    color = PixelAmber.copy(alpha = 0.45f),
                    topLeft = Offset(marginX, marginY),
                    size = Size(size.width - marginX * 2, size.height - marginY * 2),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            val hrs = recordingSec / 3600
            val mins = (recordingSec % 3600) / 60
            val secs = recordingSec % 60
            Text(
                text = String.format("TC %02d:%02d:%02d:00  •  DIRECTOR", hrs, mins, secs),
                color = PixelAmber,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        // 5. Panorama Sweep Alignment Guide
        if (mode == CameraMode.PANORAMA) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (panoFrameCount == 0) {
                            "Tap Shutter to capture frame 1 • Sweep Right"
                        } else {
                            "Frames: $panoFrameCount captured • Keep level (${orientation.rollDeg}°) • Tap ✓ to Stitch"
                        },
                        color = if (orientation.isLevel) PixelGreen else PixelAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // 6. Photo Sphere 360° Gyro Reticle & Target Dots
        if (mode == CameraMode.PHOTO_SPHERE) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = 44.dp.toPx()
                drawCircle(PixelBlue, radius = r, center = Offset(cx, cy), style = Stroke(width = 2.5.dp.toPx()))
                // Target dot shifts with azimuth modulo 30 degrees
                val offsetDeg = ((orientation.azimuthDeg % 30f) - 15f)
                val dotX = cx + (offsetDeg / 15f) * 90.dp.toPx()
                val aligned = kotlin.math.abs(offsetDeg) < 4f
                drawCircle(
                    color = if (aligned) PixelGreen else PixelAmber,
                    radius = 10.dp.toPx(),
                    center = Offset(dotX, cy)
                )
            }
            Text(
                text = "360° SPHERE  •  Azimuth ${orientation.azimuthDeg.toInt()}°  •  Points: $sphereCapturedDots/12",
                color = PixelBlue,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        // 7. QR & Lens Framing Corners
        if (mode == CameraMode.QR_LENS || mode == CameraMode.DOCUMENT_SCAN) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val boxSize = size.width * 0.68f
                val left = (size.width - boxSize) / 2f
                val top = (size.height - boxSize) / 2f
                drawRect(
                    color = PixelBlue.copy(alpha = 0.75f),
                    topLeft = Offset(left, top),
                    size = Size(boxSize, boxSize),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        // 8. Tap-to-Focus Animated Ring
        if (focusPoint != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = PixelAmber,
                    radius = 34.dp.toPx(),
                    center = focusPoint,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = PixelAmber,
                    radius = 3.dp.toPx(),
                    center = focusPoint
                )
            }
        }

        // 9. Recording Timer Pill
        if (isRecording) {
            val mins = recordingSec / 60
            val secs = recordingSec % 60
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .background(PixelRed.copy(alpha = 0.9f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = String.format("● REC  %02d:%02d  •  %s", mins, secs, mode.shortBadge),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
