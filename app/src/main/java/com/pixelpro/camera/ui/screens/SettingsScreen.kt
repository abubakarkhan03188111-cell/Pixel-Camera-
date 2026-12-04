package com.pixelpro.camera.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixelpro.camera.ai.AiModelHub
import com.pixelpro.camera.data.SettingsCatalog
import com.pixelpro.camera.data.SettingsRepository
import com.pixelpro.camera.model.CameraSettingItem
import com.pixelpro.camera.model.SettingCategory
import com.pixelpro.camera.model.SettingType
import com.pixelpro.camera.ui.theme.PixelAmber
import com.pixelpro.camera.ui.theme.PixelBlack
import com.pixelpro.camera.ui.theme.PixelBlue
import com.pixelpro.camera.ui.theme.PixelSurface
import com.pixelpro.camera.ui.theme.PixelSurfaceElevated
import com.pixelpro.camera.ui.theme.PixelTextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsMap: Map<String, String>,
    repository: SettingsRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<SettingCategory?>(null) }

    val allSettings = SettingsCatalog.allSettings
    val filteredSettings = remember(searchQuery, selectedCategory) {
        allSettings.filter { item ->
            val matchesCat = selectedCategory == null || item.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.key.lowercase().contains(q) ||
                item.category.title.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    Scaffold(
        containerColor = PixelBlack,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "PixelPro Settings & Plugins",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${allSettings.size} Settings  •  ${SettingsCatalog.plugins.size} Modular Plugins",
                            fontSize = 11.sp,
                            color = PixelBlue
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            val json = repository.exportConfigJson()
                            clipboard.setText(AnnotatedString(json))
                            Toast.makeText(context, "Config JSON copied (${allSettings.size} keys)", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Rounded.Save, contentDescription = "Export Config", tint = PixelBlue)
                    }
                    IconButton(onClick = {
                        scope.launch {
                            repository.resetAllToDefaults()
                            Toast.makeText(context, "All ${allSettings.size} settings reset", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset All", tint = PixelAmber)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PixelSurface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = PixelSurface,
                contentColor = PixelBlue
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("All Settings (${allSettings.size})", fontSize = 13.sp) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Plugins & AI (${SettingsCatalog.plugins.size})", fontSize = 13.sp) }
                )
            }

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ${allSettings.size} settings (HDR, Log, LibPatcher, ISO...)", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = PixelBlue) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All (${allSettings.size})", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PixelBlue,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                    items(SettingCategory.entries) { cat ->
                        val count = remember(cat) { allSettings.count { it.category == cat } }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.title} ($count)", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PixelBlue,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                }

                Text(
                    text = "Showing ${filteredSettings.size} settings",
                    color = PixelTextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(filteredSettings, key = { it.key }) { item ->
                        val currentVal = settingsMap[item.key] ?: item.defaultValue
                        SettingRowCard(
                            item = item,
                            currentValue = currentVal,
                            showRawKey = settingsMap["dev_show_setting_keys"] == "true",
                            onValueChanged = { newVal ->
                                scope.launch { repository.setValue(item.key, newVal) }
                            }
                        )
                        HorizontalDivider(color = PixelSurfaceElevated, thickness = 0.7.dp)
                    }
                }
            } else {
                // Dedicated Plugins & AI Modules Manager (Live Runtime Status)
                val bundledStatus = remember { AiModelHub.inspectBundledAssets(context) }
                val totalPackMb = SettingsCatalog.plugins
                    .filter { settingsMap[it.id] != "false" }
                    .sumOf { it.estimatedSizeMb }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(PixelSurfaceElevated)
                                .padding(14.dp)
                        ) {
                            Column {
                                Text(
                                    text = "Modular Plugin & AI Model Architecture",
                                    color = PixelAmber,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "OpenCV Native: ${if (bundledStatus.openCvReady) "ACTIVE" else "FALLBACK"}  •  TFLite Models: ${bundledStatus.tfliteModels.size}  •  3D LUTs: ${bundledStatus.lutFiles.size}  •  Bundled Assets: ${String.format("%.1f", bundledStatus.totalAssetBytes / (1024f * 1024f))} MB (Full Pack Profile: ~${totalPackMb} MB)",
                                    color = PixelTextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    items(SettingsCatalog.plugins, key = { it.id }) { plugin ->
                        val enabled = (settingsMap[plugin.id] ?: plugin.enabledByDefault.toString()) == "true"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(PixelSurface)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = if (enabled) PixelBlue else PixelTextSecondary,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${plugin.name}  v${plugin.version}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${plugin.category}  •  ~${plugin.estimatedSizeMb} MB pack  •  ${plugin.assetPath}",
                                    color = PixelBlue,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = plugin.description,
                                    color = PixelTextSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { checked ->
                                    scope.launch { repository.setValue(plugin.id, checked.toString()) }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = PixelBlue)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingRowCard(
    item: CameraSettingItem,
    currentValue: String,
    showRawKey: Boolean,
    onValueChanged: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        when (item.type) {
            SettingType.TOGGLE -> {
                val checked = currentValue == "true"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(text = item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(text = item.description, color = PixelTextSecondary, fontSize = 12.sp)
                        if (showRawKey) {
                            Text(text = item.key, color = PixelBlue, fontSize = 10.sp)
                        }
                    }
                    Switch(
                        checked = checked,
                        onCheckedChange = { onValueChanged(it.toString()) },
                        colors = SwitchDefaults.colors(checkedThumbColor = PixelBlue)
                    )
                }
            }
            SettingType.SLIDER -> {
                val num = currentValue.toFloatOrNull() ?: item.defaultValue.toFloatOrNull() ?: item.minVal
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        text = if (item.step < 1f) String.format("%.2f%s", num, item.unit) else "${num.toInt()}${item.unit}",
                        color = PixelAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(text = item.description, color = PixelTextSecondary, fontSize = 12.sp)
                Slider(
                    value = num.coerceIn(item.minVal, item.maxVal),
                    onValueChange = { onValueChanged(it.toString()) },
                    valueRange = item.minVal..item.maxVal,
                    colors = SliderDefaults.colors(thumbColor = PixelBlue, activeTrackColor = PixelBlue)
                )
            }
            SettingType.CHOICE -> {
                Text(text = item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(text = item.description, color = PixelTextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(item.options) { option ->
                        val selected = option == currentValue
                        Text(
                            text = option,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) PixelBlue else PixelSurfaceElevated)
                                .clickable { onValueChanged(option) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
