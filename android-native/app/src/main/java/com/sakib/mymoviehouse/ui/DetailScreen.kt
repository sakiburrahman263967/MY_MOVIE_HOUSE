package com.sakib.mymoviehouse.ui

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.sakib.mymoviehouse.data.model.AddonScanStatus
import com.sakib.mymoviehouse.data.model.AzNudeImageItem
import com.sakib.mymoviehouse.data.model.CastMember
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.Season
import com.sakib.mymoviehouse.data.model.SubtitleTrack
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.ui.components.AzNudeHubTab
import com.sakib.mymoviehouse.ui.components.AzNudePhotoLightboxDialog
import com.sakib.mymoviehouse.ui.components.BackendErrorCard
import com.sakib.mymoviehouse.ui.components.PosterGlassCard
import com.sakib.mymoviehouse.ui.components.ResourceStreamsBox
import com.sakib.mymoviehouse.ui.components.ServerWakeLoadingCard
import com.sakib.mymoviehouse.ui.components.SpatialBrandingFooter
import com.sakib.mymoviehouse.ui.components.YouTubeTrailerBackdrop
import com.sakib.mymoviehouse.ui.components.azNudeHubItems
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape
import com.sakib.mymoviehouse.viewmodel.DetailViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    type: String,
    id: String,
    initialPreview: Meta? = null,
    viewModel: DetailViewModel = viewModel(),
    onBack: () -> Unit,
    onMovieClick: (Meta) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onPlayStream: (
        stream: ResolvedStream,
        playTitle: String,
        meta: Meta?,
        episodeLabel: String?,
        subtitles: List<SubtitleTrack>,
        allStreams: List<ResolvedStream>,
    ) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isAzNudeItem = id.startsWith("cs:aznude:")
    var azTab by remember(id) { mutableStateOf(AzNudeHubTab.PRIMARY) }
    var lightboxImages by remember { mutableStateOf<List<AzNudeImageItem>>(emptyList()) }
    var lightboxStartIndex by remember { mutableIntStateOf(0) }

    val isDataSaver = remember(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        cm?.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    }

    LaunchedEffect(type, id) {
        viewModel.load(type = type, id = id, initialPreview = initialPreview, isDataSaver = isDataSaver)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.pauseTrailer()
                Lifecycle.Event.ON_RESUME -> viewModel.onLifecycleResume(isDataSaver)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopTrailer()
        }
    }

    val meta = state.meta ?: initialPreview

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Backdrop Hero Banner
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(334.dp),
                ) {
                    val backdropUrl = state.azNudeDetail?.posterUrl ?: meta?.bestBackdrop
                    if (!backdropUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(backdropUrl)
                                .size(720, 480)
                                .allowRgb565(true)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(false)
                                .build(),
                            contentDescription = meta?.displayTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }

                    // Auto Trailer Inline Backdrop Overlay (kept mounted across pause/resume)
                    if (!isAzNudeItem && !state.hasTrailerEnded && (!state.trailerYtId.isNullOrBlank() || !state.trailerDirectUrl.isNullOrBlank())) {
                        YouTubeTrailerBackdrop(
                            ytId = state.trailerYtId,
                            directUrl = state.trailerDirectUrl,
                            isMuted = state.isTrailerMuted,
                            isActive = state.isTrailerPlaying,
                            onEnded = { viewModel.onTrailerEnded() },
                            onFailed = { viewModel.onTrailerError() },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF070A12).copy(alpha = 0.40f),
                                        Color(0xFF070A12).copy(alpha = 0.58f),
                                        Color(0xFF070A12),
                                    )
                                )
                            )
                    )

                    // Top Navigation Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassPillButton(onClick = {
                            viewModel.stopTrailer()
                            onBack()
                        }) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text("Back", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isAzNudeItem && state.isTrailerPlaying) {
                                GlassPillButton(onClick = { viewModel.toggleTrailerMute() }) {
                                    Icon(
                                        imageVector = if (state.isTrailerMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                        contentDescription = if (state.isTrailerMuted) "Unmute trailer" else "Mute trailer",
                                        tint = if (state.isTrailerMuted) GlassColors.TextSecondary else GlassColors.AccentCyan,
                                        modifier = Modifier.padding(9.dp).size(18.dp),
                                    )
                                }
                            }

                            val rating = meta?.displayRating
                            if (!rating.isNullOrBlank()) {
                                GlassPillButton(onClick = {}) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.Star, null, tint = GlassColors.Gold, modifier = Modifier.size(14.dp))
                                        Text("$rating IMDb", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            GlassPillButton(onClick = { viewModel.toggleWatchlist() }) {
                                Icon(
                                    imageVector = if (state.isSavedInWatchlist) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    contentDescription = "Watchlist",
                                    tint = if (state.isSavedInWatchlist) GlassColors.Gold else Color.White,
                                    modifier = Modifier.padding(9.dp).size(18.dp),
                                )
                            }
                        }
                    }

                    // Poster + Headline + Curated Badge + Play CTA floating at bottom of banner
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        GlassCard(
                            modifier = Modifier
                                .width(104.dp)
                                .height(152.dp),
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = 0.dp,
                            borderColor = GlassColors.GlassBorderBright,
                        ) {
                            val posterToShow = state.azNudeDetail?.posterUrl ?: meta?.poster
                            if (!posterToShow.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(posterToShow)
                                        .size(260, 390)
                                        .allowRgb565(true)
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .diskCachePolicy(CachePolicy.ENABLED)
                                        .crossfade(false)
                                        .build(),
                                    contentDescription = meta?.displayTitle,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Movie, null, tint = GlassColors.TextTertiary)
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(GlassColors.Accent.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, null, tint = GlassColors.AccentHover, modifier = Modifier.size(12.dp))
                                    Text(
                                        "Curated by Sakibur Rahman",
                                        color = GlassColors.AccentHover,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }

                            Text(
                                text = meta?.displayTitle ?: "Loading...",
                                color = Color.White,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(
                                    meta?.type?.uppercase(),
                                    meta?.displayYear?.takeIf { it.isNotBlank() },
                                    meta?.runtime?.takeIf { it.isNotBlank() },
                                ).joinToString(" • "),
                                color = GlassColors.AccentCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickPlayStream = state.streams.firstOrNull { it.playableUrl == state.selectedStreamUrl }
                                    ?: state.streams.firstOrNull()
                                if (quickPlayStream != null) {
                                    AccentPillButton(
                                        onClick = {
                                            viewModel.stopTrailer()
                                            val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                                            onPlayStream(quickPlayStream, titleText, meta, state.selectedEpisodeLabel, state.subtitles, state.streams)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Text("Play Now", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (state.isMetaLoading && meta == null) {
                item(key = "meta_loading") {
                    ServerWakeLoadingCard(
                        title = "Loading Title Details...",
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    )
                }
            }

            if (!state.metaError.isNullOrBlank()) {
                item(key = "meta_error") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BackendErrorCard(
                            title = "Metadata Connection Issue",
                            message = state.metaError.orEmpty(),
                            onRetry = { viewModel.load(type = type, id = id, initialPreview = initialPreview, isDataSaver = isDataSaver) },
                            onOpenSettings = onOpenSettings,
                        )
                        if (state.streams.isNotEmpty()) {
                            val directStream = state.streams.first()
                            AccentPillButton(
                                onClick = {
                                    viewModel.stopTrailer()
                                    val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                                    onPlayStream(directStream, titleText, meta, state.selectedEpisodeLabel, state.subtitles, state.streams)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Play Stream Directly", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Synopsis & Genres Glass Card
            item(key = "metadata_card") {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (meta != null && meta.safeGenres.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            meta.safeGenres.take(6).forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(GlassColors.GlassFillStrong)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(genre, color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    if (!meta?.description.isNullOrBlank()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Overview", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(meta?.description.orEmpty(), color = GlassColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                                if (meta?.safeDirector?.isNotEmpty() == true) {
                                    Text(
                                        text = "Director: ${meta.safeDirector.joinToString(", ")}",
                                        color = GlassColors.TextTertiary,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // AZNude Full Movie & Actress Filmography Hub (Movie-Wise Categories + Separated Videos & Images)
            if (isAzNudeItem) {
                azNudeHubItems(
                    detail = state.azNudeDetail,
                    isLoading = state.isAzNudeLoading,
                    selectedTab = azTab,
                    resolvingClipId = state.resolvingClipId,
                    azClipError = state.azClipError,
                    onSelectTab = { azTab = it },
                    onNavigateMeta = onMovieClick,
                    onPlayClip = { clip ->
                        viewModel.stopTrailer()
                        viewModel.resolveAndPlayAzNudeClip(clip) { primary, all, playTitle ->
                            onPlayStream(primary, playTitle, meta, clip.movieTitle, emptyList(), all)
                        }
                    },
                    onOpenLightbox = { imgs, startIdx ->
                        lightboxImages = imgs
                        lightboxStartIndex = startIdx
                    },
                )
            }

            // Cast Row (tap an actor to see their filmography & bio)
            if (meta != null && meta.safeCast.isNotEmpty()) {
                item(key = "cast_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Cast & Filmography",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(
                                items = meta.safeCast.take(15),
                                key = { idx, actor -> "cast_${idx}_${actor.name}_${actor.character.orEmpty()}" },
                            ) { _, actor ->
                                CastChipCard(
                                    actor = actor,
                                    onClick = { viewModel.openActorCredits(actor) },
                                )
                            }
                        }
                    }
                }
            }

            // Series Seasons & Episodes Selector (with safe season guard)
            if (meta?.type == "series" || meta?.type == "tv") {
                val seasons = meta.safeSeasons
                    .filter { it.episodeCount > 0 || !it.name.isNullOrBlank() }
                    .ifEmpty {
                        listOf(Season(seasonNumber = 1, name = "Season 1"))
                    }

                item(key = "series_seasons") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Seasons & Episodes",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(seasons, key = { idx, s -> "sea_${idx}_${s.seasonNumber}" }) { _, season ->
                                val selected = state.selectedSeason == season.seasonNumber
                                val label = buildString {
                                    append(season.name?.takeIf { it.isNotBlank() } ?: "Season ${season.seasonNumber}")
                                    if (season.episodeCount > 0) append(" (${season.episodeCount})")
                                }
                                if (selected) {
                                    AccentPillButton(onClick = { viewModel.selectSeason(season.seasonNumber) }) {
                                        Text(
                                            text = label,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        )
                                    }
                                } else {
                                    GlassPillButton(onClick = { viewModel.selectSeason(season.seasonNumber) }) {
                                        Text(
                                            text = label,
                                            color = GlassColors.TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (state.isEpisodesLoading) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CircularProgressIndicator(color = GlassColors.Accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Loading episodes...", color = GlassColors.TextSecondary, fontSize = 12.sp)
                            }
                        } else if (state.episodes.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    items = state.episodes,
                                    key = { idx, ep -> "ep_${idx}_${ep.seasonNumber}_${ep.episodeNumber}_${ep.id}" },
                                ) { _, ep ->
                                    EpisodeGlassCard(
                                        episode = ep,
                                        selected = state.selectedEpisodeId == ep.id ||
                                            state.selectedEpisodeLabel?.startsWith("S${ep.seasonNumber}E${ep.episodeNumber} ") == true,
                                        onClick = { viewModel.selectEpisode(ep) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // MovieBox & External Subtitles Picker Summary
            if (state.subtitles.isNotEmpty()) {
                item(key = "subtitles_summary") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Subtitles, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Available Subtitles (${state.subtitles.size})",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(state.subtitles, key = { idx, sub -> "sub_${idx}_${sub.id}_${sub.url}" }) { _, sub ->
                                val isSel = state.selectedSubtitle?.url == sub.url
                                GlassPillButton(
                                    onClick = { viewModel.selectSubtitle(sub) },
                                    containerColor = if (isSel) GlassColors.AccentCyan.copy(alpha = 0.25f) else GlassColors.GlassFill,
                                    borderColor = if (isSel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                                ) {
                                    Text(
                                        text = "${sub.name} (${sub.lang.uppercase()})",
                                        color = if (isSel) Color.White else GlassColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Single Scrollable Resources & Streams Container Box
            item(key = "resource_streams_section") {
                val visibleStreams = remember(state.streams, state.selectedAddonFilterId) {
                    if (state.selectedAddonFilterId.isNullOrBlank()) {
                        state.streams
                    } else {
                        state.streams.filter {
                            it.addonId.equals(state.selectedAddonFilterId, true) ||
                                it.addonLabel.contains(state.selectedAddonFilterId.orEmpty(), true)
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (state.addonStatuses.isNotEmpty() || state.streams.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.selectedEpisodeLabel ?: "All Sources & Servers",
                                color = GlassColors.TextTertiary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            GlassPillButton(
                                onClick = { viewModel.openAddonFilterModal() },
                                containerColor = if (!state.selectedAddonFilterId.isNullOrBlank()) {
                                    GlassColors.Accent.copy(alpha = 0.3f)
                                } else {
                                    GlassColors.GlassFill
                                },
                                borderColor = if (!state.selectedAddonFilterId.isNullOrBlank()) {
                                    GlassColors.Accent
                                } else {
                                    GlassColors.GlassBorder
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.FilterList, "Filter Addons", tint = GlassColors.AccentHover, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (state.selectedAddonFilterId.isNullOrBlank()) "Filter Addons" else "Filtered",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    if (!state.streamsError.isNullOrBlank()) {
                        BackendErrorCard(
                            title = "Could not load sources",
                            message = state.streamsError.orEmpty(),
                            onRetry = { viewModel.refreshStreams() },
                            onOpenSettings = onOpenSettings,
                        )
                    }

                    ResourceStreamsBox(
                        streams = visibleStreams,
                        selectedStreamUrl = state.selectedStreamUrl,
                        addonStatuses = state.addonStatuses,
                        isLoading = state.isStreamsLoading,
                        isExpanded = state.isResourcesBoxExpanded,
                        onToggleExpand = { viewModel.toggleResourcesBoxExpanded() },
                        onSelectStream = { stream ->
                            viewModel.selectStream(stream)
                            viewModel.stopTrailer()
                            val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                            onPlayStream(stream, titleText, meta, state.selectedEpisodeLabel, state.subtitles, state.streams)
                        },
                        onRetrySource = { sourceId -> viewModel.retryFailedSource(sourceId) },
                        onRefreshAll = { viewModel.refreshStreams() },
                        maxListHeight = 360.dp,
                    )
                }
            }

            // More Like This
            if (state.similar.isNotEmpty()) {
                item(key = "similar_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "More Like This",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(state.similar, key = { idx, sim -> "sim_${idx}_${sim.id}" }) { _, sim ->
                                PosterGlassCard(meta = sim, onClick = { onMovieClick(sim) })
                            }
                        }
                    }
                }
            }

            item(key = "detail_footer") {
                SpatialBrandingFooter(modifier = Modifier.padding(horizontal = 20.dp))
            }
        }
    }

    // Addon Sources Filter Modal Bottom Sheet
    if (state.showAddonFilterModal) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeAddonFilterModal() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF0C1222),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Filter Addon Sources", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    GlassPillButton(onClick = { viewModel.closeAddonFilterModal() }) {
                        Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.padding(8.dp).size(18.dp))
                    }
                }

                // All Sources row
                val isAll = state.selectedAddonFilterId.isNullOrBlank()
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = 12.dp,
                    borderColor = if (isAll) GlassColors.Accent else GlassColors.GlassBorder,
                    onClick = { viewModel.selectAddonFilter(null) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("All Sources", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("${state.streams.size} total streams available", color = GlassColors.TextTertiary, fontSize = 11.sp)
                        }
                        if (isAll) {
                            Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan)
                        }
                    }
                }

                // Individual addon rows
                val uniqueAddons = state.addonStatuses.ifEmpty {
                    state.streams
                        .groupBy { it.addonId.ifBlank { it.addonLabel } }
                        .map { (idKey, list) ->
                            AddonScanStatus(
                                id = idKey,
                                name = list.firstOrNull()?.addonLabel?.ifBlank { idKey } ?: idKey,
                                status = "ok",
                                count = list.size,
                            )
                        }
                }

                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    itemsIndexed(uniqueAddons, key = { idx, st -> "modal_${idx}_${st.id}" }) { _, status ->
                        val isSel = state.selectedAddonFilterId == status.id
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = 12.dp,
                            borderColor = if (isSel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                            onClick = { viewModel.selectAddonFilter(status.id) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(status.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    val subText = when (status.status) {
                                        "loading" -> "Scanning..."
                                        "error" -> status.error ?: "Failed"
                                        "empty" -> "0 streams • ${status.latencyMs}ms"
                                        else -> "${status.count} streams • ${status.latencyMs}ms"
                                    }
                                    Text(
                                        text = subText,
                                        color = if (status.status == "error") GlassColors.Rose else GlassColors.TextTertiary,
                                        fontSize = 11.sp,
                                    )
                                }
                                if (isSel) {
                                    Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Actor Filmography & Bio Modal Sheet
    val actor = state.selectedActor
    if (actor != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeActorModal() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF0C1222),
            contentColor = Color.White,
        ) {
            val credits = state.actorCredits
            val person = credits?.person
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(580.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(GlassColors.GlassFillStrong),
                            contentAlignment = Alignment.Center,
                        ) {
                            val photo = person?.photo ?: actor.photo
                            if (!photo.isNullOrBlank()) {
                                AsyncImage(
                                    model = photo,
                                    contentDescription = actor.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Icon(Icons.Filled.Person, null, tint = GlassColors.TextSecondary)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(actor.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                            if (!actor.character.isNullOrBlank()) {
                                Text("as ${actor.character}", color = GlassColors.AccentCyan, fontSize = 12.sp)
                            }
                            val bioMeta = listOfNotNull(
                                person?.knownFor?.takeIf { it.isNotBlank() },
                                person?.birthday?.takeIf { it.isNotBlank() }?.let { "Born $it" },
                                person?.placeOfBirth?.takeIf { it.isNotBlank() },
                            ).joinToString(" • ")
                            if (bioMeta.isNotBlank()) {
                                Text(
                                    text = bioMeta,
                                    color = GlassColors.TextTertiary,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    GlassPillButton(onClick = { viewModel.closeActorModal() }) {
                        Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.padding(8.dp).size(18.dp))
                    }
                }

                if (!person?.biography.isNullOrBlank()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = 12.dp,
                    ) {
                        Text(
                            text = person?.biography.orEmpty(),
                            color = GlassColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (state.isActorLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = GlassColors.Accent)
                    }
                } else {
                    val castItems = credits?.cast.orEmpty()
                    if (castItems.isEmpty()) {
                        Text("No filmography titles found.", color = GlassColors.TextSecondary, fontSize = 13.sp)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 104.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            gridItemsIndexed(castItems, key = { idx, it -> "ac_${idx}_${it.id}" }) { _, creditItem ->
                                PosterGlassCard(
                                    meta = creditItem,
                                    cardWidth = null,
                                    onClick = {
                                        viewModel.closeActorModal()
                                        onMovieClick(creditItem)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (lightboxImages.isNotEmpty()) {
        AzNudePhotoLightboxDialog(
            images = lightboxImages,
            initialIndex = lightboxStartIndex,
            onDismiss = { lightboxImages = emptyList() },
        )
    }
}

@Composable
private fun CastChipCard(
    actor: CastMember,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    GlassCard(
        modifier = Modifier.width(126.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = 10.dp,
        onClick = onClick,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(GlassColors.GlassFillStrong),
                contentAlignment = Alignment.Center,
            ) {
                if (!actor.photo.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(actor.photo)
                            .size(160, 160)
                            .allowRgb565(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .crossfade(false)
                            .build(),
                        contentDescription = actor.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Filled.Person, null, tint = GlassColors.TextTertiary)
                }
            }
            Text(
                text = actor.name,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!actor.character.isNullOrBlank()) {
                Text(
                    text = actor.character,
                    color = GlassColors.TextTertiary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EpisodeGlassCard(
    episode: Episode,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    GlassCard(
        modifier = Modifier.width(232.dp),
        shape = RoundedCornerShape(20.dp),
        contentPadding = 10.dp,
        borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassColors.GlassFill),
                contentAlignment = Alignment.Center,
            ) {
                if (!episode.stillPath.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(episode.stillPath)
                            .size(464, 216)
                            .allowRgb565(true)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .crossfade(false)
                            .build(),
                        contentDescription = episode.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Icon(Icons.Filled.PlayArrow, null, tint = GlassColors.TextTertiary)
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(PillShape)
                        .background(if (selected) GlassColors.Accent else Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("E${episode.episodeNumber}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = episode.name.ifBlank { "Episode ${episode.episodeNumber}" },
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            val metaLine = listOfNotNull(
                episode.airDate.takeIf { it.isNotBlank() },
                episode.runtime?.takeIf { it > 0 }?.let { "${it}m" },
            ).joinToString(" • ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    color = GlassColors.AccentCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            if (episode.overview.isNotBlank()) {
                Text(
                    text = episode.overview,
                    color = GlassColors.TextTertiary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun buildPlayTitle(baseTitle: String?, episodeLabel: String?): String {
    val cleanBase = baseTitle?.takeIf { it.isNotBlank() } ?: "My Movie House"
    return if (episodeLabel.isNullOrBlank()) cleanBase else "$cleanBase • $episodeLabel"
}
