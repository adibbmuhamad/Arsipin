package com.example.ui.screen.crop

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.domain.model.ImageFilter
import com.example.ui.component.CropOverlay
import com.example.ui.component.FilterChipGroup
import com.example.ui.screen.scan.ScanViewModel
import com.example.util.ImageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class CropAspectPreset(val displayName: String, val ratio: Float?) {
    FULL("Penuh (100%)", -1f),
    FREE("Bebas", null),
    A4("A4 (1:1.41)", 595f / 842f),
    LETTER("Letter", 612f / 792f),
    LEGAL("Legal", 612f / 1008f),
    ID_CARD("KTP / ID", 85.6f / 53.9f)
}

fun computeCenteredCropRectForPreset(
    preset: CropAspectPreset,
    imageWidth: Int,
    imageHeight: Int
): RectF {
    if (preset == CropAspectPreset.FULL) {
        return RectF(0f, 0f, 1f, 1f)
    }
    val targetRatio = preset.ratio
    if (targetRatio == null || targetRatio <= 0f || imageWidth <= 0 || imageHeight <= 0) {
        return RectF(0f, 0f, 1f, 1f)
    }

    val imgRatio = imageWidth.toFloat() / imageHeight.toFloat()
    val normalizedTargetRatio = targetRatio / imgRatio

    val normWidth: Float
    val normHeight: Float

    if (normalizedTargetRatio <= 1f) {
        normHeight = 0.95f
        normWidth = (normHeight * normalizedTargetRatio).coerceIn(0.1f, 1.0f)
    } else {
        normWidth = 0.95f
        normHeight = (normWidth / normalizedTargetRatio).coerceIn(0.1f, 1.0f)
    }

    val left = (1f - normWidth) / 2f
    val top = (1f - normHeight) / 2f
    return RectF(left, top, left + normWidth, top + normHeight)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropEditScreen(
    viewModel: ScanViewModel,
    pageIndex: Int,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val page = uiState.pages.getOrNull(pageIndex)

    if (page == null) {
        onNavigateBack()
        return
    }

    var rotation by remember(page) { mutableFloatStateOf(page.rotationDegrees) }
    var cropRect by remember(page) {
        mutableStateOf(page.cropRect ?: ImageUtils.detectAutoEdgeRectFromFile(page.originalImagePath))
    }
    var brightness by remember(page) { mutableFloatStateOf(page.brightness) }
    var contrast by remember(page) { mutableFloatStateOf(page.contrast) }
    var selectedFilter by remember(page) { mutableStateOf(page.filter) }
    var selectedAspectPreset by remember { mutableStateOf(CropAspectPreset.FREE) }

    var showAdjustControls by remember { mutableStateOf(false) }

    var originalBitmap by remember(page.originalImagePath) { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isPreviewRendering by remember { mutableStateOf(false) }

    // Async load base bitmap
    LaunchedEffect(page.originalImagePath) {
        withContext(Dispatchers.IO) {
            originalBitmap = ImageUtils.loadBitmapFromFile(page.originalImagePath, maxDimension = 1200)
        }
    }

    // Automatically recalculate live preview bitmap whenever transformations change
    LaunchedEffect(originalBitmap, rotation, brightness, contrast, selectedFilter) {
        val base = originalBitmap ?: return@LaunchedEffect
        isPreviewRendering = true
        withContext(Dispatchers.Default) {
            val transformed = ImageUtils.applyImageTransformations(
                sourceBitmap = base,
                rotationDegrees = rotation,
                cropRect = null,
                brightness = brightness,
                contrast = contrast,
                filter = selectedFilter
            )
            previewBitmap = transformed
            isPreviewRendering = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Edit Halaman ${pageIndex + 1} dari ${uiState.pages.size}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("crop_back_button")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.removePageAt(pageIndex)
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("delete_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Hapus Halaman",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }

                    IconButton(
                        onClick = {
                            viewModel.updatePageTransformations(
                                pageIndex = pageIndex,
                                rotationDegrees = rotation,
                                cropRect = cropRect,
                                brightness = brightness,
                                contrast = contrast,
                                filter = selectedFilter
                            )
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("crop_save_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Simpan Edit",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black)
        ) {
            // Main Image Canvas with Live Transformed Preview & Crop Overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.DarkGray),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap!!.asImageBitmap(),
                        contentDescription = "Live Preview Page",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = page.originalImagePath,
                        contentDescription = "Original Page",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                val activeImgWidth = originalBitmap?.width ?: 1000
                val activeImgHeight = originalBitmap?.height ?: 1414

                val activeRatio = if (selectedAspectPreset.ratio != null && selectedAspectPreset.ratio!! > 0f) {
                    selectedAspectPreset.ratio
                } else null

                CropOverlay(
                    cropRect = cropRect,
                    imageWidth = activeImgWidth,
                    imageHeight = activeImgHeight,
                    targetAspectRatio = activeRatio,
                    onCropRectChanged = { cropRect = it },
                    modifier = Modifier.fillMaxSize()
                )

                // Quick Full-Image Crop Button
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clickable {
                            selectedAspectPreset = CropAspectPreset.FULL
                            cropRect = RectF(0f, 0f, 1f, 1f)
                        }
                        .testTag("crop_full_image_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fullscreen,
                            contentDescription = "Crop Gambar Penuh",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Full Gambar (100%)",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (uiState.isProcessing || isPreviewRendering) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Memproses Gambar...", color = Color.White)
                        }
                    }
                }
            }

            // Bottom Editing Toolbar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(bottom = 16.dp)
            ) {
                // Paper Size Aspect Ratio Chips Row
                Column(modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    Text(
                        text = "Rasio Ukuran Kertas Crop:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(CropAspectPreset.entries) { preset ->
                            val isSelected = selectedAspectPreset == preset
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedAspectPreset = preset
                                    val bmpWidth = originalBitmap?.width ?: 1000
                                    val bmpHeight = originalBitmap?.height ?: 1414
                                    cropRect = computeCenteredCropRectForPreset(preset, bmpWidth, bmpHeight)
                                },
                                label = {
                                    Text(
                                        text = preset.displayName,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.testTag("crop_preset_${preset.name.lowercase()}")
                            )
                        }
                    }
                }

                // Filter Selection Chips
                FilterChipGroup(
                    selectedFilter = selectedFilter,
                    onFilterSelected = { selectedFilter = it }
                )

                // Brightness & Contrast Sliders Panel (if toggled)
                if (showAdjustControls) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Kecerahan:",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(80.dp)
                            )
                            Slider(
                                value = brightness,
                                onValueChange = { brightness = it },
                                valueRange = -100f..100f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Kontras:",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(80.dp)
                            )
                            Slider(
                                value = contrast,
                                onValueChange = { contrast = it },
                                valueRange = 0.5f..2.0f,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }

                // Primary Quick Actions Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Rotate Left
                    IconButton(
                        onClick = { rotation = (rotation - 90f) % 360f },
                        modifier = Modifier.testTag("rotate_left_button")
                    ) {
                        Icon(Icons.Default.RotateLeft, contentDescription = "Putar Kiri")
                    }

                    // Rotate Right
                    IconButton(
                        onClick = { rotation = (rotation + 90f) % 360f },
                        modifier = Modifier.testTag("rotate_right_button")
                    ) {
                        Icon(Icons.Default.RotateRight, contentDescription = "Putar Kanan")
                    }

                    // Auto-Crop / Auto-Detect Reset
                    IconButton(
                        onClick = { cropRect = ImageUtils.detectAutoEdgeRectFromFile(page.originalImagePath) },
                        modifier = Modifier.testTag("auto_crop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Deteksi Tepi Otomatis",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Adjust Sliders Toggle
                    IconButton(
                        onClick = { showAdjustControls = !showAdjustControls },
                        modifier = Modifier.testTag("adjust_controls_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Pengaturan Lanjutan",
                            tint = if (showAdjustControls) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Apply Button
                Button(
                    onClick = {
                        viewModel.updatePageTransformations(
                            pageIndex = pageIndex,
                            rotationDegrees = rotation,
                            cropRect = cropRect,
                            brightness = brightness,
                            contrast = contrast,
                            filter = selectedFilter
                        )
                        onNavigateBack()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 4.dp)
                        .testTag("apply_changes_button")
                ) {
                    Text("Terapkan Perubahan")
                }
            }
        }
    }
}
