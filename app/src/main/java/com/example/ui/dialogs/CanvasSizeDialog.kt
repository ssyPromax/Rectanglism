package com.example.ui.dialogs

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CanvasPreset
import com.example.model.DefaultCanvasPresets
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.SunsetRose

private val QuickBgSwatches = listOf(
    0xFFFFFFFFL,
    0xFF14151CL,
    0xFF000000L,
    0xFFFCE7F3L,
    0xFFEDE9FEL,
    0xFFFEF3C7L,
    0xFFE0F2FEL,
    0xFF1E293BL
)

@Composable
fun CanvasSizeDialog(
    isCreatingNew: Boolean,
    initialTitle: String = "我的构图",
    initialWidth: Int = 1080,
    initialHeight: Int = 1440,
    initialBgColor: Long = 0xFFFFFFFFL,
    initialTransparent: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (title: String, width: Int, height: Int, bgColor: Long, transparent: Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var widthText by remember { mutableStateOf(initialWidth.toString()) }
    var heightText by remember { mutableStateOf(initialHeight.toString()) }
    var selectedBgColor by remember { mutableLongStateOf(initialBgColor) }
    var transparentBg by remember { mutableStateOf(initialTransparent) }

    val parsedW = widthText.toIntOrNull()
    val parsedH = heightText.toIntOrNull()
    val isValid = parsedW != null && parsedH != null && parsedW in 128..4096 && parsedH in 128..4096

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(24.dp),
            color = StudioSurfaceElevated,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = if (isCreatingNew) "新建自定义画布" else "调整画布尺寸",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (isCreatingNew) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(28) },
                        label = { Text("画布名称") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("canvas_title_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SunsetRose,
                            unfocusedBorderColor = StudioOutline
                        )
                    )
                }

                // Visual Aspect Ratio Presets
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "常用画幅预设",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DefaultCanvasPresets.forEach { preset ->
                            val isSelected = parsedW == preset.width && parsedH == preset.height
                            PresetChipCard(
                                preset = preset,
                                selected = isSelected,
                                onClick = {
                                    widthText = preset.width.toString()
                                    heightText = preset.height.toString()
                                }
                            )
                        }
                    }
                }

                // Exact Pixel Width / Height + Swap
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "自定义像素尺寸 (128 ~ 4096 px)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { input ->
                                widthText = input.filter { it.isDigit() }.take(4)
                            },
                            label = { Text("宽 W (px)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = parsedW == null || parsedW !in 128..4096,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("canvas_width_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        FilledTonalIconButton(
                            onClick = {
                                val oldW = widthText
                                widthText = heightText
                                heightText = oldW
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("swap_dimensions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "互换宽高"
                            )
                        }

                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { input ->
                                heightText = input.filter { it.isDigit() }.take(4)
                            },
                            label = { Text("高 H (px)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = parsedH == null || parsedH !in 128..4096,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("canvas_height_input"),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }
                }

                if (isCreatingNew) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GridOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "透明 PNG 背景",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Switch(
                                checked = transparentBg,
                                onCheckedChange = { transparentBg = it },
                                modifier = Modifier.testTag("canvas_transparent_switch")
                            )
                        }

                        if (!transparentBg) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                QuickBgSwatches.forEach { argb ->
                                    val chosen = selectedBgColor == argb
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(
                                                width = if (chosen) 2.5.dp else 1.dp,
                                                color = if (chosen) SunsetRose else StudioOutline,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedBgColor = argb },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (chosen) {
                                            val isLight = argb == 0xFFFFFFFFL || argb == 0xFFFCE7F3L || argb == 0xFFEDE9FEL || argb == 0xFFFEF3C7L || argb == 0xFFE0F2FEL
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "已选底色",
                                                tint = if (isLight) Color(0xFF181920) else Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("canvas_dialog_cancel")
                    ) {
                        Text("取消")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (parsedW != null && parsedH != null) {
                                onConfirm(
                                    title.ifBlank { "未命名画布" },
                                    parsedW.coerceIn(128, 4096),
                                    parsedH.coerceIn(128, 4096),
                                    selectedBgColor,
                                    transparentBg
                                )
                            }
                        },
                        enabled = isValid,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SunsetRose,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("canvas_dialog_confirm")
                    ) {
                        Text(if (isCreatingNew) "创建画布" else "应用尺寸")
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChipCard(
    preset: CanvasPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ratio = preset.width.toFloat() / preset.height.toFloat()
    val previewW = if (ratio >= 1f) 28.dp else (28f * ratio).coerceAtLeast(14f).dp
    val previewH = if (ratio >= 1f) (28f / ratio).coerceAtLeast(14f).dp else 28.dp

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SunsetRose else StudioOutline
        )
    ) {
        Column(
            modifier = Modifier
                .width(88.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = previewW, height = previewH)
                        .clip(RoundedCornerShape(4.dp))
                        .border(
                            width = 1.5.dp,
                            color = if (selected) SunsetRose else MaterialTheme.colorScheme.onSurfaceVariant,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .background(
                            if (selected) SunsetRose.copy(alpha = 0.22f)
                            else Color.Transparent
                        )
                )
            }
            Text(
                text = preset.ratioLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) SunsetRose else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = preset.label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
