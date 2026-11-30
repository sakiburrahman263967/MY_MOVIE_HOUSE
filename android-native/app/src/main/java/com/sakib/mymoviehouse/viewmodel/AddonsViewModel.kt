package com.sakib.mymoviehouse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakib.mymoviehouse.data.model.AddIptvPlaylistRequest
import com.sakib.mymoviehouse.data.model.AddonHealthItem
import com.sakib.mymoviehouse.data.model.AddonInfo
import com.sakib.mymoviehouse.data.model.CloudStreamRepo
import com.sakib.mymoviehouse.data.model.IptvPlaylist
import com.sakib.mymoviehouse.data.remote.ApiErrorParser
import com.sakib.mymoviehouse.data.repository.HomeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AddonsTab(val label: String) {
    ADDONS("Stremio Addons"),
    CLOUDSTREAM("CloudStream & BDIX"),
    IPTV("IPTV Playlists"),
}

data class AddonsUiState(
    val activeTab: AddonsTab = AddonsTab.ADDONS,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
    // Stremio Addons
    val addons: List<AddonInfo> = emptyList(),
    val healthMap: Map<String, AddonHealthItem> = emptyMap(),
    val isRefreshingHealth: Boolean = false,
    // CloudStream
    val csRepos: List<CloudStreamRepo> = emptyList(),
    val csMasterEnabled: Boolean = true,
    val expandedRepoId: String? = null,
    val csPluginSearch: String = "",
    // IPTV
    val iptvPlaylists: List<IptvPlaylist> = emptyList(),
)

