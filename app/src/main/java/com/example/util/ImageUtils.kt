package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import com.example.domain.model.ImageFilter
import java.io.File
import java.io.FileOutputStream

object ImageUtils {

    fun loadBitmapFromFile(path: String, maxDimension: Int = 1920): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null

        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(path, options)

        var sampleSize = 1
        val (width, height) = options.outWidth to options.outHeight
        if (width > maxDimension || height > maxDimension) {
            val halfWidth = width / 2
            val halfHeight = height / 2
            while ((halfWidth / sampleSize) >= maxDimension && (halfHeight / sampleSize) >= maxDimension) {
                sampleSize *= 2
            }
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        return BitmapFactory.decodeFile(path, decodeOptions)
    }

    fun applyImageTransformations(
        sourceBitmap: Bitmap,
        rotationDegrees: Float,
        cropRect: RectF?,
        brightness: Float, // -100f to 100f
        contrast: Float,   // 0.5f to 2.0f
        filter: ImageFilter
    ): Bitmap {
        var result = sourceBitmap

        // 1. Rotation
        if (rotationDegrees % 360 != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            result = Bitmap.createBitmap(result, 0, 0, result.width, result.height, matrix, true)
        }

        // 2. Crop
        if (cropRect != null) {
            val left = (cropRect.left * result.width).toInt().coerceIn(0, result.width - 1)
            val top = (cropRect.top * result.height).toInt().coerceIn(0, result.height - 1)
            val width = (cropRect.width() * result.width).toInt().coerceIn(1, result.width - left)
            val height = (cropRect.height() * result.height).toInt().coerceIn(1, result.height - top)
            if (width > 0 && height > 0) {
                result = Bitmap.createBitmap(result, left, top, width, height)
            }
        }

        // 3. Brightness, Contrast & Filter using ColorMatrix
        if (brightness != 0f || contrast != 1.0f || filter != ImageFilter.ORIGINAL) {
            val output = Bitmap.createBitmap(result.width, result.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)

            val colorMatrix = ColorMatrix()

            // Filter base
            when (filter) {
                ImageFilter.GRAYSCALE -> {
                    colorMatrix.setSaturation(0f)
                }
                ImageFilter.BLACK_AND_WHITE -> {
                    // High-contrast B&W threshold matrix
                    colorMatrix.set(floatArrayOf(
                        1.5f, 1.5f, 1.5f, 0f, -160f,
                        1.5f, 1.5f, 1.5f, 0f, -160f,
                        1.5f, 1.5f, 1.5f, 0f, -160f,
                        0f, 0f, 0f, 1f, 0f
                    ))
                }
                ImageFilter.MAGIC_COLOR -> {
                    // Document enhancement: boost contrast, crisp whites, sharp darks
                    val cmSat = ColorMatrix().apply { setSaturation(1.2f) }
                    val cmContrast = ColorMatrix().apply {
                        val scale = 1.3f
                        val translate = (-0.5f * scale + 0.5f) * 255f
                        set(floatArrayOf(
                            scale, 0f, 0f, 0f, translate,
                            0f, scale, 0f, 0f, translate,
                            0f, 0f, scale, 0f, translate,
                            0f, 0f, 0f, 1f, 0f
                        ))
                    }
                    cmSat.postConcat(cmContrast)
                    colorMatrix.postConcat(cmSat)
                }
                ImageFilter.ORIGINAL -> {
                    // Default
                }
            }

            // Apply Brightness & Contrast adjustment
            if (brightness != 0f || contrast != 1.0f) {
                val bShift = brightness
                val cScale = contrast
                val cTranslate = (-0.5f * cScale + 0.5f) * 255f + bShift

                val bcMatrix = ColorMatrix(floatArrayOf(
                    cScale, 0f, 0f, 0f, cTranslate,
                    0f, cScale, 0f, 0f, cTranslate,
                    0f, 0f, cScale, 0f, cTranslate,
                    0f, 0f, 0f, 1f, 0f
                ))
                colorMatrix.postConcat(bcMatrix)
            }

            paint.colorFilter = ColorMatrixColorFilter(colorMatrix)
            canvas.drawBitmap(result, 0f, 0f, paint)
            result = output
        }

        return result
    }

