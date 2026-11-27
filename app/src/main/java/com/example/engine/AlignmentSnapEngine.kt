package com.example.engine

import com.example.model.AlignmentGuide
import com.example.model.GridMode
import com.example.model.GuideType
import com.example.model.PipLayer
import com.example.model.TransformHudInfo
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class ResizeHandle {
    TOP_LEFT,
    TOP_CENTER,
    TOP_RIGHT,
    CENTER_LEFT,
    CENTER_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_CENTER,
    BOTTOM_RIGHT
}

data class SnapTransformResult(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val guides: List<AlignmentGuide>,
    val hudInfo: TransformHudInfo,
    val didSnap: Boolean
)

object AlignmentSnapEngine {

    private data class SnapTarget(
        val position: Float,
        val type: GuideType,
        val label: String?
    )

    private val StandardRatios = listOf(
        1f to "1:1",
        4f / 3f to "4:3",
        3f / 4f to "3:4",
        16f / 9f to "16:9",
        9f / 16f to "9:16",
        3f / 2f to "3:2",
        2f / 3f to "2:3"
    )

    fun snapMove(
        proposedX: Float,
        proposedY: Float,
        width: Float,
        height: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        otherLayers: List<PipLayer>,
        gridMode: GridMode,
        snapEnabled: Boolean
    ): SnapTransformResult {
        if (!snapEnabled) {
            return SnapTransformResult(
                x = proposedX,
                y = proposedY,
                width = width,
                height = height,
                guides = emptyList(),
                hudInfo = TransformHudInfo(
                    widthPx = width.roundToInt(),
                    heightPx = height.roundToInt(),
                    xPx = proposedX.roundToInt(),
                    yPx = proposedY.roundToInt(),
                    ratioTag = detectRatioTag(width, height)
                ),
                didSnap = false
            )
        }

        val threshold = max(10f, minOf(canvasWidth, canvasHeight) * 0.015f)
        val xTargets = buildTargets(canvasWidth, otherLayers, isHorizontalAxis = true, gridMode = gridMode)
        val yTargets = buildTargets(canvasHeight, otherLayers, isHorizontalAxis = false, gridMode = gridMode)

        val guides = mutableListOf<AlignmentGuide>()
        var finalX = proposedX
        var finalY = proposedY
        var snapLabel: String? = null

        // Check left, centerX, right against xTargets
        val xOffsets = listOf(
            0f to proposedX,
            width * 0.5f to (proposedX + width * 0.5f),
            width to (proposedX + width)
        )
        var bestDx = Float.MAX_VALUE
        var bestXTarget: SnapTarget? = null
        for ((offset, candidatePos) in xOffsets) {
            for (target in xTargets) {
                val diff = target.position - candidatePos
                if (abs(diff) <= threshold && abs(diff) < abs(bestDx)) {
                    bestDx = diff
                    bestXTarget = target
                    finalX = target.position - offset
                }
            }
        }
        bestXTarget?.let { target ->
            guides.add(AlignmentGuide(isVertical = true, position = target.position, type = target.type, label = target.label))
            snapLabel = target.label
        }

        // Check top, centerY, bottom against yTargets
        val yOffsets = listOf(
            0f to proposedY,
            height * 0.5f to (proposedY + height * 0.5f),
            height to (proposedY + height)
        )
        var bestDy = Float.MAX_VALUE
        var bestYTarget: SnapTarget? = null
        for ((offset, candidatePos) in yOffsets) {
            for (target in yTargets) {
                val diff = target.position - candidatePos
                if (abs(diff) <= threshold && abs(diff) < abs(bestDy)) {
                    bestDy = diff
                    bestYTarget = target
                    finalY = target.position - offset
                }
            }
        }
        bestYTarget?.let { target ->
            guides.add(AlignmentGuide(isVertical = false, position = target.position, type = target.type, label = target.label))
            snapLabel = if (snapLabel != null && target.type == GuideType.CENTER) "画布居中" else (snapLabel ?: target.label)
        }

        return SnapTransformResult(
            x = finalX,
            y = finalY,
            width = width,
            height = height,
            guides = guides,
            hudInfo = TransformHudInfo(
                widthPx = width.roundToInt(),
                heightPx = height.roundToInt(),
                xPx = finalX.roundToInt(),
                yPx = finalY.roundToInt(),
                ratioTag = detectRatioTag(width, height),
                snapTag = snapLabel
            ),
            didSnap = guides.isNotEmpty()
        )
    }

