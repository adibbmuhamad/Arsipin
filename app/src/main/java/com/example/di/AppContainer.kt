package com.example.di

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.DocumentRepositoryImpl
import com.example.domain.repository.DocumentRepository
import com.example.domain.usecase.ImageProcessingUseCase
import com.example.domain.usecase.PdfGeneratorUseCase

class AppContainer(private val context: Context) {

    private val database by lazy {
        AppDatabase.getInstance(context)
    }

    private val settingsDataStore by lazy {
        SettingsDataStore(context)
    }

    val documentRepository: DocumentRepository by lazy {
        DocumentRepositoryImpl(
            documentDao = database.documentDao(),
            settingsDataStore = settingsDataStore
        )
    }

    val pdfGeneratorUseCase by lazy {
        PdfGeneratorUseCase(context)
    }

    val imageProcessingUseCase by lazy {
        ImageProcessingUseCase(context)
    }
}
