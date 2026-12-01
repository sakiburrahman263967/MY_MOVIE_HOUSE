package com.sakib.mymoviehouse.ui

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
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.sakib.mymoviehouse.ui.components.ServerWakeLoadingCard
import com.sakib.mymoviehouse.ui.components.SpatialBrandingFooter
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
    val isAzNudeItem = id.startsWith("cs:aznude:")
    var azTab by remember(id) { mutableStateOf(AzNudeHubTab.PRIMARY) }
    var lightboxImages by remember { mutableStateOf<List<AzNudeImageItem>>(emptyList()) }
    var lightboxStartIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(type, id) {
        viewModel.load(type = type, id = id, initialPreview = initialPreview)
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
                        GlassPillButton(onClick = onBack) {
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
                                val quickPlayStream = state.filteredStreams.firstOrNull() ?: state.streams.firstOrNull()
                                if (quickPlayStream != null) {
                                    AccentPillButton(
                                        onClick = {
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
                            onRetry = { viewModel.load(type = type, id = id, initialPreview = initialPreview) },
                            onOpenSettings = onOpenSettings,
                        )
                        if (state.streams.isNotEmpty()) {
                            val directStream = state.streams.first()
                            AccentPillButton(
                                onClick = {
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
                    if (meta != null && meta.genres.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            meta.genres.take(6).forEach { genre ->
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
                                if (meta?.director?.isNotEmpty() == true) {
                                    Text(
                                        text = "Director: ${meta.director.joinToString(", ")}",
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
            if (meta != null && meta.cast.isNotEmpty()) {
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
                                items = meta.cast.take(15),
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
                val seasons = meta.seasons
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

            // Available Streams Header + Filter Addons button
            item(key = "streams_header") {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Available Sources (${state.totalFilteredCount})",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = buildString {
                                    append(state.selectedEpisodeLabel ?: "Sorted: Emby & FTP • Direct Links • Embeds")
                                    if (!state.selectedAddonFilterId.isNullOrBlank()) {
                                        append(" • Filtered")
                                    }
                                },
                                color = GlassColors.TextTertiary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.addonStatuses.isNotEmpty() || state.streams.isNotEmpty()) {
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
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.FilterList, "Filter Addons", tint = GlassColors.AccentHover, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = if (state.selectedAddonFilterId.isNullOrBlank()) "Filter Addons" else "Filtered",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }

                            GlassPillButton(onClick = { viewModel.refreshStreams() }) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.Refresh, "Reload sources", tint = GlassColors.TextSecondary, modifier = Modifier.size(14.dp))
                                    Text("Refresh", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    // Live Per-Addon Status Chips Row
                    if (state.addonStatuses.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(state.addonStatuses, key = { idx, st -> "st_${idx}_${st.id}" }) { _, status ->
                                AddonScanChip(
                                    status = status,
                                    isSelected = state.selectedAddonFilterId == status.id,
                                    onClick = { viewModel.selectAddonFilter(status.id) },
                                )
                            }
                        }
                    }
                }
            }

            // Streams Loading / Error / List
            if (state.isStreamsLoading && state.streams.isEmpty()) {
                item(key = "streams_loading") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = GlassColors.Accent, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Scanning sources locally...", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    "Checking Stremio/Nuvio addons, MovieBox, Dramachi, FTP, Emby & CloudStream (.cs3)...",
                                    color = GlassColors.TextSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            } else if (!state.streamsError.isNullOrBlank()) {
                item(key = "streams_error") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BackendErrorCard(
                            title = "Could not load sources",
                            message = state.streamsError.orEmpty(),
                            onRetry = { viewModel.refreshStreams() },
                            onOpenSettings = onOpenSettings,
                        )
                        if (state.streams.isNotEmpty()) {
                            val directStream = state.streams.first()
                            AccentPillButton(
                                onClick = {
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
            } else if (state.filteredStreams.isEmpty()) {
                item(key = "streams_empty") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (!state.selectedAddonFilterId.isNullOrBlank()) {
                                    "No streams matched this addon filter. Tap 'All Sources' to clear the filter."
                                } else {
                                    "No playable sources found from active addons, MovieBox, FTP, Emby, or CloudStream plugins."
                                },
                                color = GlassColors.TextSecondary,
                                fontSize = 13.sp,
                            )
                            if (!state.selectedAddonFilterId.isNullOrBlank()) {
                                GlassPillButton(onClick = { viewModel.selectAddonFilter(null) }) {
                                    Text(
                                        "Show All Sources",
                                        color = GlassColors.AccentCyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = state.filteredStreams,
                    key = { idx, it -> "strm_${idx}_${it.addonId}_${it.playableUrl}_${it.qualityBadge}" },
                ) { _, stream ->
                    StreamSourceCard(
                        stream = stream,
                        onPlay = {
                            val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                            onPlayStream(stream, titleText, meta, state.selectedEpisodeLabel, state.subtitles, state.streams)
                        },
                    )
                }

                // Show More / Show Less Toggle (10+ streams parity)
                if (state.totalFilteredCount > 10) {
                    item(key = "streams_show_more_toggle") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            GlassPillButton(onClick = { viewModel.toggleShowAllStreams() }) {
                                Text(
                                    text = if (state.showAllStreams) {
                                        "Show Less (Showing All ${state.totalFilteredCount})"
                                    } else {
                                        "Show More (+${state.totalFilteredCount - 10} more sources)"
                                    },
                                    color = GlassColors.AccentCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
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
private fun AddonScanChip(
    status: AddonScanStatus,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = when {
        isSelected -> GlassColors.AccentCyan.copy(alpha = 0.28f)
        status.status == "ok" -> GlassColors.Emerald.copy(alpha = 0.16f)
        status.status == "error" -> GlassColors.Rose.copy(alpha = 0.16f)
        status.status == "loading" -> GlassColors.Accent.copy(alpha = 0.18f)
        else -> GlassColors.GlassFill
    }
    val borderColor = when {
        isSelected -> GlassColors.AccentCyan
        status.status == "ok" -> GlassColors.Emerald.copy(alpha = 0.55f)
        status.status == "error" -> GlassColors.Rose.copy(alpha = 0.45f)
        else -> GlassColors.GlassBorder
    }
    val textColor = when (status.status) {
        "ok" -> GlassColors.Emerald
        "error" -> GlassColors.Rose
        "loading" -> GlassColors.AccentHover
        else -> GlassColors.TextTertiary
    }

    GlassPillButton(
        onClick = onClick,
        containerColor = bgColor,
        borderColor = borderColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (status.status == "loading") {
                CircularProgressIndicator(
                    color = GlassColors.AccentHover,
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.5.dp,
                )
            }
            Text(
                text = when (status.status) {
                    "ok" -> "${status.name} (${status.count}) • ${status.latencyMs}ms"
                    "loading" -> "${status.name}..."
                    "error" -> "${status.name} !"
                    else -> "${status.name} (0)"
                },
                color = if (isSelected) Color.White else textColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreamSourceCard(
    stream: ResolvedStream,
    onPlay: () -> Unit,
) {
    val borderColor = when {
        stream.isCustomFtp || stream.isEmby -> GlassColors.Gold.copy(alpha = 0.45f)
        stream.preferLibVlc -> GlassColors.AccentCyan.copy(alpha = 0.38f)
        stream.isEmbed -> GlassColors.GlassBorder
        else -> GlassColors.Emerald.copy(alpha = 0.35f)
    }
    val icon = when {
        stream.isCustomFtp || stream.isEmby -> Icons.Filled.FolderZip
        stream.isEmbed -> Icons.Filled.Language
        stream.preferLibVlc -> Icons.Filled.Transform
        else -> Icons.Filled.CloudQueue
    }
    val iconTint = when {
        stream.isCustomFtp || stream.isEmby -> GlassColors.Gold
        stream.isEmbed -> GlassColors.TextSecondary
        stream.preferLibVlc -> GlassColors.AccentCyan
        else -> GlassColors.Emerald
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(22.dp),
        contentPadding = 14.dp,
        borderColor = borderColor,
        onClick = onPlay,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
                    Text(
                        text = stream.serverLabel,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Multi-line FlowRow of Quality / Size / Audio Codec / Language / Dual-Multi-Dubbed / Mode badges
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SourceBadge(
                        text = stream.qualityBadge,
                        color = GlassColors.Accent.copy(alpha = 0.28f),
                        textColor = GlassColors.AccentHover,
                    )
                    if (!stream.sizeBadge.isNullOrBlank()) {
                        SourceBadge(
                            text = stream.sizeBadge,
                            color = GlassColors.GlassFillStrong,
                            textColor = GlassColors.TextSecondary,
                        )
                    }
                    if (!stream.audioBadge.isNullOrBlank()) {
                        SourceBadge(
                            text = stream.audioBadge,
                            color = GlassColors.GlassFillStrong,
                            textColor = GlassColors.Gold,
                        )
                    }
                    if (stream.languageLabel.isNotBlank() && !stream.languageLabel.equals("Unknown", ignoreCase = true)) {
                        SourceBadge(
                            text = stream.languageLabel,
                            color = if (stream.isDualAudio || stream.isMultiAudio) {
                                GlassColors.AccentCyan.copy(alpha = 0.22f)
                            } else {
                                Color(0xFF9333EA).copy(alpha = 0.24f)
                            },
                            textColor = if (stream.isDualAudio || stream.isMultiAudio) {
                                GlassColors.AccentCyan
                            } else {
                                Color(0xFFD8B4FE)
                            },
                        )
                    }
                    if (stream.isDualAudio && !stream.languageLabel.contains("Dual", ignoreCase = true)) {
                        SourceBadge(
                            text = "Dual Audio",
                            color = GlassColors.AccentCyan.copy(alpha = 0.20f),
                            textColor = GlassColors.AccentCyan,
                        )
                    } else if (stream.isMultiAudio && !stream.languageLabel.contains("Multi", ignoreCase = true)) {
                        SourceBadge(
                            text = "Multi Audio",
                            color = GlassColors.AccentCyan.copy(alpha = 0.20f),
                            textColor = GlassColors.AccentCyan,
                        )
                    }
                    if (stream.isDubbed && !stream.languageLabel.contains("Dub", ignoreCase = true)) {
                        SourceBadge(
                            text = "Dubbed",
                            color = GlassColors.Gold.copy(alpha = 0.20f),
                            textColor = GlassColors.Gold,
                        )
                    }
                    SourceBadge(
                        text = stream.modeBadge,
                        color = when {
                            stream.isCustomFtp || stream.isEmby -> GlassColors.Gold.copy(alpha = 0.22f)
                            stream.isEmbed -> Color.White.copy(alpha = 0.12f)
                            stream.preferLibVlc -> GlassColors.AccentCyan.copy(alpha = 0.20f)
                            else -> GlassColors.Emerald.copy(alpha = 0.20f)
                        },
                        textColor = iconTint,
                    )
                }

                Text(
                    text = stream.detailsLine,
                    color = GlassColors.TextTertiary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AccentPillButton(onClick = onPlay) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(if (stream.isEmbed) "Open" else "Play", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SourceBadge(
    text: String,
    color: Color,
    textColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(PillShape)
            .background(color)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text = text, color = textColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

private fun buildPlayTitle(baseTitle: String?, episodeLabel: String?): String {
    val cleanBase = baseTitle?.takeIf { it.isNotBlank() } ?: "My Movie House"
    return if (episodeLabel.isNullOrBlank()) cleanBase else "$cleanBase • $episodeLabel"
}
