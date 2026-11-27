package com.example.engine

import android.graphics.Path as AndroidPath
import android.graphics.RectF
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.model.PipShape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object ShapePathBuilder {

    fun toComposeShape(shape: PipShape, cornerRadiusFraction: Float = 0.14f): Shape {
        return object : Shape {
            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density
            ): Outline {
                val path = buildComposePath(shape, size.width, size.height, cornerRadiusFraction)
                return Outline.Generic(path)
            }
        }
    }

    fun buildComposePath(
        shape: PipShape,
        width: Float,
        height: Float,
        cornerRadiusFraction: Float = 0.14f
    ): Path {
        val path = Path()
        if (width <= 0f || height <= 0f) return path

        when (shape) {
            PipShape.RECTANGLE -> {
                path.addRect(Rect(0f, 0f, width, height))
            }

            PipShape.ROUNDED_RECT -> {
                val r = min(width, height) * cornerRadiusFraction.coerceIn(0f, 0.5f)
                path.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = width,
                        bottom = height,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }

            PipShape.CIRCLE -> {
                path.addOval(Rect(0f, 0f, width, height))
            }

            PipShape.TRIANGLE -> {
                path.moveTo(width * 0.5f, 0f)
                path.lineTo(width, height)
                path.lineTo(0f, height)
                path.close()
            }

            PipShape.DIAMOND -> {
                path.moveTo(width * 0.5f, 0f)
                path.lineTo(width, height * 0.5f)
                path.lineTo(width * 0.5f, height)
                path.lineTo(0f, height * 0.5f)
                path.close()
            }

            PipShape.STAR -> {
                val cx = width * 0.5f
                val cy = height * 0.52f
                val outerRx = width * 0.5f
                val outerRy = height * 0.5f
                val innerRx = outerRx * 0.42f
                val innerRy = outerRy * 0.42f
                val points = 5
                for (i in 0 until points * 2) {
                    val angle = -PI / 2.0 + i * PI / points
                    val rx = if (i % 2 == 0) outerRx else innerRx
                    val ry = if (i % 2 == 0) outerRy else innerRy
                    val px = cx + (rx * cos(angle)).toFloat()
                    val py = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }

            PipShape.HEXAGON -> {
                val cx = width * 0.5f
                val cy = height * 0.5f
                val rx = width * 0.5f
                val ry = height * 0.5f
                for (i in 0 until 6) {
                    val angle = -PI / 2.0 + i * PI / 3.0
                    val px = cx + (rx * cos(angle)).toFloat()
                    val py = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }

            PipShape.HEART -> {
                path.moveTo(width * 0.5f, height * 0.94f)
                path.cubicTo(
                    width * 0.04f, height * 0.64f,
                    0f, height * 0.24f,
                    width * 0.25f, height * 0.12f
                )
                path.cubicTo(
                    width * 0.40f, height * 0.05f,
                    width * 0.5f, height * 0.18f,
                    width * 0.5f, height * 0.28f
                )
                path.cubicTo(
                    width * 0.5f, height * 0.18f,
                    width * 0.60f, height * 0.05f,
                    width * 0.75f, height * 0.12f
                )
                path.cubicTo(
                    width, height * 0.24f,
                    width * 0.96f, height * 0.64f,
                    width * 0.5f, height * 0.94f
                )
                path.close()
            }

            PipShape.CAPSULE -> {
                val r = min(width, height) * 0.5f
                path.addRoundRect(
                    RoundRect(
                        left = 0f,
                        top = 0f,
                        right = width,
                        bottom = height,
                        cornerRadius = CornerRadius(r, r)
                    )
                )
            }

            PipShape.ARCH -> {
                val archRadius = min(width * 0.5f, height * 0.55f)
                path.moveTo(0f, height)
                path.lineTo(0f, archRadius)
                path.arcTo(
                    rect = Rect(0f, 0f, width, archRadius * 2f),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false
                )
                path.lineTo(width, height)
                path.close()
            }
        }
        return path
    }

    fun buildAndroidPath(
        shape: PipShape,
        width: Float,
        height: Float,
        cornerRadiusFraction: Float = 0.14f
    ): AndroidPath {
        val path = AndroidPath()
        if (width <= 0f || height <= 0f) return path

        when (shape) {
            PipShape.RECTANGLE -> {
                path.addRect(0f, 0f, width, height, AndroidPath.Direction.CW)
            }

            PipShape.ROUNDED_RECT -> {
                val r = min(width, height) * cornerRadiusFraction.coerceIn(0f, 0.5f)
                path.addRoundRect(RectF(0f, 0f, width, height), r, r, AndroidPath.Direction.CW)
            }

            PipShape.CIRCLE -> {
                path.addOval(RectF(0f, 0f, width, height), AndroidPath.Direction.CW)
            }

            PipShape.TRIANGLE -> {
                path.moveTo(width * 0.5f, 0f)
                path.lineTo(width, height)
                path.lineTo(0f, height)
                path.close()
            }

            PipShape.DIAMOND -> {
                path.moveTo(width * 0.5f, 0f)
                path.lineTo(width, height * 0.5f)
                path.lineTo(width * 0.5f, height)
                path.lineTo(0f, height * 0.5f)
                path.close()
            }

            PipShape.STAR -> {
                val cx = width * 0.5f
                val cy = height * 0.52f
                val outerRx = width * 0.5f
                val outerRy = height * 0.5f
                val innerRx = outerRx * 0.42f
                val innerRy = outerRy * 0.42f
                val points = 5
                for (i in 0 until points * 2) {
                    val angle = -PI / 2.0 + i * PI / points
                    val rx = if (i % 2 == 0) outerRx else innerRx
                    val ry = if (i % 2 == 0) outerRy else innerRy
                    val px = cx + (rx * cos(angle)).toFloat()
                    val py = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }

            PipShape.HEXAGON -> {
                val cx = width * 0.5f
                val cy = height * 0.5f
                val rx = width * 0.5f
                val ry = height * 0.5f
                for (i in 0 until 6) {
                    val angle = -PI / 2.0 + i * PI / 3.0
                    val px = cx + (rx * cos(angle)).toFloat()
                    val py = cy + (ry * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
            }

            PipShape.HEART -> {
                path.moveTo(width * 0.5f, height * 0.94f)
                path.cubicTo(
                    width * 0.04f, height * 0.64f,
                    0f, height * 0.24f,
                    width * 0.25f, height * 0.12f
                )
                path.cubicTo(
                    width * 0.40f, height * 0.05f,
                    width * 0.5f, height * 0.18f,
                    width * 0.5f, height * 0.28f
                )
                path.cubicTo(
                    width * 0.5f, height * 0.18f,
                    width * 0.60f, height * 0.05f,
                    width * 0.75f, height * 0.12f
                )
                path.cubicTo(
                    width, height * 0.24f,
                    width * 0.96f, height * 0.64f,
                    width * 0.5f, height * 0.94f
                )
                path.close()
            }

            PipShape.CAPSULE -> {
                val r = min(width, height) * 0.5f
                path.addRoundRect(RectF(0f, 0f, width, height), r, r, AndroidPath.Direction.CW)
            }

            PipShape.ARCH -> {
                val archRadius = min(width * 0.5f, height * 0.55f)
                path.moveTo(0f, height)
                path.lineTo(0f, archRadius)
                path.arcTo(RectF(0f, 0f, width, archRadius * 2f), 180f, 180f, false)
                path.lineTo(width, height)
                path.close()
            }
        }
        return path
    }
}
