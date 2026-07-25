package com.example.ui.screen.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AppSettings
import com.example.domain.model.PaperSize
import com.example.domain.model.PdfQuality
import com.example.domain.repository.DocumentRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: DocumentRepository) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDarkMode(enabled)
        }
    }

    fun setPdfQuality(quality: PdfQuality) {
        viewModelScope.launch {
            repository.setPdfQuality(quality)
        }
    }

    fun setPaperSize(size: PaperSize) {
        viewModelScope.launch {
            repository.setPaperSize(size)
        }
    }

    fun setAutoEdgeDetect(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoEdgeDetect(enabled)
        }
    }

    fun setCustomFolderPath(path: String) {
        viewModelScope.launch {
            repository.setCustomFolderPath(path)
        }
    }

    class Factory(private val repository: DocumentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository) as T
        }
    }
}
