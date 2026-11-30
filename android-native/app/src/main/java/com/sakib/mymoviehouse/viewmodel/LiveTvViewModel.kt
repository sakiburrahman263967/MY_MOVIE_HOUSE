package com.sakib.mymoviehouse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakib.mymoviehouse.data.model.IptvChannel
import com.sakib.mymoviehouse.data.remote.ApiErrorParser
import com.sakib.mymoviehouse.data.repository.HomeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LiveTvUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val allChannels: List<IptvChannel> = emptyList(),
    val categories: List<String> = emptyList(),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val playlistCount: Int = 0,
    val error: String? = null,
) {
    val filteredChannels: List<IptvChannel>
        get() {
            val q = searchQuery.trim().lowercase()
            return allChannels.filter { ch ->
                val catMatches = selectedCategory == "All" ||
                    detectLiveCategory(ch).equals(selectedCategory, ignoreCase = true) ||
                    ch.category.equals(selectedCategory, ignoreCase = true) ||
                    ch.group.equals(selectedCategory, ignoreCase = true)
                val searchMatches = q.isEmpty() ||
                    ch.name.lowercase().contains(q) ||
                    (ch.group?.lowercase()?.contains(q) == true) ||
                    (ch.playlistName?.lowercase()?.contains(q) == true)
                catMatches && searchMatches
            }
        }
}

fun detectLiveCategory(ch: IptvChannel): String {
    val pre = ch.category?.takeIf { it.isNotBlank() } ?: ch.group?.takeIf { it.isNotBlank() }
    val text = "${ch.name} ${ch.rawGroup.orEmpty()} ${ch.group.orEmpty()} ${ch.logo.orEmpty()}".lowercase()
    return when {
        Regex("\\b(xxx|adult|18\\+|porn|playboy|hustler|brazzers|penthouse|redlight|erotic|babes|dorcel|nsfw)\\b").containsMatchIn(text) -> "Adult"
        Regex("\\b(sport|sports|t sports|sony ten|star sports|bein|espn|cricket|football|soccer|wwe|ufc|willow|supersport|sky sport|eurosport|dazn|ptv sports)\\b").containsMatchIn(text) -> "Sports"
        Regex("\\b(movie|movies|cinema|film|films|hbo|star movies|zee cinema|sony max|cinemax|cine|goldmines|star gold|b4u movie)\\b").containsMatchIn(text) -> "Movies"
        Regex("\\b(series|tv series|serial|season|episode|drama series|web series)\\b").containsMatchIn(text) -> "TV Series"
        Regex("\\b(music|mtv|vh1|9xm|9x jalwa|8xm|sangeet|b4u music|mastiii|songs|radio)\\b").containsMatchIn(text) -> "Music"
        Regex("\\b(news|samachar|khobor|somoy|jamuna|ekattor|dbc|channel 24|cnn|bbc|al jazeera|ndtv|aaj tak|republic|abp|india today|bloomberg|euronews)\\b").containsMatchIn(text) -> "News"
        Regex("\\b(cartoon|kids|pogo|nickelodeon|nick|disney|sonic|hungama|toon|anime|animation|duronto|chuchu)\\b").containsMatchIn(text) -> "Kids"
        Regex("\\b(documentary|discovery|national geographic|nat geo|natgeo|animal planet|history|bbc earth|tlc|smithsonian)\\b").containsMatchIn(text) -> "Documentary"
        !pre.isNullOrBlank() -> pre
        else -> "Entertainment"
    }
}

class LiveTvViewModel(private val repository: HomeRepository = HomeRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveTvUiState())
    val uiState: StateFlow<LiveTvUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val (channelsRes, cats, playlists) = coroutineScope {
                    val ch = async { repository.fetchIptvChannels() }
                    val c = async { runCatching { repository.fetchIptvCategories() }.getOrDefault(emptyList()) }
                    val p = async { runCatching { repository.fetchIptvPlaylists() }.getOrDefault(emptyList()) }
                    Triple(ch.await(), c.await(), p.await())
                }
                val channels = channelsRes.channels
                val detectedCats = channels.map { detectLiveCategory(it) }.distinct()
                val mergedCats = (listOf("All") + (cats + detectedCats)).distinct()

                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    allChannels = channels,
                    categories = mergedCats,
                    playlistCount = playlists.size,
                    error = null,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = ApiErrorParser.format(e, "Failed to load Live TV channels"),
                )
            }
        }
    }

    fun refreshChannels() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true, error = null)
            try {
                repository.refreshIptvChannels()
                load()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = ApiErrorParser.format(e, "IPTV refresh failed")
                )
            } finally {
                _uiState.value = _uiState.value.copy(isRefreshing = false)
            }
        }
    }

    fun selectCategory(cat: String) {
        _uiState.value = _uiState.value.copy(selectedCategory = cat)
    }

    fun onSearchChanged(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }
}
