package com.gocalsd.eyesUpLive.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.graphics.ImageDecoder
import androidx.core.graphics.scale
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pixel-space crop rectangle computed by [CustomBackgroundManager.computeCenterCropBounds] to
 * center-crop a source background bitmap to a target viewport aspect ratio.
 */
internal data class CropBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/**
 * Storage, image decoding, center-crop drawing, and blur pipeline for user-selected wallpaper
 * backgrounds.
 *
 * ### Internal Mechanics
 * - **Safe Import**: [importFromUri] decodes with EXIF orientation normalization (via `ImageDecoder`
 *   on API 28+ or `BitmapFactory` + `ExifInterface` on older APIs), caps dimensions at
 *   [MAX_STORED_DIMENSION], and atomically writes `custom_background.jpg` inside app-private
 *   `filesDir`.
 * - **Blur Pipeline**: [loadPreparedBitmap] scales down to [MAX_BLUR_WORK_DIMENSION] when blur is
 *   active and executes [blurPixels] — a 3-pass separable sliding-window box blur approximating a
 *   Gaussian blur in `O(width * height)` time independent of radius.
 * - **Wallpaper & Material You Integration**: [drawCenterCropped] fills arbitrary viewports for both
 *   [com.gocalsd.eyesUpLive.GhostEyePreview] and [GhostWallpaperService]; [applyAsSystemWallpaper]
 *   pushes a static bitmap copy to `WallpaperManager` (lock-only when [isEyesUpLiveActive] is
 *   true) so system Material You theming updates alongside the live wallpaper.
 */
internal object CustomBackgroundManager {
    private const val BACKGROUND_FILE_NAME = "custom_background.jpg"
    private const val MAX_STORED_DIMENSION = 2048
    private const val MAX_BLUR_WORK_DIMENSION = 420
    private const val MAX_BLUR_RADIUS = 34

    fun importFromUri(context: Context, uri: Uri): String? {
        val decoded = decodeOrientedBitmap(context, uri, MAX_STORED_DIMENSION) ?: return null
        val targetFile = File(context.filesDir, BACKGROUND_FILE_NAME)
        val tempFile = File(context.filesDir, "$BACKGROUND_FILE_NAME.tmp")
        return try {
            FileOutputStream(tempFile).use { out ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile.absolutePath
        } catch (_: Exception) {
            tempFile.delete()
            null
        } finally {
            decoded.recycle()
        }
    }

    fun deleteCustomBackground(context: Context, path: String?) {
        val file = if (path != null) File(path) else File(context.filesDir, BACKGROUND_FILE_NAME)
        if (file.exists() && file.parentFile?.canonicalPath == context.filesDir.canonicalPath) {
            file.delete()
        }
    }

    fun loadPreparedBitmap(
        path: String?,
        blurEnabled: Boolean,
        blurIntensity: Float,
        maxDimension: Int = MAX_STORED_DIMENSION,
    ): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null

        val clampedIntensity = blurIntensity.coerceIn(0f, 1f)
        val applyBlur = blurEnabled && clampedIntensity > 0.01f
        val targetMax = if (applyBlur) min(maxDimension, MAX_BLUR_WORK_DIMENSION) else maxDimension

        val bitmap = decodeFileScaled(file, targetMax) ?: return null
        if (!applyBlur) return bitmap

        val radius = blurRadiusForIntensity(clampedIntensity)
        if (radius <= 0) return bitmap
        return try {
            val working = if (bitmap.config == Bitmap.Config.ARGB_8888 && bitmap.isMutable) {
                bitmap
            } else {
                bitmap.copy(Bitmap.Config.ARGB_8888, true).also { bitmap.recycle() }
            }
            val w = working.width
            val h = working.height
            val pixels = IntArray(w * h)
            working.getPixels(pixels, 0, w, 0, 0, w, h)
            blurPixels(pixels, w, h, radius)
            working.setPixels(pixels, 0, w, 0, 0, w, h)
            working
        } catch (_: Exception) {
            bitmap
        }
    }

