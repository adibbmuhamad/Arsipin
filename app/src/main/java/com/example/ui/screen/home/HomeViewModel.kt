package com.example.ui.screen.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Document
import com.example.domain.model.SortOrder
import com.example.domain.repository.DocumentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val documents: List<Document> = emptyList(),
    val searchQuery: String = "",
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val isLoading: Boolean = false,
    val message: String? = null
)

class HomeViewModel(private val repository: DocumentRepository) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(SortOrder.NEWEST)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.getAllDocuments(),
        _searchQuery,
        _sortOrder
    ) { docs, query, sort ->
        var filtered = if (query.isBlank()) {
            docs
        } else {
            docs.filter { it.name.contains(query, ignoreCase = true) }
        }

        filtered = when (sort) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.dateCreated }
            SortOrder.OLDEST -> filtered.sortedBy { it.dateCreated }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            SortOrder.NAME_DESC -> filtered.sortedByDescending { it.name.lowercase() }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.fileSize }
        }

        HomeUiState(
            documents = filtered,
            searchQuery = query,
            sortOrder = sort,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(isLoading = true)
    )

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onSortOrderChanged(sortOrder: SortOrder) {
        _sortOrder.value = sortOrder
    }

    fun renameDocument(docId: Long, newName: String) {
        viewModelScope.launch {
            repository.renameDocument(docId, newName)
        }
    }

    fun deleteDocument(document: Document) {
        viewModelScope.launch {
            repository.deleteDocument(document)
        }
    }

    fun deleteDocuments(documents: List<Document>) {
        viewModelScope.launch {
            documents.forEach { doc ->
                repository.deleteDocument(doc)
            }
        }
    }

    class Factory(private val repository: DocumentRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository) as T
        }
    }
}
