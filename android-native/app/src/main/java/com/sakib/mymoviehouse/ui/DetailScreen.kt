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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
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
import com.sakib.mymoviehouse.data.model.CastMember
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.ui.components.BackendErrorCard
import com.sakib.mymoviehouse.ui.components.PosterGlassCard
import com.sakib.mymoviehouse.ui.components.ServerWakeLoadingCard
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
    onPlayStream: (stream: ResolvedStream, playTitle: String, meta: Meta?, episodeLabel: String?) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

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
                        .height(318.dp),
                ) {
                    val backdropUrl = meta?.bestBackdrop
                    if (!backdropUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(backdropUrl)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(true)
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

                    // Poster + Headline + Play CTA floating at bottom of banner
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
                            if (!meta?.poster.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(meta?.poster)
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .diskCachePolicy(CachePolicy.ENABLED)
                                        .crossfade(true)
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
                                if (state.streams.isNotEmpty()) {
                                    val firstStream = state.streams.first()
                                    AccentPillButton(
                                        onClick = {
                                            val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                                            onPlayStream(firstStream, titleText, meta, state.selectedEpisodeLabel)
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
                    BackendErrorCard(
                        title = "Metadata Connection Issue",
                        message = state.metaError.orEmpty(),
                        onRetry = { viewModel.load(type = type, id = id, initialPreview = initialPreview) },
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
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

            // Cast Row (tap an actor to see their filmography)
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
                            items(meta.cast.take(15), key = { "${it.name}_${it.character.orEmpty()}" }) { actor ->
                                CastChipCard(
                                    actor = actor,
                                    onClick = { viewModel.openActorCredits(actor) },
                                )
                            }
                        }
                    }
                }
            }

            // Series Seasons & Episodes Selector
            if (meta?.type == "series" || meta?.type == "tv") {
                val seasons = meta.seasons.ifEmpty {
                    listOf(com.sakib.mymoviehouse.data.model.Season(seasonNumber = 1, name = "Season 1"))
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
                            items(seasons, key = { it.seasonNumber }) { season ->
                                val selected = state.selectedSeason == season.seasonNumber
                                if (selected) {
                                    AccentPillButton(onClick = { viewModel.selectSeason(season.seasonNumber) }) {
                                        Text(
                                            text = season.name ?: "Season ${season.seasonNumber}",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                        )
                                    }
                                } else {
                                    GlassPillButton(onClick = { viewModel.selectSeason(season.seasonNumber) }) {
                                        Text(
                                            text = season.name ?: "Season ${season.seasonNumber}",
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
                                items(state.episodes, key = { "${it.seasonNumber}_${it.episodeNumber}_${it.id}" }) { ep ->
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

            // Available Streams Header
            item(key = "streams_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Available Sources (${state.streams.size})",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = state.selectedEpisodeLabel
                                ?: "Sorted: Custom FTP • Direct Links • Embeds",
                            color = GlassColors.TextTertiary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    GlassPillButton(onClick = { viewModel.refreshStreams() }) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(Icons.Filled.Refresh, "Reload sources", tint = GlassColors.TextSecondary, modifier = Modifier.size(14.dp))
                            Text("Refresh", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Streams Loading / Error / List
            if (state.isStreamsLoading) {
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
                                    "Checking Stremio/Nuvio addons, FTP, Emby, and CloudStream (.cs3) plugins...",
                                    color = GlassColors.TextSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            } else if (!state.streamsError.isNullOrBlank()) {
                item(key = "streams_error") {
                    BackendErrorCard(
                        title = "Could not load sources",
                        message = state.streamsError.orEmpty(),
                        onRetry = { viewModel.refreshStreams() },
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                }
            } else if (state.streams.isEmpty()) {
                item(key = "streams_empty") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        Text(
                            text = "No playable sources found from active addons, FTP, Emby, or CloudStream plugins.",
                            color = GlassColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                items(
                    items = state.streams,
                    key = { "${it.serverLabel}_${it.playableUrl}_${it.qualityBadge}" },
                ) { stream ->
                    StreamSourceCard(
                        stream = stream,
                        onPlay = {
                            val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                            onPlayStream(stream, titleText, meta, state.selectedEpisodeLabel)
                        },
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
                            items(state.similar, key = { "sim_${it.id}_${it.displayTitle}" }) { sim ->
                                PosterGlassCard(meta = sim, onClick = { onMovieClick(sim) })
                            }
                        }
                    }
                }
            }
        }
    }

    // Actor Filmography Modal Sheet
    val actor = state.selectedActor
    if (actor != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeActorModal() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF0C1222),
            contentColor = Color.White,
        ) {
            val credits = state.actorCredits
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(540.dp)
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
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(GlassColors.GlassFillStrong),
                            contentAlignment = Alignment.Center,
                        ) {
                            val photo = credits?.person?.photo ?: actor.photo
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
                        Column {
                            Text(actor.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                            if (!actor.character.isNullOrBlank()) {
                                Text("as ${actor.character}", color = GlassColors.AccentCyan, fontSize = 12.sp)
                            }
                        }
                    }
                    GlassPillButton(onClick = { viewModel.closeActorModal() }) {
                        Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.padding(8.dp).size(18.dp))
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
                            items(castItems, key = { "ac_${it.id}_${it.displayTitle}" }) { creditItem ->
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
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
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
        modifier = Modifier.width(210.dp),
        shape = RoundedCornerShape(20.dp),
        contentPadding = 10.dp,
        borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
        onClick = onClick,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(GlassColors.GlassFill),
                contentAlignment = Alignment.Center,
            ) {
                if (!episode.stillPath.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(episode.stillPath)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .crossfade(true)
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
        }
    }
}

@Composable
private fun StreamSourceCard(
    stream: ResolvedStream,
    onPlay: () -> Unit,
) {
    val borderColor = when {
        stream.isCustomFtp -> GlassColors.Gold.copy(alpha = 0.45f)
        stream.preferLibVlc -> GlassColors.AccentCyan.copy(alpha = 0.38f)
        stream.isEmbed -> GlassColors.GlassBorder
        else -> GlassColors.Emerald.copy(alpha = 0.35f)
    }
    val icon = when {
        stream.isCustomFtp -> Icons.Filled.FolderZip
        stream.isEmbed -> Icons.Filled.Language
        stream.preferLibVlc -> Icons.Filled.Transform
        else -> Icons.Filled.CloudQueue
    }
    val iconTint = when {
        stream.isCustomFtp -> GlassColors.Gold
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

                // Badges Row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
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
                    SourceBadge(
                        text = stream.modeBadge,
                        color = when {
                            stream.isCustomFtp -> GlassColors.Gold.copy(alpha = 0.22f)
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
