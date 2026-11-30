package com.sakib.mymoviehouse.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.WatchProgress
import com.sakib.mymoviehouse.data.remote.StreamUrlResolver
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape
import kotlinx.coroutines.delay
import java.util.Locale

const val DUMMY_VIDEO_URL = "https://storage.googleapis.com/exoplayer-test-media-0/play.mp3"

/**
 * Native Media3 ExoPlayer screen with iOS / VisionOS Liquid Glass controls:
 * - Supports HLS (.m3u8), direct MP4, proxy streams, Live TV IPTV channels, and /api/transcode/stream
 * - Saves Continue Watching progress in PrefsStore for VOD titles
 * - Supports Prev/Next Channel zapping in Live TV mode
 */
@Composable
fun VideoPlayerScreen(
    modifier: Modifier = Modifier,
    streamUrl: String = DUMMY_VIDEO_URL,
    rawUrl: String = streamUrl,
    title: String = "My Movie House",
    isTranscodedInitially: Boolean = false,
    isLiveTv: Boolean = false,
    mediaId: String? = null,
    mediaType: String = "movie",
    posterUrl: String? = null,
    backdropUrl: String? = null,
    episodeLabel: String? = null,
    resumePositionMs: Long = 0L,
    onPrevChannel: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var activeUrl by remember(streamUrl) { mutableStateOf(streamUrl) }
    var isTranscoded by remember(streamUrl, isTranscodedInitially) { mutableStateOf(isTranscodedInitially) }
    var isFullscreen by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember(streamUrl) { mutableStateOf<String?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(resumePositionMs) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }

    val exoPlayer = remember(activeUrl) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent("MyMovieHouse-Android/1.0 (ExoPlayer)")

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(activeUrl))
                prepare()
                if (resumePositionMs > 0L && !isLiveTv) {
                    seekTo(resumePositionMs)
                }
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = error.localizedMessage ?: "Unable to play this stream."
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val curPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val curDur = exoPlayer.duration.coerceAtLeast(0L)
            if (!isLiveTv && !mediaId.isNullOrBlank() && curPos > 5_000L) {
                PrefsStore.saveWatchProgress(
                    WatchProgress(
                        id = mediaId,
                        type = mediaType,
                        title = title,
                        poster = posterUrl,
                        backdrop = backdropUrl,
                        streamUrl = activeUrl,
                        rawUrl = rawUrl,
                        isTranscoded = isTranscoded,
                        episodeLabel = episodeLabel,
                        positionMs = curPos,
                        durationMs = curDur,
                    )
                )
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Poll playback position & persist VOD Continue Watching periodically
    LaunchedEffect(exoPlayer, isScrubbing) {
        var tick = 0
        while (true) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val d = exoPlayer.duration
                if (d > 0) durationMs = d
            }
            tick++
            if (tick % 12 == 0 && !isLiveTv && !mediaId.isNullOrBlank() && positionMs > 5_000L) {
                PrefsStore.saveWatchProgress(
                    WatchProgress(
                        id = mediaId,
                        type = mediaType,
                        title = title,
                        poster = posterUrl,
                        backdrop = backdropUrl,
                        streamUrl = activeUrl,
                        rawUrl = rawUrl,
                        isTranscoded = isTranscoded,
                        episodeLabel = episodeLabel,
                        positionMs = positionMs,
                        durationMs = durationMs,
                    )
                )
            }
            delay(400)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, isScrubbing) {
        if (controlsVisible && isPlaying && !isScrubbing) {
            delay(3500)
            controlsVisible = false
        }
    }

    LaunchedEffect(isFullscreen) {
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                controlsVisible = !controlsVisible
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering && playbackError == null) {
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(shape = PillShape, contentPadding = 16.dp) {
                    CircularProgressIndicator(
                        color = GlassColors.Accent,
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 3.dp,
                    )
                }
            }
        }

        if (playbackError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Playback Error", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                        Text(playbackError.orEmpty(), color = GlassColors.TextSecondary, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!isTranscoded) {
                                AccentPillButton(
                                    onClick = {
                                        playbackError = null
                                        isBuffering = true
                                        isTranscoded = true
                                        activeUrl = StreamUrlResolver.buildTranscodeUrl(
                                            sourceUrl = rawUrl,
                                            baseUrl = PrefsStore.getBaseUrl(),
                                        )
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Filled.Transform, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text("Transcode via Server", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            GlassPillButton(onClick = onBack) {
                                Text(
                                    "Back",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && playbackError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                // Top Glass Bar
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    shape = PillShape,
                    contentPadding = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassPillButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp).size(18.dp),
                            )
                        }

                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        val modeLabel = when {
                            isLiveTv -> "LIVE TV"
                            isTranscoded -> "Transcoded"
                            activeUrl.contains(".m3u8", ignoreCase = true) -> "HLS"
                            else -> "Direct"
                        }
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(
                                    when {
                                        isLiveTv -> GlassColors.Rose.copy(alpha = 0.28f)
                                        isTranscoded -> GlassColors.AccentCyan.copy(alpha = 0.22f)
                                        else -> GlassColors.GlassFillStrong
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = modeLabel,
                                color = when {
                                    isLiveTv -> GlassColors.Rose
                                    isTranscoded -> GlassColors.AccentCyan
                                    else -> GlassColors.TextSecondary
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Center Transport Pills
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    if (isLiveTv && onPrevChannel != null) {
                        GlassPillButton(onClick = onPrevChannel) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = "Previous Channel",
                                tint = Color.White,
                                modifier = Modifier.padding(14.dp).size(26.dp),
                            )
                        }
                    } else {
                        GlassPillButton(
                            onClick = {
                                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                positionMs = target
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay10,
                                contentDescription = "Rewind 10s",
                                tint = Color.White,
                                modifier = Modifier.padding(14.dp).size(26.dp),
                            )
                        }
                    }

                    GlassPillButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        containerColor = Color.White.copy(alpha = 0.20f),
                        borderColor = Color.White.copy(alpha = 0.35f),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.padding(18.dp).size(36.dp),
                        )
                    }

                    if (isLiveTv && onNextChannel != null) {
                        GlassPillButton(onClick = onNextChannel) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = "Next Channel",
                                tint = Color.White,
                                modifier = Modifier.padding(14.dp).size(26.dp),
                            )
                        }
                    } else {
                        GlassPillButton(
                            onClick = {
                                val maxDur = if (durationMs > 0) durationMs else Long.MAX_VALUE
                                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                                exoPlayer.seekTo(target)
                                positionMs = target
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forward10,
                                contentDescription = "Forward 10s",
                                tint = Color.White,
                                modifier = Modifier.padding(14.dp).size(26.dp),
                            )
                        }
                    }
                }

                // Bottom Seek & Fullscreen Dock
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    contentPadding = 12.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!isLiveTv) {
                            val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
                            val shownPos = if (isScrubbing) scrubPositionMs else positionMs

                            Slider(
                                value = shownPos.toFloat().coerceIn(0f, sliderMax),
                                onValueChange = { newVal ->
                                    isScrubbing = true
                                    scrubPositionMs = newVal.toLong()
                                },
                                onValueChangeFinished = {
                                    exoPlayer.seekTo(scrubPositionMs)
                                    positionMs = scrubPositionMs
                                    isScrubbing = false
                                },
                                valueRange = 0f..sliderMax,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = GlassColors.Accent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isLiveTv) "Live Broadcast"
                                else "${formatDuration(if (isScrubbing) scrubPositionMs else positionMs)} / ${formatDuration(durationMs)}",
                                color = GlassColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!isTranscoded && !isLiveTv) {
                                    GlassPillButton(
                                        onClick = {
                                            isBuffering = true
                                            isTranscoded = true
                                            activeUrl = StreamUrlResolver.buildTranscodeUrl(
                                                sourceUrl = rawUrl,
                                                baseUrl = PrefsStore.getBaseUrl(),
                                            )
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Filled.Transform, "Transcode", tint = GlassColors.AccentCyan, modifier = Modifier.size(14.dp))
                                            Text("Transcode", color = GlassColors.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                GlassPillButton(onClick = { isFullscreen = !isFullscreen }) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = "Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = if (isFullscreen) "Exit" else "Full",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
