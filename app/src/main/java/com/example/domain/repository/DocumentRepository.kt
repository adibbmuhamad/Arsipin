package com.example.domain.repository

import com.example.domain.model.AppSettings
import com.example.domain.model.Document
import com.example.domain.model.PaperSize
import com.example.domain.model.PdfQuality
import kotlinx.coroutines.flow.Flow

interface DocumentRepository {
    fun getAllDocuments(): Flow<List<Document>>
    fun searchDocuments(query: String): Flow<List<Document>>
    suspend fun getDocumentById(id: Long): Document?
    suspend fun insertDocument(document: Document): Long
    suspend fun updateDocument(document: Document)
    suspend fun deleteDocument(document: Document): Boolean
    suspend fun renameDocument(id: Long, newName: String): Boolean

    val settings: Flow<AppSettings>
    suspend fun setDarkMode(enabled: Boolean)
    suspend fun setPdfQuality(quality: PdfQuality)
    suspend fun setPaperSize(size: PaperSize)
    suspend fun setAutoEdgeDetect(enabled: Boolean)
    suspend fun setCustomFolderPath(path: String)
}
