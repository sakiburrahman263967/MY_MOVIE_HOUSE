package com.sakib.mymoviehouse.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import com.sakib.mymoviehouse.data.model.Episode
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape
import com.sakib.mymoviehouse.viewmodel.DetailViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    type: String,
    id: String,
    initialPreview: Meta? = null,
    viewModel: DetailViewModel = viewModel(),
    onBack: () -> Unit,
    onPlayStream: (ResolvedStream, String) -> Unit,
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
            contentPadding = PaddingValues(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Backdrop Hero Banner
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp),
                ) {
                    val backdropUrl = meta?.background ?: meta?.poster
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
                                        Color(0xFF070A12).copy(alpha = 0.45f),
                                        Color(0xFF070A12).copy(alpha = 0.55f),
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
                                Text(
                                    text = "Back",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        if (!meta?.imdbRating.isNullOrBlank()) {
                            GlassPillButton(onClick = {}) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = GlassColors.Gold,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "${meta?.imdbRating} IMDb",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    // Poster + Headline floating at bottom of banner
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
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOfNotNull(
                                    meta?.type?.uppercase(),
                                    meta?.displayYear?.takeIf { it.isNotBlank() },
                                    meta?.runtime,
                                ).joinToString(" • "),
                                color = GlassColors.AccentCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (state.streams.isNotEmpty()) {
                                val firstStream = state.streams.first()
                                AccentPillButton(
                                    onClick = {
                                        val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                                        onPlayStream(firstStream, titleText)
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Quick Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Play Now",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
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
                            meta.genres.take(5).forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .clip(PillShape)
                                        .background(GlassColors.GlassFillStrong)
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        color = GlassColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }

                    if (!meta?.description.isNullOrBlank()) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Overview",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                                Text(
                                    text = meta?.description.orEmpty(),
                                    color = GlassColors.TextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                )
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

            // Series Seasons & Episodes Selector
            if (meta?.type == "series") {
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
                                CircularProgressIndicator(
                                    color = GlassColors.Accent,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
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
                                            state.selectedEpisodeLabel?.startsWith("S${ep.seasonNumber}E${ep.episodeNumber}") == true,
                                        onClick = { viewModel.selectEpisode(ep) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Available Streams Header (Stremio + Custom FTP + Emby merged by backend)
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
                            text = "Available Sources",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = state.selectedEpisodeLabel
                                ?: "Merged Stremio Addons, Custom FTP & Emby",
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
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reload sources",
                                tint = GlassColors.TextSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Refresh",
                                color = GlassColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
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
                            CircularProgressIndicator(
                                color = GlassColors.Accent,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                            )
                            Column {
                                Text(
                                    text = "Fetching streams from backend...",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                )
                                Text(
                                    text = "Querying Stremio addons, Custom FTP & Emby",
                                    color = GlassColors.TextTertiary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            } else if (!state.streamsError.isNullOrBlank()) {
                item(key = "streams_error") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Could not load sources", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(state.streamsError.orEmpty(), color = GlassColors.Rose, fontSize = 12.sp)
                        }
                    }
                }
            } else if (state.streams.isEmpty()) {
                item(key = "streams_empty") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    ) {
                        Text(
                            text = "No playable sources returned by backend for this title.",
                            color = GlassColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                items(
                    items = state.streams,
                    key = { "${it.serverLabel}_${it.playableUrl}" },
                ) { stream ->
                    StreamSourceCard(
                        stream = stream,
                        onPlay = {
                            val titleText = buildPlayTitle(meta?.displayTitle, state.selectedEpisodeLabel)
                            onPlayStream(stream, titleText)
                        },
                    )
                }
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
                        .background(
                            if (selected) GlassColors.Accent else Color.Black.copy(alpha = 0.72f)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "E${episode.episodeNumber}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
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
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(22.dp),
        contentPadding = 14.dp,
        borderColor = if (stream.isTranscoded) GlassColors.AccentCyan.copy(alpha = 0.35f) else GlassColors.GlassBorder,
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
                    Icon(
                        imageVector = if (stream.isTranscoded) Icons.Filled.Transform else Icons.Filled.CloudQueue,
                        contentDescription = null,
                        tint = if (stream.isTranscoded) GlassColors.AccentCyan else GlassColors.AccentHover,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stream.serverLabel,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Badges Row (Quality, Size, Audio, Direct vs Transcode)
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
                        text = if (stream.isTranscoded) "Transcode" else if (stream.isHls) "HLS" else "Direct",
                        color = if (stream.isTranscoded) {
                            GlassColors.AccentCyan.copy(alpha = 0.20f)
                        } else {
                            GlassColors.Emerald.copy(alpha = 0.20f)
                        },
                        textColor = if (stream.isTranscoded) GlassColors.AccentCyan else GlassColors.Emerald,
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
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Play",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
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
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private fun buildPlayTitle(baseTitle: String?, episodeLabel: String?): String {
    val cleanBase = baseTitle?.takeIf { it.isNotBlank() } ?: "My Movie House"
    return if (episodeLabel.isNullOrBlank()) cleanBase else "$cleanBase • $episodeLabel"
}
