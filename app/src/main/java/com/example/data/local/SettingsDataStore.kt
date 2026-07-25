package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.PaperSize
import com.example.domain.model.PdfQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "docscan_settings")

class SettingsDataStore(private val context: Context) {

    private object PreferenceKeys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val PDF_QUALITY = stringPreferencesKey("pdf_quality")
        val PAPER_SIZE = stringPreferencesKey("paper_size")
        val AUTO_EDGE_DETECT = booleanPreferencesKey("auto_edge_detect")
        val CUSTOM_FOLDER_PATH = stringPreferencesKey("custom_folder_path")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { preferences ->
        val isDarkMode = preferences[PreferenceKeys.DARK_MODE] ?: false
        val qualityName = preferences[PreferenceKeys.PDF_QUALITY] ?: PdfQuality.MEDIUM.name
        val paperName = preferences[PreferenceKeys.PAPER_SIZE] ?: PaperSize.A4.name
        val autoEdge = preferences[PreferenceKeys.AUTO_EDGE_DETECT] ?: true
        val customFolder = preferences[PreferenceKeys.CUSTOM_FOLDER_PATH] ?: "Arsipin"

        val pdfQuality = runCatching { PdfQuality.valueOf(qualityName) }.getOrDefault(PdfQuality.MEDIUM)
        val paperSize = runCatching { PaperSize.valueOf(paperName) }.getOrDefault(PaperSize.A4)

        AppSettings(
            isDarkMode = isDarkMode,
            pdfQuality = pdfQuality,
            paperSize = paperSize,
            autoEdgeDetect = autoEdge,
            customFolderPath = customFolder
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.DARK_MODE] = enabled
        }
    }

    suspend fun setPdfQuality(quality: PdfQuality) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.PDF_QUALITY] = quality.name
        }
    }

    suspend fun setPaperSize(size: PaperSize) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.PAPER_SIZE] = size.name
        }
    }

    suspend fun setAutoEdgeDetect(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.AUTO_EDGE_DETECT] = enabled
        }
    }

    suspend fun setCustomFolderPath(folderPath: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferenceKeys.CUSTOM_FOLDER_PATH] = folderPath.trim().ifBlank { "Arsipin" }
        }
    }
}
