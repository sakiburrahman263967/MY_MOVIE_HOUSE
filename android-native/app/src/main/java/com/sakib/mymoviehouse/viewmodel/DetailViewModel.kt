package com.sakib.mymoviehouse.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.AddonScanStatus
import com.sakib.mymoviehouse.data.model.AzNudePageDetail
import com.sakib.mymoviehouse.data.model.AzNudeVideoClip
import com.sakib.mymoviehouse.data.model.CastMember
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PersonCreditsResponse
import com.sakib.mymoviehouse.data.model.PersonInfo
import com.sakib.mymoviehouse.data.model.SubtitleTrack
import com.sakib.mymoviehouse.data.model.TrailerSource
import com.sakib.mymoviehouse.data.remote.ApiErrorParser
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.data.remote.ResolvedTrailer
import com.sakib.mymoviehouse.data.remote.StreamUrlResolver
import com.sakib.mymoviehouse.data.remote.YouTubioClient
import com.sakib.mymoviehouse.data.repository.HomeRepository
import com.sakib.mymoviehouse.util.AppLogger
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailUiState(
    val meta: Meta? = null,
    val isMetaLoading: Boolean = true,
    val metaError: String? = null,
    val isSavedInWatchlist: Boolean = false,
    val selectedSeason: Int = 1,
    val episodes: List<Episode> = emptyList(),
    val isEpisodesLoading: Boolean = false,
    val selectedEpisodeId: String? = null,
    val selectedEpisodeLabel: String? = null,
    val streams: List<ResolvedStream> = emptyList(),
    val selectedStreamUrl: String? = null,
    val isResourcesBoxExpanded: Boolean = true,
    val addonStatuses: List<AddonScanStatus> = emptyList(),
    val selectedAddonFilterId: String? = null,
    val showAddonFilterModal: Boolean = false,
    val showAllStreams: Boolean = true,
    val subtitles: List<SubtitleTrack> = emptyList(),
    val selectedSubtitle: SubtitleTrack? = null,
    val isStreamsLoading: Boolean = false,
    val streamsError: String? = null,
    val similar: List<Meta> = emptyList(),
    val selectedActor: CastMember? = null,
    val actorCredits: PersonCreditsResponse? = null,
    val isActorLoading: Boolean = false,
    val azNudeDetail: AzNudePageDetail? = null,
    val isAzNudeLoading: Boolean = false,
    val resolvingClipId: String? = null,
    val azClipError: String? = null,
    // YouTubio Auto Trailer State
    val trailerYtId: String? = null,
    val trailerTitle: String? = null,
    val trailerDirectUrl: String? = null,
    val isTrailerLoading: Boolean = false,
    val isTrailerMuted: Boolean = PrefsStore.isTrailerSoundMuted(),
    val isTrailerPlaying: Boolean = false,
    val hasTrailerEnded: Boolean = false,
) {
    val filteredStreams: List<ResolvedStream>
        get() {
            val base = if (selectedAddonFilterId.isNullOrBlank()) {
                streams
            } else {
                streams.filter {
                    it.addonId.equals(selectedAddonFilterId, true) ||
                        it.addonLabel.contains(selectedAddonFilterId, true)
                }
            }
            return if (showAllStreams) base else base.take(10)
        }

    val totalFilteredCount: Int
        get() = if (selectedAddonFilterId.isNullOrBlank()) {
            streams.size
        } else {
            streams.count {
                it.addonId.equals(selectedAddonFilterId, true) ||
                    it.addonLabel.contains(selectedAddonFilterId, true)
            }
        }
}

