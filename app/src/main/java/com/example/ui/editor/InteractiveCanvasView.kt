package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.engine.ResizeHandle
import com.example.engine.ShapePathBuilder
import com.example.model.AlignmentGuide
import com.example.model.CanvasDocument
import com.example.model.EditorTool
import com.example.model.GridMode
import com.example.model.GuideType
import com.example.model.PipLayer
import com.example.model.TransformHudInfo
import com.example.ui.theme.GuideAmber
import com.example.ui.theme.GuideCyan
import com.example.ui.theme.GuideMagenta
import com.example.ui.theme.HandleWhite
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.SunsetRose
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun InteractiveCanvasStage(
    document: CanvasDocument,
    selectedLayerId: String?,
    activeTool: EditorTool,
    bucketColor: Long,
    gridMode: GridMode,
    isInteractingWithLayer: Boolean,
    activeGuides: List<AlignmentGuide>,
    transformHud: TransformHudInfo?,
    onSelectLayer: (String?) -> Unit,
    onTapCanvasWithBucket: () -> Unit,
    onTapLayerWithBucket: (String) -> Unit,
    onBeginGesture: (String) -> Unit,
    onDragLayer: (dxCanvas: Float, dyCanvas: Float) -> Boolean,
    onResizeLayer: (handle: ResizeHandle, dxCanvas: Float, dyCanvas: Float) -> Boolean,
    onRotateLayer: (newDegrees: Float) -> Unit,
    onEndGesture: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val context = LocalContext.current

    val currentDoc by rememberUpdatedState(document)
    val currentTool by rememberUpdatedState(activeTool)
    val currentSelectedId by rememberUpdatedState(selectedLayerId)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        val availW = constraints.maxWidth.toFloat().coerceAtLeast(100f)
        val availH = constraints.maxHeight.toFloat().coerceAtLeast(100f)

        // Reserve subtle breathing room around the artboard for resize/rotate handles
        val handleMarginPx = with(density) { 26.dp.toPx() }
        val usableW = (availW - handleMarginPx * 2f).coerceAtLeast(120f)
        val usableH = (availH - handleMarginPx * 2f).coerceAtLeast(120f)

        val scale = min(
            usableW / document.canvasWidth.coerceAtLeast(1).toFloat(),
            usableH / document.canvasHeight.coerceAtLeast(1).toFloat()
        )
        val boardW = document.canvasWidth * scale
        val boardH = document.canvasHeight * scale
        val boardWDp = with(density) { boardW.toDp() }
        val boardHDp = with(density) { boardH.toDp() }

        val currentScale by rememberUpdatedState(scale)

        // Artboard container (allows handles slightly outside artboard bounds)
        Box(
            modifier = Modifier
                .size(boardWDp, boardHDp)
                .testTag("interactive_canvas_board")
        ) {
            // 1. Clipped Canvas Artboard Surface (background + layers + grid + guides)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(16.dp, RoundedCornerShape(4.dp))
                    .clip(RoundedCornerShape(2.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                    .pointerInput(document.id) {
                        detectTapGestures { offset ->
                            val canvasX = offset.x / currentScale
                            val canvasY = offset.y / currentScale
                            val hitLayer = findTopmostHitLayer(currentDoc.layers, canvasX, canvasY)
                            if (currentTool == EditorTool.BUCKET) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (hitLayer != null) {
                                    onTapLayerWithBucket(hitLayer.id)
                                } else {
                                    onTapCanvasWithBucket()
                                }
                            } else {
                                onSelectLayer(hitLayer?.id)
                            }
                        }
                    }
                    .pointerInput(document.id) {
                        var draggingLayerId: String? = null
                        var accumDx = 0f
                        var accumDy = 0f
                        var wasSnapped = false
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                if (currentTool == EditorTool.BUCKET) return@detectDragGestures
                                val cx = startOffset.x / currentScale
                                val cy = startOffset.y / currentScale
                                val hit = findTopmostHitLayer(currentDoc.layers, cx, cy)
                                draggingLayerId = hit?.id ?: currentSelectedId?.takeIf { id ->
                                    currentDoc.layers.any { it.id == id && isPointInLayer(it, cx, cy) }
                                }
                                draggingLayerId?.let { id ->
                                    accumDx = 0f
                                    accumDy = 0f
                                    wasSnapped = false
                                    onBeginGesture(id)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                if (draggingLayerId != null) {
                                    change.consume()
                                    accumDx += dragAmount.x / currentScale
                                    accumDy += dragAmount.y / currentScale
                                    val snapped = onDragLayer(accumDx, accumDy)
                                    if (snapped && !wasSnapped) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    wasSnapped = snapped
                                }
                            },
                            onDragEnd = {
                                if (draggingLayerId != null) {
                                    onEndGesture()
                                    draggingLayerId = null
                                }
                            },
                            onDragCancel = {
                                if (draggingLayerId != null) {
                                    onEndGesture()
                                    draggingLayerId = null
                                }
                            }
                        )
                    }
            ) {
                // Background: Transparency Checkerboard or Solid Color
                if (document.transparentBackground) {
                    TransparencyCheckerboard(modifier = Modifier.fillMaxSize())
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(document.backgroundColor))
                    )
                }

                // Background Imported Photo
                document.backgroundImagePath?.let { bgPath ->
                    val file = remember(bgPath) { File(bgPath) }
                    if (file.exists()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(file)
                                .crossfade(false)
                                .build(),
                            contentDescription = "画布背景图",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // PiP Layers rendered in z-order
                document.layers.forEach { layer ->
                    PipLayerItemView(
                        layer = layer,
                        scale = scale
                    )
                }

                // Drafting Grid Overlay (auto-shows during resize/move even if gridMode == OFF)
                val showGrid = gridMode != GridMode.OFF || isInteractingWithLayer
                if (showGrid) {
                    val effectiveDivisions = if (gridMode.divisions > 0) gridMode.divisions else 3
                    DraftingGridOverlay(
                        divisions = effectiveDivisions,
                        emphasized = isInteractingWithLayer,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Real-Time Smart Alignment Guide Lines
                if (activeGuides.isNotEmpty()) {
                    AlignmentGuidesOverlay(
                        guides = activeGuides,
                        scale = scale,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 2. Interactive Selection Bounding Box + 8 Resize Handles + Rotation Handle
            val selectedLayer = document.layers.find { it.id == selectedLayerId }
            if (selectedLayer != null && activeTool != EditorTool.BUCKET) {
                SelectionTransformHandlesOverlay(
                    layer = selectedLayer,
                    scale = scale,
                    onBeginGesture = { onBeginGesture(selectedLayer.id) },
                    onResize = { handle, dx, dy ->
                        onResizeLayer(handle, dx, dy)
                    },
                    onRotate = onRotateLayer,
                    onEndGesture = onEndGesture
                )
            }
        }

        // 3. Top Floating Transform HUD Pill (live px dimensions + ratio + snap indicator)
        if (transformHud != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(50),
                color = StudioObsidian.copy(alpha = 0.92f),
                border = androidx.compose.foundation.BorderStroke(1.dp, GuideCyan.copy(alpha = 0.7f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${transformHud.widthPx} × ${transformHud.heightPx} px",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    transformHud.ratioTag?.let { ratio ->
                        Text(
                            text = ratio,
                            style = MaterialTheme.typography.labelMedium,
                            color = GuideAmber
                        )
                    }
                    transformHud.snapTag?.let { tag ->
                        Text(
                            text = "• $tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = GuideCyan
                        )
                    }
                }
            }
        } else if (activeTool == EditorTool.BUCKET) {
            // Paint Bucket Live Instruction Pill
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(50),
                color = StudioObsidian.copy(alpha = 0.90f),
                border = androidx.compose.foundation.BorderStroke(1.dp, SunsetRose.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatColorFill,
                        contentDescription = null,
                        tint = SunsetRose,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(Color(bucketColor))
                            .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                    )
                    Text(
                        text = "点击画中画或空白画布一键上色",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun PipLayerItemView(
    layer: PipLayer,
    scale: Float
) {
    val density = LocalDensity.current
    val context = LocalContext.current

    val xPx = (layer.x * scale).roundToInt()
    val yPx = (layer.y * scale).roundToInt()
    val wDp = with(density) { (layer.width * scale).coerceAtLeast(1f).toDp() }
    val hDp = with(density) { (layer.height * scale).coerceAtLeast(1f).toDp() }
    val shape = remember(layer.shape, layer.cornerRadiusFraction) {
        ShapePathBuilder.toComposeShape(layer.shape, layer.cornerRadiusFraction)
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx, yPx) }
            .size(wDp, hDp)
            .graphicsLayer {
                rotationZ = layer.rotation
                alpha = layer.opacity.coerceIn(0f, 1f)
                if (layer.hasShadow) {
                    shadowElevation = (12f * scale).coerceIn(2f, 18f)
                    this.shape = shape
                    clip = false
                }
            }
    ) {
        // Clipped Shape Fill + Optional Photo
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(Color(layer.fillColor))
        ) {
            layer.imagePath?.let { path ->
                val file = remember(path) { File(path) }
                if (file.exists()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(file)
                            .crossfade(false)
                            .build(),
                        contentDescription = layer.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Vector Shape Border Stroke
        if (layer.borderWidth > 0.5f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = ShapePathBuilder.buildComposePath(
                    shape = layer.shape,
                    width = size.width,
                    height = size.height,
                    cornerRadiusFraction = layer.cornerRadiusFraction
                )
                drawPath(
                    path = path,
                    color = Color(layer.borderColor),
                    style = Stroke(
                        width = (layer.borderWidth * scale).coerceAtLeast(1f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
private fun SelectionTransformHandlesOverlay(
    layer: PipLayer,
    scale: Float,
    onBeginGesture: () -> Unit,
    onResize: (handle: ResizeHandle, dxCanvas: Float, dyCanvas: Float) -> Boolean,
    onRotate: (newDegrees: Float) -> Unit,
    onEndGesture: () -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val currentScale by rememberUpdatedState(scale)
    val currentLayer by rememberUpdatedState(layer)

    val xPx = layer.x * scale
    val yPx = layer.y * scale
    val wPx = layer.width * scale
    val hPx = layer.height * scale
    val wDp = with(density) { wPx.coerceAtLeast(1f).toDp() }
    val hDp = with(density) { hPx.coerceAtLeast(1f).toDp() }

    // Visual selection bounding outline (rotates with layer)
    Box(
        modifier = Modifier
            .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
            .size(wDp, hDp)
            .graphicsLayer { rotationZ = layer.rotation }
            .border(1.5.dp, SunsetRose, RoundedCornerShape(1.dp))
    )

    // Compute rotated screen-space handle positions relative to artboard origin
    val cx = xPx + wPx * 0.5f
    val cy = yPx + hPx * 0.5f
    val rad = Math.toRadians(layer.rotation.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()

    fun rotateLocal(lx: Float, ly: Float): Offset {
        return Offset(
            cx + lx * cosA - ly * sinA,
            cy + lx * sinA + ly * cosA
        )
    }

    val halfW = wPx * 0.5f
    val halfH = hPx * 0.5f
    val handles = listOf(
        ResizeHandle.TOP_LEFT to rotateLocal(-halfW, -halfH),
        ResizeHandle.TOP_CENTER to rotateLocal(0f, -halfH),
        ResizeHandle.TOP_RIGHT to rotateLocal(halfW, -halfH),
        ResizeHandle.CENTER_LEFT to rotateLocal(-halfW, 0f),
        ResizeHandle.CENTER_RIGHT to rotateLocal(halfW, 0f),
        ResizeHandle.BOTTOM_LEFT to rotateLocal(-halfW, halfH),
        ResizeHandle.BOTTOM_CENTER to rotateLocal(0f, halfH),
        ResizeHandle.BOTTOM_RIGHT to rotateLocal(halfW, halfH)
    )

    val hitBoxSize = 44.dp
    val hitHalfPx = with(density) { (hitBoxSize / 2).toPx() }

    handles.forEach { (handle, pos) ->
        val isCorner = handle == ResizeHandle.TOP_LEFT ||
            handle == ResizeHandle.TOP_RIGHT ||
            handle == ResizeHandle.BOTTOM_LEFT ||
            handle == ResizeHandle.BOTTOM_RIGHT

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (pos.x - hitHalfPx).roundToInt(),
                        (pos.y - hitHalfPx).roundToInt()
                    )
                }
                .size(hitBoxSize)
                .testTag("resize_handle_${handle.name.lowercase()}")
                .pointerInput(layer.id, handle) {
                    var accumDx = 0f
                    var accumDy = 0f
                    var wasSnapped = false
                    detectDragGestures(
                        onDragStart = {
                            accumDx = 0f
                            accumDy = 0f
                            wasSnapped = false
                            onBeginGesture()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            // Rotate drag delta back into layer's local axis if rotated
                            val rRad = Math.toRadians(-currentLayer.rotation.toDouble())
                            val c = cos(rRad).toFloat()
                            val s = sin(rRad).toFloat()
                            val localDx = (dragAmount.x * c - dragAmount.y * s) / currentScale
                            val localDy = (dragAmount.x * s + dragAmount.y * c) / currentScale
                            accumDx += localDx
                            accumDy += localDy
                            val snapped = onResize(handle, accumDx, accumDy)
                            if (snapped && !wasSnapped) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            wasSnapped = snapped
                        },
                        onDragEnd = { onEndGesture() },
                        onDragCancel = { onEndGesture() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (isCorner) {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .shadow(3.dp, CircleShape)
                        .clip(CircleShape)
                        .background(HandleWhite)
                        .border(2.dp, SunsetRose, CircleShape)
                )
            } else {
                val isHorizontalEdge = handle == ResizeHandle.TOP_CENTER || handle == ResizeHandle.BOTTOM_CENTER
                Box(
                    modifier = Modifier
                        .graphicsLayer { rotationZ = layer.rotation }
                        .size(
                            width = if (isHorizontalEdge) 20.dp else 7.dp,
                            height = if (isHorizontalEdge) 7.dp else 20.dp
                        )
                        .shadow(2.dp, RoundedCornerShape(4.dp))
                        .clip(RoundedCornerShape(4.dp))
                        .background(HandleWhite)
                        .border(1.5.dp, SunsetRose, RoundedCornerShape(4.dp))
                )
            }
        }
    }

    // Top Rotation Handle
    val rotateStemPx = with(density) { 26.dp.toPx() }
    val rotatePos = rotateLocal(0f, -halfH - rotateStemPx)
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (rotatePos.x - hitHalfPx).roundToInt(),
                    (rotatePos.y - hitHalfPx).roundToInt()
                )
            }
            .size(hitBoxSize)
            .testTag("rotate_handle")
            .pointerInput(layer.id) {
                var pointerBoardPos = Offset.Zero
                detectDragGestures(
                    onDragStart = {
                        pointerBoardPos = rotatePos
                        onBeginGesture()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        pointerBoardPos += dragAmount
                        val angleRad = atan2(
                            (pointerBoardPos.y - cy).toDouble(),
                            (pointerBoardPos.x - cx).toDouble()
                        )
                        val degrees = Math.toDegrees(angleRad).toFloat() + 90f
                        onRotate(degrees)
                    },
                    onDragEnd = { onEndGesture() },
                    onDragCancel = { onEndGesture() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .shadow(3.dp, CircleShape)
                .clip(CircleShape)
                .background(SunsetRose)
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "旋转图框",
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun TransparencyCheckerboard(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val tile = 12.dp.toPx()
        val light = Color(0xFF2B2E3B)
        val dark = Color(0xFF1F212B)
        val cols = (size.width / tile).toInt() + 1
        val rows = (size.height / tile).toInt() + 1
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) light else dark,
                    topLeft = Offset(c * tile, r * tile),
                    size = Size(tile, tile)
                )
            }
        }
    }
}

@Composable
private fun DraftingGridOverlay(
    divisions: Int,
    emphasized: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (divisions <= 1) return@Canvas
        val lineAlpha = if (emphasized) 0.42f else 0.20f
        val strokePx = if (emphasized) 1.dp.toPx() else 0.75.dp.toPx()
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)

        for (i in 1 until divisions) {
            val x = size.width * i / divisions.toFloat()
            val y = size.height * i / divisions.toFloat()
            val isCenter = divisions % 2 == 0 && i == divisions / 2
            val lineColor = if (isCenter && emphasized) {
                GuideAmber.copy(alpha = 0.45f)
            } else {
                GuideCyan.copy(alpha = lineAlpha)
            }

            drawLine(
                color = lineColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = strokePx,
                pathEffect = dash
            )
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx,
                pathEffect = dash
            )
        }

        // Also draw faint canvas centerlines when interacting so thirds grids still reveal exact center
        if (emphasized && divisions % 2 != 0) {
            drawLine(
                color = GuideAmber.copy(alpha = 0.25f),
                start = Offset(size.width * 0.5f, 0f),
                end = Offset(size.width * 0.5f, size.height),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = dash
            )
            drawLine(
                color = GuideAmber.copy(alpha = 0.25f),
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = dash
            )
        }
    }
}

@Composable
private fun AlignmentGuidesOverlay(
    guides: List<AlignmentGuide>,
    scale: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.6.dp.toPx()
        val glowWidth = 4.5.dp.toPx()
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)

        guides.forEach { guide ->
            val color = when (guide.type) {
                GuideType.CENTER -> GuideAmber
                GuideType.LAYER_ALIGN -> GuideMagenta
                GuideType.GRID, GuideType.EDGE -> GuideCyan
            }
            val effect = if (guide.type == GuideType.CENTER) null else dashEffect
            val pos = guide.position * scale

            if (guide.isVertical) {
                drawLine(
                    color = color.copy(alpha = 0.26f),
                    start = Offset(pos, 0f),
                    end = Offset(pos, size.height),
                    strokeWidth = glowWidth
                )
                drawLine(
                    color = color,
                    start = Offset(pos, 0f),
                    end = Offset(pos, size.height),
                    strokeWidth = strokeWidth,
                    pathEffect = effect
                )
            } else {
                drawLine(
                    color = color.copy(alpha = 0.26f),
                    start = Offset(0f, pos),
                    end = Offset(size.width, pos),
                    strokeWidth = glowWidth
                )
                drawLine(
                    color = color,
                    start = Offset(0f, pos),
                    end = Offset(size.width, pos),
                    strokeWidth = strokeWidth,
                    pathEffect = effect
                )
            }
        }
    }
}

private fun findTopmostHitLayer(layers: List<PipLayer>, canvasX: Float, canvasY: Float): PipLayer? {
    for (i in layers.indices.reversed()) {
        val layer = layers[i]
        if (isPointInLayer(layer, canvasX, canvasY)) return layer
    }
    return null
}

private fun isPointInLayer(layer: PipLayer, px: Float, py: Float): Boolean {
    val cx = layer.x + layer.width * 0.5f
    val cy = layer.y + layer.height * 0.5f
    val dx = px - cx
    val dy = py - cy
    val rad = Math.toRadians(-layer.rotation.toDouble())
    val localX = dx * cos(rad) - dy * sin(rad)
    val localY = dx * sin(rad) + dy * cos(rad)
    val halfW = layer.width * 0.5f
    val halfH = layer.height * 0.5f
    return localX in -halfW..halfW && localY in -halfH..halfH
}
