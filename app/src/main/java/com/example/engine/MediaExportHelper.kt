package com.example.engine

import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

enum class ShareChannel(val label: String, val packageName: String?, val activityName: String?) {
    WECHAT_CHAT("微信好友", "com.tencent.mm", "com.tencent.mm.ui.tools.ShareImgUI"),
    WECHAT_MOMENTS("微信朋友圈", "com.tencent.mm", "com.tencent.mm.ui.tools.ShareToTimeLineUI"),
    QQ_CHAT("QQ 好友", "com.tencent.mobileqq", "com.tencent.mobileqq.activity.JumpActivity"),
    SYSTEM("更多分享", null, null)
}

data class ExportedImageResult(
    val shareUri: Uri,
    val cacheFile: File,
    val savedToGallery: Boolean,
    val width: Int,
    val height: Int,
    val fileSizeKb: Long
)

object MediaExportHelper {

    private const val MAX_IMPORT_EDGE = 2400

    suspend fun importPhotoToLocalStorage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val mediaDir = File(context.filesDir, "media").apply { mkdirs() }
                val resolver = context.contentResolver

                // First inspect bounds to safely downsample gigantic images (>2400px)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, bounds)
                }
                val srcW = bounds.outWidth
                val srcH = bounds.outHeight
                if (srcW <= 0 || srcH <= 0) return@withContext null

                var sample = 1
                while ((srcW / (sample * 2)) >= MAX_IMPORT_EDGE || (srcH / (sample * 2)) >= MAX_IMPORT_EDGE) {
                    sample *= 2
                }

                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = resolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, opts)
                } ?: return@withContext null

                val maxDim = max(decoded.width, decoded.height)
                val finalBitmap = if (maxDim > MAX_IMPORT_EDGE) {
                    val scale = MAX_IMPORT_EDGE.toFloat() / maxDim.toFloat()
                    val scaled = Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).roundToInt().coerceAtLeast(1),
                        (decoded.height * scale).roundToInt().coerceAtLeast(1),
                        true
                    )
                    if (scaled !== decoded) decoded.recycle()
                    scaled
                } else {
                    decoded
                }

                val outFile = File(mediaDir, "img_${UUID.randomUUID()}.png")
                FileOutputStream(outFile).use { out ->
                    finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                finalBitmap.recycle()
                outFile.absolutePath
            } catch (_: Throwable) {
                null
            }
        }

    suspend fun saveThumbnailToDisk(context: Context, draftId: String, bitmap: Bitmap): String? =
        withContext(Dispatchers.IO) {
            try {
                val thumbDir = File(context.filesDir, "thumbs").apply { mkdirs() }
                val file = File(thumbDir, "thumb_${draftId}.png")
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                }
                file.absolutePath
            } catch (_: Throwable) {
                null
            }
        }

    suspend fun exportHighResPng(
        context: Context,
        bitmap: Bitmap,
        saveToGallery: Boolean
    ): ExportedImageResult = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Rectanglism_${timestamp}.png"

        // Always write lossless PNG to FileProvider cache dir for instant sharing
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Keep cache tidy by deleting older temporary exports (>6)
        exportDir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(6)?.forEach { it.delete() }

        val cacheFile = File(exportDir, fileName)
        FileOutputStream(cacheFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        var gallerySaved = false
        if (saveToGallery) {
            gallerySaved = writePngToMediaStore(context, cacheFile, fileName)
        }

        val authority = "${context.packageName}.fileprovider"
        val shareUri = FileProvider.getUriForFile(context, authority, cacheFile)

        ExportedImageResult(
            shareUri = shareUri,
            cacheFile = cacheFile,
            savedToGallery = gallerySaved,
            width = bitmap.width,
            height = bitmap.height,
            fileSizeKb = (cacheFile.length() / 1024L).coerceAtLeast(1L)
        )
    }

    private fun writePngToMediaStore(context: Context, sourceFile: File, fileName: String): Boolean {
        return try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Rectanglism"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val itemUri = resolver.insert(collection, values) ?: return false
            resolver.openOutputStream(itemUri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Launches a one-tap share intent targeting WeChat, WeChat Moments, QQ, or System Chooser.
     * Returns a user-facing status message if a fallback occurred.
     */
    fun sharePng(context: Context, shareUri: Uri, channel: ShareChannel): String? {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (channel == ShareChannel.SYSTEM || channel.packageName == null) {
            val chooser = Intent.createChooser(baseIntent, "分享高清 PNG 图片").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            return null
        }

        val pkg = channel.packageName
        if (!isPackageInstalled(context, pkg)) {
            val chooser = Intent.createChooser(baseIntent, "未检测到${channel.label}，使用系统分享").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            return "未检测到${channel.label}客户端，已打开系统分享面板"
        }

        // First try explicit component (WeChat Friend / WeChat Moments / QQ JumpActivity)
        if (channel.activityName != null) {
            try {
                val targeted = Intent(baseIntent).apply {
                    component = ComponentName(pkg, channel.activityName)
                    if (channel == ShareChannel.WECHAT_MOMENTS) {
                        putExtra("Kdescription", "由 Rectanglism 创作")
                    }
                }
                context.startActivity(targeted)
                return null
            } catch (_: Throwable) {
                // Fall back to package-level intent below
            }
        }

        // Fallback to package-scoped ACTION_SEND
        return try {
            val pkgIntent = Intent(baseIntent).apply {
                setPackage(pkg)
            }
            context.startActivity(pkgIntent)
            null
        } catch (_: Throwable) {
            val chooser = Intent.createChooser(baseIntent, "分享到 ${channel.label}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            "已调用系统分享面板发送至${channel.label}"
        }
    }
}