class DetailViewModel(private val repository: HomeRepository = HomeRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    private var currentType: String = "movie"
    private var currentId: String = ""
    private var trailerJob: Job? = null
    private var lastTrailerQueryKey: String? = null
    private var lastTrailerTitleKey: String? = null
    private var backupTrailers: List<ResolvedTrailer> = emptyList()
    private var streamsJob: Job? = null
    private var episodesJob: Job? = null
    private var allowTrailerAutoplay: Boolean = true

    fun load(
        type: String,
        id: String,
        initialPreview: Meta? = null,
        isDataSaver: Boolean = false,
    ) {
        if (currentType == type && currentId == id && _uiState.value.meta != null) return
        currentType = type
        currentId = id
        trailerJob?.cancel()
        lastTrailerQueryKey = null
        lastTrailerTitleKey = null
        backupTrailers = emptyList()
        streamsJob?.cancel()
        episodesJob?.cancel()
        allowTrailerAutoplay = !isDataSaver && PrefsStore.isAutoplayTrailers()

        val isAzNude = id.startsWith("cs:aznude:")
        val isInitSeries = type.equals("series", true) || type.equals("tv", true)
        _uiState.value = DetailUiState(
            meta = initialPreview,
            isMetaLoading = true,
            isSavedInWatchlist = PrefsStore.isInWatchlist(id),
            isStreamsLoading = !isInitSeries,
            isAzNudeLoading = isAzNude,
            isTrailerMuted = PrefsStore.isTrailerSoundMuted(),
            isResourcesBoxExpanded = true,
        )

        // Schedule trailer after ~400ms debounce if preview available
        if (!isAzNude && initialPreview != null && allowTrailerAutoplay) {
            scheduleTrailerFetch(
                title = initialPreview.displayTitle,
                year = initialPreview.displayYear,
                seasonNumber = if (isInitSeries) 1 else null,
            )
        }

        viewModelScope.launch {
            val similarDeferred = async {
                runCatching { repository.fetchSimilar(type, id) }.getOrDefault(emptyList())
            }
            val azNudeDeferred = async {
                if (isAzNude) runCatching { repository.fetchAzNudeDetail(id) }.getOrNull() else null
            }

            var fetchError: String? = null
            val loadedMeta = try {
                repository.fetchMeta(type, id)
            } catch (e: Exception) {
                fetchError = ApiErrorParser.format(e, "Metadata error")
                initialPreview
            }

            val similarItems = similarDeferred.await()
            val azDetail = azNudeDeferred.await()

            if (loadedMeta == null) {
                _uiState.value = _uiState.value.copy(
                    isMetaLoading = false,
                    metaError = fetchError ?: "Details not found for this title.",
                    similar = similarItems,
                    azNudeDetail = azDetail,
                    isAzNudeLoading = false,
                )
                return@launch
            }

            val resolvedType = loadedMeta.type.ifBlank { type }
            currentType = resolvedType

            _uiState.value = _uiState.value.copy(
                meta = loadedMeta,
                isMetaLoading = false,
                metaError = null,
                isSavedInWatchlist = PrefsStore.isInWatchlist(loadedMeta.id.ifBlank { id }),
                similar = similarItems,
                azNudeDetail = azDetail,
                isAzNudeLoading = false,
            )

            // Trigger trailer with official loaded title, year & Cinemeta trailer fallback
            if (!isAzNude && allowTrailerAutoplay && !_uiState.value.hasTrailerEnded) {
                val isSeriesLoaded = resolvedType.equals("series", true) || resolvedType.equals("tv", true)
                val sNum = if (isSeriesLoaded) 1 else null
                scheduleTrailerFetch(
                    title = loadedMeta.displayTitle,
                    year = loadedMeta.displayYear,
                    seasonNumber = sNum,
                    forceIfUnresolved = !_uiState.value.isTrailerLoading &&
                        _uiState.value.trailerYtId.isNullOrBlank() &&
                        _uiState.value.trailerDirectUrl.isNullOrBlank(),
                )
            }

            if (resolvedType.equals("series", true) || resolvedType.equals("tv", true)) {
                val firstSeason = loadedMeta.safeSeasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
                    ?: loadedMeta.safeSeasons.firstOrNull()?.seasonNumber
                    ?: 1
                selectSeason(firstSeason)
            } else {
                loadStreams(resolvedType, loadedMeta.id.ifBlank { id }, label = null)
            }
        }
    }

    private fun scheduleTrailerFetch(
        title: String,
        year: String?,
        seasonNumber: Int?,
        forceIfUnresolved: Boolean = false,
    ) {
        if (!allowTrailerAutoplay || !PrefsStore.isAutoplayTrailers()) {
            AppLogger.trailer("skip scheduleTrailerFetch autoplay disabled")
            _uiState.value = _uiState.value.copy(isTrailerLoading = false, isTrailerPlaying = false)
            return
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() || cleanTitle.equals("Untitled", ignoreCase = true)) return

        val hasResolvedSource = !_uiState.value.trailerYtId.isNullOrBlank() || !_uiState.value.trailerDirectUrl.isNullOrBlank()
        if (hasResolvedSource) {
            AppLogger.trailer("keep existing trailer ytId=${_uiState.value.trailerYtId} title='$cleanTitle'")
            return
        }

        val normalizedTitleKey = cleanTitle.lowercase()
        val queryKey = "${normalizedTitleKey}_${year?.take(4).orEmpty()}_${seasonNumber ?: 0}"
        if (!forceIfUnresolved && trailerJob?.isActive == true && lastTrailerTitleKey == normalizedTitleKey) {
            AppLogger.trailer("skip redundant trailer restart while in-flight title='$cleanTitle'")
            return
        }
        if (!forceIfUnresolved && queryKey == lastTrailerQueryKey && _uiState.value.isTrailerLoading) {
            return
        }

        lastTrailerQueryKey = queryKey
        lastTrailerTitleKey = normalizedTitleKey
        trailerJob?.cancel()
        _uiState.value = _uiState.value.copy(isTrailerLoading = true)
        trailerJob = viewModelScope.launch {
            delay(350)
            AppLogger.trailer("fetching trailer title='$cleanTitle' year=${year?.take(4)} season=$seasonNumber")
            val ytCandidate = runCatching { YouTubioClient.resolveTrailer(cleanTitle, year, seasonNumber) }.getOrNull()
            val tmdbCandidate = runCatching { repository.fetchTmdbTrailerFallback(currentType, currentId, cleanTitle, year) }.getOrNull()
            val metaCandidates = extractMetaTrailerFallbacks(_uiState.value.meta?.safeTrailers.orEmpty(), cleanTitle)

            val allCandidates = buildList {
                ytCandidate?.let { add(it) }
                addAll(metaCandidates)
                tmdbCandidate?.let { add(it) }
            }.distinctBy { it.ytId.ifBlank { it.streamUrl.orEmpty() } }

            val resolved = allCandidates.firstOrNull()
            backupTrailers = if (allCandidates.size > 1) allCandidates.drop(1) else emptyList()
            AppLogger.trailer("fetch finished title='$cleanTitle' ytId=${resolved?.ytId} backups=${backupTrailers.size} directHost=${AppLogger.maskUrl(resolved?.streamUrl)}")
            _uiState.value = _uiState.value.copy(
                trailerYtId = resolved?.ytId,
                trailerTitle = resolved?.title,
                trailerDirectUrl = resolved?.streamUrl,
                isTrailerLoading = false,
                isTrailerPlaying = resolved != null,
                hasTrailerEnded = false,
            )
        }
    }

    private fun extractMetaTrailerFallbacks(
        trailers: List<TrailerSource>,
        title: String,
    ): List<ResolvedTrailer> {
        val preferred = trailers
            .filter { !it.source.isNullOrBlank() }
            .sortedByDescending { if (it.type.equals("Trailer", ignoreCase = true)) 1 else 0 }
        val out = mutableListOf<ResolvedTrailer>()
        for (item in preferred) {
            val raw = item.source?.trim().orEmpty()
            val ytId = when {
                raw.matches(Regex("^[a-zA-Z0-9_-]{6,20}$")) -> raw
                raw.contains("v=") -> raw.substringAfter("v=").substringBefore("&").trim()
                raw.contains("youtu.be/") -> raw.substringAfter("youtu.be/").substringBefore("?").trim()
                else -> ""
            }
            if (ytId.matches(Regex("^[a-zA-Z0-9_-]{6,20}$"))) {
                out.add(ResolvedTrailer(ytId = ytId, title = "$title Official Trailer", streamUrl = null))
            }
        }
        return out.distinctBy { it.ytId }
    }

    fun toggleTrailerMute() {
        val nextMuted = !_uiState.value.isTrailerMuted
        PrefsStore.setTrailerSoundMuted(nextMuted)
        AppLogger.trailer("toggleTrailerMute -> muted=$nextMuted")
        _uiState.value = _uiState.value.copy(isTrailerMuted = nextMuted)
    }

    fun pauseTrailer() {
        trailerJob?.cancel()
        if (_uiState.value.isTrailerPlaying) {
            AppLogger.trailer("pauseTrailer")
            _uiState.value = _uiState.value.copy(isTrailerPlaying = false)
        }
    }

    fun onLifecycleResume(isDataSaver: Boolean) {
        allowTrailerAutoplay = !isDataSaver && PrefsStore.isAutoplayTrailers()
        _uiState.value = _uiState.value.copy(isTrailerMuted = PrefsStore.isTrailerSoundMuted())
        if (allowTrailerAutoplay) {
            resumeTrailerIfReady()
        } else {
            stopTrailer()
        }
    }

    fun resumeTrailerIfReady() {
        if (!allowTrailerAutoplay || !PrefsStore.isAutoplayTrailers() || _uiState.value.hasTrailerEnded) return
        val hasSource = !_uiState.value.trailerYtId.isNullOrBlank() || !_uiState.value.trailerDirectUrl.isNullOrBlank()
        if (hasSource) {
            AppLogger.trailer("resumeTrailerIfReady")
            _uiState.value = _uiState.value.copy(isTrailerPlaying = true)
        }
    }

    fun stopTrailer() {
        trailerJob?.cancel()
        _uiState.value = _uiState.value.copy(
            trailerYtId = null,
            trailerDirectUrl = null,
            isTrailerLoading = false,
            isTrailerPlaying = false,
        )
    }

    fun onTrailerEnded() {
        AppLogger.trailer("onTrailerEnded")
        _uiState.value = _uiState.value.copy(
            isTrailerPlaying = false,
            hasTrailerEnded = true,
        )
    }

    fun onTrailerError() {
        val nextBackup = backupTrailers.firstOrNull()
        if (nextBackup != null) {
            backupTrailers = backupTrailers.drop(1)
            AppLogger.trailer("onTrailerError -> trying backup trailer ytId=${nextBackup.ytId}")
            _uiState.value = _uiState.value.copy(
                trailerYtId = nextBackup.ytId,
                trailerTitle = nextBackup.title,
                trailerDirectUrl = nextBackup.streamUrl,
                isTrailerLoading = false,
                isTrailerPlaying = true,
                hasTrailerEnded = false,
            )
            return
        }
        AppLogger.trailer("onTrailerError -> fallback to static backdrop")
        _uiState.value = _uiState.value.copy(
            trailerYtId = null,
            trailerDirectUrl = null,
            isTrailerLoading = false,
            isTrailerPlaying = false,
        )
    }

    fun toggleResourcesBoxExpanded() {
        _uiState.value = _uiState.value.copy(
            isResourcesBoxExpanded = !_uiState.value.isResourcesBoxExpanded
        )
    }

    fun selectStream(stream: ResolvedStream) {
        val sorted = StreamUrlResolver.sortStreamsForResourceBox(
            list = _uiState.value.streams,
            selectedUrl = stream.playableUrl,
        )
        _uiState.value = _uiState.value.copy(
            selectedStreamUrl = stream.playableUrl,
            streams = sorted,
        )
    }

    fun retryFailedSource(sourceId: String) {
        val targetId = _uiState.value.selectedEpisodeId
            ?: _uiState.value.meta?.id?.ifBlank { currentId }
            ?: currentId
        viewModelScope.launch {
            repository.retrySingleStreamSource(
                sourceId = sourceId,
                type = currentType,
                id = targetId,
                meta = _uiState.value.meta,
                onStreamsBatch = { batch ->
                    val resolvedBatch = batch.mapNotNull { StreamUrlResolver.resolve(it) }
                    if (resolvedBatch.isNotEmpty()) {
                        val merged = (_uiState.value.streams + resolvedBatch)
                        val autoPick = _uiState.value.selectedStreamUrl
                            ?: StreamUrlResolver.sortStreamsForResourceBox(merged, null).firstOrNull { it.isPlayable }?.playableUrl
                        val sorted = StreamUrlResolver.sortStreamsForResourceBox(merged, autoPick)
                        AppLogger.streams("retryFailedSource batch=${resolvedBatch.size} total=${sorted.size}")
                        _uiState.value = _uiState.value.copy(
                            streams = sorted,
                            selectedStreamUrl = autoPick,
                        )
                    }
                },
                onAddonStatus = { status ->
                    val currentList = _uiState.value.addonStatuses.toMutableList()
                    val idx = currentList.indexOfFirst { it.id == status.id }
                    if (idx >= 0) currentList[idx] = status else currentList.add(status)
                    _uiState.value = _uiState.value.copy(addonStatuses = currentList)
                },
            )
        }
    }

    fun resolveAndPlayAzNudeClip(
        clip: AzNudeVideoClip,
        onReady: (primary: ResolvedStream, all: List<ResolvedStream>, playTitle: String) -> Unit,
    ) {
        if (clip.pageUrl.isBlank()) return
        val clipKey = clip.id.ifBlank { clip.pageUrl }
        _uiState.value = _uiState.value.copy(resolvingClipId = clipKey, azClipError = null)
        viewModelScope.launch {
            val raw = runCatching { repository.resolveAzNudeClipStreams(clip.pageUrl) }.getOrDefault(emptyList())
            val resolved = StreamUrlResolver.sortStreams(raw.mapNotNull { StreamUrlResolver.resolve(it) }.filter { it.isPlayable })
            _uiState.value = _uiState.value.copy(
                resolvingClipId = null,
                azClipError = if (resolved.isEmpty()) "No playable video stream found on clip page." else null,
            )
            val first = resolved.firstOrNull()
            if (first != null) {
                val titleStr = listOfNotNull(
                    clip.celebName?.takeIf { it.isNotBlank() },
                    clip.movieTitle?.takeIf { it.isNotBlank() && it != clip.celebName },
                ).joinToString(" • ").ifBlank { clip.title }
                onReady(first, resolved, titleStr)
            }
        }
    }

    fun toggleWatchlist() {
        val meta = _uiState.value.meta ?: return
        val normalized = meta.copy(
            id = meta.id.ifBlank { currentId },
            type = meta.type.ifBlank { currentType },
        )
        val saved = PrefsStore.toggleWatchlist(normalized)
        _uiState.value = _uiState.value.copy(isSavedInWatchlist = saved)
    }

    fun selectSeason(seasonNumber: Int) {
        val currentMeta = _uiState.value.meta
        val metaId = currentMeta?.id?.ifBlank { currentId } ?: currentId
        val streamBase = currentMeta?.imdbId?.takeIf { it.startsWith("tt", ignoreCase = true) } ?: metaId
        episodesJob?.cancel()

        val localEps = currentMeta?.safeVideos
            ?.filter { (it.season ?: 1) == seasonNumber }
            ?.mapIndexed { idx, v ->
                val epNum = v.episode ?: v.number ?: (idx + 1)
                Episode(
                    id = v.id?.takeIf { it.isNotBlank() } ?: "$streamBase:$seasonNumber:$epNum",
                    episodeNumber = epNum,
                    seasonNumber = v.season ?: seasonNumber,
                    name = v.title?.takeIf { it.isNotBlank() }
                        ?: v.name?.takeIf { it.isNotBlank() }
                        ?: "Episode $epNum",
                    overview = v.overview ?: "",
                    stillPath = v.thumbnail ?: currentMeta.poster,
                    airDate = v.released?.take(10) ?: "",
                )
            }
            ?.distinctBy { it.episodeNumber }
            ?.sortedBy { it.episodeNumber }
            .orEmpty()

        if (localEps.isNotEmpty()) {
            _uiState.value = _uiState.value.copy(
                selectedSeason = seasonNumber,
                isEpisodesLoading = false,
                episodes = localEps,
            )
            selectEpisode(localEps.first())
            return
        }

        _uiState.value = _uiState.value.copy(
            selectedSeason = seasonNumber,
            isEpisodesLoading = true,
            episodes = emptyList(),
        )

        episodesJob = viewModelScope.launch {
            val eps = runCatching {
                repository.fetchSeasonEpisodes(
                    id = metaId,
                    seasonNumber = seasonNumber,
                    imdbId = currentMeta?.imdbId,
                )
            }.getOrDefault(emptyList())

            val firstEp = eps.firstOrNull()
            _uiState.value = _uiState.value.copy(
                episodes = eps,
                isEpisodesLoading = false,
            )

            if (firstEp != null) {
                selectEpisode(firstEp)
            } else {
                loadStreams("series", "$streamBase:$seasonNumber:1", label = "S${seasonNumber}E1")
            }
        }
    }

    fun selectEpisode(episode: Episode) {
        val currentMeta = _uiState.value.meta
        val metaId = currentMeta?.id?.ifBlank { currentId } ?: currentId
        val streamBase = currentMeta?.imdbId?.takeIf { it.startsWith("tt", ignoreCase = true) } ?: metaId
        val streamId = "$streamBase:${episode.seasonNumber}:${episode.episodeNumber}"
        val label = "S${episode.seasonNumber}E${episode.episodeNumber} • ${episode.name}"
        loadStreams("series", streamId, label = label)
    }

    fun refreshStreams() {
        val targetId = _uiState.value.selectedEpisodeId
            ?: _uiState.value.meta?.id?.ifBlank { currentId }
            ?: currentId
        loadStreams(currentType, targetId, label = _uiState.value.selectedEpisodeLabel)
    }

    fun toggleShowAllStreams() {
        _uiState.value = _uiState.value.copy(showAllStreams = !_uiState.value.showAllStreams)
    }

    fun selectAddonFilter(addonId: String?) {
        _uiState.value = _uiState.value.copy(
            selectedAddonFilterId = if (_uiState.value.selectedAddonFilterId == addonId) null else addonId,
            showAddonFilterModal = false,
        )
    }

    fun openAddonFilterModal() {
        _uiState.value = _uiState.value.copy(showAddonFilterModal = true)
    }

    fun closeAddonFilterModal() {
        _uiState.value = _uiState.value.copy(showAddonFilterModal = false)
    }

    fun selectSubtitle(sub: SubtitleTrack?) {
        _uiState.value = _uiState.value.copy(selectedSubtitle = sub)
    }

    fun openActorCredits(actor: CastMember) {
        _uiState.value = _uiState.value.copy(
            selectedActor = actor,
            isActorLoading = true,
            actorCredits = null,
        )
        viewModelScope.launch {
            val result = runCatching { repository.fetchPersonCredits(actor.name) }
                .getOrElse {
                    PersonCreditsResponse(
                        person = PersonInfo(
                            name = actor.name,
                            photo = actor.photo,
                        ),
                        cast = emptyList(),
                    )
                }
            _uiState.value = _uiState.value.copy(
                actorCredits = result,
                isActorLoading = false,
            )
        }
    }

    fun closeActorModal() {
        _uiState.value = _uiState.value.copy(
            selectedActor = null,
            actorCredits = null,
            isActorLoading = false,
        )
    }

    private fun loadStreams(type: String, streamId: String, label: String?) {
        streamsJob?.cancel()
        _uiState.value = _uiState.value.copy(
            selectedEpisodeId = streamId,
            selectedEpisodeLabel = label,
            isStreamsLoading = true,
            streamsError = null,
            streams = emptyList(),
            selectedStreamUrl = null,
            addonStatuses = emptyList(),
            selectedAddonFilterId = null,
            showAllStreams = true,
            subtitles = emptyList(),
            selectedSubtitle = null,
        )

        streamsJob = viewModelScope.launch {
            val subsDeferred = async {
                runCatching {
                    repository.fetchSubtitles(type, streamId, meta = _uiState.value.meta)
                }.getOrDefault(emptyList())
            }
            try {
                val rawStreams = repository.fetchStreamsStreaming(
                    type = type,
                    id = streamId,
                    meta = _uiState.value.meta,
                    onStreamsBatch = { batch ->
                        val resolvedBatch = batch.mapNotNull { StreamUrlResolver.resolve(it) }
                        if (resolvedBatch.isNotEmpty()) {
                            val merged = (_uiState.value.streams + resolvedBatch)
                            val autoPick = _uiState.value.selectedStreamUrl
                                ?: StreamUrlResolver.sortStreamsForResourceBox(merged, null).firstOrNull { it.isPlayable }?.playableUrl
                            val sorted = StreamUrlResolver.sortStreamsForResourceBox(merged, autoPick)
                            AppLogger.streams("onStreamsBatch raw=${batch.size} resolved=${resolvedBatch.size} displayed=${sorted.size}")
                            _uiState.value = _uiState.value.copy(
                                streams = sorted,
                                selectedStreamUrl = autoPick,
                            )
                        }
                    },
                    onAddonStatus = { status ->
                        val currentList = _uiState.value.addonStatuses.toMutableList()
                        val idx = currentList.indexOfFirst { it.id == status.id }
                        if (idx >= 0) currentList[idx] = status else currentList.add(status)
                        _uiState.value = _uiState.value.copy(addonStatuses = currentList)
                    },
                )

                val allResolved = _uiState.value.streams + rawStreams.mapNotNull { StreamUrlResolver.resolve(it) }
                val finalSelected = _uiState.value.selectedStreamUrl
                    ?: StreamUrlResolver.sortStreamsForResourceBox(allResolved, null).firstOrNull { it.isPlayable }?.playableUrl
                val sortedFinal = StreamUrlResolver.sortStreamsForResourceBox(allResolved, finalSelected)
                AppLogger.streams("loadStreams complete id=$streamId raw=${rawStreams.size} totalDisplayed=${sortedFinal.size} playable=${sortedFinal.count { it.isPlayable }}")
                val subs = subsDeferred.await()
                _uiState.value = _uiState.value.copy(
                    streams = sortedFinal,
                    selectedStreamUrl = finalSelected,
                    subtitles = subs,
                    selectedSubtitle = subs.firstOrNull { it.name.contains("english", true) } ?: subs.firstOrNull(),
                    isStreamsLoading = false,
                    streamsError = null,
                )
            } catch (e: Exception) {
                AppLogger.streamsError("loadStreams failed id=$streamId", e)
                _uiState.value = _uiState.value.copy(
                    isStreamsLoading = false,
                    streamsError = ApiErrorParser.format(e, "Streams error"),
                )
            }
        }
    }
}