    fun saveBitmapToCache(context: Context, bitmap: Bitmap, quality: Int = 85): File {
        val cacheDir = FileUtils.getCacheDirectory(context)
        val outFile = File(cacheDir, "processed_${System.currentTimeMillis()}_${(1000..9999).random()}.jpg")
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        return outFile
    }

    /**
     * Auto document edge detection algorithm.
     * Analyzes luminance gradients and contrast boundaries to detect document paper edges.
     * Returns normalized crop rect (0.0f..1.0f).
     */
    fun detectAutoEdgeRect(bitmap: Bitmap? = null): RectF {
        if (bitmap == null || bitmap.width < 10 || bitmap.height < 10) {
            return RectF(0.04f, 0.04f, 0.96f, 0.96f)
        }

        try {
            // Downscale for fast edge analysis
            val targetSize = 300
            val scale = targetSize.toFloat() / Math.max(bitmap.width, bitmap.height)
            val w = (bitmap.width * scale).toInt().coerceAtLeast(20)
            val h = (bitmap.height * scale).toInt().coerceAtLeast(20)

            val scaledBitmap = Bitmap.createScaledBitmap(bitmap, w, h, true)
            val pixels = IntArray(w * h)
            scaledBitmap.getPixels(pixels, 0, w, 0, 0, w, h)

            // Convert to luminance map
            val luminance = FloatArray(w * h)
            for (i in pixels.indices) {
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                luminance[i] = 0.299f * r + 0.587f * g + 0.114f * b
            }

            // Calculate row and column edge gradient intensity profiles
            val colGradients = FloatArray(w)
            val rowGradients = FloatArray(h)

            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    val gx = Math.abs(luminance[idx + 1] - luminance[idx - 1])
                    val gy = Math.abs(luminance[idx + w] - luminance[idx - w])
                    colGradients[x] += gx
                    rowGradients[y] += gy
                }
            }

            // Find left edge boundary (2% to 35% of width)
            val minX = (w * 0.02f).toInt()
            val maxX = (w * 0.35f).toInt()
            var leftPx = minX
            var maxColGradLeft = 0f
            for (x in minX..maxX) {
                if (colGradients[x] > maxColGradLeft) {
                    maxColGradLeft = colGradients[x]
                    leftPx = x
                }
            }

            // Find right edge boundary (65% to 98% of width)
            val minRightX = (w * 0.65f).toInt()
            val maxRightX = (w * 0.98f).toInt()
            var rightPx = maxRightX
            var maxColGradRight = 0f
            for (x in minRightX..maxRightX) {
                if (colGradients[x] > maxColGradRight) {
                    maxColGradRight = colGradients[x]
                    rightPx = x
                }
            }

            // Find top edge boundary (2% to 35% of height)
            val minY = (h * 0.02f).toInt()
            val maxY = (h * 0.35f).toInt()
            var topPx = minY
            var maxRowGradTop = 0f
            for (y in minY..maxY) {
                if (rowGradients[y] > maxRowGradTop) {
                    maxRowGradTop = rowGradients[y]
                    topPx = y
                }
            }

            // Find bottom edge boundary (65% to 98% of height)
            val minBottomY = (h * 0.65f).toInt()
            var maxBottomY = (h * 0.98f).toInt()
            var bottomPx = maxBottomY
            var maxRowGradBottom = 0f
            for (y in minBottomY..maxBottomY) {
                if (rowGradients[y] > maxRowGradBottom) {
                    maxRowGradBottom = rowGradients[y]
                    bottomPx = y
                }
            }

            val leftNorm = (leftPx.toFloat() / w).coerceIn(0.02f, 0.35f)
            val rightNorm = (rightPx.toFloat() / w).coerceIn(0.65f, 0.98f)
            val topNorm = (topPx.toFloat() / h).coerceIn(0.02f, 0.35f)
            val bottomNorm = (bottomPx.toFloat() / h).coerceIn(0.65f, 0.98f)

            if (scaledBitmap != bitmap) {
                scaledBitmap.recycle()
            }

            return RectF(leftNorm, topNorm, rightNorm, bottomNorm)
        } catch (e: Exception) {
            e.printStackTrace()
            return RectF(0.04f, 0.04f, 0.96f, 0.96f)
        }
    }

    fun detectAutoEdgeRectFromFile(imagePath: String): RectF {
        val bitmap = loadBitmapFromFile(imagePath, maxDimension = 600)
        return detectAutoEdgeRect(bitmap)
    }
}
