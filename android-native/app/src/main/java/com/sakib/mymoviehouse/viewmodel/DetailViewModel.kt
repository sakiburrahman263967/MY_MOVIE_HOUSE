package com.sakib.mymoviehouse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.data.remote.StreamUrlResolver
import com.sakib.mymoviehouse.data.repository.HomeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailUiState(
    val meta: Meta? = null,
    val isMetaLoading: Boolean = true,
    val metaError: String? = null,
    val selectedSeason: Int = 1,
    val episodes: List<Episode> = emptyList(),
    val isEpisodesLoading: Boolean = false,
    val selectedEpisodeId: String? = null,
    val selectedEpisodeLabel: String? = null,
    val streams: List<ResolvedStream> = emptyList(),
    val isStreamsLoading: Boolean = false,
    val streamsError: String? = null,
)

class DetailViewModel(private val repository: HomeRepository = HomeRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var currentType: String = "movie"
    private var currentId: String = ""

    fun load(type: String, id: String, initialPreview: Meta? = null) {
        if (currentType == type && currentId == id && _uiState.value.meta != null) return
        currentType = type
        currentId = id

        _uiState.value = DetailUiState(
            meta = initialPreview,
            isMetaLoading = true,
            isStreamsLoading = type != "series",
        )

        viewModelScope.launch {
            val loadedMeta = try {
                repository.fetchMeta(type, id)
            } catch (e: Exception) {
                initialPreview
            }

            if (loadedMeta == null) {
                _uiState.value = _uiState.value.copy(
                    isMetaLoading = false,
                    metaError = "Unable to load title details.",
                )
                return@launch
            }

            val resolvedType = loadedMeta.type.ifBlank { type }
            currentType = resolvedType

            _uiState.value = _uiState.value.copy(
                meta = loadedMeta,
                isMetaLoading = false,
                metaError = null,
            )

            if (resolvedType == "series") {
                val firstSeason = loadedMeta.seasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
                    ?: loadedMeta.seasons.firstOrNull()?.seasonNumber
                    ?: 1
                selectSeason(firstSeason)
            } else {
                loadStreams(resolvedType, loadedMeta.id.ifBlank { id }, label = null)
            }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        val metaId = _uiState.value.meta?.id?.ifBlank { currentId } ?: currentId
        _uiState.value = _uiState.value.copy(
            selectedSeason = seasonNumber,
            isEpisodesLoading = true,
            episodes = emptyList(),
        )

        viewModelScope.launch {
            val eps = try {
                repository.fetchSeasonEpisodes(metaId, seasonNumber)
            } catch (_: Exception) {
                // Fallback to meta.videos if backend season endpoint returns empty/errors
                _uiState.value.meta?.videos
                    ?.filter { (it.season ?: 1) == seasonNumber }
                    ?.map { v ->
                        val epNum = v.number ?: v.episode ?: 1
                        Episode(
                            id = v.id ?: "$metaId:$seasonNumber:$epNum",
                            episodeNumber = epNum,
                            seasonNumber = v.season ?: seasonNumber,
                            name = v.title ?: v.name ?: "Episode $epNum",
                            overview = v.overview ?: "",
                            stillPath = v.thumbnail,
                            airDate = v.released?.take(10) ?: "",
                        )
                    }.orEmpty()
            }

            val firstEp = eps.firstOrNull()
            _uiState.value = _uiState.value.copy(
                episodes = eps,
                isEpisodesLoading = false,
            )

            if (firstEp != null) {
                selectEpisode(firstEp)
            } else {
                // Still allow fetching streams for the base series ID if no episode list is available
                loadStreams("series", "$metaId:$seasonNumber:1", label = "S${seasonNumber}E1")
            }
        }
    }

    fun selectEpisode(episode: Episode) {
        val metaId = _uiState.value.meta?.id?.ifBlank { currentId } ?: currentId
        val streamId = episode.id.ifBlank { "$metaId:${episode.seasonNumber}:${episode.episodeNumber}" }
        val label = "S${episode.seasonNumber}E${episode.episodeNumber} • ${episode.name}"
        loadStreams("series", streamId, label = label)
    }

    fun refreshStreams() {
        val targetId = _uiState.value.selectedEpisodeId
            ?: _uiState.value.meta?.id?.ifBlank { currentId }
            ?: currentId
        loadStreams(currentType, targetId, label = _uiState.value.selectedEpisodeLabel)
    }

    private fun loadStreams(type: String, streamId: String, label: String?) {
        _uiState.value = _uiState.value.copy(
            selectedEpisodeId = streamId,
            selectedEpisodeLabel = label,
            isStreamsLoading = true,
            streamsError = null,
            streams = emptyList(),
        )

        viewModelScope.launch {
            try {
                val rawStreams = repository.fetchStreams(type, streamId)
                val resolved = rawStreams.mapNotNull { StreamUrlResolver.resolve(it) }
                _uiState.value = _uiState.value.copy(
                    streams = resolved,
                    isStreamsLoading = false,
                    streamsError = null,
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isStreamsLoading = false,
                    streamsError = e.message ?: "Failed to load stream sources",
                )
            }
        }
    }
}