class AddonsViewModel(private val repository: HomeRepository = HomeRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow(AddonsUiState())
    val uiState: StateFlow<AddonsUiState> = _uiState.asStateFlow()

    init {
        loadAll()
    }

    fun selectTab(tab: AddonsTab) {
        _uiState.value = _uiState.value.copy(activeTab = tab, statusMessage = null)
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    fun loadAll() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, statusMessage = null, isError = false)
            try {
                val (addons, health, cs, iptv) = coroutineScope {
                    val a = async { repository.fetchAddons() }
                    val h = async { runCatching { repository.fetchAddonsHealth() }.getOrDefault(emptyList()) }
                    val c = async { runCatching { repository.fetchCloudStreamRepos() }.getOrNull() }
                    val i = async { runCatching { repository.fetchIptvPlaylists() }.getOrDefault(emptyList()) }
                    listOf(a.await(), h.await(), c.await(), i.await())
                }
                @Suppress("UNCHECKED_CAST")
                val addonList = addons as List<AddonInfo>
                @Suppress("UNCHECKED_CAST")
                val healthList = health as List<AddonHealthItem>
                val csResp = cs as com.sakib.mymoviehouse.data.model.CloudStreamReposResponse?
                @Suppress("UNCHECKED_CAST")
                val iptvList = iptv as List<IptvPlaylist>

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    addons = addonList,
                    healthMap = healthList.associateBy { it.id },
                    csRepos = csResp?.repos ?: emptyList(),
                    csMasterEnabled = csResp?.masterEnabled ?: true,
                    iptvPlaylists = iptvList,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    statusMessage = ApiErrorParser.format(e, "Could not load addons"),
                    isError = true,
                )
            }
        }
    }

    // ─── Stremio Addons Actions ───
    fun addAddon(url: String, name: String? = null) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) {
            _uiState.value = _uiState.value.copy(statusMessage = "Please enter an addon manifest URL.", isError = true)
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, statusMessage = null, isError = false)
            try {
                val added = repository.addAddon(trimmed, name)
                val updated = repository.fetchAddons()
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    addons = updated,
                    statusMessage = "Installed addon: ${added.name}",
                    isError = false,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    statusMessage = ApiErrorParser.format(e, "Failed to install addon"),
                    isError = true,
                )
            }
        }
    }

    fun toggleAddon(id: String) {
        viewModelScope.launch {
            try {
                repository.toggleAddon(id)
                val updated = repository.fetchAddons()
                _uiState.value = _uiState.value.copy(addons = updated)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    statusMessage = ApiErrorParser.format(e, "Toggle addon failed"),
                    isError = true,
                )
            }
        }
    }

    fun removeAddon(id: String) {
        viewModelScope.launch {
            try {
                repository.removeAddon(id)
                val updated = repository.fetchAddons()
                _uiState.value = _uiState.value.copy(
                    addons = updated,
                    statusMessage = "Addon removed.",
                    isError = false,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    statusMessage = ApiErrorParser.format(e, "Remove addon failed"),
                    isError = true,
                )
            }
        }
    }

    fun refreshAddonsAndHealth() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshingHealth = true)
            try {
                val updated = repository.refreshAddons()
                val health = runCatching { repository.fetchAddonsHealth() }.getOrDefault(emptyList())
                _uiState.value = _uiState.value.copy(
                    isRefreshingHealth = false,
                    addons = updated,
                    healthMap = health.associateBy { it.id },
                    statusMessage = "Addons & health status synced.",
                    isError = false,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isRefreshingHealth = false,
                    statusMessage = ApiErrorParser.format(e, "Refresh failed"),
                    isError = true,
                )
            }
        }
    }

    // ─── CloudStream Actions ───
    fun toggleCloudStreamMaster() {
        viewModelScope.launch {
            try {
                val res = repository.toggleCloudStreamMaster()
                _uiState.value = _uiState.value.copy(
                    csMasterEnabled = res.masterEnabled ?: !_uiState.value.csMasterEnabled,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    statusMessage = ApiErrorParser.format(e, "CloudStream toggle failed"),
                    isError = true,
                )
            }
        }
    }

    fun addCloudStreamRepo(url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, statusMessage = null, isError = false)
            try {
                val res = repository.addCloudStreamRepo(trimmed)
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    csRepos = res.repos ?: repository.fetchCloudStreamRepos().repos,
                    csMasterEnabled = res.masterEnabled ?: _uiState.value.csMasterEnabled,
                    statusMessage = "Repository added: ${res.repo?.name ?: "CloudStream Repo"}",
                    isError = false,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    statusMessage = ApiErrorParser.format(e, "Add repo failed"),
                    isError = true,
                )
            }
        }
    }

    fun toggleCloudStreamRepo(repoId: String) {
        viewModelScope.launch {
            runCatching { repository.toggleCloudStreamRepo(repoId) }
                .onSuccess { res ->
                    res.repos?.let { _uiState.value = _uiState.value.copy(csRepos = it) }
                }
        }
    }

    fun removeCloudStreamRepo(repoId: String) {
        viewModelScope.launch {
            runCatching { repository.removeCloudStreamRepo(repoId) }
                .onSuccess { res ->
                    _uiState.value = _uiState.value.copy(
                        csRepos = res.repos ?: _uiState.value.csRepos.filterNot { it.id == repoId },
                        statusMessage = "Repository removed.",
                        isError = false,
                    )
                }
        }
    }

    fun toggleExpandedRepo(repoId: String) {
        _uiState.value = _uiState.value.copy(
            expandedRepoId = if (_uiState.value.expandedRepoId == repoId) null else repoId
        )
    }

    fun onCsPluginSearchChanged(q: String) {
        _uiState.value = _uiState.value.copy(csPluginSearch = q)
    }

    fun toggleCloudStreamPlugin(repoId: String, pluginId: String) {
        viewModelScope.launch {
            runCatching { repository.toggleCloudStreamPlugin(repoId, pluginId) }
                .onSuccess { res ->
                    res.repos?.let { _uiState.value = _uiState.value.copy(csRepos = it) }
                }
        }
    }

    fun enableAllCloudStreamPlugins(repoId: String) {
        viewModelScope.launch {
            runCatching { repository.enableAllCloudStreamPlugins(repoId) }
                .onSuccess { res ->
                    res.repos?.let { _uiState.value = _uiState.value.copy(csRepos = it) }
                }
        }
    }

    fun disableAllCloudStreamPlugins(repoId: String) {
        viewModelScope.launch {
            runCatching { repository.disableAllCloudStreamPlugins(repoId) }
                .onSuccess { res ->
                    res.repos?.let { _uiState.value = _uiState.value.copy(csRepos = it) }
                }
        }
    }

    // ─── IPTV Playlist Actions ───
    fun addIptvPlaylist(request: AddIptvPlaylistRequest) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true, statusMessage = null, isError = false)
            try {
                val updated = repository.addIptvPlaylist(request)
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    iptvPlaylists = updated,
                    statusMessage = "Playlist \"${request.name}\" loaded!",
                    isError = false,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    statusMessage = ApiErrorParser.format(e, "Failed to add IPTV playlist"),
                    isError = true,
                )
            }
        }
    }

    fun toggleIptvPlaylist(id: String) {
        viewModelScope.launch {
            runCatching { repository.toggleIptvPlaylist(id) }
                .onSuccess { updated -> _uiState.value = _uiState.value.copy(iptvPlaylists = updated) }
        }
    }

    fun removeIptvPlaylist(id: String) {
        viewModelScope.launch {
            runCatching { repository.removeIptvPlaylist(id) }
                .onSuccess { updated ->
                    _uiState.value = _uiState.value.copy(
                        iptvPlaylists = updated,
                        statusMessage = "IPTV playlist removed.",
                        isError = false,
                    )
                }
        }
    }
}
