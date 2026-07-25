package com.example.ui.screen.detail

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Document
import com.example.domain.model.PaperSize
import com.example.domain.repository.DocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DocumentDetailUiState(
    val document: Document? = null,
    val pdfPagesBitmaps: List<Bitmap> = emptyList(),
    val paperSize: PaperSize = PaperSize.A4,
    val detectedPaperSizeName: String = "A4",
    val isLoading: Boolean = true,
    val isDeleted: Boolean = false,
    val errorMessage: String? = null
)

class DocumentDetailViewModel(
    private val repository: DocumentRepository,
    private val docId: Long,
    private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(DocumentDetailUiState())
    val uiState: StateFlow<DocumentDetailUiState> = _uiState.asStateFlow()

    init {
        observeSettings()
        loadDocument()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            repository.settings.collect { settings ->
                _uiState.update { currentState ->
                    if (currentState.pdfPagesBitmaps.isEmpty()) {
                        currentState.copy(
                            paperSize = settings.paperSize,
                            detectedPaperSizeName = settings.paperSize.name
                        )
                    } else {
                        currentState
                    }
                }
            }
        }
    }

    fun loadDocument() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val doc = repository.getDocumentById(docId)
            if (doc != null) {
                _uiState.update { it.copy(document = doc, isLoading = false) }
                renderPdfPages(doc.filePath)
            } else {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Dokumen tidak ditemukan") }
            }
        }
    }

    private fun renderPdfPages(filePath: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(filePath)
            if (!file.exists()) return@launch

            try {
                val fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val pdfRenderer = PdfRenderer(fileDescriptor)
                val pageCount = pdfRenderer.pageCount

                var detectedPaperSize = PaperSize.A4
                var detectedName = "A4"

                val bitmaps = mutableListOf<Bitmap>()
                for (i in 0 until pageCount.coerceAtMost(50)) { // render up to 50 pages for interactive preview
                    val page = pdfRenderer.openPage(i)

                    if (i == 0) {
                        val width = page.width
                        val height = page.height

                        val matchedSize = PaperSize.entries.find { size ->
                            (Math.abs(size.widthPt - width) <= 25 && Math.abs(size.heightPt - height) <= 25) ||
                            (Math.abs(size.widthPt - height) <= 25 && Math.abs(size.heightPt - width) <= 25)
                        }

                        if (matchedSize != null) {
                            detectedPaperSize = matchedSize
                            detectedName = matchedSize.name
                        } else {
                            detectedName = "${width}x${height} pt"
                        }
                    }

                    val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bitmap)
                    page.close()
                }

                pdfRenderer.close()
                fileDescriptor.close()

                withContext(Dispatchers.Main) {
                    _uiState.update { 
                        it.copy(
                            pdfPagesBitmaps = bitmaps,
                            paperSize = detectedPaperSize,
                            detectedPaperSizeName = detectedName
                        ) 
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun renameDocument(newName: String) {
        viewModelScope.launch {
            if (repository.renameDocument(docId, newName)) {
                loadDocument()
            }
        }
    }

    fun deleteDocument(onDeleted: () -> Unit) {
        val currentDoc = _uiState.value.document ?: return
        viewModelScope.launch {
            if (repository.deleteDocument(currentDoc)) {
                _uiState.update { it.copy(isDeleted = true) }
                onDeleted()
            }
        }
    }

    class Factory(
        private val repository: DocumentRepository,
        private val docId: Long,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DocumentDetailViewModel(repository, docId, context) as T
        }
    }
}
