package com.example.data.model

import android.graphics.RectF
import com.example.domain.model.ImageFilter
import java.util.UUID

data class ScannedPage(
    val id: String = UUID.randomUUID().toString(),
    val pageNumber: Int,
    val originalImagePath: String,
    val processedImagePath: String = originalImagePath,
    val rotationDegrees: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 1.0f,
    val filter: ImageFilter = ImageFilter.ORIGINAL,
    val cropRect: RectF? = null
)
