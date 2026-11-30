package com.sakib.mymoviehouse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PRESET_STREAMING_PLATFORMS
import com.sakib.mymoviehouse.data.model.PlatformPreset
import com.sakib.mymoviehouse.data.model.WatchProgress
import com.sakib.mymoviehouse.data.remote.ApiErrorParser
import com.sakib.mymoviehouse.data.repository.HomeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class HomeCategoryFilter(val key: String, val label: String) {
    ALL("all", "All"),
    MOVIES("movies", "Movies"),
    SERIES("series", "TV Series"),
    ADULT("adult", "Adult 18+"),
    CLOUDSTREAM("cloudstream", "CloudStream & BDIX"),
}

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(
        val rows: List<Catalog>,
        val featured: List<Meta>,
        val movies: List<Meta>,
        val totalCatalogCount: Int,
        val liveTvChannelCount: Int,
    ) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

data class PlatformShelfState(
    val category: String = "all",
    val selectedPlatform: PlatformPreset = PRESET_STREAMING_PLATFORMS.first(),
    val items: List<Meta> = emptyList(),
    val isLoading: Boolean = false,
)

class HomeViewModel(private val repository: HomeRepository = HomeRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _categoryFilter = MutableStateFlow(HomeCategoryFilter.ALL)
    val categoryFilter: StateFlow<HomeCategoryFilter> = _categoryFilter.asStateFlow()

    private val _platformState = MutableStateFlow(PlatformShelfState())
    val platformState: StateFlow<PlatformShelfState> = _platformState.asStateFlow()

    private val _explorerCatalog = MutableStateFlow<Catalog?>(null)
    val explorerCatalog: StateFlow<Catalog?> = _explorerCatalog.asStateFlow()

    private val _explorerItems = MutableStateFlow<List<Meta>>(emptyList())
    val explorerItems: StateFlow<List<Meta>> = _explorerItems.asStateFlow()

    private val _isExplorerLoading = MutableStateFlow(false)
    val isExplorerLoading: StateFlow<Boolean> = _isExplorerLoading.asStateFlow()

    val continueWatching: StateFlow<List<WatchProgress>> = PrefsStore.continueWatching
    val watchlist: StateFlow<List<Meta>> = PrefsStore.watchlist

    private var cachedHomeRows: List<Catalog> = emptyList()
    private var allCatalogDefs: List<Catalog> = emptyList()
    private var liveTvCount: Int = 0
    private var platformJob: Job? = null

    init {
        load()
        loadPlatformContent(PRESET_STREAMING_PLATFORMS.first())
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = HomeUiState.Loading
            try {
                val (homeRows, catalogDefs, iptvCount) = coroutineScope {
                    val homeDeferred = async { repository.fetchCatalogRows() }
                    val defsDeferred = async {
                        runCatching { repository.fetchAllCatalogDefinitions() }.getOrDefault(emptyList())
                    }
                    val iptvDeferred = async {
                        runCatching { repository.fetchIptvChannels().total }.getOrDefault(0)
                    }
                    Triple(homeDeferred.await(), defsDeferred.await(), iptvDeferred.await())
                }
                cachedHomeRows = homeRows
                allCatalogDefs = catalogDefs.filterNot { it.extraRequired.contains("search") }
                liveTvCount = iptvCount
                applyCategoryFilter(_categoryFilter.value)
            } catch (e: Exception) {
                _uiState.value = HomeUiState.Error(
                    ApiErrorParser.format(e, "Failed to load Home catalogs")
                )
            }
        }
    }

    fun selectCategory(filter: HomeCategoryFilter) {
        if (_categoryFilter.value == filter && _uiState.value is HomeUiState.Success) return
        _categoryFilter.value = filter
        if (cachedHomeRows.isEmpty() && allCatalogDefs.isEmpty()) {
            load()
            return
        }
        applyCategoryFilter(filter)
    }

    private fun applyCategoryFilter(filter: HomeCategoryFilter) {
        viewModelScope.launch {
            val selectedRows: List<Catalog> = when (filter) {
                HomeCategoryFilter.ALL -> {
                    val savedKeys = PrefsStore.getEnabledHomeSections()
                    if (savedKeys.isNotEmpty() && allCatalogDefs.isNotEmpty()) {
                        val homeMap = cachedHomeRows.associateBy { it.catalogKey }
                        val defMap = allCatalogDefs.filterNot { isAdultCatalog(it) }.associateBy { it.catalogKey }
                        val targetDefs = savedKeys.mapNotNull { defMap[it] }.take(12)
                        if (targetDefs.isNotEmpty()) {
                            hydrateCatalogDefs(targetDefs, homeMap)
                        } else {
                            cachedHomeRows.filterNot { isAdultCatalog(it) }
                        }
                    } else {
                        cachedHomeRows.filterNot { isAdultCatalog(it) }
                    }
                }
                HomeCategoryFilter.MOVIES -> {
                    val defs = allCatalogDefs.filter { it.type == "movie" && !isAdultCatalog(it) }.take(8)
                    val homeMap = cachedHomeRows.associateBy { it.catalogKey }
                    if (defs.isNotEmpty()) hydrateCatalogDefs(defs, homeMap)
                    else cachedHomeRows.filter { it.type == "movie" && !isAdultCatalog(it) }
                }
                HomeCategoryFilter.SERIES -> {
                    val defs = allCatalogDefs.filter { (it.type == "series" || it.type == "tv") && !isAdultCatalog(it) }.take(8)
                    val homeMap = cachedHomeRows.associateBy { it.catalogKey }
                    if (defs.isNotEmpty()) hydrateCatalogDefs(defs, homeMap)
                    else cachedHomeRows.filter { (it.type == "series" || it.type == "tv") && !isAdultCatalog(it) }
                }
                HomeCategoryFilter.ADULT -> {
                    val defs = allCatalogDefs.filter { isAdultCatalog(it) }.take(10)
                    val homeMap = cachedHomeRows.associateBy { it.catalogKey }
                    if (defs.isNotEmpty()) hydrateCatalogDefs(defs, homeMap)
                    else cachedHomeRows.filter { isAdultCatalog(it) }
                }
                HomeCategoryFilter.CLOUDSTREAM -> {
                    val defs = allCatalogDefs.filter {
                        (it.addonId?.startsWith("cloudstream") == true ||
                            it.addonName?.contains("bdix", ignoreCase = true) == true ||
                            it.addonName?.contains("ftp", ignoreCase = true) == true) && !isAdultCatalog(it)
                    }.take(10)
                    val homeMap = cachedHomeRows.associateBy { it.catalogKey }
                    if (defs.isNotEmpty()) hydrateCatalogDefs(defs, homeMap)
                    else cachedHomeRows.filter { it.addonId?.startsWith("cloudstream") == true }
                }
            }

            val allItems = (selectedRows.ifEmpty { cachedHomeRows })
                .flatMap { it.items }
                .distinctBy { it.id.ifBlank { it.displayTitle } }
            val featured = allItems
                .filter { !it.bestBackdrop.isNullOrBlank() }
                .take(7)

            _uiState.value = HomeUiState.Success(
                rows = selectedRows,
                featured = featured,
                movies = allItems,
                totalCatalogCount = allCatalogDefs.size.coerceAtLeast(cachedHomeRows.size),
                liveTvChannelCount = liveTvCount,
            )
        }
    }

    private suspend fun hydrateCatalogDefs(
        defs: List<Catalog>,
        homeMap: Map<String, Catalog>,
    ): List<Catalog> = coroutineScope {
        defs.map { def ->
            async {
                val cached = homeMap[def.catalogKey]
                if (cached != null && cached.items.isNotEmpty()) {
                    cached
                } else {
                    val addonId = def.addonId.orEmpty()
                    val items = if (addonId.isNotBlank()) {
                        runCatching { repository.fetchCatalogItems(addonId, def.type, def.id) }
                            .getOrDefault(emptyList())
                    } else emptyList()
                    def.copy(items = items)
                }
            }
        }.awaitAll().filter { it.items.isNotEmpty() }
    }

    // ─── Streaming Platforms Shelf ───
    fun selectPlatformCategory(category: String) {
        val filtered = if (category == "all") PRESET_STREAMING_PLATFORMS
        else PRESET_STREAMING_PLATFORMS.filter { it.category == category }
        val first = filtered.firstOrNull() ?: PRESET_STREAMING_PLATFORMS.first()
        _platformState.value = _platformState.value.copy(category = category, selectedPlatform = first)
        loadPlatformContent(first)
    }

    fun selectPlatform(platform: PlatformPreset) {
        _platformState.value = _platformState.value.copy(selectedPlatform = platform)
        loadPlatformContent(platform)
    }

    private fun loadPlatformContent(platform: PlatformPreset) {
        platformJob?.cancel()
        platformJob = viewModelScope.launch {
            delay(180)
            _platformState.value = _platformState.value.copy(isLoading = true)
            val items = runCatching {
                repository.fetchPlatformContent(
                    platformName = platform.name,
                    category = platform.category,
                    platformId = platform.id,
                )
            }.getOrDefault(emptyList())
            _platformState.value = _platformState.value.copy(items = items, isLoading = false)
        }
    }

    // ─── Catalog "See All" Explorer ───
    fun openCatalogExplorer(catalog: Catalog) {
        _explorerCatalog.value = catalog
        _explorerItems.value = catalog.items
        val addonId = catalog.addonId ?: return
        viewModelScope.launch {
            _isExplorerLoading.value = true
            val fullItems = runCatching {
                repository.fetchCatalogItems(addonId, catalog.type, catalog.id)
            }.getOrNull()
            if (!fullItems.isNullOrEmpty()) {
                _explorerItems.value = fullItems
            }
            _isExplorerLoading.value = false
        }
    }

    fun closeCatalogExplorer() {
        _explorerCatalog.value = null
        _explorerItems.value = emptyList()
    }

    fun removeContinueWatching(id: String) {
        PrefsStore.removeWatchProgress(id)
    }

    private fun isAdultCatalog(cat: Catalog): Boolean {
        val text = "${cat.addonId.orEmpty()} ${cat.addonName.orEmpty()} ${cat.name} ${cat.id}".lowercase()
        val adultKeywords = listOf(
            "cxxx", "adult", "porn", "xvideo", "xnxx", "jav", "superjav",
            "hentai", "cam4", "ptube", "eporner", "xhamster", "perverzija",
            "actionview", "desisins", "film1k", "aznude", "erotic", "nude", "nsfw"
        )
        return adultKeywords.any { text.contains(it) } ||
            cat.genres.any { it.contains("adult", true) || it.contains("erotica", true) || it.contains("nsfw", true) }
    }
}
