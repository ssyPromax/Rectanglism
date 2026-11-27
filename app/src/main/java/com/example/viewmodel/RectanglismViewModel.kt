package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DraftRepository
import com.example.data.RectanglismDatabase
import com.example.engine.AlignmentSnapEngine
import com.example.engine.CanvasBitmapRenderer
import com.example.engine.ExportedImageResult
import com.example.engine.MediaExportHelper
import com.example.engine.ResizeHandle
import com.example.engine.ShareChannel
import com.example.model.AlignmentGuide
import com.example.model.AutoSaveStatus
import com.example.model.BucketTarget
import com.example.model.CanvasDocument
import com.example.model.DraftSummary
import com.example.model.EditorTool
import com.example.model.ExportScale
import com.example.model.GridMode
import com.example.model.PhotoImportMode
import com.example.model.PipLayer
import com.example.model.PipShape
import com.example.model.TransformHudInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.min

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data object Rendering : ExportUiState
    data class Success(val result: ExportedImageResult, val message: String) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class EditorUiState(
    val document: CanvasDocument? = null,
    val selectedLayerId: String? = null,
    val activeTool: EditorTool = EditorTool.PIP,
    val bucketColor: Long = 0xFFF07CC0L,
    val bucketTarget: BucketTarget = BucketTarget.FILL_COLOR,
    val gridMode: GridMode = GridMode.THIRDS_3X3,
    val snapEnabled: Boolean = true,
    val lockAspectRatio: Boolean = false,
    val isInteractingWithLayer: Boolean = false,
    val activeGuides: List<AlignmentGuide> = emptyList(),
    val transformHud: TransformHudInfo? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoCount: Int = 0,
    val redoCount: Int = 0,
    val autoSaveStatus: AutoSaveStatus = AutoSaveStatus.IDLE,
    val pendingPhotoImportMode: PhotoImportMode = PhotoImportMode.NEW_PIP,
    val exportScale: ExportScale = ExportScale.HIGH_RES,
    val exportState: ExportUiState = ExportUiState.Idle,
    val statusMessage: String? = null,
    val weChatInstalled: Boolean = false,
    val qqInstalled: Boolean = false
)

class RectanglismViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: DraftRepository

    val drafts: StateFlow<List<DraftSummary>>

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val undoStack = ArrayDeque<CanvasDocument>()
    private val redoStack = ArrayDeque<CanvasDocument>()
    private var gestureBaseDocument: CanvasDocument? = null
    private var gestureBaseLayer: PipLayer? = null
    private var autoSaveJob: Job? = null

    companion object {
        private const val MAX_HISTORY = 50
    }

    init {
        val db = RectanglismDatabase.getInstance(application)
        repository = DraftRepository(db.draftDao())
        drafts = repository.allDraftSummaries.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
        refreshShareAppAvailability()
    }

    private fun refreshShareAppAvailability() {
        val ctx = getApplication<Application>()
        val wx = MediaExportHelper.isPackageInstalled(ctx, "com.tencent.mm")
        val qq = MediaExportHelper.isPackageInstalled(ctx, "com.tencent.mobileqq")
        _editorState.update { it.copy(weChatInstalled = wx, qqInstalled = qq) }
    }

    // ---- Draft Lifecycle ----

    fun createNewDraft(
        title: String,
        width: Int,
        height: Int,
        backgroundColor: Long,
        transparentBg: Boolean
    ) {
        val now = System.currentTimeMillis()
        val safeW = width.coerceIn(128, 4096)
        val safeH = height.coerceIn(128, 4096)
        val defaultPipSize = min(safeW, safeH) * 0.44f
        val starterLayer = PipLayer(
            name = "画中画 1",
            shape = PipShape.ROUNDED_RECT,
            x = (safeW - defaultPipSize) * 0.5f,
            y = (safeH - defaultPipSize) * 0.5f,
            width = defaultPipSize,
            height = defaultPipSize,
            fillColor = 0xFFF07CC0L,
            borderWidth = 4f,
            borderColor = 0xFFFFFFFFL
        )
        val doc = CanvasDocument(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "未命名画布" },
            canvasWidth = safeW,
            canvasHeight = safeH,
            backgroundColor = backgroundColor,
            transparentBackground = transparentBg,
            layers = listOf(starterLayer),
            createdAt = now,
            updatedAt = now
        )
        openLoadedDocument(doc, selectedId = starterLayer.id)
        saveNow(doc)
    }

    fun openDraft(draftId: String) {
        viewModelScope.launch {
            val loaded = repository.loadDocument(draftId)
            if (loaded != null) {
                openLoadedDocument(loaded, selectedId = loaded.layers.lastOrNull()?.id)
            } else {
                showStatus("无法打开该草稿")
            }
        }
    }

    private fun openLoadedDocument(doc: CanvasDocument, selectedId: String?) {
        undoStack.clear()
        redoStack.clear()
        gestureBaseDocument = null
        gestureBaseLayer = null
        refreshShareAppAvailability()
        _editorState.update {
            it.copy(
                document = doc,
                selectedLayerId = selectedId,
                activeTool = EditorTool.PIP,
                activeGuides = emptyList(),
                transformHud = null,
                isInteractingWithLayer = false,
                canUndo = false,
                canRedo = false,
                undoCount = 0,
                redoCount = 0,
                autoSaveStatus = AutoSaveStatus.SAVED,
                exportState = ExportUiState.Idle
            )
        }
    }

    fun closeEditor() {
        val current = _editorState.value.document
        if (current != null) {
            saveNow(current)
        }
        autoSaveJob?.cancel()
        undoStack.clear()
        redoStack.clear()
        _editorState.update {
            it.copy(
                document = null,
                selectedLayerId = null,
                activeGuides = emptyList(),
                transformHud = null,
                exportState = ExportUiState.Idle
            )
        }
    }

    fun saveOnLifecycleStop() {
        val current = _editorState.value.document ?: return
        saveNow(current)
    }

    fun renameDraftInHub(draftId: String, newTitle: String) {
        val clean = newTitle.trim().ifBlank { return }
        viewModelScope.launch {
            repository.renameDraft(draftId, clean)
            _editorState.update { state ->
                if (state.document?.id == draftId) {
                    state.copy(document = state.document.copy(title = clean))
                } else state
            }
        }
    }

    fun renameCurrentDocument(newTitle: String) {
        val clean = newTitle.trim().ifBlank { return }
        mutateDocument(recordHistory = false) { it.copy(title = clean) }
    }

    fun duplicateDraftInHub(draftId: String) {
        viewModelScope.launch {
            val copy = repository.duplicateDraft(draftId)
            if (copy != null) {
                // Render thumbnail for duplicated draft
                val thumbPath = withContext(Dispatchers.IO) {
                    val bmp = CanvasBitmapRenderer.renderThumbnailBitmap(copy)
                    val path = MediaExportHelper.saveThumbnailToDisk(getApplication(), copy.id, bmp)
                    bmp.recycle()
                    path
                }
                repository.saveDocument(copy, thumbPath)
                showStatus("已复制草稿「${copy.title}」")
            }
        }
    }

    fun deleteDraftInHub(draftId: String) {
        viewModelScope.launch {
            repository.deleteDraft(draftId)
            showStatus("草稿已删除")
        }
    }

    // ---- History & Auto-Save Core ----

    private fun pushUndoSnapshot(previous: CanvasDocument) {
        undoStack.addLast(previous)
        while (undoStack.size > MAX_HISTORY) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    private fun mutateDocument(
        recordHistory: Boolean = true,
        newSelectedLayerId: String? = _editorState.value.selectedLayerId,
        transform: (CanvasDocument) -> CanvasDocument
    ) {
        val current = _editorState.value.document ?: return
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        if (updated == current) return
        if (recordHistory) {
            pushUndoSnapshot(current)
        }
        _editorState.update {
            it.copy(
                document = updated,
                selectedLayerId = newSelectedLayerId,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                undoCount = undoStack.size,
                redoCount = redoStack.size,
                autoSaveStatus = AutoSaveStatus.SAVING
            )
        }
        scheduleAutoSave(updated)
    }

    fun undo() {
        val current = _editorState.value.document ?: return
        if (undoStack.isEmpty()) return
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        val validSelection = _editorState.value.selectedLayerId?.takeIf { id ->
            previous.layers.any { it.id == id }
        } ?: previous.layers.lastOrNull()?.id

        _editorState.update {
            it.copy(
                document = previous,
                selectedLayerId = validSelection,
                activeGuides = emptyList(),
                transformHud = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                undoCount = undoStack.size,
                redoCount = redoStack.size,
                autoSaveStatus = AutoSaveStatus.SAVING
            )
        }
        scheduleAutoSave(previous)
    }

    fun redo() {
        val current = _editorState.value.document ?: return
        if (redoStack.isEmpty()) return
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        val validSelection = _editorState.value.selectedLayerId?.takeIf { id ->
            next.layers.any { it.id == id }
        } ?: next.layers.lastOrNull()?.id

        _editorState.update {
            it.copy(
                document = next,
                selectedLayerId = validSelection,
                activeGuides = emptyList(),
                transformHud = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                undoCount = undoStack.size,
                redoCount = redoStack.size,
                autoSaveStatus = AutoSaveStatus.SAVING
            )
        }
        scheduleAutoSave(next)
    }

    private fun scheduleAutoSave(doc: CanvasDocument) {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(550)
            persistDocumentWithThumbnail(doc)
        }
    }

    private fun saveNow(doc: CanvasDocument) {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            persistDocumentWithThumbnail(doc)
        }
    }

    private suspend fun persistDocumentWithThumbnail(doc: CanvasDocument) {
        val thumbPath = withContext(Dispatchers.IO) {
            val bmp = CanvasBitmapRenderer.renderThumbnailBitmap(doc)
            val path = MediaExportHelper.saveThumbnailToDisk(getApplication(), doc.id, bmp)
            bmp.recycle()
            path
        }
        repository.saveDocument(doc, thumbPath)
        _editorState.update { state ->
            if (state.document?.id == doc.id) {
                state.copy(autoSaveStatus = AutoSaveStatus.SAVED)
            } else state
        }
    }

    // ---- Tool & Grid Settings ----

    fun selectTool(tool: EditorTool) {
        _editorState.update { it.copy(activeTool = tool) }
    }

    fun selectLayer(layerId: String?) {
        _editorState.update { it.copy(selectedLayerId = layerId) }
    }

    fun setGridMode(mode: GridMode) {
        _editorState.update { it.copy(gridMode = mode) }
    }

    fun cycleGridMode() {
        val entries = GridMode.entries
        val nextIdx = (entries.indexOf(_editorState.value.gridMode) + 1) % entries.size
        _editorState.update { it.copy(gridMode = entries[nextIdx]) }
    }

    fun toggleSnapEnabled() {
        _editorState.update { it.copy(snapEnabled = !it.snapEnabled) }
    }

    fun toggleLockAspectRatio() {
        _editorState.update { it.copy(lockAspectRatio = !it.lockAspectRatio) }
    }

    fun setBucketColor(colorArgb: Long) {
        _editorState.update { it.copy(bucketColor = colorArgb) }
    }

    fun setBucketTarget(target: BucketTarget) {
        _editorState.update { it.copy(bucketTarget = target) }
    }

    fun setPendingPhotoImportMode(mode: PhotoImportMode) {
        _editorState.update { it.copy(pendingPhotoImportMode = mode) }
    }

    // ---- Canvas Resizing & Background ----

    fun updateCanvasSize(newWidth: Int, newHeight: Int) {
        val safeW = newWidth.coerceIn(128, 4096)
        val safeH = newHeight.coerceIn(128, 4096)
        mutateDocument { doc ->
            val sx = safeW.toFloat() / doc.canvasWidth.coerceAtLeast(1).toFloat()
            val sy = safeH.toFloat() / doc.canvasHeight.coerceAtLeast(1).toFloat()
            val uniformScale = min(sx, sy)
            val adjustedLayers = doc.layers.map { layer ->
                val newW = (layer.width * uniformScale).coerceAtLeast(48f)
                val newH = (layer.height * uniformScale).coerceAtLeast(48f)
                val centerX = (layer.x + layer.width * 0.5f) * sx
                val centerY = (layer.y + layer.height * 0.5f) * sy
                layer.copy(
                    x = centerX - newW * 0.5f,
                    y = centerY - newH * 0.5f,
                    width = newW,
                    height = newH
                )
            }
            doc.copy(
                canvasWidth = safeW,
                canvasHeight = safeH,
                layers = adjustedLayers
            )
        }
        showStatus("画布尺寸已调整为 ${safeW} × ${safeH} px")
    }

    fun toggleTransparentBackground() {
        mutateDocument { doc ->
            doc.copy(transparentBackground = !doc.transparentBackground)
        }
    }

    fun clearBackgroundImage() {
        mutateDocument { doc ->
            doc.copy(backgroundImagePath = null)
        }
    }

    // ---- PiP Creation & Styling ----

    fun addPipLayer(shape: PipShape, imagePath: String? = null) {
        val doc = _editorState.value.document ?: return
        val base = min(doc.canvasWidth, doc.canvasHeight) * 0.42f
        val (w, h) = when (shape) {
            PipShape.CAPSULE -> base * 1.15f to base * 0.52f
            PipShape.ARCH -> base * 0.84f to base * 1.12f
            else -> base to base
        }
        val stagger = (doc.layers.size % 5) * 32f - 64f
        val x = ((doc.canvasWidth - w) * 0.5f + stagger).coerceIn(0f, (doc.canvasWidth - w).coerceAtLeast(0f))
        val y = ((doc.canvasHeight - h) * 0.5f + stagger).coerceIn(0f, (doc.canvasHeight - h).coerceAtLeast(0f))

        val fillColors = listOf(0xFFF07CC0L, 0xFFA78BFAL, 0xFF22D3EEL, 0xFFFB923CL, 0xFF34D399L, 0xFFFB7185L)
        val layer = PipLayer(
            name = "${shape.label} ${doc.layers.size + 1}",
            shape = shape,
            x = x,
            y = y,
            width = w,
            height = h,
            fillColor = if (imagePath != null) 0xFF1F2230L else fillColors[doc.layers.size % fillColors.size],
            imagePath = imagePath,
            cornerRadiusFraction = if (shape == PipShape.ROUNDED_RECT) 0.16f else 0.12f,
            borderWidth = if (imagePath != null) 4f else 0f,
            borderColor = 0xFFFFFFFFL
        )
        mutateDocument(newSelectedLayerId = layer.id) { current ->
            current.copy(layers = current.layers + layer)
        }
    }

    fun updateSelectedLayer(recordHistory: Boolean = true, transform: (PipLayer) -> PipLayer) {
        val selId = _editorState.value.selectedLayerId ?: return
        mutateDocument(recordHistory = recordHistory) { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == selId) transform(it) else it })
        }
    }

    fun duplicateSelectedLayer() {
        val doc = _editorState.value.document ?: return
        val sel = doc.layers.find { it.id == _editorState.value.selectedLayerId } ?: return
        val copy = sel.copy(
            id = UUID.randomUUID().toString(),
            name = "${sel.name} 副本",
            x = (sel.x + 36f).coerceAtMost((doc.canvasWidth - sel.width).coerceAtLeast(0f)),
            y = (sel.y + 36f).coerceAtMost((doc.canvasHeight - sel.height).coerceAtLeast(0f))
        )
        mutateDocument(newSelectedLayerId = copy.id) { it.copy(layers = it.layers + copy) }
    }

    fun deleteLayer(layerId: String) {
        val doc = _editorState.value.document ?: return
        val remaining = doc.layers.filterNot { it.id == layerId }
        val nextSel = if (_editorState.value.selectedLayerId == layerId) {
            remaining.lastOrNull()?.id
        } else {
            _editorState.value.selectedLayerId
        }
        mutateDocument(newSelectedLayerId = nextSel) { it.copy(layers = remaining) }
    }

    fun moveLayerOrder(layerId: String, bringForward: Boolean) {
        mutateDocument { doc ->
            val list = doc.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == layerId }
            if (idx == -1) return@mutateDocument doc
            val targetIdx = if (bringForward) idx + 1 else idx - 1
            if (targetIdx !in list.indices) return@mutateDocument doc
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            doc.copy(layers = list)
        }
    }

    fun centerSelectedLayer() {
        val doc = _editorState.value.document ?: return
        val selId = _editorState.value.selectedLayerId ?: return
        mutateDocument { current ->
            current.copy(
                layers = current.layers.map { layer ->
                    if (layer.id == selId) {
                        layer.copy(
                            x = (current.canvasWidth - layer.width) * 0.5f,
                            y = (current.canvasHeight - layer.height) * 0.5f
                        )
                    } else layer
                }
            )
        }
    }

    // ---- Interactive Move / Resize / Rotate Gestures with Alignment Guides ----

    fun beginLayerGesture(layerId: String) {
        val doc = _editorState.value.document ?: return
        val layer = doc.layers.find { it.id == layerId } ?: return
        gestureBaseDocument = doc
        gestureBaseLayer = layer
        _editorState.update {
            it.copy(
                selectedLayerId = layerId,
                isInteractingWithLayer = true
            )
        }
    }

    fun dragSelectedLayerBy(totalDeltaXCanvas: Float, totalDeltaYCanvas: Float): Boolean {
        val baseDoc = gestureBaseDocument ?: return false
        val baseLayer = gestureBaseLayer ?: return false
        val state = _editorState.value
        val otherLayers = baseDoc.layers.filterNot { it.id == baseLayer.id }

        val result = AlignmentSnapEngine.snapMove(
            proposedX = baseLayer.x + totalDeltaXCanvas,
            proposedY = baseLayer.y + totalDeltaYCanvas,
            width = baseLayer.width,
            height = baseLayer.height,
            canvasWidth = baseDoc.canvasWidth.toFloat(),
            canvasHeight = baseDoc.canvasHeight.toFloat(),
            otherLayers = otherLayers,
            gridMode = state.gridMode,
            snapEnabled = state.snapEnabled
        )

        val updatedLayers = baseDoc.layers.map {
            if (it.id == baseLayer.id) it.copy(x = result.x, y = result.y) else it
        }
        _editorState.update {
            it.copy(
                document = baseDoc.copy(layers = updatedLayers, updatedAt = System.currentTimeMillis()),
                activeGuides = result.guides,
                transformHud = result.hudInfo,
                isInteractingWithLayer = true
            )
        }
        return result.didSnap
    }

    fun resizeSelectedLayer(
        handle: ResizeHandle,
        totalDeltaXCanvas: Float,
        totalDeltaYCanvas: Float
    ): Boolean {
        val baseDoc = gestureBaseDocument ?: return false
        val baseLayer = gestureBaseLayer ?: return false
        val state = _editorState.value
        val otherLayers = baseDoc.layers.filterNot { it.id == baseLayer.id }

        val result = AlignmentSnapEngine.snapResize(
            original = baseLayer,
            handle = handle,
            deltaX = totalDeltaXCanvas,
            deltaY = totalDeltaYCanvas,
            canvasWidth = baseDoc.canvasWidth.toFloat(),
            canvasHeight = baseDoc.canvasHeight.toFloat(),
            otherLayers = otherLayers,
            gridMode = state.gridMode,
            snapEnabled = state.snapEnabled,
            lockAspectRatio = state.lockAspectRatio
        )

        val updatedLayers = baseDoc.layers.map {
            if (it.id == baseLayer.id) {
                it.copy(x = result.x, y = result.y, width = result.width, height = result.height)
            } else it
        }
        _editorState.update {
            it.copy(
                document = baseDoc.copy(layers = updatedLayers, updatedAt = System.currentTimeMillis()),
                activeGuides = result.guides,
                transformHud = result.hudInfo,
                isInteractingWithLayer = true
            )
        }
        return result.didSnap
    }

    fun rotateSelectedLayer(newDegrees: Float) {
        val baseDoc = gestureBaseDocument ?: _editorState.value.document ?: return
        val baseLayer = gestureBaseLayer ?: return
        // Snap gently every 45 degrees within 4 degrees
        val normalized = ((newDegrees % 360f) + 360f) % 360f
        val snapped = listOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f, 360f)
            .minByOrNull { kotlin.math.abs(it - normalized) }
            ?.let { if (kotlin.math.abs(it - normalized) <= 4f) it % 360f else normalized }
            ?: normalized

        val updatedLayers = baseDoc.layers.map {
            if (it.id == baseLayer.id) it.copy(rotation = snapped) else it
        }
        _editorState.update {
            it.copy(
                document = baseDoc.copy(layers = updatedLayers, updatedAt = System.currentTimeMillis()),
                transformHud = TransformHudInfo(
                    widthPx = baseLayer.width.toInt(),
                    heightPx = baseLayer.height.toInt(),
                    xPx = baseLayer.x.toInt(),
                    yPx = baseLayer.y.toInt(),
                    snapTag = "旋转 ${snapped.toInt()}°"
                ),
                isInteractingWithLayer = true
            )
        }
    }

    fun endLayerGesture() {
        val baseDoc = gestureBaseDocument
        val currentDoc = _editorState.value.document
        gestureBaseDocument = null
        gestureBaseLayer = null

        if (baseDoc != null && currentDoc != null && baseDoc.layers != currentDoc.layers) {
            pushUndoSnapshot(baseDoc)
            _editorState.update {
                it.copy(
                    activeGuides = emptyList(),
                    transformHud = null,
                    isInteractingWithLayer = false,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    undoCount = undoStack.size,
                    redoCount = redoStack.size,
                    autoSaveStatus = AutoSaveStatus.SAVING
                )
            }
            scheduleAutoSave(currentDoc)
        } else {
            _editorState.update {
                it.copy(
                    activeGuides = emptyList(),
                    transformHud = null,
                    isInteractingWithLayer = false
                )
            }
        }
    }

    // ---- Paint Bucket (一键上色) ----

    fun applyPaintBucketToLayer(layerId: String) {
        val color = _editorState.value.bucketColor
        val target = _editorState.value.bucketTarget
        when (target) {
            BucketTarget.BACKGROUND -> {
                applyPaintBucketToCanvasBackground()
            }
            BucketTarget.BORDER_COLOR -> {
                mutateDocument(newSelectedLayerId = layerId) { doc ->
                    doc.copy(
                        layers = doc.layers.map { layer ->
                            if (layer.id == layerId) {
                                layer.copy(
                                    borderColor = color,
                                    borderWidth = if (layer.borderWidth < 2f) 8f else layer.borderWidth
                                )
                            } else layer
                        }
                    )
                }
                showStatus("已为图框边框上色")
            }
            BucketTarget.FILL_COLOR -> {
                mutateDocument(newSelectedLayerId = layerId) { doc ->
                    doc.copy(
                        layers = doc.layers.map { layer ->
                            if (layer.id == layerId) {
                                layer.copy(fillColor = color, imagePath = null)
                            } else layer
                        }
                    )
                }
                showStatus("已一键上色填充图框")
            }
        }
    }

    fun applyPaintBucketToCanvasBackground() {
        val color = _editorState.value.bucketColor
        mutateDocument { doc ->
            doc.copy(
                backgroundColor = color,
                backgroundImagePath = null,
                transparentBackground = false
            )
        }
        showStatus("已一键上色填充画布背景")
    }

    // ---- Album Photo Import ----

    fun handlePickedPhoto(uri: Uri) {
        val mode = _editorState.value.pendingPhotoImportMode
        viewModelScope.launch {
            val savedPath = MediaExportHelper.importPhotoToLocalStorage(getApplication(), uri)
            if (savedPath == null) {
                showStatus("图片读取失败，请重试")
                return@launch
            }
            when (mode) {
                PhotoImportMode.NEW_PIP -> {
                    addPipLayer(PipShape.ROUNDED_RECT, imagePath = savedPath)
                    showStatus("已导入相册图片作为新画中画")
                }
                PhotoImportMode.REPLACE_SELECTED_PIP -> {
                    val selId = _editorState.value.selectedLayerId
                    if (selId != null) {
                        updateSelectedLayer { it.copy(imagePath = savedPath) }
                        showStatus("已将照片填充到当前画中画")
                    } else {
                        addPipLayer(PipShape.ROUNDED_RECT, imagePath = savedPath)
                        showStatus("已导入相册图片作为新画中画")
                    }
                }
                PhotoImportMode.SET_CANVAS_BACKGROUND -> {
                    mutateDocument { doc ->
                        doc.copy(backgroundImagePath = savedPath, transparentBackground = false)
                    }
                    showStatus("已将相册图片设为画布背景")
                }
            }
        }
    }

    // ---- High-Res PNG Export & WeChat/QQ Share ----

    fun setExportScale(scale: ExportScale) {
        _editorState.update { it.copy(exportScale = scale, exportState = ExportUiState.Idle) }
    }

    fun resetExportState() {
        _editorState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun exportPngToGallery() {
        val doc = _editorState.value.document ?: return
        val scale = _editorState.value.exportScale.multiplier
        _editorState.update { it.copy(exportState = ExportUiState.Rendering) }

        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val bmp = CanvasBitmapRenderer.renderHighResBitmap(doc, scale)
                    val exported = MediaExportHelper.exportHighResPng(
                        context = getApplication(),
                        bitmap = bmp,
                        saveToGallery = true
                    )
                    bmp.recycle()
                    exported
                }
                val msg = if (result.savedToGallery) {
                    "已导出 ${result.width}×${result.height} 高清 PNG 至相册 (${result.fileSizeKb} KB)"
                } else {
                    "已生成 ${result.width}×${result.height} 高清 PNG (${result.fileSizeKb} KB)"
                }
                _editorState.update { it.copy(exportState = ExportUiState.Success(result, msg)) }
            } catch (e: Throwable) {
                _editorState.update {
                    it.copy(exportState = ExportUiState.Error("导出失败：${e.localizedMessage ?: "未知错误"}"))
                }
            }
        }
    }

    fun exportAndShare(channel: ShareChannel) {
        val doc = _editorState.value.document ?: return
        val scale = _editorState.value.exportScale.multiplier
        _editorState.update { it.copy(exportState = ExportUiState.Rendering) }

        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val bmp = CanvasBitmapRenderer.renderHighResBitmap(doc, scale)
                    val exported = MediaExportHelper.exportHighResPng(
                        context = getApplication(),
                        bitmap = bmp,
                        saveToGallery = false
                    )
                    bmp.recycle()
                    exported
                }
                val notice = MediaExportHelper.sharePng(getApplication(), result.shareUri, channel)
                val msg = notice ?: "已唤起${channel.label}分享 ${result.width}×${result.height} PNG"
                _editorState.update { it.copy(exportState = ExportUiState.Success(result, msg)) }
            } catch (e: Throwable) {
                _editorState.update {
                    it.copy(exportState = ExportUiState.Error("分享失败：${e.localizedMessage ?: "未知错误"}"))
                }
            }
        }
    }

    fun showStatus(msg: String) {
        _editorState.update { it.copy(statusMessage = msg) }
    }

    fun consumeStatusMessage() {
        _editorState.update { it.copy(statusMessage = null) }
    }
}