    fun snapResize(
        original: PipLayer,
        handle: ResizeHandle,
        deltaX: Float,
        deltaY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        otherLayers: List<PipLayer>,
        gridMode: GridMode,
        snapEnabled: Boolean,
        lockAspectRatio: Boolean
    ): SnapTransformResult {
        val minSize = max(48f, minOf(canvasWidth, canvasHeight) * 0.05f)
        var left = original.x
        var top = original.y
        var right = original.x + original.width
        var bottom = original.y + original.height

        val movesLeft = handle == ResizeHandle.TOP_LEFT || handle == ResizeHandle.CENTER_LEFT || handle == ResizeHandle.BOTTOM_LEFT
        val movesRight = handle == ResizeHandle.TOP_RIGHT || handle == ResizeHandle.CENTER_RIGHT || handle == ResizeHandle.BOTTOM_RIGHT
        val movesTop = handle == ResizeHandle.TOP_LEFT || handle == ResizeHandle.TOP_CENTER || handle == ResizeHandle.TOP_RIGHT
        val movesBottom = handle == ResizeHandle.BOTTOM_LEFT || handle == ResizeHandle.BOTTOM_CENTER || handle == ResizeHandle.BOTTOM_RIGHT

        if (movesLeft) left = (original.x + deltaX).coerceAtMost(right - minSize)
        if (movesRight) right = (original.x + original.width + deltaX).coerceAtLeast(left + minSize)
        if (movesTop) top = (original.y + deltaY).coerceAtMost(bottom - minSize)
        if (movesBottom) bottom = (original.y + original.height + deltaY).coerceAtLeast(top + minSize)

        if (lockAspectRatio && original.height > 0f && original.width > 0f) {
            val aspect = original.width / original.height
            val curW = right - left
            val curH = bottom - top
            val isCorner = (movesLeft || movesRight) && (movesTop || movesBottom)
            if (isCorner) {
                val targetH = (curW / aspect).coerceAtLeast(minSize)
                val targetW = (targetH * aspect).coerceAtLeast(minSize)
                if (movesLeft) left = right - targetW else right = left + targetW
                if (movesTop) top = bottom - targetH else bottom = top + targetH
            } else if (movesLeft || movesRight) {
                val targetH = (curW / aspect).coerceAtLeast(minSize)
                val centerY = (original.y + original.height * 0.5f)
                top = centerY - targetH * 0.5f
                bottom = centerY + targetH * 0.5f
            } else {
                val targetW = (curH * aspect).coerceAtLeast(minSize)
                val centerX = (original.x + original.width * 0.5f)
                left = centerX - targetW * 0.5f
                right = centerX + targetW * 0.5f
            }
        }

        val guides = mutableListOf<AlignmentGuide>()
        var snapLabel: String? = null

        if (snapEnabled) {
            val threshold = max(10f, minOf(canvasWidth, canvasHeight) * 0.016f)
            val activeGrid = if (gridMode == GridMode.OFF) GridMode.THIRDS_3X3 else gridMode
            val xTargets = buildTargets(canvasWidth, otherLayers, isHorizontalAxis = true, gridMode = activeGrid)
            val yTargets = buildTargets(canvasHeight, otherLayers, isHorizontalAxis = false, gridMode = activeGrid)

            if (movesLeft) {
                findBestTarget(left, xTargets, threshold)?.let { t ->
                    if (right - t.position >= minSize) {
                        left = t.position
                        guides.add(AlignmentGuide(true, t.position, t.type, t.label))
                        snapLabel = t.label
                    }
                }
            }
            if (movesRight) {
                findBestTarget(right, xTargets, threshold)?.let { t ->
                    if (t.position - left >= minSize) {
                        right = t.position
                        guides.add(AlignmentGuide(true, t.position, t.type, t.label))
                        snapLabel = snapLabel ?: t.label
                    }
                }
            }
            if (movesTop) {
                findBestTarget(top, yTargets, threshold)?.let { t ->
                    if (bottom - t.position >= minSize) {
                        top = t.position
                        guides.add(AlignmentGuide(false, t.position, t.type, t.label))
                        snapLabel = snapLabel ?: t.label
                    }
                }
            }
            if (movesBottom) {
                findBestTarget(bottom, yTargets, threshold)?.let { t ->
                    if (t.position - top >= minSize) {
                        bottom = t.position
                        guides.add(AlignmentGuide(false, t.position, t.type, t.label))
                        snapLabel = snapLabel ?: t.label
                    }
                }
            }

            // Re-enforce aspect ratio if locked and one edge snapped
            if (lockAspectRatio && original.height > 0f && guides.isNotEmpty()) {
                val aspect = original.width / original.height
                val w = right - left
                val h = (w / aspect).coerceAtLeast(minSize)
                if (movesTop && !movesBottom) top = bottom - h else bottom = top + h
            }
        }

        val finalW = (right - left).coerceAtLeast(minSize)
        val finalH = (bottom - top).coerceAtLeast(minSize)
        val ratioTag = detectRatioTag(finalW, finalH)

        return SnapTransformResult(
            x = left,
            y = top,
            width = finalW,
            height = finalH,
            guides = guides,
            hudInfo = TransformHudInfo(
                widthPx = finalW.roundToInt(),
                heightPx = finalH.roundToInt(),
                xPx = left.roundToInt(),
                yPx = top.roundToInt(),
                ratioTag = ratioTag,
                snapTag = snapLabel ?: ratioTag?.let { "比例 $it" }
            ),
            didSnap = guides.isNotEmpty()
        )
    }