    fun drawCenterCropped(
        canvas: Canvas,
        bitmap: Bitmap,
        width: Float,
        height: Float,
        paint: Paint,
        srcRect: Rect = Rect(),
        dstRect: RectF = RectF(),
    ) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0 || width <= 0f || height <= 0f) {
            return
        }
        val (left, top, right, bottom) = computeCenterCropBounds(bitmap.width, bitmap.height, width, height)
        srcRect.set(left, top, right, bottom)
        dstRect.set(0f, 0f, width, height)
        val prevFilter = paint.isFilterBitmap
        val prevAlpha = paint.alpha
        paint.shader = null
        paint.isFilterBitmap = true
        paint.alpha = 255
        canvas.drawBitmap(bitmap, srcRect, dstRect, paint)
        paint.isFilterBitmap = prevFilter
        paint.alpha = prevAlpha
    }

    fun isEyesUpLiveActive(context: Context): Boolean {
        val info = WallpaperManager.getInstance(context).wallpaperInfo ?: return false
        return info.packageName == context.packageName &&
            info.serviceName == GhostWallpaperService::class.java.name
    }

    /**
     * Applies [bitmap] as the normal static wallpaper so Android's Material You color system
     * can extract dynamic system theme colors from the custom background.
     *
     * When [includeHomeScreen] is false (for example while EyesUpLive is already active on the
     * home screen and the user is tweaking settings), only the lock screen wallpaper is updated
     * so we don't accidentally replace the running live wallpaper; live wallpaper colors are
     * propagated via `WallpaperService.Engine.onComputeColors()` + `notifyColorsChanged()`.
     */
    fun applyAsSystemWallpaper(
        context: Context,
        bitmap: Bitmap,
        includeHomeScreen: Boolean,
    ): Boolean {
        if (bitmap.isRecycled) return false
        val wallpaperManager = WallpaperManager.getInstance(context)
        return try {
            val flags = if (includeHomeScreen) {
                WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            } else {
                WallpaperManager.FLAG_LOCK
            }
            wallpaperManager.setBitmap(bitmap, null, true, flags)
            true
        } catch (_: Exception) {
            false
        }
    }

    internal fun blurRadiusForIntensity(intensity: Float): Int {
        val t = intensity.coerceIn(0f, 1f)
        if (t <= 0.01f) return 0
        return (1f + t * t * (MAX_BLUR_RADIUS - 1)).roundToInt().coerceIn(1, MAX_BLUR_RADIUS)
    }

    internal fun computeCenterCropBounds(
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Float,
        dstHeight: Float,
    ): CropBounds {
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0f || dstHeight <= 0f) {
            return CropBounds(0, 0, max(0, srcWidth), max(0, srcHeight))
        }
        val srcAspect = srcWidth.toFloat() / srcHeight.toFloat()
        val dstAspect = dstWidth / dstHeight
        return if (srcAspect > dstAspect) {
            val targetSrcWidth = (srcHeight * dstAspect).roundToInt().coerceIn(1, srcWidth)
            val left = (srcWidth - targetSrcWidth) / 2
            CropBounds(left, 0, left + targetSrcWidth, srcHeight)
        } else {
            val targetSrcHeight = (srcWidth / dstAspect).roundToInt().coerceIn(1, srcHeight)
            val top = (srcHeight - targetSrcHeight) / 2
            CropBounds(0, top, srcWidth, top + targetSrcHeight)
        }
    }

    /**
     * Fast 3-pass separable sliding-window box blur approximating a smooth Gaussian blur
     * in O(width * height) time independent of [radius].
     */
    internal fun blurPixels(pixels: IntArray, width: Int, height: Int, radius: Int) {
        if (width <= 1 || height <= 1 || radius <= 0 || pixels.size < width * height) return
        val clampedRadius = radius.coerceAtMost(max(width, height) - 1)
        val scratch = IntArray(width * height)
        repeat(3) {
            boxBlurHorizontal(pixels, scratch, width, height, clampedRadius)
            boxBlurVertical(scratch, pixels, width, height, clampedRadius)
        }
    }

    private fun boxBlurHorizontal(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        val windowSize = radius * 2 + 1
        val lastX = width - 1
        for (y in 0 until height) {
            val rowOffset = y * width
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val px = src[rowOffset + i.coerceIn(0, lastX)]
                rSum += (px ushr 16) and 0xff
                gSum += (px ushr 8) and 0xff
                bSum += px and 0xff
            }
            for (x in 0 until width) {
                val r = (rSum / windowSize) and 0xff
                val g = (gSum / windowSize) and 0xff
                val b = (bSum / windowSize) and 0xff
                dst[rowOffset + x] = (0xff shl 24) or (r shl 16) or (g shl 8) or b

                val addIdx = (x + radius + 1).coerceAtMost(lastX)
                val subIdx = (x - radius).coerceAtLeast(0)
                val addPx = src[rowOffset + addIdx]
                val subPx = src[rowOffset + subIdx]
                rSum += ((addPx ushr 16) and 0xff) - ((subPx ushr 16) and 0xff)
                gSum += ((addPx ushr 8) and 0xff) - ((subPx ushr 8) and 0xff)
                bSum += (addPx and 0xff) - (subPx and 0xff)
            }
        }
    }

    private fun boxBlurVertical(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        val windowSize = radius * 2 + 1
        val lastY = height - 1
        for (x in 0 until width) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -radius..radius) {
                val px = src[i.coerceIn(0, lastY) * width + x]
                rSum += (px ushr 16) and 0xff
                gSum += (px ushr 8) and 0xff
                bSum += px and 0xff
            }
            for (y in 0 until height) {
                val r = (rSum / windowSize) and 0xff
                val g = (gSum / windowSize) and 0xff
                val b = (bSum / windowSize) and 0xff
                dst[y * width + x] = (0xff shl 24) or (r shl 16) or (g shl 8) or b

                val addY = (y + radius + 1).coerceAtMost(lastY)
                val subY = (y - radius).coerceAtLeast(0)
                val addPx = src[addY * width + x]
                val subPx = src[subY * width + x]
                rSum += ((addPx ushr 16) and 0xff) - ((subPx ushr 16) and 0xff)
                gSum += ((addPx ushr 8) and 0xff) - ((subPx ushr 8) and 0xff)
                bSum += (addPx and 0xff) - (subPx and 0xff)
            }
        }
    }

    private fun decodeOrientedBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val size = info.size
                    val largest = max(size.width, size.height)
                    if (largest > maxDim) {
                        val scale = maxDim.toFloat() / largest.toFloat()
                        decoder.setTargetSize(
                            (size.width * scale).roundToInt().coerceAtLeast(1),
                            (size.height * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                decodeLegacyOrientedBitmap(context, uri, maxDim)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeLegacyOrientedBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val orientation = try {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> Unit
        }
        val rotated = if (!matrix.isIdentity) {
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
                if (it !== raw) raw.recycle()
            }
        } else {
            raw
        }

        val largest = max(rotated.width, rotated.height)
        return if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            rotated.scale(
                (rotated.width * scale).roundToInt().coerceAtLeast(1),
                (rotated.height * scale).roundToInt().coerceAtLeast(1),
            ).also {
                if (it !== rotated) rotated.recycle()
            }
        } else {
            rotated
        }
    }

    private fun decodeFileScaled(file: File, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val largest = max(decoded.width, decoded.height)
        return if (largest > maxDim) {
            val scale = maxDim.toFloat() / largest.toFloat()
            decoded.scale(
                (decoded.width * scale).roundToInt().coerceAtLeast(1),
                (decoded.height * scale).roundToInt().coerceAtLeast(1),
            ).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        var largest = max(width, height)
        while (largest / 2 >= maxDim) {
            sample *= 2
            largest /= 2
        }
        return sample
    }
}
