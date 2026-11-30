package com.sakib.mymoviehouse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.remote.ApiErrorParser
import com.sakib.mymoviehouse.data.repository.HomeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val backendUrlInput: String = PrefsStore.getBaseUrl(),
    val connectionStatus: String? = null,
    val isTestingConnection: Boolean = false,
    val isConnectionHealthy: Boolean? = null,
    val tmdbKeyInput: String = "",
    val savedTmdbKey: String = "",
    val tmdbMessage: String? = null,
    val isSavingTmdb: Boolean = false,
    val allCatalogs: List<Catalog> = emptyList(),
    val enabledSectionKeys: Set<String> = emptySet(),
    val isLoadingCatalogs: Boolean = false,
    val catalogMessage: String? = null,
    val sectionSearch: String = "",
)

class SettingsViewModel(private val repository: HomeRepository = HomeRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val preferredQuality: StateFlow<String> = PrefsStore.preferredQuality
    val preferredAudio: StateFlow<String> = PrefsStore.preferredAudio
    val watchlistCount: StateFlow<List<com.sakib.mymoviehouse.data.model.Meta>> = PrefsStore.watchlist
    val progressCount: StateFlow<List<com.sakib.mymoviehouse.data.model.WatchProgress>> = PrefsStore.continueWatching

    init {
        loadRemoteConfig()
    }

    fun onBackendUrlChanged(url: String) {
        _uiState.value = _uiState.value.copy(backendUrlInput = url)
    }

    fun saveAndTestBackendUrl() {
        val normalized = PrefsStore.setBaseUrl(_uiState.value.backendUrlInput)
        _uiState.value = _uiState.value.copy(
            backendUrlInput = normalized,
            isTestingConnection = true,
            connectionStatus = "Testing $normalized...",
            isConnectionHealthy = null,
        )
        viewModelScope.launch {
            try {
                val health = repository.checkHealth()
                _uiState.value = _uiState.value.copy(
                    isTestingConnection = false,
                    isConnectionHealthy = health.status == "ok",
                    connectionStatus = "Connected (status: ${health.status}, supabase: ${health.supabase})",
                )
                loadRemoteConfig()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isTestingConnection = false,
                    isConnectionHealthy = false,
                    connectionStatus = ApiErrorParser.format(e, "Connection check failed"),
                )
            }
        }
    }

    fun resetDefaultBackendUrl() {
        val def = PrefsStore.resetBaseUrl()
        _uiState.value = _uiState.value.copy(backendUrlInput = def)
        saveAndTestBackendUrl()
    }

    fun loadRemoteConfig() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingCatalogs = true)
            try {
                val (config, catalogs) = coroutineScope {
                    val cfg = async { runCatching { repository.fetchConfig() }.getOrNull() }
                    val cats = async { runCatching { repository.fetchAllCatalogDefinitions() }.getOrDefault(emptyList()) }
                    cfg.await() to cats.await()
                }
                val savedSections = PrefsStore.getEnabledHomeSections()
                    .ifEmpty { config?.homeCatalogSections.orEmpty() }
                val browseable = catalogs.filterNot { it.extraRequired.contains("search") }
                val effectiveKeys = if (savedSections.isNotEmpty()) {
                    savedSections.toSet()
                } else {
                    browseable.take(12).map { it.catalogKey }.toSet()
                }
                _uiState.value = _uiState.value.copy(
                    savedTmdbKey = config?.tmdbApiKey.orEmpty(),
                    tmdbKeyInput = config?.tmdbApiKey.orEmpty(),
                    allCatalogs = browseable,
                    enabledSectionKeys = effectiveKeys,
                    isLoadingCatalogs = false,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoadingCatalogs = false,
                    catalogMessage = ApiErrorParser.format(e, "Could not load remote config"),
                )
            }
        }
    }

    fun onTmdbKeyChanged(value: String) {
        _uiState.value = _uiState.value.copy(tmdbKeyInput = value, tmdbMessage = null)
    }

    fun saveAndVerifyTmdbKey() {
        val key = _uiState.value.tmdbKeyInput.trim()
        if (key.isBlank()) {
            _uiState.value = _uiState.value.copy(tmdbMessage = "Please enter a TMDB v3 API key.")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSavingTmdb = true, tmdbMessage = null)
            try {
                val res = repository.saveConfig(tmdbApiKey = key)
                _uiState.value = _uiState.value.copy(
                    isSavingTmdb = false,
                    savedTmdbKey = res.config?.tmdbApiKey ?: key,
                    tmdbMessage = if (res.success) "TMDB API Key verified & saved!" else (res.error ?: "Saved."),
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSavingTmdb = false,
                    tmdbMessage = ApiErrorParser.format(e, "TMDB verification failed"),
                )
            }
        }
    }

    fun onSectionSearchChanged(query: String) {
        _uiState.value = _uiState.value.copy(sectionSearch = query)
    }

    fun toggleCatalogSection(key: String) {
        val updated = _uiState.value.enabledSectionKeys.toMutableSet()
        if (updated.contains(key)) {
            updated.remove(key)
        } else {
            if (updated.size >= 16) {
                _uiState.value = _uiState.value.copy(catalogMessage = "Max 16 home sections recommended.")
                return
            }
            updated.add(key)
        }
        persistSections(updated)
    }

    fun resetDefaultSections() {
        val defaults = _uiState.value.allCatalogs.take(12).map { it.catalogKey }.toSet()
        persistSections(defaults)
    }

    private fun persistSections(keys: Set<String>) {
        val list = keys.toList()
        PrefsStore.setEnabledHomeSections(list)
        _uiState.value = _uiState.value.copy(enabledSectionKeys = keys, catalogMessage = "Home sections updated (${keys.size} active).")
        viewModelScope.launch {
            runCatching { repository.saveConfig(homeCatalogSections = list) }
        }
    }

    fun setPreferredQuality(q: String) = PrefsStore.setPreferredQuality(q)
    fun setPreferredAudio(a: String) = PrefsStore.setPreferredAudio(a)
    fun clearWatchlist() = PrefsStore.clearWatchlist()
    fun clearContinueWatching() = PrefsStore.clearWatchProgress()
}
