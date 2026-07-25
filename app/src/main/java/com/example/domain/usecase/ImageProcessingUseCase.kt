package com.example.domain.usecase

import android.content.Context
import android.graphics.RectF
import com.example.data.model.ScannedPage
import com.example.domain.model.ImageFilter
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ImageProcessingUseCase(private val context: Context) {

    suspend fun processPage(
        page: ScannedPage,
        rotationDegrees: Float = page.rotationDegrees,
        cropRect: RectF? = page.cropRect,
        brightness: Float = page.brightness,
        contrast: Float = page.contrast,
        filter: ImageFilter = page.filter
    ): ScannedPage = withContext(Dispatchers.IO) {
        val originalBitmap = ImageUtils.loadBitmapFromFile(page.originalImagePath)
            ?: return@withContext page

        // Automatically detect document edges if cropRect is not set yet
        val effectiveCropRect = cropRect ?: ImageUtils.detectAutoEdgeRect(originalBitmap)

        val processedBitmap = ImageUtils.applyImageTransformations(
            sourceBitmap = originalBitmap,
            rotationDegrees = rotationDegrees,
            cropRect = effectiveCropRect,
            brightness = brightness,
            contrast = contrast,
            filter = filter
        )

        val processedFile = ImageUtils.saveBitmapToCache(context, processedBitmap, quality = 85)

        page.copy(
            processedImagePath = processedFile.absolutePath,
            rotationDegrees = rotationDegrees,
            cropRect = effectiveCropRect,
            brightness = brightness,
            contrast = contrast,
            filter = filter
        )
    }
}
