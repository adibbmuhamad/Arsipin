package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.Document

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dateCreated: Long,
    val pageCount: Int,
    val fileSize: Long,
    val filePath: String,
    val thumbnailPath: String
) {
    fun toDomainModel(): Document {
        return Document(
            id = id,
            name = name,
            dateCreated = dateCreated,
            pageCount = pageCount,
            fileSize = fileSize,
            filePath = filePath,
            thumbnailPath = thumbnailPath
        )
    }

    companion object {
        fun fromDomainModel(document: Document): DocumentEntity {
            return DocumentEntity(
                id = document.id,
                name = document.name,
                dateCreated = document.dateCreated,
                pageCount = document.pageCount,
                fileSize = document.fileSize,
                filePath = document.filePath,
                thumbnailPath = document.thumbnailPath
            )
        }
    }
}
