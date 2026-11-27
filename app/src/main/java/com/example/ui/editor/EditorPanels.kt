package com.example.ui.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ShapePathBuilder
import com.example.model.BucketTarget
import com.example.model.CanvasDocument
import com.example.model.CuratedPaletteColors
import com.example.model.DefaultCanvasPresets
import com.example.model.GridMode
import com.example.model.PhotoImportMode
import com.example.model.PipLayer
import com.example.model.PipShape
import com.example.ui.theme.GuideCyan
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.SunsetRose
import com.example.ui.theme.TwilightLavender
import kotlin.math.roundToInt

@Composable
fun PipToolPanel(
    selectedLayer: PipLayer?,
    lockAspectRatio: Boolean,
    onAddShape: (PipShape) -> Unit,
    onChangeShape: (PipShape) -> Unit,
    onToggleLockAspect: () -> Unit,
    onCenterLayer: () -> Unit,
    onDuplicateLayer: () -> Unit,
    onDeleteSelected: () -> Unit,
    onUpdateCornerRadius: (Float) -> Unit,
    onUpdateBorderWidth: (Float) -> Unit,
    onUpdateOpacity: (Float) -> Unit,
    onToggleShadow: () -> Unit,
    onResetRotation: () -> Unit,
    onPickPhotoIntoSelected: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Row 1: Create new PiP shape (or tap selected chip to switch shape)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "添加任意形状画中画",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (selectedLayer != null) {
                Text(
                    text = "${selectedLayer.width.roundToInt()}×${selectedLayer.height.roundToInt()} px",
                    style = MaterialTheme.typography.labelMedium,
                    color = GuideCyan
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PipShape.entries.forEach { shape ->
                val isCurrent = selectedLayer?.shape == shape
                ShapeActionChip(
                    shape = shape,
                    highlighted = isCurrent,
                    onClick = { onAddShape(shape) },
                    modifier = Modifier.testTag("add_pip_${shape.name.lowercase()}")
                )
            }
        }

        // Row 2: Selected PiP Quick Actions & Fine Controls
        if (selectedLayer != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniActionPill(
                    icon = Icons.Rounded.AddPhotoAlternate,
                    label = if (selectedLayer.imagePath != null) "换照片" else "填照片",
                    active = selectedLayer.imagePath != null,
                    onClick = onPickPhotoIntoSelected,
                    modifier = Modifier.testTag("pip_fill_photo_button")
                )
                MiniActionPill(
                    icon = if (lockAspectRatio) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    label = if (lockAspectRatio) "已锁比例" else "自由比例",
                    active = lockAspectRatio,
                    onClick = onToggleLockAspect,
                    modifier = Modifier.testTag("pip_lock_ratio_button")
                )
                MiniActionPill(
                    icon = Icons.Rounded.CenterFocusStrong,
                    label = "画布居中",
                    active = false,
                    onClick = onCenterLayer,
                    modifier = Modifier.testTag("pip_center_button")
                )
                MiniActionPill(
                    icon = Icons.Rounded.ContentCopy,
                    label = "复制",
                    active = false,
                    onClick = onDuplicateLayer,
                    modifier = Modifier.testTag("pip_duplicate_button")
                )
                MiniActionPill(
                    icon = Icons.Rounded.Tune,
                    label = if (selectedLayer.hasShadow) "投影开" else "投影关",
                    active = selectedLayer.hasShadow,
                    onClick = onToggleShadow
                )
                if (selectedLayer.rotation != 0f) {
                    MiniActionPill(
                        icon = Icons.Rounded.Close,
                        label = "回正 ${selectedLayer.rotation.roundToInt()}°",
                        active = false,
                        onClick = onResetRotation
                    )
                }
                MiniActionPill(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "删除",
                    active = false,
                    danger = true,
                    onClick = onDeleteSelected,
                    modifier = Modifier.testTag("pip_delete_button")
                )
            }

            // Switch shape of selected PiP + Sliders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "切换当前形状:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                PipShape.entries.forEach { shape ->
                    val chosen = selectedLayer.shape == shape
                    Surface(
                        onClick = { onChangeShape(shape) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
                        border = BorderStroke(1.dp, if (chosen) SunsetRose else StudioOutline)
                    ) {
                        Text(
                            text = shape.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (chosen) SunsetRose else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Compact Dual Sliders: Border + Opacity (or Corner Radius for RoundedRect)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedLayer.shape == PipShape.ROUNDED_RECT) {
                    CompactSliderControl(
                        label = "圆角",
                        valueText = "${(selectedLayer.cornerRadiusFraction * 100).roundToInt()}%",
                        value = selectedLayer.cornerRadiusFraction,
                        valueRange = 0f..0.48f,
                        onValueChange = onUpdateCornerRadius,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    CompactSliderControl(
                        label = "透明度",
                        valueText = "${(selectedLayer.opacity * 100).roundToInt()}%",
                        value = selectedLayer.opacity,
                        valueRange = 0.15f..1f,
                        onValueChange = onUpdateOpacity,
                        modifier = Modifier.weight(1f)
                    )
                }
                CompactSliderControl(
                    label = "边框",
                    valueText = "${selectedLayer.borderWidth.roundToInt()}px",
                    value = selectedLayer.borderWidth,
                    valueRange = 0f..32f,
                    onValueChange = onUpdateBorderWidth,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun PaintBucketPanel(
    bucketColor: Long,
    bucketTarget: BucketTarget,
    hasSelectedLayer: Boolean,
    onSelectColor: (Long) -> Unit,
    onSelectTarget: (BucketTarget) -> Unit,
    onFillSelectedNow: () -> Unit,
    onFillBackgroundNow: () -> Unit
) {
    val hsv = remember(bucketColor) {
        val out = FloatArray(3)
        AndroidColor.colorToHSV(bucketColor.toInt(), out)
        out
    }
    var hue by remember(bucketColor) { mutableFloatStateOf(hsv[0]) }
    var sat by remember(bucketColor) { mutableFloatStateOf(hsv[1]) }
    var brightness by remember(bucketColor) { mutableFloatStateOf(hsv[2]) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Target Mode Selector + One-Tap Quick Fill Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BucketTarget.entries.forEach { target ->
                    val selected = bucketTarget == target
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTarget(target) },
                        label = { Text(target.label, style = MaterialTheme.typography.bodySmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = SunsetRose
                        ),
                        modifier = Modifier.testTag("bucket_target_${target.name.lowercase()}")
                    )
                }
            }
        }

        // Swatch Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CuratedPaletteColors.forEach { argb ->
                val isSelected = bucketColor == argb
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Color.White else StudioOutline,
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(argb) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        val lum = (AndroidColor.red(argb.toInt()) * 0.299 +
                            AndroidColor.green(argb.toInt()) * 0.587 +
                            AndroidColor.blue(argb.toInt()) * 0.114)
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "当前油漆桶颜色",
                            tint = if (lum > 170) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Custom Hue + Brightness Sliders with Hex Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(bucketColor))
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Red, Color.Yellow, Color.Green,
                                    Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                                )
                            )
                        )
                )
                Slider(
                    value = hue,
                    onValueChange = { newHue ->
                        hue = newHue
                        val s = if (sat < 0.15f) 0.75f else sat
                        val v = if (brightness < 0.2f) 0.92f else brightness
                        sat = s
                        brightness = v
                        val rgb = AndroidColor.HSVToColor(floatArrayOf(newHue, s, v))
                        onSelectColor(rgb.toLong() and 0xFFFFFFFFL)
                    },
                    valueRange = 0f..360f,
                    modifier = Modifier.height(26.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent
                    )
                )
            }
            Text(
                text = String.format("#%06X", bucketColor.toInt() and 0xFFFFFF),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // One-Tap Fill Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onFillSelectedNow,
                enabled = hasSelectedLayer,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bucket_fill_selected_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SunsetRose,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Rounded.FormatColorFill, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (bucketTarget == BucketTarget.BORDER_COLOR) "一键填充边框" else "一键填充选中图框",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onFillBackgroundNow,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bucket_fill_bg_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("一键填充画布背景", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun PhotoImportPanel(
    hasSelectedLayer: Boolean,
    hasBackgroundPhoto: Boolean,
    onLaunchPicker: (PhotoImportMode) -> Unit,
    onClearSelectedPhoto: () -> Unit,
    onClearBackgroundPhoto: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "从相册导入照片（零权限安全选择器）",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PhotoActionCard(
                icon = Icons.Rounded.AddPhotoAlternate,
                title = "导入为新画中画",
                subtitle = "自由形状裁剪",
                highlighted = true,
                onClick = { onLaunchPicker(PhotoImportMode.NEW_PIP) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_photo_new_pip")
            )
            PhotoActionCard(
                icon = Icons.Rounded.PhotoLibrary,
                title = "填入选中图框",
                subtitle = if (hasSelectedLayer) "替换当前图片" else "请先选中图框",
                highlighted = false,
                onClick = { onLaunchPicker(PhotoImportMode.REPLACE_SELECTED_PIP) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_photo_replace_pip")
            )
            PhotoActionCard(
                icon = Icons.Rounded.Wallpaper,
                title = "设为画布背景",
                subtitle = "铺满整张画布",
                highlighted = false,
                onClick = { onLaunchPicker(PhotoImportMode.SET_CANVAS_BACKGROUND) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("import_photo_background")
            )
        }

        if (hasSelectedLayer || hasBackgroundPhoto) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (hasSelectedLayer) {
                    MiniActionPill(
                        icon = Icons.Rounded.Close,
                        label = "清除图框照片",
                        active = false,
                        onClick = onClearSelectedPhoto
                    )
                }
                if (hasBackgroundPhoto) {
                    MiniActionPill(
                        icon = Icons.Rounded.Close,
                        label = "移除背景照片",
                        active = false,
                        onClick = onClearBackgroundPhoto
                    )
                }
            }
        }
    }
}

@Composable
fun CanvasSettingsPanel(
    document: CanvasDocument,
    gridMode: GridMode,
    snapEnabled: Boolean,
    onOpenCustomSizeDialog: () -> Unit,
    onApplyPresetSize: (Int, Int) -> Unit,
    onSelectGridMode: (GridMode) -> Unit,
    onToggleSnap: () -> Unit,
    onToggleTransparentBg: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "当前画布尺寸",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${document.canvasWidth} × ${document.canvasHeight} px",
                    style = MaterialTheme.typography.labelMedium,
                    color = SunsetRose
                )
            }
            Button(
                onClick = onOpenCustomSizeDialog,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SunsetRose,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.testTag("open_custom_canvas_size_button")
            ) {
                Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("自定义像素尺寸")
            }
        }

        // Quick Presets Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DefaultCanvasPresets.forEach { preset ->
                val active = document.canvasWidth == preset.width && document.canvasHeight == preset.height
                Surface(
                    onClick = { onApplyPresetSize(preset.width, preset.height) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (active) SunsetRose else StudioOutline)
                ) {
                    Text(
                        text = "${preset.ratioLabel} ${preset.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) SunsetRose else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Grid & Snap Settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniActionPill(
                icon = Icons.Rounded.FilterCenterFocus,
                label = if (snapEnabled) "磁吸对齐开" else "磁吸对齐关",
                active = snapEnabled,
                onClick = onToggleSnap,
                modifier = Modifier.testTag("canvas_snap_toggle")
            )
            MiniActionPill(
                icon = Icons.Rounded.GridOn,
                label = if (document.transparentBackground) "透明PNG底" else "纯色画布底",
                active = document.transparentBackground,
                onClick = onToggleTransparentBg,
                modifier = Modifier.testTag("canvas_transparent_toggle")
            )
            GridMode.entries.forEach { mode ->
                val chosen = gridMode == mode
                Surface(
                    onClick = { onSelectGridMode(mode) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (chosen) TwilightLavender.copy(alpha = 0.22f) else StudioSurfaceHighest,
                    border = BorderStroke(1.dp, if (chosen) TwilightLavender else StudioOutline)
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chosen) TwilightLavender else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LayersPanel(
    layers: List<PipLayer>,
    selectedLayerId: String?,
    onSelectLayer: (String) -> Unit,
    onMoveOrder: (String, Boolean) -> Unit,
    onDeleteLayer: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "画中画图层顺序 (${layers.size})",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (layers.isEmpty()) {
            Text(
                text = "还没有画中画图层，切换到「画中画」或「相册」即可添加。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                layers.reversed().forEachIndexed { visualIndex, layer ->
                    val actualIdx = layers.lastIndex - visualIndex
                    val selected = layer.id == selectedLayerId
                    Surface(
                        onClick = { onSelectLayer(layer.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
                        border = BorderStroke(1.dp, if (selected) SunsetRose else StudioOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(136.dp)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(layer.fillColor)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (layer.imagePath != null) {
                                        Icon(
                                            imageVector = Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = layer.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = layer.shape.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { onMoveOrder(layer.id, true) },
                                    enabled = actualIdx < layers.lastIndex,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, contentDescription = "上移一层", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onMoveOrder(layer.id, false) },
                                    enabled = actualIdx > 0,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, contentDescription = "下移一层", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onDeleteLayer(layer.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "删除图层",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShapeActionChip(
    shape: PipShape,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
        border = BorderStroke(1.dp, if (highlighted) SunsetRose else StudioOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .width(66.dp)
                .padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Canvas(modifier = Modifier.size(24.dp)) {
                val path = ShapePathBuilder.buildComposePath(
                    shape = shape,
                    width = size.width,
                    height = size.height,
                    cornerRadiusFraction = 0.22f
                )
                drawPath(
                    path = path,
                    color = if (highlighted) SunsetRose else Color(0xFFD6DAE8)
                )
            }
            Text(
                text = shape.label,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlighted) SunsetRose else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = when {
        danger -> MaterialTheme.colorScheme.error
        active -> SunsetRose
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
        border = BorderStroke(1.dp, if (active) SunsetRose else StudioOutline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = tint)
        }
    }
}

@Composable
private fun CompactSliderControl(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = SunsetRose)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.height(26.dp),
            colors = SliderDefaults.colors(
                thumbColor = SunsetRose,
                activeTrackColor = SunsetRose,
                inactiveTrackColor = StudioOutline
            )
        )
    }
}

@Composable
private fun PhotoActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
        border = BorderStroke(1.dp, if (highlighted) SunsetRose else StudioOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (highlighted) SunsetRose else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
