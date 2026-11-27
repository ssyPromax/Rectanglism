package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.engine.CanvasBitmapRenderer
import com.example.engine.ShareChannel
import com.example.model.CanvasDocument
import com.example.model.ExportScale
import com.example.ui.theme.QqBlue
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.SunsetRose
import com.example.ui.theme.TwilightLavender
import com.example.ui.theme.WeChatGreen
import com.example.viewmodel.ExportUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportShareBottomSheet(
    document: CanvasDocument,
    selectedScale: ExportScale,
    exportState: ExportUiState,
    weChatInstalled: Boolean,
    qqInstalled: Boolean,
    onSelectScale: (ExportScale) -> Unit,
    onSavePngToGallery: () -> Unit,
    onShareViaChannel: (ShareChannel) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val (outW, outH) = CanvasBitmapRenderer.computeExportDimensions(document, selectedScale.multiplier)
    val isBusy = exportState is ExportUiState.Rendering

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurfaceElevated,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "导出高清 PNG 与分享",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "无损 PNG 格式 · ${if (document.transparentBackground) "保留透明通道" else "纯色/图片背景"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSurfaceHighest,
                    border = BorderStroke(1.dp, SunsetRose.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "$outW × $outH",
                        style = MaterialTheme.typography.labelMedium,
                        color = SunsetRose,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Export Resolution Tier Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExportScale.entries.forEach { scale ->
                    val chosen = scale == selectedScale
                    val (w, h) = CanvasBitmapRenderer.computeExportDimensions(document, scale.multiplier)
                    Surface(
                        onClick = { if (!isBusy) onSelectScale(scale) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceHighest,
                        border = BorderStroke(if (chosen) 1.5.dp else 1.dp, if (chosen) SunsetRose else StudioOutline),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_scale_${scale.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = scale.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (chosen) SunsetRose else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${w}×${h}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = scale.desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Export Status Feedback Banner
            when (exportState) {
                ExportUiState.Idle -> Unit
                ExportUiState.Rendering -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = StudioSurfaceHighest
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = SunsetRose
                            )
                            Text("正在渲染无损高清 PNG (${outW}×${outH})…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                is ExportUiState.Success -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = StatusSuccess.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusSuccess)
                            Text(
                                text = exportState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                is ExportUiState.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = StatusDanger.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusDanger)
                            Text(
                                text = exportState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Primary Save to Gallery Button
            Button(
                onClick = onSavePngToGallery,
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_save_png_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SunsetRose,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("保存到系统相册 (高清 PNG)", style = MaterialTheme.typography.titleMedium)
            }

            // One-Tap WeChat & QQ Share Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "微信 / QQ 一键分享",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "PNG 原图直传",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SocialShareTile(
                        icon = Icons.Rounded.ChatBubble,
                        label = "微信好友",
                        badge = if (weChatInstalled) "直达" else "系统分享",
                        accent = WeChatGreen,
                        enabled = !isBusy,
                        onClick = { onShareViaChannel(ShareChannel.WECHAT_CHAT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_wechat_button")
                    )
                    SocialShareTile(
                        icon = Icons.Rounded.Public,
                        label = "朋友圈",
                        badge = if (weChatInstalled) "直达" else "系统分享",
                        accent = Color(0xFF10B981),
                        enabled = !isBusy,
                        onClick = { onShareViaChannel(ShareChannel.WECHAT_MOMENTS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_wechat_moments_button")
                    )
                    SocialShareTile(
                        icon = Icons.Rounded.Forum,
                        label = "QQ 好友",
                        badge = if (qqInstalled) "直达" else "系统分享",
                        accent = QqBlue,
                        enabled = !isBusy,
                        onClick = { onShareViaChannel(ShareChannel.QQ_CHAT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_qq_button")
                    )
                    SocialShareTile(
                        icon = Icons.Rounded.Share,
                        label = "更多方式",
                        badge = "全部应用",
                        accent = TwilightLavender,
                        enabled = !isBusy,
                        onClick = { onShareViaChannel(ShareChannel.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_more_button")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SocialShareTile(
    icon: ImageVector,
    label: String,
    badge: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = StudioSurfaceHighest,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
