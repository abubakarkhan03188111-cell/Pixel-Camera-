package com.pixelpro.camera.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelpro.camera.model.CameraMode
import com.pixelpro.camera.model.ProManualState
import com.pixelpro.camera.ui.theme.PixelAmber
import com.pixelpro.camera.ui.theme.PixelBlue
import com.pixelpro.camera.ui.theme.PixelSurfaceElevated
import com.pixelpro.camera.ui.theme.PixelTextSecondary

@Composable
fun ProControlsPanel(
    mode: CameraMode,
    pro: ProManualState,
    onUpdate: (ProManualState) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("EV", "ISO", "SHUTTER", "FOCUS", "WB", "MODE")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.80f), RoundedCornerShape(16.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            tabs.forEachIndexed { idx, label ->
                val selected = activeTab == idx
                Text(
                    text = label,
                    color = if (selected) Color.Black else PixelTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) PixelAmber else PixelSurfaceElevated)
                        .clickable { activeTab = idx }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }

        when (activeTab) {
            0 -> {
                ProSliderRow(
                    title = "Exposure (EV)",
                    valueText = String.format("%+.1f EV", pro.evCompensation),
                    value = pro.evCompensation,
                    range = -3.0f..3.0f,
                    onValueChange = { onUpdate(pro.copy(evCompensation = it)) },
                    onResetAuto = { onUpdate(pro.copy(evCompensation = 0f)) }
                )
            }
            1 -> {
                ProSliderRow(
                    title = "Sensor ISO",
                    valueText = if (pro.autoIso) "AUTO" else "ISO ${pro.iso}",
                    value = pro.iso.toFloat(),
                    range = 50f..6400f,
                    onValueChange = { onUpdate(pro.copy(iso = (it / 50).toInt() * 50, autoIso = false)) },
                    onResetAuto = { onUpdate(pro.copy(autoIso = true)) }
                )
            }
            2 -> {
                ProSliderRow(
                    title = "Shutter Speed",
                    valueText = if (pro.autoShutter) "AUTO" else "1/${pro.shutterSpeedDenom}s",
                    value = pro.shutterSpeedDenom.toFloat(),
                    range = 4f..4000f,
                    onValueChange = { onUpdate(pro.copy(shutterSpeedDenom = it.toInt().coerceAtLeast(4), autoShutter = false)) },
                    onResetAuto = { onUpdate(pro.copy(autoShutter = true)) }
                )
            }
            3 -> {
                ProSliderRow(
                    title = "Manual Focus",
                    valueText = if (pro.autoFocus) "AF" else String.format("%.0f%%", pro.focusDistance * 100f),
                    value = pro.focusDistance,
                    range = 0f..1f,
                    onValueChange = { onUpdate(pro.copy(focusDistance = it, autoFocus = false)) },
                    onResetAuto = { onUpdate(pro.copy(autoFocus = true)) }
                )
            }
            4 -> {
                ProSliderRow(
                    title = "White Balance",
                    valueText = if (pro.autoWb) "AWB" else "${pro.wbKelvin}K",
                    value = pro.wbKelvin.toFloat(),
                    range = 2400f..8000f,
                    onValueChange = { onUpdate(pro.copy(wbKelvin = (it / 100).toInt() * 100, autoWb = false)) },
                    onResetAuto = { onUpdate(pro.copy(autoWb = true)) }
                )
            }
            5 -> {
                when (mode) {
                    CameraMode.BOKEH -> ProSliderRow(
                        title = "Bokeh Aperture",
                        valueText = String.format("f/%.1f", pro.bokehAperture),
                        value = pro.bokehAperture,
                        range = 1.4f..16.0f,
                        onValueChange = { onUpdate(pro.copy(bokehAperture = it)) },
                        onResetAuto = { onUpdate(pro.copy(bokehAperture = 2.0f)) }
                    )
                    CameraMode.SLOW_MO -> ProSliderRow(
                        title = "Slow-Mo Factor",
                        valueText = "1/${pro.slowMoFactor}x",
                        value = pro.slowMoFactor.toFloat(),
                        range = 2f..8f,
                        onValueChange = { onUpdate(pro.copy(slowMoFactor = it.toInt())) },
                        onResetAuto = { onUpdate(pro.copy(slowMoFactor = 4)) }
                    )
                    CameraMode.TIME_LAPSE -> ProSliderRow(
                        title = "Time Lapse Speed",
                        valueText = "${pro.timeLapseSpeed}x",
                        value = pro.timeLapseSpeed.toFloat(),
                        range = 5f..120f,
                        onValueChange = { onUpdate(pro.copy(timeLapseSpeed = (it / 5).toInt() * 5)) },
                        onResetAuto = { onUpdate(pro.copy(timeLapseSpeed = 30)) }
                    )
                    CameraMode.SHORT_VIDEO -> ProSliderRow(
                        title = "Short Clip Timer",
                        valueText = "${pro.shortDurationSec}s",
                        value = pro.shortDurationSec.toFloat(),
                        range = 15f..60f,
                        onValueChange = { onUpdate(pro.copy(shortDurationSec = if (it < 25) 15 else if (it < 45) 30 else 60)) },
                        onResetAuto = { onUpdate(pro.copy(shortDurationSec = 15)) }
                    )
                    else -> ProSliderRow(
                        title = "Precision Zoom",
                        valueText = String.format("%.1fx", pro.zoomRatio),
                        value = pro.zoomRatio,
                        range = 0.6f..10.0f,
                        onValueChange = { onUpdate(pro.copy(zoomRatio = it)) },
                        onResetAuto = { onUpdate(pro.copy(zoomRatio = 1.0f)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onResetAuto: () -> Unit
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = valueText, color = PixelAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "AUTO",
                    color = PixelBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(PixelSurfaceElevated)
                        .clickable { onResetAuto() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = PixelBlue,
                activeTrackColor = PixelBlue
            )
        )
    }
}