    private fun buildTargets(
        canvasExtent: Float,
        otherLayers: List<PipLayer>,
        isHorizontalAxis: Boolean,
        gridMode: GridMode
    ): List<SnapTarget> {
        val list = mutableListOf<SnapTarget>()
        // Canvas center (highest priority)
        list.add(
            SnapTarget(
                position = canvasExtent * 0.5f,
                type = GuideType.CENTER,
                label = if (isHorizontalAxis) "水平居中" else "垂直居中"
            )
        )
        // Canvas edges
        list.add(SnapTarget(0f, GuideType.EDGE, "画布边缘"))
        list.add(SnapTarget(canvasExtent, GuideType.EDGE, "画布边缘"))

        // Grid subdivision lines
        val divisions = if (gridMode.divisions > 0) gridMode.divisions else 3
        for (i in 1 until divisions) {
            val pos = canvasExtent * i / divisions.toFloat()
            if (abs(pos - canvasExtent * 0.5f) > 1f) {
                list.add(SnapTarget(pos, GuideType.GRID, "网格对齐"))
            }
        }

        // Other PiP layers' edges & centers
        for (layer in otherLayers) {
            val start = if (isHorizontalAxis) layer.x else layer.y
            val extent = if (isHorizontalAxis) layer.width else layer.height
            list.add(SnapTarget(start, GuideType.LAYER_ALIGN, "图层边缘"))
            list.add(SnapTarget(start + extent * 0.5f, GuideType.LAYER_ALIGN, "图层中心"))
            list.add(SnapTarget(start + extent, GuideType.LAYER_ALIGN, "图层边缘"))
        }
        return list
    }

    private fun findBestTarget(value: Float, targets: List<SnapTarget>, threshold: Float): SnapTarget? {
        var best: SnapTarget? = null
        var bestDist = threshold
        for (t in targets) {
            val dist = abs(t.position - value)
            if (dist <= bestDist) {
                bestDist = dist
                best = t
            }
        }
        return best
    }

    fun detectRatioTag(width: Float, height: Float): String? {
        if (width <= 0f || height <= 0f) return null
        val ratio = width / height
        for ((target, label) in StandardRatios) {
            if (abs(ratio - target) <= 0.025f) return label
        }
        return null
    }
}
