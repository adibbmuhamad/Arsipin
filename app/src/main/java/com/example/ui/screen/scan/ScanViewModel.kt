package com.example.ui.screen.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.ScannedPage
import com.example.domain.model.Document
import com.example.domain.model.ImageFilter
import com.example.domain.model.PaperSize
import com.example.domain.model.PdfQuality
import com.example.domain.repository.DocumentRepository
import com.example.domain.usecase.ImageProcessingUseCase
import com.example.domain.usecase.PdfGeneratorUseCase
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ScanUiState(
    val pages: List<ScannedPage> = emptyList(),
    val documentTitle: String = DateUtils.generateDefaultDocName(),
    val activePageIndex: Int = 0,
    val isProcessing: Boolean = false,
    val generatedDocument: Document? = null,
    val errorMessage: String? = null,
    val editingDocumentId: Long? = null
)

class ScanViewModel(
    private val repository: DocumentRepository,
    private val pdfGeneratorUseCase: PdfGeneratorUseCase,
    private val imageProcessingUseCase: ImageProcessingUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    fun loadDocumentForEditing(docId: Long, context: Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
            val doc = repository.getDocumentById(docId)
            if (doc == null) {
                _uiState.update { it.copy(isProcessing = false, errorMessage = "Dokumen tidak ditemukan") }
                return@launch
            }

            withContext(Dispatchers.IO) {
                try {
                    val pdfFile = File(doc.filePath)
                    if (!pdfFile.exists()) {
                        withContext(Dispatchers.Main) {
                            _uiState.update { it.copy(isProcessing = false, errorMessage = "File PDF tidak ditemukan") }
                        }
                        return@withContext
                    }

                    val fileDescriptor = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                    val pdfRenderer = PdfRenderer(fileDescriptor)
                    val pageCount = pdfRenderer.pageCount

                    val loadedPages = mutableListOf<ScannedPage>()
                    val cacheDir = File(context.cacheDir, "edit_doc_${doc.id}_${System.currentTimeMillis()}").apply { mkdirs() }

                    for (i in 0 until pageCount) {
                        val page = pdfRenderer.openPage(i)
                        val renderWidth = (page.width * 2f).toInt()
                        val renderHeight = (page.height * 2f).toInt()
                        val bitmap = Bitmap.createBitmap(renderWidth, renderHeight, Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()

                        val tempFile = File(cacheDir, "page_${i + 1}.jpg")
                        FileOutputStream(tempFile).use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                        }
                        bitmap.recycle()

                        loadedPages.add(
                            ScannedPage(
                                pageNumber = i + 1,
                                originalImagePath = tempFile.absolutePath,
                                processedImagePath = tempFile.absolutePath
                            )
                        )
                    }

                    pdfRenderer.close()
                    fileDescriptor.close()

                    withContext(Dispatchers.Main) {
                        _uiState.update {
                            it.copy(
                                pages = loadedPages,
                                documentTitle = doc.name,
                                activePageIndex = 0,
                                isProcessing = false,
                                editingDocumentId = doc.id
                            )
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    withContext(Dispatchers.Main) {
                        _uiState.update { it.copy(isProcessing = false, errorMessage = "Gagal memuat PDF: ${e.message}") }
                    }
                }
            }
        }
    }

    fun addPage(imagePath: String) {
        val newPageNumber = _uiState.value.pages.size + 1
        val newPage = ScannedPage(
            pageNumber = newPageNumber,
            originalImagePath = imagePath,
            processedImagePath = imagePath
        )
        _uiState.update { state ->
            val updatedList = state.pages + newPage
            state.copy(
                pages = updatedList,
                activePageIndex = updatedList.size - 1
            )
        }
        processPageAtIndex(newPageNumber - 1)
    }

    fun addPages(imagePaths: List<String>) {
        imagePaths.forEach { addPage(it) }
    }

    fun removePageAt(index: Int) {
        _uiState.update { state ->
            val updated = state.pages.toMutableList().apply {
                if (index in indices) removeAt(index)
            }.mapIndexed { idx, page -> page.copy(pageNumber = idx + 1) }

            val newActiveIndex = if (updated.isEmpty()) 0 else (state.activePageIndex).coerceIn(0, updated.size - 1)
            state.copy(
                pages = updated,
                activePageIndex = newActiveIndex
            )
        }
    }

    fun setActivePageIndex(index: Int) {
        _uiState.update { it.copy(activePageIndex = index) }
    }

    fun setDocumentTitle(title: String) {
        _uiState.update { it.copy(documentTitle = title) }
    }

    fun updatePageTransformations(
        pageIndex: Int,
        rotationDegrees: Float,
        cropRect: RectF?,
        brightness: Float,
        contrast: Float,
        filter: ImageFilter
    ) {
        val page = _uiState.value.pages.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true) }
            val processed = imageProcessingUseCase.processPage(
                page = page,
                rotationDegrees = rotationDegrees,
                cropRect = cropRect,
                brightness = brightness,
                contrast = contrast,
                filter = filter
            )

            _uiState.update { state ->
                val updatedPages = state.pages.toMutableList()
                if (pageIndex in updatedPages.indices) {
                    updatedPages[pageIndex] = processed
                }
                state.copy(pages = updatedPages, isProcessing = false)
            }
        }
    }

    fun rotatePage(pageIndex: Int, degreesDelta: Float = 90f) {
        val page = _uiState.value.pages.getOrNull(pageIndex) ?: return
        var newRotation = (page.rotationDegrees + degreesDelta) % 360f
        if (newRotation < 0f) newRotation += 360f
        updatePageTransformations(
            pageIndex = pageIndex,
            rotationDegrees = newRotation,
            cropRect = page.cropRect,
            brightness = page.brightness,
            contrast = page.contrast,
            filter = page.filter
        )
    }

    fun processPageAtIndex(pageIndex: Int) {
        val page = _uiState.value.pages.getOrNull(pageIndex) ?: return
        viewModelScope.launch {
            val processed = imageProcessingUseCase.processPage(page)
            _uiState.update { state ->
                val updatedPages = state.pages.toMutableList()
                if (pageIndex in updatedPages.indices) {
                    updatedPages[pageIndex] = processed
                }
                state.copy(pages = updatedPages)
            }
        }
    }

    fun generatePdfAndSave(
        paperSize: PaperSize = PaperSize.A4,
        quality: PdfQuality = PdfQuality.MEDIUM,
        onSuccess: (Long) -> Unit
    ) {
        val currentState = _uiState.value
        if (currentState.pages.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
            val currentSettings = repository.settings.first()
            val result = pdfGeneratorUseCase.generatePdf(
                docName = currentState.documentTitle,
                pages = currentState.pages,
                paperSize = paperSize,
                quality = quality,
                customFolderPath = currentSettings.customFolderPath
            )

            result.onSuccess { doc ->
                val editingId = currentState.editingDocumentId
                val finalId: Long
                if (editingId != null) {
                    val oldDoc = repository.getDocumentById(editingId)
                    if (oldDoc != null && oldDoc.filePath != doc.filePath) {
                        try { File(oldDoc.filePath).delete() } catch (_: Exception) {}
                        try { File(oldDoc.thumbnailPath).delete() } catch (_: Exception) {}
                    }
                    val updatedDoc = doc.copy(id = editingId, dateCreated = oldDoc?.dateCreated ?: doc.dateCreated)
                    repository.updateDocument(updatedDoc)
                    finalId = editingId
                    _uiState.update { it.copy(isProcessing = false, generatedDocument = updatedDoc) }
                } else {
                    val newId = repository.insertDocument(doc)
                    finalId = newId
                    _uiState.update { it.copy(isProcessing = false, generatedDocument = doc.copy(id = newId)) }
                }
                onSuccess(finalId)
            }.onFailure { err ->
                _uiState.update { it.copy(isProcessing = false, errorMessage = err.message ?: "Gagal membuat PDF") }
            }
        }
    }

    fun resetState() {
        _uiState.value = ScanUiState()
    }

    class Factory(
        private val repository: DocumentRepository,
        private val pdfGeneratorUseCase: PdfGeneratorUseCase,
        private val imageProcessingUseCase: ImageProcessingUseCase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ScanViewModel(repository, pdfGeneratorUseCase, imageProcessingUseCase) as T
        }
    }
}
