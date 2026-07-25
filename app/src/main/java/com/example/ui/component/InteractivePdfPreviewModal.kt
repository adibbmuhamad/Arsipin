package com.example.ui.component

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.example.domain.model.PaperSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ui.theme.BentoAccentIndigo
import com.example.ui.theme.BentoCardBorderLight
import com.example.ui.theme.BentoPrimaryDark
import com.example.ui.theme.BentoSoftIndigo
import kotlinx.coroutines.launch

sealed class PagePreviewSource {
    data class FilePaths(val paths: List<String>) : PagePreviewSource()
    data class Bitmaps(val bitmapList: List<Bitmap>) : PagePreviewSource()
}

@Composable
fun InteractivePdfPreviewModal(
    title: String,
    pageSource: PagePreviewSource,
    initialPageIndex: Int = 0,
    paperSizeInfo: String = "A4 Standard",
    paperSize: PaperSize = PaperSize.A4,
    pdfQualityInfo: String = "High Resolution",
    onDismiss: () -> Unit,
    onRotatePage: ((pageIndex: Int, degreesDelta: Float) -> Unit)? = null,
    onShareClick: (() -> Unit)? = null,
    onOpenExternalClick: (() -> Unit)? = null
) {
    val pageCount = when (pageSource) {
        is PagePreviewSource.FilePaths -> pageSource.paths.size
        is PagePreviewSource.Bitmaps -> pageSource.bitmapList.size
    }

    if (pageCount == 0) return

    val initialIndex = initialPageIndex.coerceIn(0, pageCount - 1)
    val pagerState = rememberPagerState(initialPage = initialIndex) { pageCount }
    val scope = rememberCoroutineScope()

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var pageRotations by remember { androidx.compose.runtime.mutableStateOf(mapOf<Int, Float>()) }

    fun rotateCurrentPage(delta: Float) {
        val currentPage = pagerState.currentPage
        val currentAngle = pageRotations[currentPage] ?: 0f
        var newAngle = (currentAngle + delta) % 360f
        if (newAngle < 0f) newAngle += 360f
        pageRotations = pageRotations + (currentPage to newAngle)
        onRotatePage?.invoke(currentPage, delta)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BentoPrimaryDark.copy(alpha = 0.95f))
                .testTag("interactive_pdf_preview_modal")
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BentoSoftIndigo,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = null,
                                    tint = BentoAccentIndigo,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = title.ifBlank { "Prinjau Dokumen PDF" },
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                text = "Halaman ${pagerState.currentPage + 1} dari $pageCount • $paperSizeInfo ($pdfQualityInfo)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onShareClick != null) {
                            IconButton(
                                onClick = onShareClick,
                                modifier = Modifier.testTag("modal_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Bagikan",
                                    tint = Color.White
                                )
                            }
                        }

                        if (onOpenExternalClick != null) {
                            IconButton(
                                onClick = onOpenExternalClick,
                                modifier = Modifier.testTag("modal_open_external_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Buka External",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_preview_modal_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Prinjau",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Main Interactive PDF Pager View
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) { pageIndex ->
                        val localRotation = pageRotations[pageIndex] ?: 0f
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    rotationZ = localRotation,
                                    scaleX = zoomScale,
                                    scaleY = zoomScale
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            val paperRatio = paperSize.widthPt.toFloat() / paperSize.heightPt.toFloat()
                            Card(
                                modifier = Modifier
                                    .fillMaxHeight(0.90f)
                                    .aspectRatio(paperRatio)
                                    .clip(RoundedCornerShape(14.dp)),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                                border = BorderStroke(1.dp, BentoCardBorderLight)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    when (pageSource) {
                                        is PagePreviewSource.FilePaths -> {
                                            AsyncImage(
                                                model = pageSource.paths[pageIndex],
                                                contentDescription = "PDF Halaman ${pageIndex + 1}",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.White)
                                            )
                                        }
                                        is PagePreviewSource.Bitmaps -> {
                                            val bmp = pageSource.bitmapList[pageIndex]
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "PDF Halaman ${pageIndex + 1}",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.White)
                                            )
                                        }
                                    }

                                    // Page Number & Rotation Watermark Badge
                                    Surface(
                                        shape = RoundedCornerShape(bottomEnd = 12.dp),
                                        color = BentoPrimaryDark.copy(alpha = 0.85f),
                                        modifier = Modifier.align(Alignment.TopStart)
                                    ) {
                                        val rotationText = if (localRotation != 0f) " • Rotasi ${localRotation.toInt()}°" else ""
                                        Text(
                                            text = "${paperSize.name} • Hal ${pageIndex + 1}$rotationText",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating Controls Overlay (Rotation & Zoom)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Black.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            // Rotation controls
                            IconButton(
                                onClick = { rotateCurrentPage(-90f) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("modal_rotate_left_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RotateLeft,
                                    contentDescription = "Putar Kiri Kertas (-90°)",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { rotateCurrentPage(90f) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("modal_rotate_right_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RotateRight,
                                    contentDescription = "Putar Kanan Kertas (+90°)",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            val activeAngle = (pageRotations[pagerState.currentPage] ?: 0f).toInt()
                            if (activeAngle != 0) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = BentoAccentIndigo
                                ) {
                                    Text(
                                        text = "${activeAngle}°",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .height(20.dp)
                                    .width(1.dp)
                                    .padding(horizontal = 2.dp)
                                    .background(Color.White.copy(alpha = 0.3f))
                            )

                            // Zoom controls
                            IconButton(
                                onClick = { zoomScale = (zoomScale - 0.25f).coerceAtLeast(0.75f) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomOut,
                                    contentDescription = "Zoom Out",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Text(
                                text = "${(zoomScale * 100).toInt()}%",
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            IconButton(
                                onClick = { zoomScale = (zoomScale + 0.25f).coerceAtMost(2.5f) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = "Zoom In",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = { zoomScale = 1f },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FitScreen,
                                    contentDescription = "Reset Zoom",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom Page Strip Thumbnail Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .padding(vertical = 10.dp)
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(
                            items = when (pageSource) {
                                is PagePreviewSource.FilePaths -> pageSource.paths
                                is PagePreviewSource.Bitmaps -> pageSource.bitmapList
                            }
                        ) { index, item ->
                            val isSelected = index == pagerState.currentPage

                            Card(
                                modifier = Modifier
                                    .size(54.dp, 72.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) BentoAccentIndigo else Color.White.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        scope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                    },
                                colors = CardDefaults.cardColors(containerColor = Color.DarkGray)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (item is String) {
                                        AsyncImage(
                                            model = item,
                                            contentDescription = "Hal ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else if (item is Bitmap) {
                                        Image(
                                            bitmap = item.asImageBitmap(),
                                            contentDescription = "Hal ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    Surface(
                                        color = if (isSelected) BentoAccentIndigo else Color.Black.copy(alpha = 0.7f),
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
