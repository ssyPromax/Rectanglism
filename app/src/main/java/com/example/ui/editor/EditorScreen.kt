package com.example.ui.editor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AutoSaveStatus
import com.example.model.EditorTool
import com.example.model.GridMode
import com.example.model.PhotoImportMode
import com.example.ui.dialogs.CanvasSizeDialog
import com.example.ui.theme.GuideCyan
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioOutlineSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SunsetRose
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.RectanglismViewModel

@Composable
fun EditorScreen(
    state: EditorUiState,
    viewModel: RectanglismViewModel,
    onNavigateBack: () -> Unit
) {
    val doc = state.document ?: return
    val selectedLayer = doc.layers.find { it.id == state.selectedLayerId }

    var showCanvasSizeDialog by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.handlePickedPhoto(uri)
            }
        }
    )

    fun launchPhotoPicker(mode: PhotoImportMode) {
        viewModel.setPendingPhotoImportMode(mode)
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = StudioObsidian,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            EditorTopStudioBar(
                title = doc.title,
                dimensionsText = "${doc.canvasWidth}×${doc.canvasHeight}",
                autoSaveStatus = state.autoSaveStatus,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                gridMode = state.gridMode,
                onBack = onNavigateBack,
                onTitleClick = { showRenameDialog = true },
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                onCycleGrid = { viewModel.cycleGridMode() },
                onExportClick = {
                    viewModel.resetExportState()
                    showExportSheet = true
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurface)
            ) {
                HorizontalDivider(color = StudioOutlineSubtle, thickness = 1.dp)

                // Contextual Active Tool Tray
                AnimatedContent(
                    targetState = state.activeTool,
                    label = "tool_panel_transition"
                ) { tool ->
                    when (tool) {
                        EditorTool.PIP -> PipToolPanel(
                            selectedLayer = selectedLayer,
                            lockAspectRatio = state.lockAspectRatio,
                            onAddShape = { viewModel.addPipLayer(it) },
                            onChangeShape = { newShape ->
                                viewModel.updateSelectedLayer { it.copy(shape = newShape) }
                            },
                            onToggleLockAspect = { viewModel.toggleLockAspectRatio() },
                            onCenterLayer = { viewModel.centerSelectedLayer() },
                            onDuplicateLayer = { viewModel.duplicateSelectedLayer() },
                            onDeleteSelected = {
                                state.selectedLayerId?.let { viewModel.deleteLayer(it) }
                            },
                            onUpdateCornerRadius = { r ->
                                viewModel.updateSelectedLayer(recordHistory = false) {
                                    it.copy(cornerRadiusFraction = r)
                                }
                            },
                            onUpdateBorderWidth = { bw ->
                                viewModel.updateSelectedLayer(recordHistory = false) {
                                    it.copy(borderWidth = bw)
                                }
                            },
                            onUpdateOpacity = { op ->
                                viewModel.updateSelectedLayer(recordHistory = false) {
                                    it.copy(opacity = op)
                                }
                            },
                            onToggleShadow = {
                                viewModel.updateSelectedLayer { it.copy(hasShadow = !it.hasShadow) }
                            },
                            onResetRotation = {
                                viewModel.updateSelectedLayer { it.copy(rotation = 0f) }
                            },
                            onPickPhotoIntoSelected = {
                                launchPhotoPicker(PhotoImportMode.REPLACE_SELECTED_PIP)
                            }
                        )

                        EditorTool.BUCKET -> PaintBucketPanel(
                            bucketColor = state.bucketColor,
                            bucketTarget = state.bucketTarget,
                            hasSelectedLayer = selectedLayer != null,
                            onSelectColor = { viewModel.setBucketColor(it) },
                            onSelectTarget = { viewModel.setBucketTarget(it) },
                            onFillSelectedNow = {
                                state.selectedLayerId?.let { viewModel.applyPaintBucketToLayer(it) }
                            },
                            onFillBackgroundNow = { viewModel.applyPaintBucketToCanvasBackground() }
                        )

                        EditorTool.PHOTO -> PhotoImportPanel(
                            hasSelectedLayer = selectedLayer != null,
                            hasBackgroundPhoto = doc.backgroundImagePath != null,
                            onLaunchPicker = { launchPhotoPicker(it) },
                            onClearSelectedPhoto = {
                                viewModel.updateSelectedLayer { it.copy(imagePath = null) }
                            },
                            onClearBackgroundPhoto = { viewModel.clearBackgroundImage() }
                        )

                        EditorTool.CANVAS -> CanvasSettingsPanel(
                            document = doc,
                            gridMode = state.gridMode,
                            snapEnabled = state.snapEnabled,
                            onOpenCustomSizeDialog = { showCanvasSizeDialog = true },
                            onApplyPresetSize = { w, h -> viewModel.updateCanvasSize(w, h) },
                            onSelectGridMode = { viewModel.setGridMode(it) },
                            onToggleSnap = { viewModel.toggleSnapEnabled() },
                            onToggleTransparentBg = { viewModel.toggleTransparentBackground() }
                        )

                        EditorTool.LAYERS -> LayersPanel(
                            layers = doc.layers,
                            selectedLayerId = state.selectedLayerId,
                            onSelectLayer = { viewModel.selectLayer(it) },
                            onMoveOrder = { id, forward -> viewModel.moveLayerOrder(id, forward) },
                            onDeleteLayer = { viewModel.deleteLayer(it) }
                        )
                    }
                }

                HorizontalDivider(color = StudioOutlineSubtle, thickness = 1.dp)

                // Bottom Studio Navigation Dock (respects system navigation bar insets!)
                StudioToolDock(
                    activeTool = state.activeTool,
                    layerCount = doc.layers.size,
                    onSelectTool = { viewModel.selectTool(it) }
                )
            }
        }
    ) { innerPadding ->
        InteractiveCanvasStage(
            document = doc,
            selectedLayerId = state.selectedLayerId,
            activeTool = state.activeTool,
            bucketColor = state.bucketColor,
            gridMode = state.gridMode,
            isInteractingWithLayer = state.isInteractingWithLayer,
            activeGuides = state.activeGuides,
            transformHud = state.transformHud,
            onSelectLayer = { viewModel.selectLayer(it) },
            onTapCanvasWithBucket = { viewModel.applyPaintBucketToCanvasBackground() },
            onTapLayerWithBucket = { viewModel.applyPaintBucketToLayer(it) },
            onBeginGesture = { viewModel.beginLayerGesture(it) },
            onDragLayer = { dx, dy -> viewModel.dragSelectedLayerBy(dx, dy) },
            onResizeLayer = { handle, dx, dy -> viewModel.resizeSelectedLayer(handle, dx, dy) },
            onRotateLayer = { deg -> viewModel.rotateSelectedLayer(deg) },
            onEndGesture = { viewModel.endLayerGesture() },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }

    if (showCanvasSizeDialog) {
        CanvasSizeDialog(
            isCreatingNew = false,
            initialTitle = doc.title,
            initialWidth = doc.canvasWidth,
            initialHeight = doc.canvasHeight,
            initialBgColor = doc.backgroundColor,
            initialTransparent = doc.transparentBackground,
            onDismiss = { showCanvasSizeDialog = false },
            onConfirm = { _, w, h, _, _ ->
                showCanvasSizeDialog = false
                viewModel.updateCanvasSize(w, h)
            }
        )
    }

    if (showExportSheet) {
        ExportShareBottomSheet(
            document = doc,
            selectedScale = state.exportScale,
            exportState = state.exportState,
            weChatInstalled = state.weChatInstalled,
            qqInstalled = state.qqInstalled,
            onSelectScale = { viewModel.setExportScale(it) },
            onSavePngToGallery = { viewModel.exportPngToGallery() },
            onShareViaChannel = { channel -> viewModel.exportAndShare(channel) },
            onDismiss = { showExportSheet = false }
        )
    }

    if (showRenameDialog) {
        var titleInput by remember(doc.title) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = StudioSurfaceElevated,
            title = { Text("修改草稿名称") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it.take(28) },
                    singleLine = true,
                    label = { Text("画布名称") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameCurrentDocument(titleInput)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SunsetRose)
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun EditorTopStudioBar(
    title: String,
    dimensionsText: String,
    autoSaveStatus: AutoSaveStatus,
    canUndo: Boolean,
    canRedo: Boolean,
    gridMode: GridMode,
    onBack: () -> Unit,
    onTitleClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCycleGrid: () -> Unit,
    onExportClick: () -> Unit
) {
    Surface(
        color = StudioSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回草稿箱",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onTitleClick() }
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = dimensionsText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val saveIcon = if (autoSaveStatus == AutoSaveStatus.SAVING) {
                            Icons.Rounded.Sync
                        } else {
                            Icons.Rounded.CloudDone
                        }
                        val saveColor = if (autoSaveStatus == AutoSaveStatus.SAVING) {
                            GuideCyan
                        } else {
                            StatusSuccess
                        }
                        Icon(
                            imageVector = saveIcon,
                            contentDescription = null,
                            tint = saveColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (autoSaveStatus == AutoSaveStatus.SAVING) "保存中" else "已自动保存",
                            style = MaterialTheme.typography.labelSmall,
                            color = saveColor
                        )
                    }
                }

                // Undo
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "撤回",
                        tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }

                // Redo
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "重做",
                        tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }

                // Quick Grid Cycle
                IconButton(
                    onClick = onCycleGrid,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("editor_grid_toggle_button")
                ) {
                    Icon(
                        imageVector = if (gridMode == GridMode.OFF) Icons.Rounded.GridOff else Icons.Rounded.Grid4x4,
                        contentDescription = "切换网格辅助线",
                        tint = if (gridMode != GridMode.OFF) GuideCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                // Export / Share Primary Pill
                Surface(
                    onClick = onExportClick,
                    shape = RoundedCornerShape(12.dp),
                    color = SunsetRose,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .height(38.dp)
                        .testTag("editor_export_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = "导出与分享",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "导出",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
            HorizontalDivider(color = StudioOutlineSubtle, thickness = 1.dp)
        }
    }
}

@Composable
private fun StudioToolDock(
    activeTool: EditorTool,
    layerCount: Int,
    onSelectTool: (EditorTool) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockToolButton(
            icon = Icons.Rounded.Category,
            label = EditorTool.PIP.label,
            selected = activeTool == EditorTool.PIP,
            onClick = { onSelectTool(EditorTool.PIP) },
            modifier = Modifier
                .weight(1f)
                .testTag("dock_tool_pip")
        )
        DockToolButton(
            icon = Icons.Rounded.PhotoLibrary,
            label = EditorTool.PHOTO.label,
            selected = activeTool == EditorTool.PHOTO,
            onClick = { onSelectTool(EditorTool.PHOTO) },
            modifier = Modifier
                .weight(1f)
                .testTag("dock_tool_photo")
        )
        DockToolButton(
            icon = Icons.Rounded.FormatColorFill,
            label = EditorTool.BUCKET.label,
            selected = activeTool == EditorTool.BUCKET,
            onClick = { onSelectTool(EditorTool.BUCKET) },
            modifier = Modifier
                .weight(1f)
                .testTag("dock_tool_bucket")
        )
        DockToolButton(
            icon = Icons.Rounded.AspectRatio,
            label = EditorTool.CANVAS.label,
            selected = activeTool == EditorTool.CANVAS,
            onClick = { onSelectTool(EditorTool.CANVAS) },
            modifier = Modifier
                .weight(1f)
                .testTag("dock_tool_canvas")
        )
        DockToolButton(
            icon = Icons.Rounded.Layers,
            label = "${EditorTool.LAYERS.label}($layerCount)",
            selected = activeTool == EditorTool.LAYERS,
            onClick = { onSelectTool(EditorTool.LAYERS) },
            modifier = Modifier
                .weight(1f)
                .testTag("dock_tool_layers")
        )
    }
}

@Composable
private fun DockToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else StudioSurface,
        border = if (selected) BorderStroke(1.dp, SunsetRose.copy(alpha = 0.5f)) else null,
        modifier = modifier.height(52.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) SunsetRose else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) SunsetRose else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
