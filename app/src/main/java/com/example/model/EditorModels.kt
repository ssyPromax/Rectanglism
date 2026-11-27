package com.example.model

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class PipShape(val label: String) {
    RECTANGLE("矩形"),
    ROUNDED_RECT("圆角矩形"),
    CIRCLE("圆形/椭圆"),
    TRIANGLE("三角形"),
    DIAMOND("菱形"),
    STAR("五角星"),
    HEXAGON("六边形"),
    HEART("心形"),
    CAPSULE("胶囊形"),
    ARCH("拱门形")
}

@JsonClass(generateAdapter = true)
data class PipLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "画中画",
    val shape: PipShape = PipShape.ROUNDED_RECT,
    val x: Float = 180f,
    val y: Float = 180f,
    val width: Float = 420f,
    val height: Float = 420f,
    val rotation: Float = 0f,
    val fillColor: Long = 0xFFF07CC0L,
    val imagePath: String? = null,
    val cornerRadiusFraction: Float = 0.14f,
    val borderWidth: Float = 0f,
    val borderColor: Long = 0xFFFFFFFFL,
    val opacity: Float = 1f,
    val hasShadow: Boolean = true
)

data class CanvasDocument(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "未命名画布",
    val canvasWidth: Int = 1080,
    val canvasHeight: Int = 1440,
    val backgroundColor: Long = 0xFFFFFFFFL,
    val backgroundImagePath: String? = null,
    val transparentBackground: Boolean = false,
    val layers: List<PipLayer> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class DraftSummary(
    val id: String,
    val title: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val layerCount: Int,
    val backgroundColor: Long,
    val thumbnailPath: String?,
    val updatedAt: Long
)

data class CanvasPreset(
    val label: String,
    val ratioLabel: String,
    val width: Int,
    val height: Int
)

val DefaultCanvasPresets = listOf(
    CanvasPreset("方形社媒", "1:1", 1080, 1080),
    CanvasPreset("小红书/海报", "3:4", 1080, 1440),
    CanvasPreset("手机壁纸", "9:16", 1080, 1920),
    CanvasPreset("横版封面", "16:9", 1920, 1080),
    CanvasPreset("经典相框", "4:3", 1440, 1080),
    CanvasPreset("2K 高清", "1:1", 2048, 2048),
    CanvasPreset("4K 宽屏", "16:9", 3840, 2160)
)

enum class EditorTool(val label: String) {
    PIP("画中画"),
    PHOTO("相册"),
    BUCKET("油漆桶"),
    CANVAS("画布"),
    LAYERS("图层")
}

enum class BucketTarget(val label: String) {
    FILL_COLOR("图框填色"),
    BORDER_COLOR("边框填色"),
    BACKGROUND("画布底色")
}

enum class GridMode(val label: String, val divisions: Int) {
    OFF("关闭", 0),
    THIRDS_3X3("3×3 九宫格", 3),
    QUARTERS_4X4("4×4 网格", 4),
    SIXTHS_6X6("6×6 精密", 6),
    EIGHTHS_8X8("8×8 栅格", 8)
}

enum class GuideType {
    CENTER,
    EDGE,
    GRID,
    LAYER_ALIGN
}

data class AlignmentGuide(
    val isVertical: Boolean,
    val position: Float,
    val type: GuideType,
    val label: String? = null
)

data class TransformHudInfo(
    val widthPx: Int,
    val heightPx: Int,
    val xPx: Int,
    val yPx: Int,
    val ratioTag: String? = null,
    val snapTag: String? = null
)

enum class AutoSaveStatus {
    IDLE,
    SAVING,
    SAVED
}

enum class PhotoImportMode {
    NEW_PIP,
    REPLACE_SELECTED_PIP,
    SET_CANVAS_BACKGROUND
}

enum class ExportScale(val label: String, val multiplier: Float, val desc: String) {
    STANDARD("标准 1×", 1f, "原始画布像素"),
    HIGH_RES("高清 2×", 2f, "超清无损放大"),
    ULTRA_RES("极致 3×", 3f, "印刷级上限4096px")
}

val CuratedPaletteColors: List<Long> = listOf(
    0xFFFFFFFFL, 0xFFF4F4F8L, 0xFF181920L, 0xFF000000L,
    0xFFF07CC0L, 0xFFA78BFAL, 0xFFFB7185L, 0xFFFB923CL,
    0xFFFBBF24L, 0xFF34D399L, 0xFF22D3EEL, 0xFF38BDF8L,
    0xFF818CF8L, 0xFFC084FCL, 0xFFFCE7F3L, 0xFFEDE9FEL,
    0xFFFEF3C7L, 0xFFD1FAE5L, 0xFFE0F2FEL, 0xFF334155L,
    0xFF7C3AEDL, 0xFFDB2777L, 0xFFEA580CL, 0xFF0D9488L
)
