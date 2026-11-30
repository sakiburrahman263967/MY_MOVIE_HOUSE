package com.sakib.mymoviehouse.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.sakib.mymoviehouse.data.model.Catalog
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PRESET_STREAMING_PLATFORMS
import com.sakib.mymoviehouse.data.model.PlatformPreset
import com.sakib.mymoviehouse.data.model.WatchProgress
import com.sakib.mymoviehouse.ui.components.PosterGlassCard
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape
import com.sakib.mymoviehouse.viewmodel.HomeCategoryFilter
import com.sakib.mymoviehouse.viewmodel.HomeUiState
import com.sakib.mymoviehouse.viewmodel.HomeViewModel
import com.sakib.mymoviehouse.viewmodel.PlatformShelfState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel(),
    onMovieClick: (Meta) -> Unit = {},
    onResumeProgress: (WatchProgress) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenLiveTv: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val platformState by viewModel.platformState.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val explorerCatalog by viewModel.explorerCatalog.collectAsStateWithLifecycle()
    val explorerItems by viewModel.explorerItems.collectAsStateWithLifecycle()
    val isExplorerLoading by viewModel.isExplorerLoading.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        // VisionOS Header + Search Trigger
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "My-Movie-House",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "VisionOS Spatial Cinema",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlassColors.TextTertiary,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(onClick = onOpenSearch) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = GlassColors.AccentHover,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).size(18.dp),
                        )
                    }
                    GlassPillButton(onClick = { viewModel.load() }) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Sync",
                                tint = GlassColors.TextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Sync",
                                color = GlassColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Category Filter Pills (All, Movies, TV Series, Adult 18+, CloudStream & BDIX)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(HomeCategoryFilter.entries) { filter ->
                    val selected = categoryFilter == filter
                    if (selected) {
                        AccentPillButton(onClick = { viewModel.selectCategory(filter) }) {
                            Text(
                                text = filter.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    } else {
                        GlassPillButton(onClick = { viewModel.selectCategory(filter) }) {
                            Text(
                                text = filter.label,
                                color = GlassColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
        }

        // Main Content Area
        when (val s = state) {
            is HomeUiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassCard(shape = RoundedCornerShape(28.dp), contentPadding = 24.dp) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(color = GlassColors.Accent)
                            Text(
                                text = "Loading Spatial Catalogs...",
                                color = GlassColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            is HomeUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Backend Connection Issue",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                            )
                            Text(
                                text = s.message,
                                color = GlassColors.Rose,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AccentPillButton(onClick = { viewModel.load() }) {
                                    Text(
                                        text = "Retry",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    )
                                }
                                GlassPillButton(onClick = onOpenSettings) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Filled.Settings, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text("Change Server URL", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            is HomeUiState.Success -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (s.featured.isNotEmpty()) {
                        item(key = "hero_carousel") {
                            FeaturedHeroCarousel(
                                featured = s.featured,
                                onMovieClick = onMovieClick,
                            )
                        }
                    }

                    // Live TV Quick Bar
                    item(key = "live_tv_quick_bar") {
                        LiveTvQuickCard(
                            channelCount = s.liveTvChannelCount,
                            onClick = onOpenLiveTv,
                        )
                    }

                    // Continue Watching
                    if (continueWatching.isNotEmpty()) {
                        item(key = "continue_watching") {
                            ContinueWatchingRow(
                                items = continueWatching,
                                onResume = onResumeProgress,
                                onRemove = { viewModel.removeContinueWatching(it) },
                            )
                        }
                    }

                    // My Watchlist
                    if (watchlist.isNotEmpty()) {
                        item(key = "my_watchlist") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "My Watchlist",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 20.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(watchlist, key = { "wl_${it.id}" }) { meta ->
                                        PosterGlassCard(meta = meta, onClick = { onMovieClick(meta) })
                                    }
                                }
                            }
                        }
                    }

                    // Streaming Platforms Shelf (Netflix, Prime, Disney+, Hoichoi, Chorki, Hotstar...)
                    item(key = "streaming_platforms") {
                        StreamingPlatformsSection(
                            state = platformState,
                            onSelectCategory = { viewModel.selectPlatformCategory(it) },
                            onSelectPlatform = { viewModel.selectPlatform(it) },
                            onMovieClick = onMovieClick,
                        )
                    }

                    // Catalog Rows
                    items(
                        items = s.rows,
                        key = { "${it.addonId}_${it.type}_${it.id}" },
                    ) { catalog ->
                        CatalogRowSection(
                            catalog = catalog,
                            onMovieClick = onMovieClick,
                            onSeeMore = { viewModel.openCatalogExplorer(catalog) },
                        )
                    }
                }
            }
        }
    }

    // Catalog "See All" Explorer Bottom Sheet
    val activeExplorer = explorerCatalog
    if (activeExplorer != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeCatalogExplorer() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF0C1222),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(560.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activeExplorer.name,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = activeExplorer.addonName ?: "Catalog Explorer",
                            color = GlassColors.TextTertiary,
                            fontSize = 12.sp,
                        )
                    }
                    GlassPillButton(onClick = { viewModel.closeCatalogExplorer() }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(18.dp),
                        )
                    }
                }

                if (isExplorerLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            color = GlassColors.Accent,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Text("Loading full catalog...", color = GlassColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    items(explorerItems, key = { "exp_${it.id}_${it.displayTitle}" }) { item ->
                        PosterGlassCard(
                            meta = item,
                            cardWidth = null,
                            onClick = {
                                viewModel.closeCatalogExplorer()
                                onMovieClick(item)
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeaturedHeroCarousel(
    featured: List<Meta>,
    onMovieClick: (Meta) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { featured.size })

    LaunchedEffect(featured.size) {
        if (featured.size > 1) {
            while (true) {
                delay(5500)
                val next = (pagerState.currentPage + 1) % featured.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val item = featured[page]
            HeroSlideCard(meta = item, onClick = { onMovieClick(item) })
        }

        if (featured.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(featured.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) GlassColors.Accent else Color.White.copy(alpha = 0.25f)
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSlideCard(
    meta: Meta,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val imageUrl = meta.bestBackdrop

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(218.dp),
        shape = RoundedCornerShape(28.dp),
        contentPadding = 0.dp,
        borderColor = GlassColors.GlassBorderBright,
        onClick = onClick,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageUrl)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .crossfade(true)
                        .build(),
                    contentDescription = meta.displayTitle,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.12f),
                                Color(0xFF070B14).copy(alpha = 0.62f),
                                Color(0xFF070B14).copy(alpha = 0.94f),
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassPillButton(onClick = onClick) {
                        Text(
                            text = if (meta.type == "series" || meta.type == "tv") "SERIES" else "MOVIE",
                            color = GlassColors.AccentCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    val rating = meta.displayRating
                    if (!rating.isNullOrBlank()) {
                        GlassPillButton(onClick = onClick) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.Star, null, tint = GlassColors.Gold, modifier = Modifier.size(12.dp))
                                Text(rating, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (meta.displayYear.isNotBlank()) {
                        Text(meta.displayYear, color = GlassColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                Text(
                    text = meta.displayTitle,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = meta.description.orEmpty(),
                        color = GlassColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                    AccentPillButton(onClick = onClick) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Text("Stream", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTvQuickCard(
    channelCount: Int,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(22.dp),
        contentPadding = 14.dp,
        borderColor = GlassColors.Rose.copy(alpha = 0.35f),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassColors.Rose.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.LiveTv, null, tint = GlassColors.Rose, modifier = Modifier.size(22.dp))
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("Live TV & IPTV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(GlassColors.Rose.copy(alpha = 0.25f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("LIVE", color = GlassColors.Rose, fontSize = 9.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Text(
                        text = if (channelCount > 0) "$channelCount channels ready to stream"
                        else "Watch M3U & Xtream Live Channels",
                        color = GlassColors.TextTertiary,
                        fontSize = 11.sp,
                    )
                }
            }
            GlassPillButton(onClick = onClick) {
                Text(
                    text = "Watch",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingRow(
    items: List<WatchProgress>,
    onResume: (WatchProgress) -> Unit,
    onRemove: (String) -> Unit,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Continue Watching",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { "cw_${it.id}" }) { entry ->
                GlassCard(
                    modifier = Modifier.width(210.dp),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = 10.dp,
                    onClick = { onResume(entry) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(GlassColors.GlassFill),
                        ) {
                            val img = entry.backdrop ?: entry.poster
                            if (!img.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(img)
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .diskCachePolicy(CachePolicy.ENABLED)
                                        .build(),
                                    contentDescription = entry.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Movie, null, tint = GlassColors.TextTertiary)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .clickable { onRemove(entry.id) }
                                    .padding(4.dp)
                            ) {
                                Icon(Icons.Filled.Close, "Remove", tint = Color.White, modifier = Modifier.size(12.dp))
                            }

                            val progressFrac = if (entry.durationMs > 0L) {
                                (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0.03f, 1f)
                            } else 0.15f

                            LinearProgressIndicator(
                                progress = { progressFrac },
                                color = GlassColors.Accent,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(3.dp),
                            )
                        }

                        Text(
                            text = entry.title,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!entry.episodeLabel.isNullOrBlank()) {
                            Text(
                                text = entry.episodeLabel,
                                color = GlassColors.AccentCyan,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingPlatformsSection(
    state: PlatformShelfState,
    onSelectCategory: (String) -> Unit,
    onSelectPlatform: (PlatformPreset) -> Unit,
    onMovieClick: (Meta) -> Unit,
) {
    val platformCats = listOf(
        "all" to "All OTT",
        "global" to "Global",
        "india" to "India",
        "bd" to "Bangladesh",
        "pk" to "Pakistan",
        "adult" to "18+",
    )
    val visiblePlatforms = if (state.category == "all") {
        PRESET_STREAMING_PLATFORMS
    } else {
        PRESET_STREAMING_PLATFORMS.filter { it.category == state.category }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Streaming Platforms",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(platformCats, key = { it.first }) { (key, label) ->
                val selected = state.category == key
                GlassPillButton(
                    onClick = { onSelectCategory(key) },
                    containerColor = if (selected) GlassColors.Accent.copy(alpha = 0.32f) else GlassColors.GlassFill,
                    borderColor = if (selected) GlassColors.Accent else GlassColors.GlassBorder,
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color.White else GlassColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(visiblePlatforms, key = { it.id }) { platform ->
                val active = state.selectedPlatform.id == platform.id
                val accent = Color(platform.accentHex)
                GlassCard(
                    modifier = Modifier.width(136.dp),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = 12.dp,
                    borderColor = if (active) accent else GlassColors.GlassBorder,
                    onClick = { onSelectPlatform(platform) },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = platform.name,
                            color = if (active) Color.White else GlassColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = platform.badge,
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (state.isLoading) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    color = GlassColors.Accent,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = "Loading ${state.selectedPlatform.name} catalog...",
                    color = GlassColors.TextTertiary,
                    fontSize = 12.sp,
                )
            }
        } else if (state.items.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { "plat_${state.selectedPlatform.id}_${it.id}" }) { item ->
                    PosterGlassCard(meta = item, onClick = { onMovieClick(item) })
                }
            }
        }
    }
}

@Composable
private fun CatalogRowSection(
    catalog: Catalog,
    onMovieClick: (Meta) -> Unit,
    onSeeMore: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = catalog.name.ifBlank { "Featured" },
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!catalog.addonName.isNullOrBlank()) {
                    Text(
                        text = catalog.addonName,
                        color = GlassColors.TextTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            GlassPillButton(onClick = onSeeMore) {
                Text(
                    text = "See All",
                    color = GlassColors.AccentHover,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = catalog.items,
                key = { "${catalog.id}_${it.id.ifBlank { it.displayTitle }}" },
            ) { movie ->
                PosterGlassCard(meta = movie, onClick = { onMovieClick(movie) })
            }
        }
    }
}
