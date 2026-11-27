package com.example.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import com.example.model.CanvasDocument
import com.example.model.PipLayer
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object CanvasBitmapRenderer {

    private const val MAX_EXPORT_EDGE = 4096

    fun computeExportDimensions(doc: CanvasDocument, scaleMultiplier: Float): Pair<Int, Int> {
        val rawW = (doc.canvasWidth * scaleMultiplier).roundToInt().coerceAtLeast(64)
        val rawH = (doc.canvasHeight * scaleMultiplier).roundToInt().coerceAtLeast(64)
        val maxEdge = max(rawW, rawH)
        return if (maxEdge <= MAX_EXPORT_EDGE) {
            rawW to rawH
        } else {
            val ratio = MAX_EXPORT_EDGE.toFloat() / maxEdge.toFloat()
            (rawW * ratio).roundToInt().coerceAtLeast(64) to (rawH * ratio).roundToInt().coerceAtLeast(64)
        }
    }

    fun renderHighResBitmap(doc: CanvasDocument, scaleMultiplier: Float): Bitmap {
        val (outW, outH) = computeExportDimensions(doc, scaleMultiplier)
        val actualScale = outW.toFloat() / doc.canvasWidth.coerceAtLeast(1).toFloat()
        return renderBitmapInternal(doc, outW, outH, actualScale)
    }

    fun renderThumbnailBitmap(doc: CanvasDocument, maxEdge: Int = 420): Bitmap {
        val ratio = maxEdge.toFloat() / max(doc.canvasWidth, doc.canvasHeight).coerceAtLeast(1).toFloat()
        val outW = (doc.canvasWidth * ratio).roundToInt().coerceAtLeast(80)
        val outH = (doc.canvasHeight * ratio).roundToInt().coerceAtLeast(80)
        val actualScale = outW.toFloat() / doc.canvasWidth.coerceAtLeast(1).toFloat()
        return renderBitmapInternal(doc, outW, outH, actualScale)
    }

    private fun renderBitmapInternal(
        doc: CanvasDocument,
        outWidth: Int,
        outHeight: Int,
        scale: Float
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Background fill (unless transparent PNG requested)
        if (!doc.transparentBackground) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = doc.backgroundColor.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawRect(0f, 0f, outWidth.toFloat(), outHeight.toFloat(), bgPaint)
        }

        // 2. Background image (center-cropped to cover canvas)
        doc.backgroundImagePath?.let { path ->
            decodeBitmapSafe(path, outWidth, outHeight)?.let { bgBmp ->
                drawBitmapCenterCrop(canvas, bgBmp, outWidth.toFloat(), outHeight.toFloat(), 255)
                bgBmp.recycle()
            }
        }

        // 3. Draw every PiP layer in z-order
        for (layer in doc.layers) {
            drawLayer(canvas, layer, scale)
        }

        return bitmap
    }

    private fun drawLayer(canvas: Canvas, layer: PipLayer, scale: Float) {
        val w = (layer.width * scale).coerceAtLeast(1f)
        val h = (layer.height * scale).coerceAtLeast(1f)
        val x = layer.x * scale
        val y = layer.y * scale
        val alphaInt = (layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt()

        val shapePath = ShapePathBuilder.buildAndroidPath(
            shape = layer.shape,
            width = w,
            height = h,
            cornerRadiusFraction = layer.cornerRadiusFraction
        )

        canvas.save()
        canvas.translate(x + w * 0.5f, y + h * 0.5f)
        if (layer.rotation != 0f) {
            canvas.rotate(layer.rotation)
        }
        canvas.translate(-w * 0.5f, -h * 0.5f)

        // Soft drop shadow outside the shape
        if (layer.hasShadow && alphaInt > 10) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb((alphaInt * 0.30f).roundToInt(), 0, 0, 0)
                style = Paint.Style.FILL
                setShadowLayer(18f * scale, 0f, 8f * scale, android.graphics.Color.argb((alphaInt * 0.36f).roundToInt(), 0, 0, 0))
            }
            canvas.save()
            canvas.translate(0f, 3f * scale)
            canvas.drawPath(shapePath, shadowPaint)
            canvas.restore()
        }

        // Clipped shape interior: fill color + optional photo
        canvas.save()
        canvas.clipPath(shapePath)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = layer.fillColor.toInt()
            alpha = ((layer.fillColor ushr 24 and 0xFF) * layer.opacity.coerceIn(0f, 1f)).roundToInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, w, h, fillPaint)

        layer.imagePath?.let { imgPath ->
            decodeBitmapSafe(imgPath, w.roundToInt().coerceAtLeast(64), h.roundToInt().coerceAtLeast(64))?.let { bmp ->
                drawBitmapCenterCrop(canvas, bmp, w, h, alphaInt)
                bmp.recycle()
            }
        }
        canvas.restore()

        // Crisp vector border stroke
        if (layer.borderWidth > 0.5f) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.borderColor.toInt()
                alpha = ((layer.borderColor ushr 24 and 0xFF) * layer.opacity.coerceIn(0f, 1f)).roundToInt()
                style = Paint.Style.STROKE
                strokeWidth = layer.borderWidth * scale
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawPath(shapePath, strokePaint)
        }

        canvas.restore()
    }

    private fun drawBitmapCenterCrop(
        canvas: Canvas,
        bitmap: Bitmap,
        targetW: Float,
        targetH: Float,
        alphaInt: Int
    ) {
        val bw = bitmap.width.toFloat().coerceAtLeast(1f)
        val bh = bitmap.height.toFloat().coerceAtLeast(1f)
        val scale = max(targetW / bw, targetH / bh)
        val dx = (targetW - bw * scale) * 0.5f
        val dy = (targetH - bh * scale) * 0.5f

        val matrix = Matrix().apply {
            postScale(scale, scale)
            postTranslate(dx, dy)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }
        canvas.drawBitmap(bitmap, matrix, paint)
    }

    private fun decodeBitmapSafe(path: String, reqW: Int, reqH: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var inSample = 1
            val targetMax = max(reqW, reqH).coerceAtLeast(256)
            while ((srcW / (inSample * 2)) >= targetMax && (srcH / (inSample * 2)) >= targetMax) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(path, opts)
        } catch (_: Throwable) {
            null
        }
    }
}
