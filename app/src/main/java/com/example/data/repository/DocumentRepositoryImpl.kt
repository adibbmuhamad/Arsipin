package com.example.data.repository

import com.example.data.local.DocumentDao
import com.example.data.local.DocumentEntity
import com.example.data.local.SettingsDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.Document
import com.example.domain.model.PaperSize
import com.example.domain.model.PdfQuality
import com.example.domain.repository.DocumentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

class DocumentRepositoryImpl(
    private val documentDao: DocumentDao,
    private val settingsDataStore: SettingsDataStore
) : DocumentRepository {

    override fun getAllDocuments(): Flow<List<Document>> {
        return documentDao.getAllDocuments().map { list ->
            list.map { it.toDomainModel() }
        }
    }

    override fun searchDocuments(query: String): Flow<List<Document>> {
        return documentDao.searchDocuments(query).map { list ->
            list.map { it.toDomainModel() }
        }
    }

    override suspend fun getDocumentById(id: Long): Document? {
        return documentDao.getDocumentById(id)?.toDomainModel()
    }

    override suspend fun insertDocument(document: Document): Long {
        return documentDao.insertDocument(DocumentEntity.fromDomainModel(document))
    }

    override suspend fun updateDocument(document: Document) {
        documentDao.updateDocument(DocumentEntity.fromDomainModel(document))
    }

    override suspend fun deleteDocument(document: Document): Boolean {
        return try {
            // Delete PDF file
            val pdfFile = File(document.filePath)
            if (pdfFile.exists()) {
                pdfFile.delete()
            }
            // Delete thumbnail file
            val thumbFile = File(document.thumbnailPath)
            if (thumbFile.exists()) {
                thumbFile.delete()
            }
            // Delete DB record
            documentDao.deleteDocumentById(document.id)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    override suspend fun renameDocument(id: Long, newName: String): Boolean {
        val existing = documentDao.getDocumentById(id) ?: return false
        val cleanName = if (newName.endsWith(".pdf", ignoreCase = true)) {
            newName.dropLast(4)
        } else newName

        val updated = existing.copy(name = cleanName)
        documentDao.updateDocument(updated)
        return true
    }

    override val settings: Flow<AppSettings> = settingsDataStore.settingsFlow

    override suspend fun setDarkMode(enabled: Boolean) {
        settingsDataStore.setDarkMode(enabled)
    }

    override suspend fun setPdfQuality(quality: PdfQuality) {
        settingsDataStore.setPdfQuality(quality)
    }

    override suspend fun setPaperSize(size: PaperSize) {
        settingsDataStore.setPaperSize(size)
    }

    override suspend fun setAutoEdgeDetect(enabled: Boolean) {
        settingsDataStore.setAutoEdgeDetect(enabled)
    }

    override suspend fun setCustomFolderPath(path: String) {
        settingsDataStore.setCustomFolderPath(path)
    }
}
