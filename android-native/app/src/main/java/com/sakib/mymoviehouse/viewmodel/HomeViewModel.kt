package com.sakib.mymoviehouse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.repository.HomeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(
        val rows: List<Catalog>,
        val featured: List<Meta>,
        val movies: List<Meta>,
    ) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<Meta> = emptyList(),
    val error: String? = null,
)

class HomeViewModel(private val repository: HomeRepository = HomeRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private var searchJob: Job? = null

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = HomeUiState.Loading
            _uiState.value = try {
                val rows = repository.fetchCatalogRows()
                val allItems = rows.flatMap { it.items }.distinctBy { it.id.ifBlank { it.displayTitle } }
                val featured = allItems
                    .filter { !it.background.isNullOrBlank() || !it.poster.isNullOrBlank() }
                    .take(6)
                HomeUiState.Success(rows = rows, featured = featured, movies = allItems)
            } catch (e: Exception) {
                HomeUiState.Error(e.message ?: "Failed to connect to backend")
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchState.value = _searchState.value.copy(query = query, error = null)
        searchJob?.cancel()

        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _searchState.value = SearchUiState()
            return
        }

        // Instant local filter while debouncing remote /api/search
        val localMatches = (uiState.value as? HomeUiState.Success)?.movies
            ?.filter { it.displayTitle.contains(trimmed, ignoreCase = true) }
            .orEmpty()
        _searchState.value = _searchState.value.copy(results = localMatches, isSearching = trimmed.length >= 2)

        if (trimmed.length < 2) return

        searchJob = viewModelScope.launch {
            delay(380)
            try {
                val remote = repository.search(trimmed)
                val merged = (remote + localMatches)
                    .distinctBy { it.id.ifBlank { it.displayTitle } }
                _searchState.value = _searchState.value.copy(
                    isSearching = false,
                    results = merged,
                    error = null,
                )
            } catch (e: Exception) {
                _searchState.value = _searchState.value.copy(
                    isSearching = false,
                    results = localMatches,
                    error = if (localMatches.isEmpty()) e.message else null,
                )
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _searchState.value = SearchUiState()
    }
}
