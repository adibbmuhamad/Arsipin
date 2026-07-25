package com.example.ui.component

import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.ui.theme.BentoAccentIndigo

enum class CropHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    TOP,
    BOTTOM,
    LEFT,
    RIGHT,
    CENTER_MOVE
}

@Composable
fun CropOverlay(
    cropRect: RectF,
    imageWidth: Int = 1000,
    imageHeight: Int = 1414,
    targetAspectRatio: Float? = null, // null for free form, or paper width/height ratio (e.g. A4=595f/842f)
    onCropRectChanged: (RectF) -> Unit,
    modifier: Modifier = Modifier
) {
    var rect by remember { mutableStateOf(cropRect) }

    // Sync local rect whenever cropRect changes from external actions (like preset chips or auto detect)
    LaunchedEffect(cropRect) {
        rect = cropRect
    }

    val currentRatioState by rememberUpdatedState(targetAspectRatio)
    val currentOnCropRectChanged by rememberUpdatedState(onCropRectChanged)

    var activeHandle by remember { mutableStateOf(CropHandle.NONE) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(imageWidth, imageHeight) {
                val containerWidth = size.width.toFloat()
                val containerHeight = size.height.toFloat()

                if (containerWidth <= 0 || containerHeight <= 0 || imageWidth <= 0 || imageHeight <= 0) return@pointerInput

                val imgAspect = imageWidth.toFloat() / imageHeight.toFloat()
                val containerAspect = containerWidth / containerHeight

                val displayWidth: Float
                val displayHeight: Float
                val displayLeft: Float
                val displayTop: Float

                if (imgAspect > containerAspect) {
                    displayWidth = containerWidth
                    displayHeight = containerWidth / imgAspect
                    displayLeft = 0f
                    displayTop = (containerHeight - displayHeight) / 2f
                } else {
                    displayHeight = containerHeight
                    displayWidth = containerHeight * imgAspect
                    displayTop = 0f
                    displayLeft = (containerWidth - displayWidth) / 2f
                }

                val touchThreshold = 64f // Generous touch target threshold

                detectDragGestures(
                    onDragStart = { offset ->
                        val leftPx = displayLeft + rect.left * displayWidth
                        val topPx = displayTop + rect.top * displayHeight
                        val rightPx = displayLeft + rect.right * displayWidth
                        val bottomPx = displayTop + rect.bottom * displayHeight

                        val touchX = offset.x
                        val touchY = offset.y

                        fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
                            val dx = x1 - x2
                            val dy = y1 - y2
                            return Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                        }

                        val distTopLeft = distance(touchX, touchY, leftPx, topPx)
                        val distTopRight = distance(touchX, touchY, rightPx, topPx)
                        val distBottomLeft = distance(touchX, touchY, leftPx, bottomPx)
                        val distBottomRight = distance(touchX, touchY, rightPx, bottomPx)

                        val isNearTop = Math.abs(touchY - topPx) <= touchThreshold
                        val isNearBottom = Math.abs(touchY - bottomPx) <= touchThreshold
                        val isNearLeft = Math.abs(touchX - leftPx) <= touchThreshold
                        val isNearRight = Math.abs(touchX - rightPx) <= touchThreshold

                        val inXBounds = touchX in (leftPx - touchThreshold)..(rightPx + touchThreshold)
                        val inYBounds = touchY in (topPx - touchThreshold)..(bottomPx + touchThreshold)

                        activeHandle = when {
                            // 1. Check 4 corners first
                            distTopLeft <= touchThreshold -> CropHandle.TOP_LEFT
                            distTopRight <= touchThreshold -> CropHandle.TOP_RIGHT
                            distBottomLeft <= touchThreshold -> CropHandle.BOTTOM_LEFT
                            distBottomRight <= touchThreshold -> CropHandle.BOTTOM_RIGHT

                            // 2. Check 4 side edges second
                            isNearTop && inXBounds -> CropHandle.TOP
                            isNearBottom && inXBounds -> CropHandle.BOTTOM
                            isNearLeft && inYBounds -> CropHandle.LEFT
                            isNearRight && inYBounds -> CropHandle.RIGHT

                            // 3. Center move
                            touchX in (leftPx - 10f)..(rightPx + 10f) && touchY in (topPx - 10f)..(bottomPx + 10f) -> CropHandle.CENTER_MOVE

                            else -> CropHandle.NONE
                        }
                    },
                    onDragEnd = {
                        activeHandle = CropHandle.NONE
                    },
                    onDragCancel = {
                        activeHandle = CropHandle.NONE
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        if (activeHandle == CropHandle.NONE) return@detectDragGestures

                        val ratio = currentRatioState

                        val deltaXNorm = dragAmount.x / displayWidth
                        val deltaYNorm = dragAmount.y / displayHeight

                        var newLeft = rect.left
                        var newTop = rect.top
                        var newRight = rect.right
                        var newBottom = rect.bottom

                        val minSize = 0.05f // min 5% crop box size

                        when (activeHandle) {
                            CropHandle.CENTER_MOVE -> {
                                val width = rect.width()
                                val height = rect.height()
                                newLeft = (rect.left + deltaXNorm).coerceIn(0f, 1f - width)
                                newTop = (rect.top + deltaYNorm).coerceIn(0f, 1f - height)
                                newRight = newLeft + width
                                newBottom = newTop + height
                            }
                            CropHandle.TOP_LEFT -> {
                                newLeft = (rect.left + deltaXNorm).coerceIn(0f, rect.right - minSize)
                                newTop = (rect.top + deltaYNorm).coerceIn(0f, rect.bottom - minSize)
                                if (ratio != null && ratio > 0f) {
                                    val currentWidthPx = (rect.right - newLeft) * imageWidth
                                    val desiredHeightPx = currentWidthPx / ratio
                                    val desiredHeightNorm = desiredHeightPx / imageHeight
                                    newTop = (rect.bottom - desiredHeightNorm).coerceIn(0f, rect.bottom - minSize)
                                }
                            }
                            CropHandle.TOP_RIGHT -> {
                                newRight = (rect.right + deltaXNorm).coerceIn(rect.left + minSize, 1f)
                                newTop = (rect.top + deltaYNorm).coerceIn(0f, rect.bottom - minSize)
                                if (ratio != null && ratio > 0f) {
                                    val currentWidthPx = (newRight - rect.left) * imageWidth
                                    val desiredHeightPx = currentWidthPx / ratio
                                    val desiredHeightNorm = desiredHeightPx / imageHeight
                                    newTop = (rect.bottom - desiredHeightNorm).coerceIn(0f, rect.bottom - minSize)
                                }
                            }
                            CropHandle.BOTTOM_LEFT -> {
                                newLeft = (rect.left + deltaXNorm).coerceIn(0f, rect.right - minSize)
                                newBottom = (rect.bottom + deltaYNorm).coerceIn(rect.top + minSize, 1f)
                                if (ratio != null && ratio > 0f) {
                                    val currentWidthPx = (rect.right - newLeft) * imageWidth
                                    val desiredHeightPx = currentWidthPx / ratio
                                    val desiredHeightNorm = desiredHeightPx / imageHeight
                                    newBottom = (rect.top + desiredHeightNorm).coerceIn(rect.top + minSize, 1f)
                                }
                            }
                            CropHandle.BOTTOM_RIGHT -> {
                                newRight = (rect.right + deltaXNorm).coerceIn(rect.left + minSize, 1f)
                                newBottom = (rect.bottom + deltaYNorm).coerceIn(rect.top + minSize, 1f)
                                if (ratio != null && ratio > 0f) {
                                    val currentWidthPx = (newRight - rect.left) * imageWidth
                                    val desiredHeightPx = currentWidthPx / ratio
                                    val desiredHeightNorm = desiredHeightPx / imageHeight
                                    newBottom = (rect.top + desiredHeightNorm).coerceIn(rect.top + minSize, 1f)
                                }
                            }
                            CropHandle.TOP -> {
                                newTop = (rect.top + deltaYNorm).coerceIn(0f, rect.bottom - minSize)
                                if (ratio != null && ratio > 0f) {
                                    val desiredHeightPx = (rect.bottom - newTop) * imageHeight
                                    val desiredWidthPx = desiredHeightPx * ratio
                                    val desiredWidthNorm = desiredWidthPx / imageWidth
                                    val currentCenterX = (rect.left + rect.right) / 2f
                                    newLeft = (currentCenterX - desiredWidthNorm / 2f).coerceIn(0f, 1f - desiredWidthNorm)
                                    newRight = (newLeft + desiredWidthNorm).coerceIn(newLeft + minSize, 1f)
                                }
                            }
                            CropHandle.BOTTOM -> {
                                newBottom = (rect.bottom + deltaYNorm).coerceIn(rect.top + minSize, 1f)
                                if (ratio != null && ratio > 0f) {
                                    val desiredHeightPx = (newBottom - rect.top) * imageHeight
                                    val desiredWidthPx = desiredHeightPx * ratio
                                    val desiredWidthNorm = desiredWidthPx / imageWidth
                                    val currentCenterX = (rect.left + rect.right) / 2f
                                    newLeft = (currentCenterX - desiredWidthNorm / 2f).coerceIn(0f, 1f - desiredWidthNorm)
                                    newRight = (newLeft + desiredWidthNorm).coerceIn(newLeft + minSize, 1f)
                                }
                            }
                            CropHandle.LEFT -> {
                                newLeft = (rect.left + deltaXNorm).coerceIn(0f, rect.right - minSize)
                                if (ratio != null && ratio > 0f) {
                                    val desiredWidthPx = (rect.right - newLeft) * imageWidth
                                    val desiredHeightPx = desiredWidthPx / ratio
                                    val desiredHeightNorm = desiredHeightPx / imageHeight
                                    val currentCenterY = (rect.top + rect.bottom) / 2f
                                    newTop = (currentCenterY - desiredHeightNorm / 2f).coerceIn(0f, 1f - desiredHeightNorm)
                                    newBottom = (newTop + desiredHeightNorm).coerceIn(newTop + minSize, 1f)
                                }
                            }
                            CropHandle.RIGHT -> {
                                newRight = (rect.right + deltaXNorm).coerceIn(rect.left + minSize, 1f)
                                if (ratio != null && ratio > 0f) {
                                    val desiredWidthPx = (newRight - rect.left) * imageWidth
                                    val desiredHeightPx = desiredWidthPx / ratio
                                    val desiredHeightNorm = desiredHeightPx / imageHeight
                                    val currentCenterY = (rect.top + rect.bottom) / 2f
                                    newTop = (currentCenterY - desiredHeightNorm / 2f).coerceIn(0f, 1f - desiredHeightNorm)
                                    newBottom = (newTop + desiredHeightNorm).coerceIn(newTop + minSize, 1f)
                                }
                            }
                            CropHandle.NONE -> {}
                        }

                        val updatedRect = RectF(newLeft, newTop, newRight, newBottom)
                        rect = updatedRect
                        currentOnCropRectChanged(updatedRect)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val containerWidth = size.width
            val containerHeight = size.height

            if (containerWidth <= 0 || containerHeight <= 0 || imageWidth <= 0 || imageHeight <= 0) return@Canvas

            val imgAspect = imageWidth.toFloat() / imageHeight.toFloat()
            val containerAspect = containerWidth / containerHeight

            val displayWidth: Float
            val displayHeight: Float
            val displayLeft: Float
            val displayTop: Float

            if (imgAspect > containerAspect) {
                displayWidth = containerWidth
                displayHeight = containerWidth / imgAspect
                displayLeft = 0f
                displayTop = (containerHeight - displayHeight) / 2f
            } else {
                displayHeight = containerHeight
                displayWidth = containerHeight * imgAspect
                displayTop = 0f
                displayLeft = (containerWidth - displayWidth) / 2f
            }

            val leftPx = displayLeft + rect.left * displayWidth
            val topPx = displayTop + rect.top * displayHeight
            val rightPx = displayLeft + rect.right * displayWidth
            val bottomPx = displayTop + rect.bottom * displayHeight
            val rectWidth = rightPx - leftPx
            val rectHeight = bottomPx - topPx

            // 1. Dim background outside crop box
            // Top dim
            drawRect(
                color = Color.Black.copy(alpha = 0.6f),
                topLeft = Offset(0f, 0f),
                size = Size(containerWidth, topPx.coerceAtLeast(0f))
            )
            // Bottom dim
            drawRect(
                color = Color.Black.copy(alpha = 0.6f),
                topLeft = Offset(0f, bottomPx),
                size = Size(containerWidth, (containerHeight - bottomPx).coerceAtLeast(0f))
            )
            // Left dim
            drawRect(
                color = Color.Black.copy(alpha = 0.6f),
                topLeft = Offset(0f, topPx),
                size = Size(leftPx.coerceAtLeast(0f), rectHeight)
            )
            // Right dim
            drawRect(
                color = Color.Black.copy(alpha = 0.6f),
                topLeft = Offset(rightPx, topPx),
                size = Size((containerWidth - rightPx).coerceAtLeast(0f), rectHeight)
            )

            // Outer paper crop box border
            drawRect(
                color = BentoAccentIndigo,
                topLeft = Offset(leftPx, topPx),
                size = Size(rectWidth, rectHeight),
                style = Stroke(width = 4f)
            )

            // Grid lines (rule of thirds)
            val strokeDash = PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)

            // Horizontal grid
            drawLine(
                color = Color.White.copy(alpha = 0.8f),
                start = Offset(leftPx, topPx + rectHeight / 3),
                end = Offset(rightPx, topPx + rectHeight / 3),
                strokeWidth = 2f,
                pathEffect = strokeDash
            )
            drawLine(
                color = Color.White.copy(alpha = 0.8f),
                start = Offset(leftPx, topPx + (rectHeight * 2) / 3),
                end = Offset(rightPx, topPx + (rectHeight * 2) / 3),
                strokeWidth = 2f,
                pathEffect = strokeDash
            )

            // Vertical grid
            drawLine(
                color = Color.White.copy(alpha = 0.8f),
                start = Offset(leftPx + rectWidth / 3, topPx),
                end = Offset(leftPx + rectWidth / 3, bottomPx),
                strokeWidth = 2f,
                pathEffect = strokeDash
            )
            drawLine(
                color = Color.White.copy(alpha = 0.8f),
                start = Offset(leftPx + (rectWidth * 2) / 3, topPx),
                end = Offset(leftPx + (rectWidth * 2) / 3, bottomPx),
                strokeWidth = 2f,
                pathEffect = strokeDash
            )

            // 4 Corner Handles
            val handleRadius = 26f
            val corners = listOf(
                Offset(leftPx, topPx),
                Offset(rightPx, topPx),
                Offset(rightPx, bottomPx),
                Offset(leftPx, bottomPx)
            )

            corners.forEach { corner ->
                drawCircle(
                    color = Color.White,
                    radius = handleRadius,
                    center = corner
                )
                drawCircle(
                    color = BentoAccentIndigo,
                    radius = handleRadius - 6f,
                    center = corner
                )
            }

            // 4 Edge Handles (Middle pills/bars for easy side dragging)
            val pillWidth = 32f
            val pillHeight = 12f
            val cornerRadius = CornerRadius(6f, 6f)

            // Top edge pill
            drawRoundRect(
                color = Color.White,
                topLeft = Offset((leftPx + rightPx) / 2f - pillWidth / 2f, topPx - pillHeight / 2f),
                size = Size(pillWidth, pillHeight),
                cornerRadius = cornerRadius
            )
            drawRoundRect(
                color = BentoAccentIndigo,
                topLeft = Offset((leftPx + rightPx) / 2f - (pillWidth - 6f) / 2f, topPx - (pillHeight - 4f) / 2f),
                size = Size(pillWidth - 6f, pillHeight - 4f),
                cornerRadius = cornerRadius
            )

            // Bottom edge pill
            drawRoundRect(
                color = Color.White,
                topLeft = Offset((leftPx + rightPx) / 2f - pillWidth / 2f, bottomPx - pillHeight / 2f),
                size = Size(pillWidth, pillHeight),
                cornerRadius = cornerRadius
            )
            drawRoundRect(
                color = BentoAccentIndigo,
                topLeft = Offset((leftPx + rightPx) / 2f - (pillWidth - 6f) / 2f, bottomPx - (pillHeight - 4f) / 2f),
                size = Size(pillWidth - 6f, pillHeight - 4f),
                cornerRadius = cornerRadius
            )

            // Left edge pill
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(leftPx - pillHeight / 2f, (topPx + bottomPx) / 2f - pillWidth / 2f),
                size = Size(pillHeight, pillWidth),
                cornerRadius = cornerRadius
            )
            drawRoundRect(
                color = BentoAccentIndigo,
                topLeft = Offset(leftPx - (pillHeight - 4f) / 2f, (topPx + bottomPx) / 2f - (pillWidth - 6f) / 2f),
                size = Size(pillHeight - 4f, pillWidth - 6f),
                cornerRadius = cornerRadius
            )

            // Right edge pill
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(rightPx - pillHeight / 2f, (topPx + bottomPx) / 2f - pillWidth / 2f),
                size = Size(pillHeight, pillWidth),
                cornerRadius = cornerRadius
            )
            drawRoundRect(
                color = BentoAccentIndigo,
                topLeft = Offset(rightPx - (pillHeight - 4f) / 2f, (topPx + bottomPx) / 2f - (pillWidth - 6f) / 2f),
                size = Size(pillHeight - 4f, pillWidth - 6f),
                cornerRadius = cornerRadius
            )
        }
    }
}

