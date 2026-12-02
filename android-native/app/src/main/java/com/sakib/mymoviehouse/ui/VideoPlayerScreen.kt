package com.sakib.mymoviehouse.ui

import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.drawable.Icon as AndroidIcon
import android.media.audiofx.BassBoost
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sakib.mymoviehouse.data.local.LocalCloudstreamProxy
import com.sakib.mymoviehouse.data.local.PrefsStore
import com.sakib.mymoviehouse.data.model.AddonScanStatus
import com.sakib.mymoviehouse.data.model.IptvChannel
import com.sakib.mymoviehouse.data.model.SubtitleTrack
import com.sakib.mymoviehouse.data.model.WatchProgress
import com.sakib.mymoviehouse.data.remote.HttpClients
import com.sakib.mymoviehouse.data.remote.ResolvedStream
import com.sakib.mymoviehouse.data.remote.StreamUrlResolver
import com.sakib.mymoviehouse.data.repository.HomeRepository
import com.sakib.mymoviehouse.ui.components.ResourceStreamsBox
import com.sakib.mymoviehouse.ui.theme.AccentPillButton
import com.sakib.mymoviehouse.ui.theme.GlassCard
import com.sakib.mymoviehouse.ui.theme.GlassColors
import com.sakib.mymoviehouse.ui.theme.GlassPillButton
import com.sakib.mymoviehouse.ui.theme.PillShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.Locale
import kotlin.math.roundToInt

const val DUMMY_VIDEO_URL = "https://storage.googleapis.com/exoplayer-test-media-0/play.mp3"

private enum class PlayerSheetMode {
    NONE,
    SERVERS,
    COLOR_EQ,
    AUDIO,
    SUBTITLES,
    QUALITY,
    SPEED,
    AB_LOOP,
    CHANNELS,
    CONTROL_PANEL,
}

private val ASPECT_MODES = listOf("Fit", "Fill", "16:9", "4:3", "21:9")
private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
private val PotAmber = Color(0xFFF59E0B)
private val PotAmberLight = Color(0xFFFCD34D)

/**
 * 100% On-Device PotPlayer Clone built on Dual Hardware Engines (LibVLC HW + Media3 ExoPlayer):
 * - Emby MediaSourceId direct streaming, MovieBox signed CDN, BDIX FTP, Stremio, CloudStream .cs3
 * - In-player Server Switcher (⚡ Server) + automatic/manual Try Next Server
 * - Video Color Equalizer (10 Cinema presets + Intensity scaling + Brightness/Contrast/Saturation/Sharpness + Hold Compare)
 * - Master Volume 0%–200% Boost + Sound Modes (Clean, Deep Bass Boost, 8D Mode, Big Cinema Hall)
 * - Subtitles Engine (Embedded + Online MovieBox + Custom .SRT/.VTT Upload + Sync Offset ±0.5s + Size S/M/L/XL)
 * - Quality / Resolution selector (HLS adaptive), Speed, Aspect Ratio, A-B Repeat, Frame Step, Stop, Remaining Time toggle
 * - Touch Gestures: Double-Tap Left/Right ±10s seek, Vertical Left/Right Swipe Brightness & Volume, PiP, External Player
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoPlayerScreen(
    modifier: Modifier = Modifier,
    streamUrl: String = DUMMY_VIDEO_URL,
    rawUrl: String = streamUrl,
    headersJson: String = "",
    subtitlesJson: String = "",
    allStreams: List<ResolvedStream> = emptyList(),
    title: String = "My Movie House",
    preferLibVlcInitially: Boolean = false,
    isLiveTv: Boolean = false,
    mediaId: String? = null,
    mediaType: String = "movie",
    posterUrl: String? = null,
    backdropUrl: String? = null,
    episodeLabel: String? = null,
    resumePositionMs: Long = 0L,
    liveChannels: List<IptvChannel> = emptyList(),
    onSelectLiveChannel: ((Int) -> Unit)? = null,
    onPrevChannel: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    onBack: () -> Unit = {},
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()

    val homeRepository = remember { HomeRepository() }
    var liveRawStreams by remember(allStreams, mediaId) { mutableStateOf(allStreams) }
    var activeStreamUrl by remember(streamUrl) { mutableStateOf(streamUrl) }
    var activeRawUrl by remember(rawUrl, streamUrl) { mutableStateOf(rawUrl) }
    var activeHeaders by remember(headersJson) { mutableStateOf(parseHeadersJson(headersJson)) }

    val sortedStreams = remember(liveRawStreams, activeStreamUrl) {
        StreamUrlResolver.sortStreamsForResourceBox(
            liveRawStreams,
            activeStreamUrl.takeIf { it != DUMMY_VIDEO_URL },
        )
    }
    val initialStreamObj = remember(streamUrl, allStreams) {
        allStreams.firstOrNull { it.playableUrl == streamUrl }
    }

    var playerAddonStatuses by remember(mediaId) { mutableStateOf<List<AddonScanStatus>>(emptyList()) }
    var isScanningResources by remember(mediaId) { mutableStateOf(false) }
    var hasManualChoice by remember(mediaId, streamUrl) {
        mutableStateOf(streamUrl != DUMMY_VIDEO_URL && streamUrl.isNotBlank())
    }
    var resourcesBoxExpanded by remember(mediaId) { mutableStateOf(true) }
    var resourcesBoxManualOpen by remember(mediaId) { mutableStateOf(false) }
    var resourceReloadNonce by remember { mutableIntStateOf(0) }

    var activeServerLabel by remember(initialStreamObj, isLiveTv) {
        mutableStateOf(
            initialStreamObj?.serverLabel ?: if (isLiveTv) "Live TV" else "Direct Stream"
        )
    }
    var activeQualityBadge by remember(initialStreamObj) { mutableStateOf(initialStreamObj?.qualityBadge ?: "HD") }
    var activeSizeBadge by remember(initialStreamObj) { mutableStateOf(initialStreamObj?.sizeBadge) }
    val failedUrls = remember(mediaId, title) { mutableStateListOf<String>() }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val externalSubtitles = remember(subtitlesJson) { parseSubtitlesJson(subtitlesJson) }
    val initialPreferVlc = remember(activeStreamUrl, preferLibVlcInitially, initialStreamObj) {
        initialStreamObj?.preferLibVlc ?: (
            preferLibVlcInitially ||
                activeStreamUrl.contains(".mkv", ignoreCase = true) ||
                activeStreamUrl.contains(".avi", ignoreCase = true) ||
                activeStreamUrl.contains(".ts", ignoreCase = true) ||
                activeStreamUrl.contains("/emby/Videos/", ignoreCase = true)
            )
    }

    var useLibVlc by remember(activeStreamUrl, initialPreferVlc) { mutableStateOf(initialPreferVlc) }
    var isFullscreen by remember(streamUrl) { mutableStateOf(true) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember(activeStreamUrl, useLibVlc, reloadNonce) { mutableStateOf<String?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(resumePositionMs) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var showRemaining by remember { mutableStateOf(false) }

    // PotPlayer OSD & Gesture HUD
    var osdMessage by remember { mutableStateOf<String?>(null) }
    var osdNonce by remember { mutableIntStateOf(0) }
    val showOsd: (String) -> Unit = { msg ->
        osdMessage = msg
        osdNonce++
    }
    var seekPulseText by remember { mutableStateOf<String?>(null) }
    var seekPulseNonce by remember { mutableIntStateOf(0) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudIsVolume by remember { mutableStateOf(true) }
    var gestureHudRatio by remember { mutableFloatStateOf(0.5f) }
    var gestureHudNonce by remember { mutableIntStateOf(0) }

    // Audio Boost (0–200%) & Sound Modes
    var volumePct by remember { mutableIntStateOf(100) }
    var isMuted by remember { mutableStateOf(false) }
    var audioMode by remember { mutableStateOf(PrefsStore.getAudioMode()) } // normal | bass | 8d | hall

    // Video Color Equalizer & Presets (persisted via PrefsStore)
    var eqPreset by remember { mutableStateOf(PrefsStore.getEqPreset()) }
    var eqIntensity by remember { mutableIntStateOf(PrefsStore.getEqIntensity()) }
    var eqBrightness by remember { mutableIntStateOf(PrefsStore.getEqBrightness()) }
    var eqContrast by remember { mutableIntStateOf(PrefsStore.getEqContrast()) }
    var eqSaturation by remember { mutableIntStateOf(PrefsStore.getEqSaturation()) }
    var eqSharpness by remember { mutableIntStateOf(PrefsStore.getEqSharpness()) }
    var isComparing by remember { mutableStateOf(false) }
    var screenBrightness by remember { mutableFloatStateOf(-1f) }

    // Subtitles state (Embedded + Online MovieBox + Custom .SRT/.VTT)
    var activeSheet by remember { mutableStateOf(PlayerSheetMode.NONE) }
    var selectedControlGroup by remember { mutableStateOf<String?>(null) } // null | video | audio | subtitles | servers
    val vpSectionExpanded = remember {
        mutableStateMapOf(
            "vp_eq" to PrefsStore.isSectionExpanded("vp_eq", true),
            "vp_fit_quality" to PrefsStore.isSectionExpanded("vp_fit_quality", false),
            "vp_speed" to PrefsStore.isSectionExpanded("vp_speed", false),
            "vp_ab_loop" to PrefsStore.isSectionExpanded("vp_ab_loop", false),
            "vp_audio_boost" to PrefsStore.isSectionExpanded("vp_audio_boost", true),
            "vp_audio_modes" to PrefsStore.isSectionExpanded("vp_audio_modes", false),
            "vp_audio_tracks" to PrefsStore.isSectionExpanded("vp_audio_tracks", false),
            "vp_sub_cc" to PrefsStore.isSectionExpanded("vp_sub_cc", true),
            "vp_sub_style_sync" to PrefsStore.isSectionExpanded("vp_sub_style_sync", false),
            "vp_sub_tracks" to PrefsStore.isSectionExpanded("vp_sub_tracks", false),
            "vp_server_list" to PrefsStore.isSectionExpanded("vp_server_list", true),
            "vp_engine_switch" to PrefsStore.isSectionExpanded("vp_engine_switch", false),
        )
    }
    val toggleVpSection: (String) -> Unit = { secId ->
        val next = !(vpSectionExpanded[secId] ?: false)
        vpSectionExpanded[secId] = next
        PrefsStore.setSectionExpanded(secId, next)
    }
    val toggleAllVpSections: (List<String>) -> Unit = { targetIds ->
        val anyOpen = targetIds.any { vpSectionExpanded[it] == true }
        val nextState = !anyOpen
        targetIds.forEach { id ->
            vpSectionExpanded[id] = nextState
            PrefsStore.setSectionExpanded(id, nextState)
        }
    }
    var selectedExternalSubUrl by remember { mutableStateOf<String?>(null) }
    var customCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var customSubLabel by remember { mutableStateOf<String?>(null) }
    var subtitleEnabled by remember { mutableStateOf(true) }
    var subtitleOffsetSec by remember { mutableFloatStateOf(0f) }
    var subtitleSize by remember { mutableStateOf(PrefsStore.getSubtitleSize()) } // small | normal | large | xl

    // Playback Speed, Aspect, A-B Loop
    var aspectIndex by remember { mutableIntStateOf(0) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var loopStartMs by remember { mutableStateOf<Long?>(null) }
    var loopEndMs by remember { mutableStateOf<Long?>(null) }

    // Quality selector (HLS/ExoPlayer tracks)
    var selectedVideoHeight by remember { mutableIntStateOf(-1) }

    val srtPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val text = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                if (!text.isNullOrBlank()) {
                    val cues = parseSrtOrVtt(text)
                    customCues = cues
                    customSubLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Custom Subtitle"
                    selectedExternalSubUrl = "custom-local"
                    subtitleEnabled = true
                    showOsd("Loaded ${cues.size} subtitle cues")
                } else {
                    showOsd("Could not read subtitle file")
                }
            }
        }
    }

    val vlcPlayableUrl = remember(activeStreamUrl, activeHeaders) {
        val referer = activeHeaders["Referer"] ?: activeHeaders["referer"]
        val embyToken = activeHeaders["X-Emby-Token"] ?: activeHeaders["x-emby-token"]
        val ua = activeHeaders["User-Agent"] ?: activeHeaders["user-agent"]
        if (!referer.isNullOrBlank() || (!embyToken.isNullOrBlank() && !activeStreamUrl.contains("api_key=", true))) {
            LocalCloudstreamProxy.buildLocalStreamProxyUrl(
                targetUrl = activeStreamUrl,
                referer = referer,
                userAgent = ua,
                embyToken = embyToken,
            )
        } else {
            activeStreamUrl
        }
    }

    // ─── Engine 1: LibVLC (Hardware MKV/AC3/HEVC/DTS/FTP/Emby) ───
    val vlcHolder = remember(vlcPlayableUrl, useLibVlc, reloadNonce) {
        if (!useLibVlc) null
        else {
            val options = arrayListOf(
                "--aout=opensles",
                "--http-reconnect",
                "--network-caching=2500",
                "--no-drop-late-frames",
                "--no-skip-frames",
            )
            val libVlc = LibVLC(context, options)
            val player = MediaPlayer(libVlc)
            val media = Media(libVlc, Uri.parse(vlcPlayableUrl)).apply {
                setHWDecoderEnabled(true, false)
                addOption(":network-caching=2500")
                (activeHeaders["User-Agent"] ?: activeHeaders["user-agent"])?.let {
                    addOption(":http-user-agent=$it")
                }
            }
            player.media = media
            media.release()
            libVlc to player
        }
    }

    // ─── Engine 2: Media3 ExoPlayer (HLS & MP4 + Subtitles + Quality) ───
    val exoPlayer = remember(activeStreamUrl, useLibVlc, activeHeaders, externalSubtitles, reloadNonce) {
        if (useLibVlc) null
        else {
            val ua = activeHeaders["User-Agent"] ?: activeHeaders["user-agent"] ?: "MyMovieHouse-Android/2.0 (ExoPlayer)"
            val cleanHeaders = activeHeaders.toMutableMap().apply {
                activeHeaders["X-Emby-Token"]?.let { tok ->
                    put("X-Emby-Authorization", "MediaBrowser Token=\"$tok\"")
                }
            }
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(20_000)
                .setReadTimeoutMs(30_000)
                .setUserAgent(ua)
            if (cleanHeaders.isNotEmpty()) {
                httpFactory.setDefaultRequestProperties(cleanHeaders)
            }

            val subConfigs = externalSubtitles.mapIndexedNotNull { idx, sub ->
                if (sub.url.isBlank()) null
                else {
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                        .setMimeType(guessSubtitleMime(sub.url))
                        .setLanguage(sub.lang)
                        .setLabel(formatLanguageName(sub.name))
                        .setSelectionFlags(if (idx == 0) C.SELECTION_FLAG_DEFAULT else 0)
                        .build()
                }
            }

            val mediaItem = MediaItem.Builder()
                .setUri(activeStreamUrl)
                .setSubtitleConfigurations(subConfigs)
                .build()

            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .build()
                .apply {
                    setMediaItem(mediaItem)
                    prepare()
                    if (resumePositionMs > 0L && !isLiveTv) {
                        seekTo(resumePositionMs)
                    }
                    playWhenReady = true
                    repeatMode = Player.REPEAT_MODE_OFF
                }
        }
    }

    // ─── Android AudioFX for ExoPlayer (200% Loudness Boost, Deep Bass, Cinema Hall / 8D Reverb) ───
    DisposableEffect(exoPlayer, volumePct, isMuted, audioMode) {
        val exo = exoPlayer
        if (exo == null) {
            onDispose { }
        } else {
            val sid = exo.audioSessionId
            var loudnessEnhancer: LoudnessEnhancer? = null
            var bassBoost: BassBoost? = null
            var presetReverb: PresetReverb? = null

            if (sid != C.AUDIO_SESSION_ID_UNSET && sid != 0) {
                exo.volume = if (isMuted) 0f else (volumePct / 100f).coerceIn(0f, 1f)
                if (!isMuted && volumePct > 100) {
                    runCatching {
                        loudnessEnhancer = LoudnessEnhancer(sid).apply {
                            val boostMb = ((volumePct - 100) * 15).coerceIn(0, 1500)
                            setTargetGain(boostMb)
                            enabled = boostMb > 0
                        }
                    }
                }
                if (audioMode == "bass") {
                    runCatching {
                        bassBoost = BassBoost(0, sid).apply {
                            if (strengthSupported) {
                                setStrength(820.toShort())
                            }
                            enabled = true
                        }
                    }
                } else if (audioMode == "hall" || audioMode == "8d") {
                    runCatching {
                        presetReverb = PresetReverb(0, sid).apply {
                            preset = if (audioMode == "hall") {
                                PresetReverb.PRESET_LARGEHALL
                            } else {
                                PresetReverb.PRESET_PLATE
                            }
                            enabled = true
                        }
                    }
                }
            }

            onDispose {
                runCatching { loudnessEnhancer?.release() }
                runCatching { bassBoost?.release() }
                runCatching { presetReverb?.release() }
            }
        }
    }

    // Sync Volume (0-200%) & SPU Subtitle Delay to LibVLC
    LaunchedEffect(volumePct, isMuted, useLibVlc, vlcHolder) {
        if (useLibVlc) {
            vlcHolder?.second?.let { mp ->
                runCatching { mp.volume = if (isMuted) 0 else volumePct.coerceIn(0, 200) }
            }
        }
    }

    LaunchedEffect(subtitleOffsetSec, useLibVlc, vlcHolder) {
        if (useLibVlc) {
            vlcHolder?.second?.let { mp ->
                runCatching { mp.spuDelay = (subtitleOffsetSec * 1_000_000f).toLong() }
            }
        }
    }

    // Apply Aspect Ratio & Speed whenever changed
    LaunchedEffect(aspectIndex, useLibVlc, vlcHolder) {
        if (useLibVlc) {
            vlcHolder?.second?.let { mp ->
                mp.setVideoScale(
                    when (ASPECT_MODES[aspectIndex]) {
                        "Fill" -> MediaPlayer.ScaleType.SURFACE_FILL
                        "16:9" -> MediaPlayer.ScaleType.SURFACE_16_9
                        "4:3" -> MediaPlayer.ScaleType.SURFACE_4_3
                        "21:9" -> MediaPlayer.ScaleType.SURFACE_235_1
                        else -> MediaPlayer.ScaleType.SURFACE_FIT_SCREEN
                    }
                )
            }
        }
    }

    LaunchedEffect(playbackSpeed, useLibVlc, vlcHolder, exoPlayer) {
        if (useLibVlc) {
            vlcHolder?.second?.rate = playbackSpeed
        } else {
            exoPlayer?.setPlaybackSpeed(playbackSpeed)
        }
    }

    // Auto-dismiss OSD & Gesture HUD
    LaunchedEffect(osdNonce) {
        if (osdMessage != null) {
            delay(1800)
            osdMessage = null
        }
    }
    LaunchedEffect(seekPulseNonce) {
        if (seekPulseText != null) {
            delay(750)
            seekPulseText = null
        }
    }
    LaunchedEffect(gestureHudNonce) {
        if (gestureHudText != null) {
            delay(900)
            gestureHudText = null
        }
    }

    // Helper lambdas targeting whichever engine is currently active
    val seekToMs: (Long) -> Unit = { target ->
        val maxDur = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        val safeTarget = target.coerceIn(0L, maxDur)
        if (useLibVlc) {
            vlcHolder?.second?.time = safeTarget
        } else {
            exoPlayer?.seekTo(safeTarget)
        }
        positionMs = safeTarget
    }

    val togglePlayPause: () -> Unit = {
        if (useLibVlc) {
            vlcHolder?.second?.let { mp ->
                if (mp.isPlaying) {
                    mp.pause()
                    isPlaying = false
                } else {
                    mp.play()
                    isPlaying = true
                }
            }
        } else {
            exoPlayer?.let { exo ->
                if (exo.isPlaying) exo.pause() else exo.play()
            }
        }
    }

    val stopPlayback: () -> Unit = {
        if (useLibVlc) {
            vlcHolder?.second?.let { mp ->
                mp.pause()
                mp.time = 0L
            }
        } else {
            exoPlayer?.let { exo ->
                exo.pause()
                exo.seekTo(0L)
            }
        }
        isPlaying = false
        positionMs = 0L
        showOsd("Stopped")
    }

    val stepFrame: (Int) -> Unit = { dir ->
        val stepMs = 42L * dir
        if (useLibVlc) {
            vlcHolder?.second?.let { mp ->
                if (mp.isPlaying) mp.pause()
                isPlaying = false
            }
        } else {
            exoPlayer?.let { exo ->
                if (exo.isPlaying) exo.pause()
            }
        }
        seekToMs(positionMs + stepMs)
        showOsd(if (dir > 0) "Frame +1" else "Frame -1")
    }

    val applySelectedStream: (ResolvedStream, Boolean) -> Unit = { target, manual ->
        if (manual) hasManualChoice = true
        activeStreamUrl = target.playableUrl
        activeRawUrl = target.rawUrl
        activeHeaders = target.headers
        activeServerLabel = target.serverLabel
        activeQualityBadge = target.qualityBadge
        activeSizeBadge = target.sizeBadge
        useLibVlc = target.preferLibVlc
        playbackError = null
        isBuffering = true
        reloadNonce++
        showOsd("Server: ${target.serverLabel} (${target.qualityBadge})")
    }

    val switchToStream: (ResolvedStream) -> Unit = { target ->
        applySelectedStream(target, true)
    }

    // Parallel live resources scan when entering player without streams or on Refresh
    LaunchedEffect(mediaId, mediaType, isLiveTv, resourceReloadNonce) {
        if (!isLiveTv && !mediaId.isNullOrBlank() && (allStreams.isEmpty() || resourceReloadNonce > 0)) {
            isScanningResources = true
            resourcesBoxExpanded = true
            val batchMutex = Mutex()
            val accumulated = liveRawStreams.toMutableList()
            val statuses = mutableListOf<AddonScanStatus>()
            runCatching {
                homeRepository.fetchStreamsStreaming(
                    type = mediaType,
                    id = mediaId,
                    meta = null,
                    onStreamsBatch = { batch ->
                        val resolvedBatch = batch.mapNotNull { StreamUrlResolver.resolve(it) }
                        if (resolvedBatch.isNotEmpty()) {
                            var autoPickCandidate: ResolvedStream? = null
                            batchMutex.withLock {
                                val existingUrls = accumulated.map { it.playableUrl }.toHashSet()
                                val fresh = resolvedBatch.filter { existingUrls.add(it.playableUrl) }
                                if (fresh.isNotEmpty()) {
                                    accumulated.addAll(fresh)
                                    liveRawStreams = accumulated.toList()
                                    if (!hasManualChoice && activeStreamUrl == DUMMY_VIDEO_URL) {
                                        autoPickCandidate = StreamUrlResolver.sortStreams(accumulated).firstOrNull()
                                    }
                                }
                            }
                            autoPickCandidate?.let { best ->
                                applySelectedStream(best, false)
                            }
                        }
                    },
                    onAddonStatus = { status ->
                        batchMutex.withLock {
                            val idx = statuses.indexOfFirst { it.id == status.id }
                            if (idx >= 0) statuses[idx] = status else statuses.add(status)
                            playerAddonStatuses = statuses.toList()
                        }
                    },
                )
            }
            isScanningResources = false
        }
    }

    val retryFailedPlayerSource: (String) -> Unit = { sourceId ->
        val id = mediaId
        if (!isLiveTv && !id.isNullOrBlank()) {
            coroutineScope.launch {
                val mutex = Mutex()
                val currentStatuses = playerAddonStatuses.toMutableList()
                val accumulated = liveRawStreams.toMutableList()
                runCatching {
                    homeRepository.retrySingleStreamSource(
                        sourceId = sourceId,
                        type = mediaType,
                        id = id,
                        meta = null,
                        onStreamsBatch = { batch ->
                            val resolved = batch.mapNotNull { StreamUrlResolver.resolve(it) }
                            if (resolved.isNotEmpty()) {
                                mutex.withLock {
                                    val urls = accumulated.map { it.playableUrl }.toHashSet()
                                    val fresh = resolved.filter { urls.add(it.playableUrl) }
                                    if (fresh.isNotEmpty()) {
                                        accumulated.addAll(fresh)
                                        liveRawStreams = accumulated.toList()
                                    }
                                }
                            }
                        },
                        onAddonStatus = { status ->
                            mutex.withLock {
                                val idx = currentStatuses.indexOfFirst { it.id == status.id }
                                if (idx >= 0) currentStatuses[idx] = status else currentStatuses.add(status)
                                playerAddonStatuses = currentStatuses.toList()
                            }
                        },
                    )
                }
            }
        }
    }

    // Auto-collapse Resources box and stay out of video's way once playback starts smoothly
    LaunchedEffect(isBuffering, isPlaying, isScanningResources, activeStreamUrl, playbackError) {
        if (!isLiveTv && activeStreamUrl != DUMMY_VIDEO_URL && !isBuffering && isPlaying && playbackError == null && !isScanningResources) {
            delay(650)
            if (!resourcesBoxManualOpen) {
                resourcesBoxExpanded = false
            }
        }
    }

    val launchExternalPlayer: () -> Unit = {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(activeRawUrl.ifBlank { activeStreamUrl }), "video/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            context.startActivity(Intent.createChooser(intent, "Open in VLC / MX / External Player"))
        }.isSuccess
        showOsd(if (launched) "Opening External Player..." else "No external player found")
    }

    // Preset / EQ Helper Functions
    val applyPreset: (EqPreset, Int) -> Unit = { preset, intensity ->
        val clamped = intensity.coerceIn(0, 100)
        val scaled = scalePresetByIntensity(preset, clamped)
        eqPreset = preset.id
        eqIntensity = clamped
        eqBrightness = scaled.b
        eqContrast = scaled.c
        eqSaturation = scaled.s
        eqSharpness = scaled.sh
        PrefsStore.saveEqSettings(preset.id, clamped, scaled.b, scaled.c, scaled.s, scaled.sh)
        showOsd("Preset: ${preset.name} ($clamped%)")
    }

    val updateManualEq: (String, Int) -> Unit = { kind, value ->
        eqPreset = "custom"
        when (kind) {
            "b" -> eqBrightness = value.coerceIn(50, 150)
            "c" -> eqContrast = value.coerceIn(50, 150)
            "s" -> eqSaturation = value.coerceIn(0, 200)
            "sh" -> eqSharpness = value.coerceIn(0, 50)
        }
        PrefsStore.saveEqSettings(eqPreset, eqIntensity, eqBrightness, eqContrast, eqSaturation, eqSharpness)
    }

    val resetEq: () -> Unit = {
        applyPreset(EQ_PRESETS[0], 60)
        showOsd("Video EQ Reset (Normal)")
    }

    // LibVLC lifecycle & events
    DisposableEffect(vlcHolder) {
        val pair = vlcHolder
        if (pair != null) {
            val (libVlc, mp) = pair
            var seekedInitial = false
            mp.setEventListener { event ->
                when (event.type) {
                    MediaPlayer.Event.Opening -> {
                        isBuffering = true
                        playbackError = null
                    }
                    MediaPlayer.Event.Buffering -> {
                        isBuffering = event.buffering < 99f
                    }
                    MediaPlayer.Event.Playing -> {
                        isBuffering = false
                        isPlaying = true
                        playbackError = null
                        val len = mp.length
                        if (len > 0) durationMs = len
                        runCatching { mp.volume = if (isMuted) 0 else volumePct.coerceIn(0, 200) }
                        if (!seekedInitial && resumePositionMs > 0L && !isLiveTv) {
                            seekedInitial = true
                            mp.time = resumePositionMs
                        }
                    }
                    MediaPlayer.Event.Paused -> isPlaying = false
                    MediaPlayer.Event.TimeChanged -> {
                        if (!isScrubbing) {
                            positionMs = event.timeChanged.coerceAtLeast(0L)
                        }
                    }
                    MediaPlayer.Event.LengthChanged -> {
                        if (event.lengthChanged > 0L) durationMs = event.lengthChanged
                    }
                    MediaPlayer.Event.EndReached -> {
                        isPlaying = false
                        isBuffering = false
                    }
                    MediaPlayer.Event.EncounteredError -> {
                        isBuffering = false
                        isPlaying = false
                        if (!failedUrls.contains(activeStreamUrl)) failedUrls.add(activeStreamUrl)
                        playbackError = "LibVLC could not open this stream URL ($activeServerLabel)."
                    }
                }
            }
            mp.play()

            onDispose {
                val curPos = mp.time.coerceAtLeast(positionMs)
                val curDur = mp.length.coerceAtLeast(durationMs)
                saveVodProgressIfEligible(
                    isLiveTv = isLiveTv,
                    mediaId = mediaId,
                    mediaType = mediaType,
                    title = title,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    streamUrl = activeStreamUrl,
                    rawUrl = activeRawUrl,
                    preferLibVlc = true,
                    headersJson = if (activeHeaders.isEmpty()) "" else Gson().toJson(activeHeaders),
                    episodeLabel = episodeLabel,
                    positionMs = curPos,
                    durationMs = curDur,
                )
                mp.setEventListener(null)
                runCatching { mp.stop() }
                runCatching { mp.detachViews() }
                runCatching { mp.release() }
                runCatching { libVlc.release() }
            }
        } else {
            onDispose { }
        }
    }

    // ExoPlayer lifecycle & events
    DisposableEffect(exoPlayer) {
        val exo = exoPlayer
        if (exo != null) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        playbackError = null
                        durationMs = exo.duration.coerceAtLeast(0L)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    if (!failedUrls.contains(activeStreamUrl)) failedUrls.add(activeStreamUrl)
                    playbackError = error.localizedMessage ?: "ExoPlayer codec/network error. Try LibVLC HW."
                }
            }
            exo.addListener(listener)
            onDispose {
                val curPos = exo.currentPosition.coerceAtLeast(0L)
                val curDur = exo.duration.coerceAtLeast(0L)
                saveVodProgressIfEligible(
                    isLiveTv = isLiveTv,
                    mediaId = mediaId,
                    mediaType = mediaType,
                    title = title,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    streamUrl = activeStreamUrl,
                    rawUrl = activeRawUrl,
                    preferLibVlc = false,
                    headersJson = if (activeHeaders.isEmpty()) "" else Gson().toJson(activeHeaders),
                    episodeLabel = episodeLabel,
                    positionMs = curPos,
                    durationMs = curDur,
                )
                exo.removeListener(listener)
                exo.release()
            }
        } else {
            onDispose { }
        }
    }

    // Periodic VOD progress poll, A-B loop guard, & auto-save
    LaunchedEffect(useLibVlc, vlcHolder, exoPlayer, isScrubbing, loopStartMs, loopEndMs) {
        var tick = 0
        while (true) {
            if (!isScrubbing) {
                val currentPos = if (useLibVlc) {
                    vlcHolder?.second?.let { mp ->
                        val t = mp.time
                        if (t >= 0) positionMs = t
                        val d = mp.length
                        if (d > 0) durationMs = d
                        t
                    } ?: positionMs
                } else {
                    exoPlayer?.let { exo ->
                        val p = exo.currentPosition.coerceAtLeast(0L)
                        positionMs = p
                        val d = exo.duration
                        if (d > 0) durationMs = d
                        p
                    } ?: positionMs
                }

                val lStart = loopStartMs
                val lEnd = loopEndMs
                if (!isLiveTv && lStart != null && lEnd != null && lEnd > lStart && currentPos >= lEnd) {
                    seekToMs(lStart)
                }
            }
            tick++
            if (tick % 12 == 0) {
                saveVodProgressIfEligible(
                    isLiveTv = isLiveTv,
                    mediaId = mediaId,
                    mediaType = mediaType,
                    title = title,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    streamUrl = activeStreamUrl,
                    rawUrl = activeRawUrl,
                    preferLibVlc = useLibVlc,
                    headersJson = if (activeHeaders.isEmpty()) "" else Gson().toJson(activeHeaders),
                    episodeLabel = episodeLabel,
                    positionMs = positionMs,
                    durationMs = durationMs,
                )
            }
            delay(300)
        }
    }

    // Auto-hide controls
    LaunchedEffect(controlsVisible, isPlaying, isScrubbing, activeSheet) {
        if (controlsVisible && isPlaying && !isScrubbing && activeSheet == PlayerSheetMode.NONE) {
            delay(4200)
            controlsVisible = false
        }
    }

    // Fullscreen immersive system bars + restore brightness on dispose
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

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.let { act ->
                act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val lp = act.window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                act.window.attributes = lp
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // System PiP BroadcastReceiver for Live TV Prev / Next channel actions
    DisposableEffect(context, isLiveTv, onPrevChannel, onNextChannel) {
        if (!isLiveTv || (onPrevChannel == null && onNextChannel == null)) {
            onDispose { }
        } else {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        "com.sakib.mymoviehouse.PIP_PREV_CH" -> onPrevChannel?.invoke()
                        "com.sakib.mymoviehouse.PIP_NEXT_CH" -> onNextChannel?.invoke()
                    }
                }
            }
            val filter = IntentFilter().apply {
                addAction("com.sakib.mymoviehouse.PIP_PREV_CH")
                addAction("com.sakib.mymoviehouse.PIP_NEXT_CH")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(receiver, filter)
            }
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    // Active subtitle cue computation (SRT/VTT custom or downloaded MovieBox)
    val activeCueText = remember(positionMs, subtitleOffsetSec, customCues, subtitleEnabled) {
        if (!subtitleEnabled || customCues.isEmpty()) null
        else {
            val tSec = (positionMs / 1000.0) - subtitleOffsetSec.toDouble()
            customCues.firstOrNull { tSec >= it.startSec && tSec <= it.endSec }?.text
        }
    }

    val activePresetObj = remember(eqPreset) { EQ_PRESETS.firstOrNull { it.id == eqPreset } }
    val sepiaAmt = if (isComparing) 0 else (activePresetObj?.let { scalePresetByIntensity(it, eqIntensity).sepia } ?: 0)
    val grayAmt = if (isComparing) 0 else (activePresetObj?.let { scalePresetByIntensity(it, eqIntensity).gray } ?: 0)
    val effectiveBrightness = if (isComparing) 100 else eqBrightness
    val effectiveContrast = if (isComparing) 100 else eqContrast
    val isInPip = activity?.isInPictureInPictureMode == true

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val totalWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val totalHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // ─── Gesture Layer + Video Surfaces ───
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLiveTv, durationMs, useLibVlc, vlcHolder, exoPlayer) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            if (isLiveTv) {
                                togglePlayPause()
                            } else {
                                val relX = offset.x / totalWidthPx
                                when {
                                    relX < 0.36f -> {
                                        seekToMs((positionMs - 10_000L).coerceAtLeast(0L))
                                        seekPulseText = "⏪ -10s"
                                        seekPulseNonce++
                                    }
                                    relX > 0.64f -> {
                                        val maxDur = if (durationMs > 0L) durationMs else Long.MAX_VALUE
                                        seekToMs((positionMs + 10_000L).coerceAtMost(maxDur))
                                        seekPulseText = "+10s ⏩"
                                        seekPulseNonce++
                                    }
                                    else -> {
                                        togglePlayPause()
                                    }
                                }
                            }
                        },
                    )
                }
                .pointerInput(sortedStreams, activeStreamUrl) {
                    var totalDragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalDragX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            totalDragX += dragAmount
                        },
                        onDragEnd = {
                            if (Math.abs(totalDragX) > 60f && sortedStreams.size > 1) {
                                val currentIndex = sortedStreams.indexOfFirst { it.playableUrl == activeStreamUrl }
                                if (currentIndex != -1) {
                                    val nextIdx = if (totalDragX < 0f) {
                                        (currentIndex + 1) % sortedStreams.size
                                    } else {
                                        (currentIndex - 1 + sortedStreams.size) % sortedStreams.size
                                    }
                                    val targetStream = sortedStreams[nextIdx]
                                    switchToStream(targetStream)
                                }
                            }
                        }
                    )
                }
                .pointerInput(activity) {
                    var dragOnLeft = true
                    detectVerticalDragGestures(
                        onDragStart = { startOffset ->
                            dragOnLeft = startOffset.x < totalWidthPx * 0.45f
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val deltaRatio = (-dragAmount / (totalHeightPx * 0.65f))
                            if (dragOnLeft) {
                                val current = if (screenBrightness < 0f) 0.55f else screenBrightness
                                val updated = (current + deltaRatio).coerceIn(0.05f, 1.0f)
                                screenBrightness = updated
                                activity?.let { act ->
                                    val lp = act.window.attributes
                                    lp.screenBrightness = updated
                                    act.window.attributes = lp
                                }
                                gestureHudIsVolume = false
                                gestureHudRatio = updated
                                gestureHudText = "☀ ${(updated * 100).roundToInt()}%"
                                gestureHudNonce++
                            } else {
                                val nextVol = (volumePct + (deltaRatio * 200f).roundToInt()).coerceIn(0, 200)
                                volumePct = nextVol
                                if (isMuted && nextVol > 0) isMuted = false
                                gestureHudIsVolume = true
                                gestureHudRatio = nextVol / 200f
                                gestureHudText = if (nextVol > 100) "🔊 $nextVol% ⚡" else "🔊 $nextVol%"
                                gestureHudNonce++
                            }
                        },
                    )
                }
        ) {
            if (useLibVlc && vlcHolder != null) {
                val mp = vlcHolder.second
                AndroidView(
                    factory = { ctx ->
                        VLCVideoLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            mp.attachViews(this, null, true, false)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (exoPlayer != null) {
                val resizeMode = when (ASPECT_MODES[aspectIndex]) {
                    "Fill" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    "16:9", "21:9" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    "4:3" -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            this.resizeMode = resizeMode
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { view ->
                        view.player = exoPlayer
                        view.resizeMode = resizeMode
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // Visual EQ Filter Scrim (Brightness dim/lift, Contrast punch, Warm/Sepia & B&W feel)
            if (!isComparing && (effectiveBrightness != 100 || effectiveContrast != 100 || sepiaAmt > 0 || grayAmt > 0)) {
                val dimAlpha = if (effectiveBrightness < 100) ((100 - effectiveBrightness) / 100f).coerceIn(0f, 0.55f) else 0f
                val boostAlpha = if (effectiveBrightness > 100) ((effectiveBrightness - 100) / 140f).coerceIn(0f, 0.25f) else 0f
                if (dimAlpha > 0f) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
                }
                if (boostAlpha > 0f) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = boostAlpha)))
                }
                if (sepiaAmt > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFFFFB347).copy(alpha = (sepiaAmt / 100f * 0.28f).coerceIn(0f, 0.25f)))
                    )
                }
                if (grayAmt > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF808080).copy(alpha = (grayAmt / 100f * 0.22f).coerceIn(0f, 0.22f)))
                    )
                }
                if (effectiveContrast > 105) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = ((effectiveContrast - 105) / 250f).coerceIn(0f, 0.14f)))
                    )
                }
            }
        }

        // ─── Live PotPlayer Subtitle Overlay (SRT / WebVTT / MovieBox Online) ───
        if (!activeCueText.isNullOrBlank() && !isInPip) {
            val fontSizeSp = when (subtitleSize) {
                "small" -> 13.sp
                "large" -> 21.sp
                "xl" -> 26.sp
                else -> 17.sp
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (controlsVisible) 152.dp else 32.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.80f))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = activeCueText,
                    color = PotAmberLight,
                    fontSize = fontSizeSp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = (fontSizeSp.value + 5f).sp,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // ─── PotPlayer Top-Left OSD Pill ───
        AnimatedVisibility(
            visible = osdMessage != null && !isInPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 18.dp, top = 74.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.85f))
                    .border(1.dp, PotAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(PotAmber))
                Text(
                    text = osdMessage.orEmpty(),
                    color = PotAmberLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        // ─── Double-Tap ±10s Ripple Pill ───
        AnimatedVisibility(
            visible = seekPulseText != null && !isInPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, PotAmber.copy(alpha = 0.5f), PillShape)
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            ) {
                Text(seekPulseText.orEmpty(), color = PotAmberLight, fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }

        // ─── Vertical Swipe Brightness / Volume HUD ───
        AnimatedVisibility(
            visible = gestureHudText != null && !isInPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (gestureHudIsVolume) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.82f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (gestureHudIsVolume) Icons.Filled.VolumeUp else Icons.Filled.Brightness6,
                    contentDescription = null,
                    tint = PotAmberLight,
                    modifier = Modifier.size(20.dp),
                )
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(84.dp)
                        .clip(PillShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(gestureHudRatio.coerceIn(0f, 1f))
                            .clip(PillShape)
                            .background(PotAmber)
                    )
                }
                Text(
                    text = gestureHudText.orEmpty(),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // ─── Buffering Spinner ───
        val shouldShowResourcesBox = !isLiveTv &&
            !isInPip &&
            playbackError == null &&
            activeSheet == PlayerSheetMode.NONE &&
            (isScanningResources || activeStreamUrl == DUMMY_VIDEO_URL || (isBuffering && (sortedStreams.isNotEmpty() || playerAddonStatuses.isNotEmpty())) || resourcesBoxManualOpen)

        if (isBuffering && playbackError == null && !isInPip && !shouldShowResourcesBox) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlassCard(shape = PillShape, contentPadding = 16.dp) {
                    CircularProgressIndicator(
                        color = PotAmber,
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(PillShape)
                        .background(Color.Black.copy(alpha = 0.78f))
                        .border(1.dp, PotAmber.copy(alpha = 0.35f), PillShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text("Buffering $activeServerLabel...", color = PotAmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ─── Stream Error Recovery Card (Matches Web VideoPlayer.jsx) ───
        if (playbackError != null && !isInPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = GlassColors.Rose.copy(alpha = 0.45f),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Stream Playback Error", color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp)
                            GlassPillButton(onClick = { playbackError = null }) {
                                Icon(Icons.Filled.Close, "Dismiss", tint = Color.White, modifier = Modifier.padding(6.dp).size(16.dp))
                            }
                        }
                        Text(playbackError.orEmpty(), color = GlassColors.Rose, fontSize = 12.sp)

                        val nextUnfailed = sortedStreams.firstOrNull {
                            it.playableUrl != activeStreamUrl && !failedUrls.contains(it.playableUrl)
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (nextUnfailed != null) {
                                AccentPillButton(onClick = { switchToStream(nextUnfailed) }) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.SkipNext, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Text("Try Next Server", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (sortedStreams.size > 1) {
                                GlassPillButton(
                                    onClick = { activeSheet = PlayerSheetMode.SERVERS },
                                    containerColor = GlassColors.Accent.copy(alpha = 0.25f),
                                    borderColor = GlassColors.Accent,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.Dns, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Text("Servers (${sortedStreams.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            GlassPillButton(
                                onClick = {
                                    playbackError = null
                                    isBuffering = true
                                    useLibVlc = !useLibVlc
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.SwapHoriz, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = if (useLibVlc) "Try ExoPlayer" else "Switch to LibVLC HW",
                                        color = GlassColors.AccentCyan,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            GlassPillButton(onClick = launchExternalPlayer) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.OpenInNew, null, tint = PotAmberLight, modifier = Modifier.size(15.dp))
                                    Text("External Player", color = PotAmberLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            GlassPillButton(
                                onClick = {
                                    playbackError = null
                                    isBuffering = true
                                    reloadNonce++
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(Icons.Filled.Refresh, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Text("Retry", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            GlassPillButton(onClick = onBack) {
                                Text(
                                    "Back",
                                    color = GlassColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // ─── PotPlayer Full Controls Overlay ───
        AnimatedVisibility(
            visible = controlsVisible && playbackError == null && !isInPip,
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
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                // ─── Top PotPlayer Header Bar ───
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassPillButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.padding(7.dp).size(18.dp),
                            )
                        }

                        // PotPlayer Amber Badge
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(PotAmber),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("POT", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val engineTag = when {
                                isLiveTv && useLibVlc -> "LIVE • VLC"
                                isLiveTv -> "LIVE TV"
                                useLibVlc -> "LibVLC HW"
                                activeStreamUrl.contains(".m3u8", true) -> "HLS • Exo"
                                else -> "ExoPlayer"
                            }
                            val metaLine = listOfNotNull(
                                activeServerLabel.takeIf { it.isNotBlank() },
                                activeQualityBadge.takeIf { it.isNotBlank() },
                                activeSizeBadge,
                                engineTag,
                            ).joinToString(" • ")
                            Text(
                                text = metaLine,
                                color = PotAmberLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (!isLiveTv && sortedStreams.size > 1) {
                            GlassPillButton(
                                onClick = { activeSheet = PlayerSheetMode.SERVERS },
                                containerColor = GlassColors.Accent.copy(alpha = 0.28f),
                                borderColor = GlassColors.Accent,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.Dns, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        "Server (${sortedStreams.size})",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        if (isLiveTv && liveChannels.isNotEmpty() && onSelectLiveChannel != null) {
                            GlassPillButton(onClick = { activeSheet = PlayerSheetMode.CHANNELS }) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Filled.LiveTv, null, tint = GlassColors.Rose, modifier = Modifier.size(14.dp))
                                    Text("Channels", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // External Player (VLC / MX / System)
                        GlassPillButton(onClick = launchExternalPlayer) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = "External Player",
                                tint = PotAmberLight,
                                modifier = Modifier.padding(7.dp).size(16.dp),
                            )
                        }

                        // PiP (includes Prev/Next channel remote actions when Live TV is active)
                        GlassPillButton(
                            onClick = {
                                controlsVisible = false
                                runCatching {
                                    val builder = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                    if (isLiveTv && liveChannels.size > 1) {
                                        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                        val actions = mutableListOf<RemoteAction>()
                                        if (onPrevChannel != null) {
                                            val pi = PendingIntent.getBroadcast(
                                                context,
                                                101,
                                                Intent("com.sakib.mymoviehouse.PIP_PREV_CH").setPackage(context.packageName),
                                                flags,
                                            )
                                            actions.add(
                                                RemoteAction(
                                                    AndroidIcon.createWithResource(context, android.R.drawable.ic_media_previous),
                                                    "Prev Channel",
                                                    "Previous Live Channel",
                                                    pi,
                                                )
                                            )
                                        }
                                        if (onNextChannel != null) {
                                            val pi = PendingIntent.getBroadcast(
                                                context,
                                                102,
                                                Intent("com.sakib.mymoviehouse.PIP_NEXT_CH").setPackage(context.packageName),
                                                flags,
                                            )
                                            actions.add(
                                                RemoteAction(
                                                    AndroidIcon.createWithResource(context, android.R.drawable.ic_media_next),
                                                    "Next Channel",
                                                    "Next Live Channel",
                                                    pi,
                                                )
                                            )
                                        }
                                        if (actions.isNotEmpty()) builder.setActions(actions)
                                    }
                                    activity?.enterPictureInPictureMode(builder.build())
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureInPictureAlt,
                                contentDescription = "Picture in Picture",
                                tint = Color.White,
                                modifier = Modifier.padding(7.dp).size(16.dp),
                            )
                        }

                        // PotPlayer Control Panel Toggle
                        GlassPillButton(
                            onClick = { activeSheet = PlayerSheetMode.CONTROL_PANEL },
                            containerColor = PotAmber.copy(alpha = 0.22f),
                            borderColor = PotAmber.copy(alpha = 0.55f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "PotPlayer Control Panel",
                                tint = PotAmberLight,
                                modifier = Modifier.padding(7.dp).size(16.dp),
                            )
                        }
                    }
                }

                // ─── Center Transport Pills (Stop, Frame -1, -10s, Play/Pause, +10s, Frame +1) ───
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!isLiveTv) {
                        GlassPillButton(onClick = stopPlayback) {
                            Icon(Icons.Filled.Stop, "Stop", tint = Color.White, modifier = Modifier.padding(10.dp).size(19.dp))
                        }
                        GlassPillButton(onClick = { stepFrame(-1) }) {
                            Icon(Icons.Filled.FastRewind, "Prev Frame", tint = Color.White, modifier = Modifier.padding(10.dp).size(19.dp))
                        }
                    }

                    if (isLiveTv && onPrevChannel != null) {
                        GlassPillButton(onClick = onPrevChannel) {
                            Icon(Icons.Filled.SkipPrevious, "Previous Channel", tint = Color.White, modifier = Modifier.padding(12.dp).size(24.dp))
                        }
                    } else {
                        GlassPillButton(onClick = {
                            seekToMs(positionMs - 10_000L)
                            showOsd("Seek -10s")
                        }) {
                            Icon(Icons.Filled.Replay10, "Rewind 10s", tint = Color.White, modifier = Modifier.padding(12.dp).size(24.dp))
                        }
                    }

                    GlassPillButton(
                        onClick = togglePlayPause,
                        containerColor = PotAmber.copy(alpha = 0.90f),
                        borderColor = PotAmberLight,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.Black,
                            modifier = Modifier.padding(16.dp).size(34.dp),
                        )
                    }

                    if (isLiveTv && onNextChannel != null) {
                        GlassPillButton(onClick = onNextChannel) {
                            Icon(Icons.Filled.SkipNext, "Next Channel", tint = Color.White, modifier = Modifier.padding(12.dp).size(24.dp))
                        }
                    } else {
                        GlassPillButton(onClick = {
                            val maxDur = if (durationMs > 0) durationMs else Long.MAX_VALUE
                            seekToMs((positionMs + 10_000L).coerceAtMost(maxDur))
                            showOsd("Seek +10s")
                        }) {
                            Icon(Icons.Filled.Forward10, "Forward 10s", tint = Color.White, modifier = Modifier.padding(12.dp).size(24.dp))
                        }
                    }

                    if (!isLiveTv) {
                        GlassPillButton(onClick = { stepFrame(1) }) {
                            Icon(Icons.Filled.FastForward, "Next Frame", tint = Color.White, modifier = Modifier.padding(10.dp).size(19.dp))
                        }
                    }
                }

                // ─── Bottom PotPlayer Control Deck ───
                GlassCard(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = 12.dp,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isLiveTv) {
                            val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
                            val shownPos = if (isScrubbing) scrubPositionMs else positionMs

                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val trackWidth = maxWidth
                                Slider(
                                    value = shownPos.toFloat().coerceIn(0f, sliderMax),
                                    onValueChange = { newVal ->
                                        isScrubbing = true
                                        scrubPositionMs = newVal.toLong()
                                    },
                                    onValueChangeFinished = {
                                        seekToMs(scrubPositionMs)
                                        isScrubbing = false
                                    },
                                    valueRange = 0f..sliderMax,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = PotAmber,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                // A-B Loop Visual Markers on Seekbar
                                if (durationMs > 0L) {
                                    loopStartMs?.let { aMs ->
                                        val frac = (aMs.toFloat() / sliderMax).coerceIn(0f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .offset(x = (trackWidth - 6.dp) * frac)
                                                .width(4.dp)
                                                .height(14.dp)
                                                .clip(PillShape)
                                                .background(GlassColors.Emerald)
                                        )
                                    }
                                    loopEndMs?.let { bMs ->
                                        val frac = (bMs.toFloat() / sliderMax).coerceIn(0f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .offset(x = (trackWidth - 6.dp) * frac)
                                                .width(4.dp)
                                                .height(14.dp)
                                                .clip(PillShape)
                                                .background(GlassColors.Rose)
                                        )
                                    }
                                }
                            }
                        }

                        // Timestamp (toggles Total vs Remaining) + Mute/Volume + Engine Switch + Fullscreen
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val currentShown = if (isScrubbing) scrubPositionMs else positionMs
                            val timeText = if (isLiveTv) {
                                "Live Broadcast"
                            } else if (showRemaining) {
                                "${formatDuration(currentShown)} / -${formatDuration((durationMs - currentShown).coerceAtLeast(0L))}"
                            } else {
                                "${formatDuration(currentShown)} / ${formatDuration(durationMs)}"
                            }
                            Text(
                                text = timeText,
                                color = if (showRemaining) PotAmberLight else GlassColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isLiveTv) { showRemaining = !showRemaining }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                GlassPillButton(
                                    onClick = {
                                        isMuted = !isMuted
                                        showOsd(if (isMuted) "Muted" else "Volume: $volumePct%")
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isMuted || volumePct == 0) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                            contentDescription = "Volume",
                                            tint = if (volumePct > 100 && !isMuted) PotAmberLight else Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = if (isMuted) "0%" else "$volumePct%",
                                            color = if (volumePct > 100 && !isMuted) PotAmberLight else Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                GlassPillButton(
                                    onClick = {
                                        isBuffering = true
                                        playbackError = null
                                        useLibVlc = !useLibVlc
                                        showOsd(if (!useLibVlc) "Engine: ExoPlayer" else "Engine: LibVLC HW")
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Filled.SwapHoriz, "Switch Engine", tint = GlassColors.AccentCyan, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = if (useLibVlc) "Use Exo" else "VLC HW",
                                            color = GlassColors.AccentCyan,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }

                                GlassPillButton(onClick = { isFullscreen = !isFullscreen }) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = "Fullscreen",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp),
                                        )
                                        Text(
                                            text = if (isFullscreen) "Exit" else "Full",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        // PotPlayer Feature Bar: Resources, Color/EQ, Audio+Boost, Subtitles, Quality, Speed, Aspect, A-B
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!isLiveTv) {
                                item(key = "ctrl_resources") {
                                    GlassPillButton(
                                        onClick = {
                                            resourcesBoxManualOpen = !resourcesBoxManualOpen
                                            if (resourcesBoxManualOpen) {
                                                resourcesBoxExpanded = true
                                                controlsVisible = false
                                            }
                                        },
                                        containerColor = if (resourcesBoxManualOpen) GlassColors.AccentCyan.copy(alpha = 0.25f) else GlassColors.GlassFill,
                                        borderColor = if (resourcesBoxManualOpen) GlassColors.AccentCyan else GlassColors.GlassBorder,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Filled.Dns, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(14.dp))
                                            Text(
                                                "Resources (${sortedStreams.size})",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                            item(key = "ctrl_eq") {
                                val eqActive = eqPreset != "normal" || eqBrightness != 100 || eqContrast != 100 || eqSaturation != 100
                                GlassPillButton(
                                    onClick = { activeSheet = PlayerSheetMode.COLOR_EQ },
                                    containerColor = if (eqActive) PotAmber.copy(alpha = 0.26f) else GlassColors.GlassFill,
                                    borderColor = if (eqActive) PotAmber else GlassColors.GlassBorder,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.ColorLens, null, tint = PotAmberLight, modifier = Modifier.size(14.dp))
                                        Text("Color / EQ", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            item(key = "ctrl_audio") {
                                GlassPillButton(onClick = { activeSheet = PlayerSheetMode.AUDIO }) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.Audiotrack, null, tint = GlassColors.AccentHover, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = if (audioMode != "normal") "Audio • ${audioMode.uppercase(Locale.US)}" else "Audio",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }

                            item(key = "ctrl_subs") {
                                val subActive = subtitleEnabled && (externalSubtitles.isNotEmpty() || customCues.isNotEmpty())
                                GlassPillButton(
                                    onClick = { activeSheet = PlayerSheetMode.SUBTITLES },
                                    containerColor = if (subActive) PotAmber.copy(alpha = 0.22f) else GlassColors.GlassFill,
                                    borderColor = if (subActive) PotAmber.copy(alpha = 0.7f) else GlassColors.GlassBorder,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.Subtitles, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = if (externalSubtitles.isNotEmpty()) "CC (${externalSubtitles.size})" else "CC",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }

                            if (!useLibVlc && exoPlayer != null) {
                                val hasVideoVariants = exoPlayer.currentTracks.groups.count { it.type == C.TRACK_TYPE_VIDEO && it.length > 1 } > 0
                                if (hasVideoVariants) {
                                    item(key = "ctrl_quality") {
                                        GlassPillButton(onClick = { activeSheet = PlayerSheetMode.QUALITY }) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                Icon(Icons.Filled.HighQuality, null, tint = PotAmberLight, modifier = Modifier.size(14.dp))
                                                Text(
                                                    if (selectedVideoHeight <= 0) "Auto" else "${selectedVideoHeight}p",
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "ctrl_aspect") {
                                GlassPillButton(
                                    onClick = {
                                        aspectIndex = (aspectIndex + 1) % ASPECT_MODES.size
                                        showOsd("Aspect: ${ASPECT_MODES[aspectIndex]}")
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Filled.AspectRatio, null, tint = GlassColors.Gold, modifier = Modifier.size(14.dp))
                                        Text(ASPECT_MODES[aspectIndex], color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            if (!isLiveTv) {
                                item(key = "ctrl_speed") {
                                    GlassPillButton(onClick = { activeSheet = PlayerSheetMode.SPEED }) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Filled.Speed, null, tint = GlassColors.Emerald, modifier = Modifier.size(14.dp))
                                            Text("${playbackSpeed}x", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                item(key = "ctrl_ab") {
                                    val abActive = loopStartMs != null || loopEndMs != null
                                    GlassPillButton(
                                        onClick = { activeSheet = PlayerSheetMode.AB_LOOP },
                                        containerColor = if (abActive) GlassColors.Gold.copy(alpha = 0.25f) else GlassColors.GlassFill,
                                        borderColor = if (abActive) GlassColors.Gold else GlassColors.GlassBorder,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(Icons.Filled.Repeat, null, tint = if (abActive) GlassColors.Gold else GlassColors.TextSecondary, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = when {
                                                    loopStartMs != null && loopEndMs != null -> "A-B ON"
                                                    loopStartMs != null -> "A Set"
                                                    else -> "A-B Loop"
                                                },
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

        // ─── Self-Scrolling In-Player Resource/Streams Box While Loading ───
        AnimatedVisibility(
            visible = shouldShowResourcesBox,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 68.dp),
        ) {
            ResourceStreamsBox(
                streams = liveRawStreams,
                selectedStreamUrl = activeStreamUrl.takeIf { it != DUMMY_VIDEO_URL },
                addonStatuses = playerAddonStatuses,
                isLoading = isScanningResources || activeStreamUrl == DUMMY_VIDEO_URL,
                isExpanded = resourcesBoxExpanded,
                onToggleExpand = {
                    val next = !resourcesBoxExpanded
                    resourcesBoxExpanded = next
                    if (!next) resourcesBoxManualOpen = false
                },
                onSelectStream = { selected ->
                    switchToStream(selected)
                    resourcesBoxManualOpen = false
                },
                onRetrySource = retryFailedPlayerSource,
                onRefreshAll = {
                    resourceReloadNonce++
                },
                title = "Video Resources",
                maxListHeight = 200.dp,
            )
        }
    }

    // ─── Modal Bottom Sheets for All PotPlayer Controls ───
    if (activeSheet != PlayerSheetMode.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = PlayerSheetMode.NONE },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF0C1222),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val sheetTitle = when (activeSheet) {
                        PlayerSheetMode.SERVERS -> "Switch Stream Server (${sortedStreams.size})"
                        PlayerSheetMode.COLOR_EQ -> "Video Color & Equalizer"
                        PlayerSheetMode.AUDIO -> "Audio Boost, Modes & Tracks"
                        PlayerSheetMode.SUBTITLES -> "Subtitles (CC)"
                        PlayerSheetMode.QUALITY -> "Video Quality / Resolution"
                        PlayerSheetMode.SPEED -> "Playback Speed"
                        PlayerSheetMode.AB_LOOP -> "A-B Loop Repeat"
                        PlayerSheetMode.CHANNELS -> "Live TV Channels (${liveChannels.size})"
                        PlayerSheetMode.CONTROL_PANEL -> when (selectedControlGroup) {
                            "video" -> "Video Settings"
                            "audio" -> "Audio Settings"
                            "subtitles" -> "Subtitle Settings"
                            "servers" -> "Servers & Engine"
                            else -> "Player Settings"
                        }
                        PlayerSheetMode.NONE -> ""
                    }
                    Text(
                        text = sheetTitle,
                        color = PotAmberLight,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (activeSheet == PlayerSheetMode.CONTROL_PANEL) {
                            val activeGroupIds = when (selectedControlGroup) {
                                "video" -> buildList {
                                    add("vp_eq")
                                    add("vp_fit_quality")
                                    if (!isLiveTv) {
                                        add("vp_speed")
                                        add("vp_ab_loop")
                                    }
                                }
                                "audio" -> listOf("vp_audio_boost", "vp_audio_modes", "vp_audio_tracks")
                                "subtitles" -> listOf("vp_sub_cc", "vp_sub_style_sync", "vp_sub_tracks")
                                "servers" -> listOf("vp_server_list", "vp_engine_switch")
                                else -> vpSectionExpanded.keys.toList()
                            }
                            val anyOpenInGroup = activeGroupIds.any { vpSectionExpanded[it] == true }
                            GlassPillButton(onClick = { toggleAllVpSections(activeGroupIds) }) {
                                Text(
                                    text = if (anyOpenInGroup) "Collapse All" else "Expand All",
                                    color = GlassColors.AccentCyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                        GlassPillButton(onClick = { activeSheet = PlayerSheetMode.NONE }) {
                            Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.padding(8.dp).size(18.dp))
                        }
                    }
                }

                when (activeSheet) {
                    PlayerSheetMode.SERVERS -> {
                        ServerSwitcherContent(
                            streams = sortedStreams,
                            activeUrl = activeStreamUrl,
                            onSelect = { s ->
                                switchToStream(s)
                                activeSheet = PlayerSheetMode.NONE
                            },
                        )
                    }

                    PlayerSheetMode.COLOR_EQ -> {
                        VideoEqualizerContent(
                            eqPreset = eqPreset,
                            eqIntensity = eqIntensity,
                            brightness = eqBrightness,
                            contrast = eqContrast,
                            saturation = eqSaturation,
                            sharpness = eqSharpness,
                            isComparing = isComparing,
                            onToggleCompare = { isComparing = it },
                            onSelectPreset = { p -> applyPreset(p, eqIntensity) },
                            onChangeIntensity = { newInt ->
                                val curr = EQ_PRESETS.firstOrNull { it.id == eqPreset } ?: EQ_PRESETS[0]
                                applyPreset(curr, newInt)
                            },
                            onChangeSlider = updateManualEq,
                            onReset = resetEq,
                        )
                    }

                    PlayerSheetMode.AUDIO -> {
                        AudioControlsContent(
                            useLibVlc = useLibVlc,
                            vlcPlayer = vlcHolder?.second,
                            exoPlayer = exoPlayer,
                            volumePct = volumePct,
                            isMuted = isMuted,
                            audioMode = audioMode,
                            onChangeVolume = { v ->
                                volumePct = v.coerceIn(0, 200)
                                if (isMuted && v > 0) isMuted = false
                            },
                            onToggleMute = { isMuted = !isMuted },
                            onChangeAudioMode = { mode ->
                                audioMode = mode
                                PrefsStore.setAudioMode(mode)
                                showOsd("Sound Mode: ${mode.uppercase(Locale.US)}")
                            },
                            onOpenExternalPlayer = launchExternalPlayer,
                            onClose = { activeSheet = PlayerSheetMode.NONE },
                        )
                    }

                    PlayerSheetMode.SUBTITLES -> {
                        SubtitleControlsContent(
                            useLibVlc = useLibVlc,
                            vlcPlayer = vlcHolder?.second,
                            exoPlayer = exoPlayer,
                            externalSubtitles = externalSubtitles,
                            selectedExternalSubUrl = selectedExternalSubUrl,
                            customSubLabel = customSubLabel,
                            customCuesCount = customCues.size,
                            subtitleEnabled = subtitleEnabled,
                            subtitleOffsetSec = subtitleOffsetSec,
                            subtitleSize = subtitleSize,
                            onDisableAll = {
                                selectedExternalSubUrl = null
                                customCues = emptyList()
                                customSubLabel = null
                                subtitleEnabled = false
                                if (useLibVlc) vlcHolder?.second?.spuTrack = -1
                                else exoPlayer?.let { exo ->
                                    exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                }
                                showOsd("Subtitles: OFF")
                                activeSheet = PlayerSheetMode.NONE
                            },
                            onPickSrtFile = { srtPickerLauncher.launch(arrayOf("*/*")) },
                            onSelectOnlineSub = { sub ->
                                selectedExternalSubUrl = sub.url
                                subtitleEnabled = true
                                showOsd("Loading ${formatLanguageName(sub.name)}...")
                                coroutineScope.launch {
                                    val txt = runCatching { HttpClients.getString(sub.url, useFastLan = false) }.getOrNull()
                                    if (!txt.isNullOrBlank()) {
                                        val parsed = parseSrtOrVtt(txt)
                                        customCues = parsed
                                        customSubLabel = "${formatLanguageName(sub.name)} (${parsed.size} cues)"
                                        if (useLibVlc) vlcHolder?.second?.spuTrack = -1
                                        else exoPlayer?.let { exo ->
                                            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                        }
                                        showOsd("Subtitles: ${formatLanguageName(sub.name)}")
                                    } else if (useLibVlc) {
                                        runCatching {
                                            vlcHolder?.second?.addSlave(IMedia.Slave.Type.Subtitle, Uri.parse(sub.url), true)
                                        }
                                    } else {
                                        exoPlayer?.let { exo ->
                                            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                .setPreferredTextLanguage(sub.lang)
                                                .build()
                                        }
                                    }
                                }
                                activeSheet = PlayerSheetMode.NONE
                            },
                            onSelectEmbeddedVlc = { trackId, trackName ->
                                selectedExternalSubUrl = null
                                customCues = emptyList()
                                customSubLabel = null
                                subtitleEnabled = true
                                vlcHolder?.second?.spuTrack = trackId
                                showOsd("Subtitles: $trackName")
                                activeSheet = PlayerSheetMode.NONE
                            },
                            onSelectEmbeddedExo = { trackGroup, trackIndex, trackName ->
                                selectedExternalSubUrl = null
                                customCues = emptyList()
                                customSubLabel = null
                                subtitleEnabled = true
                                exoPlayer?.let { player ->
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(trackGroup, trackIndex))
                                        .build()
                                }
                                showOsd("Subtitles: $trackName")
                                activeSheet = PlayerSheetMode.NONE
                            },
                            onChangeOffset = { newOff ->
                                subtitleOffsetSec = ((newOff * 10f).roundToInt() / 10f).coerceIn(-5.0f, 5.0f)
                                showOsd("Sub Delay: ${if (subtitleOffsetSec > 0) "+${subtitleOffsetSec}s" else "${subtitleOffsetSec}s"}")
                            },
                            onChangeSize = { sz ->
                                subtitleSize = sz
                                PrefsStore.setSubtitleSize(sz)
                                showOsd("Sub Size: ${sz.uppercase(Locale.US)}")
                            },
                        )
                    }

                    PlayerSheetMode.QUALITY -> {
                        val exo = exoPlayer
                        val videoGroups = exo?.currentTracks?.groups?.filter { it.type == C.TRACK_TYPE_VIDEO }.orEmpty()
                        LazyColumn(
                            modifier = Modifier.height(300.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            item(key = "q_auto") {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = 12.dp,
                                    borderColor = if (selectedVideoHeight <= 0) PotAmber else GlassColors.GlassBorder,
                                    onClick = {
                                        selectedVideoHeight = -1
                                        exo?.let { player ->
                                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                                .build()
                                        }
                                        showOsd("Quality: Auto (Adaptive)")
                                        activeSheet = PlayerSheetMode.NONE
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text("Auto (Adaptive)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        if (selectedVideoHeight <= 0) Icon(Icons.Filled.CheckCircle, null, tint = PotAmber)
                                    }
                                }
                            }
                            videoGroups.forEachIndexed { gIdx, group ->
                                for (i in 0 until group.length) {
                                    val fmt = group.getTrackFormat(i)
                                    val h = fmt.height
                                    if (h > 0) {
                                        val selected = selectedVideoHeight == h
                                        item(key = "q_${gIdx}_$i") {
                                            GlassCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = 12.dp,
                                                borderColor = if (selected) PotAmber else GlassColors.GlassBorder,
                                                onClick = {
                                                    selectedVideoHeight = h
                                                    exo?.let { player ->
                                                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                                                            .build()
                                                    }
                                                    showOsd("Quality: ${h}p")
                                                    activeSheet = PlayerSheetMode.NONE
                                                },
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    val bitrateStr = if (fmt.bitrate > 0) " • ${fmt.bitrate / 1000} kbps" else ""
                                                    Text("${h}p$bitrateStr", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                                    if (selected) Icon(Icons.Filled.CheckCircle, null, tint = PotAmber)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PlayerSheetMode.SPEED -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(bottom = 24.dp),
                        ) {
                            SPEED_OPTIONS.forEach { spd ->
                                val selected = playbackSpeed == spd
                                GlassPillButton(
                                    onClick = {
                                        playbackSpeed = spd
                                        showOsd("Speed: ${spd}x")
                                        activeSheet = PlayerSheetMode.NONE
                                    },
                                    containerColor = if (selected) PotAmber.copy(alpha = 0.28f) else GlassColors.GlassFill,
                                    borderColor = if (selected) PotAmber else GlassColors.GlassBorder,
                                ) {
                                    Text(
                                        text = "${spd}x",
                                        color = if (selected) PotAmberLight else GlassColors.TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    )
                                }
                            }
                        }
                    }

                    PlayerSheetMode.AB_LOOP -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(bottom = 24.dp),
                        ) {
                            Text(
                                text = "Current Time: ${formatDuration(positionMs)}" +
                                    (loopStartMs?.let { " • A = ${formatDuration(it)}" } ?: "") +
                                    (loopEndMs?.let { " • B = ${formatDuration(it)}" } ?: ""),
                                color = GlassColors.TextSecondary,
                                fontSize = 12.sp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AccentPillButton(onClick = {
                                    loopStartMs = positionMs
                                    showOsd("Loop A: ${formatDuration(positionMs)}")
                                }) {
                                    Text("Mark A", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                                }
                                AccentPillButton(onClick = {
                                    if (loopStartMs == null) loopStartMs = 0L
                                    if (positionMs > (loopStartMs ?: 0L)) {
                                        loopEndMs = positionMs
                                        showOsd("A-B Loop Active")
                                    }
                                }) {
                                    Text("Mark B", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                                }
                                GlassPillButton(onClick = {
                                    loopStartMs = null
                                    loopEndMs = null
                                    showOsd("A-B Loop Cleared")
                                    activeSheet = PlayerSheetMode.NONE
                                }) {
                                    Text("Clear A-B", color = GlassColors.Rose, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                                }
                            }
                        }
                    }

                    PlayerSheetMode.CHANNELS -> {
                        LazyColumn(
                            modifier = Modifier.height(360.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 24.dp),
                        ) {
                            itemsIndexed(liveChannels, key = { idx, ch -> "${ch.id}_$idx" }) { idx, ch ->
                                val isCurrent = ch.url == activeStreamUrl
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = 12.dp,
                                    borderColor = if (isCurrent) GlassColors.Rose else GlassColors.GlassBorder,
                                    onClick = {
                                        onSelectLiveChannel?.invoke(idx)
                                        activeSheet = PlayerSheetMode.NONE
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ch.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (!ch.playlistName.isNullOrBlank()) {
                                                Text(ch.playlistName, color = GlassColors.TextTertiary, fontSize = 10.sp)
                                            }
                                        }
                                        if (isCurrent) {
                                            Text("PLAYING", color = GlassColors.Rose, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PlayerSheetMode.CONTROL_PANEL -> {
                        if (selectedControlGroup == null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 390.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PlayerControlGroupCard(
                                    icon = Icons.Filled.ColorLens,
                                    title = "Video",
                                    subtitle = "Color / EQ • Fit (${ASPECT_MODES[aspectIndex]}) • Speed (${playbackSpeed}x) • A-B Loop",
                                    onClick = { selectedControlGroup = "video" },
                                )
                                PlayerControlGroupCard(
                                    icon = Icons.Filled.Audiotrack,
                                    title = "Audio",
                                    subtitle = "Boost (${if (isMuted) "Muted" else "$volumePct%"}) • Sound Modes (${audioMode.uppercase(Locale.US)}) • Tracks",
                                    onClick = { selectedControlGroup = "audio" },
                                )
                                PlayerControlGroupCard(
                                    icon = Icons.Filled.Subtitles,
                                    title = "Subtitles",
                                    subtitle = "CC (${if (subtitleEnabled) "ON" else "OFF"}) • Font Size (${subtitleSize.uppercase(Locale.US)}) • Tracks",
                                    onClick = { selectedControlGroup = "subtitles" },
                                )
                                PlayerControlGroupCard(
                                    icon = Icons.Filled.Dns,
                                    title = "Servers",
                                    subtitle = "Server List (${sortedStreams.size}) • Engine (${if (useLibVlc) "LibVLC HW" else "ExoPlayer"})",
                                    onClick = { selectedControlGroup = "servers" },
                                )
                            }
                        } else {
                            GlassPillButton(
                                onClick = { selectedControlGroup = null },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "All Groups",
                                        tint = GlassColors.AccentCyan,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text("All Settings Groups", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 370.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                when (selectedControlGroup) {
                                    "video" -> {
                                        PlayerAccordionSection(
                                            title = "Color / EQ",
                                            summary = "${EQ_PRESETS.firstOrNull { it.id == eqPreset }?.name ?: "Custom"} • $eqIntensity%",
                                            isExpanded = vpSectionExpanded["vp_eq"] ?: true,
                                            onToggle = { toggleVpSection("vp_eq") },
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("Presets", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    GlassPillButton(
                                                        onClick = { isComparing = !isComparing },
                                                        containerColor = if (isComparing) PotAmber else GlassColors.GlassFill,
                                                    ) {
                                                        Text(
                                                            if (isComparing) "Original ON" else "Compare",
                                                            color = if (isComparing) Color.Black else Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        )
                                                    }
                                                    GlassPillButton(onClick = resetEq) {
                                                        Text("Reset", color = PotAmberLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                                    }
                                                }
                                            }
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                                items(EQ_PRESETS, key = { it.id }) { p ->
                                                    val active = eqPreset == p.id
                                                    GlassPillButton(
                                                        onClick = { applyPreset(p, eqIntensity) },
                                                        containerColor = if (active) PotAmber else GlassColors.GlassFill,
                                                        borderColor = if (active) PotAmberLight else GlassColors.GlassBorder,
                                                    ) {
                                                        Text(
                                                            text = p.name,
                                                            color = if (active) Color.Black else Color.White,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            EqSliderRow(label = "Preset Intensity", value = eqIntensity, range = 0f..100f, suffix = "%") {
                                                val curr = EQ_PRESETS.firstOrNull { it.id == eqPreset } ?: EQ_PRESETS[0]
                                                applyPreset(curr, it.roundToInt())
                                            }
                                            EqSliderRow(label = "Brightness", value = eqBrightness, range = 50f..150f, suffix = "%") { updateManualEq("b", it.roundToInt()) }
                                            EqSliderRow(label = "Contrast", value = eqContrast, range = 50f..150f, suffix = "%") { updateManualEq("c", it.roundToInt()) }
                                            EqSliderRow(label = "Saturation", value = eqSaturation, range = 0f..200f, suffix = "%") { updateManualEq("s", it.roundToInt()) }
                                            EqSliderRow(label = "Sharpness", value = eqSharpness, range = 0f..50f, suffix = "%") { updateManualEq("sh", it.roundToInt()) }
                                        }

                                        PlayerAccordionSection(
                                            title = "Fit & Aspect Ratio",
                                            summary = ASPECT_MODES[aspectIndex],
                                            isExpanded = vpSectionExpanded["vp_fit_quality"] ?: false,
                                            onToggle = { toggleVpSection("vp_fit_quality") },
                                        ) {
                                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                ASPECT_MODES.forEachIndexed { idx, mode ->
                                                    val sel = aspectIndex == idx
                                                    GlassPillButton(
                                                        onClick = {
                                                            aspectIndex = idx
                                                            showOsd("Aspect: $mode")
                                                        },
                                                        containerColor = if (sel) PotAmber.copy(alpha = 0.28f) else GlassColors.GlassFill,
                                                        borderColor = if (sel) PotAmber else GlassColors.GlassBorder,
                                                    ) {
                                                        Text(
                                                            text = mode,
                                                            color = if (sel) PotAmberLight else Color.White,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            if (!useLibVlc && exoPlayer != null) {
                                                GlassPillButton(
                                                    onClick = { activeSheet = PlayerSheetMode.QUALITY },
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Text(
                                                        text = "Video Quality Track (${if (selectedVideoHeight <= 0) "Auto" else "${selectedVideoHeight}p"})",
                                                        color = GlassColors.AccentCyan,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                    )
                                                }
                                            }
                                        }

                                        if (!isLiveTv) {
                                            PlayerAccordionSection(
                                                title = "Playback Speed",
                                                summary = "${playbackSpeed}x",
                                                isExpanded = vpSectionExpanded["vp_speed"] ?: false,
                                                onToggle = { toggleVpSection("vp_speed") },
                                            ) {
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    SPEED_OPTIONS.forEach { spd ->
                                                        val selected = playbackSpeed == spd
                                                        GlassPillButton(
                                                            onClick = {
                                                                playbackSpeed = spd
                                                                showOsd("Speed: ${spd}x")
                                                            },
                                                            containerColor = if (selected) PotAmber.copy(alpha = 0.28f) else GlassColors.GlassFill,
                                                            borderColor = if (selected) PotAmber else GlassColors.GlassBorder,
                                                        ) {
                                                            Text(
                                                                text = "${spd}x",
                                                                color = if (selected) PotAmberLight else GlassColors.TextSecondary,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            val aMs = loopStartMs
                                            val bMs = loopEndMs
                                            PlayerAccordionSection(
                                                title = "A-B Loop",
                                                summary = when {
                                                    aMs != null && bMs != null -> "Active (${formatDuration(aMs)} → ${formatDuration(bMs)})"
                                                    aMs != null -> "A Set (${formatDuration(aMs)})"
                                                    else -> "Off"
                                                },
                                                isExpanded = vpSectionExpanded["vp_ab_loop"] ?: false,
                                                onToggle = { toggleVpSection("vp_ab_loop") },
                                            ) {
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    AccentPillButton(onClick = {
                                                        loopStartMs = positionMs
                                                        showOsd("Loop A: ${formatDuration(positionMs)}")
                                                    }) {
                                                        Text("Mark A", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                                    }
                                                    AccentPillButton(onClick = {
                                                        if (loopStartMs == null) loopStartMs = 0L
                                                        if (positionMs > (loopStartMs ?: 0L)) {
                                                            loopEndMs = positionMs
                                                            showOsd("A-B Loop Active")
                                                        }
                                                    }) {
                                                        Text("Mark B", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                                    }
                                                    GlassPillButton(onClick = {
                                                        loopStartMs = null
                                                        loopEndMs = null
                                                        showOsd("A-B Loop Cleared")
                                                    }) {
                                                        Text("Clear A-B", color = GlassColors.Rose, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    "audio" -> {
                                        PlayerAccordionSection(
                                            title = "Volume Boost (0–200%)",
                                            summary = if (isMuted) "MUTED" else "$volumePct%",
                                            isExpanded = vpSectionExpanded["vp_audio_boost"] ?: true,
                                            onToggle = { toggleVpSection("vp_audio_boost") },
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = if (isMuted) "MUTED" else if (volumePct > 100) "$volumePct% ⚡ BOOST" else "$volumePct%",
                                                    color = if (volumePct > 100 && !isMuted) PotAmberLight else Color.White,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Black,
                                                )
                                                GlassPillButton(onClick = { isMuted = !isMuted }) {
                                                    Text(if (isMuted) "Unmute" else "Mute", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                                                }
                                            }
                                            Slider(
                                                value = if (isMuted) 0f else volumePct.toFloat(),
                                                onValueChange = {
                                                    volumePct = it.roundToInt().coerceIn(0, 200)
                                                    if (isMuted && volumePct > 0) isMuted = false
                                                },
                                                valueRange = 0f..200f,
                                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = PotAmber),
                                            )
                                        }

                                        PlayerAccordionSection(
                                            title = "Sound Modes",
                                            summary = audioMode.uppercase(Locale.US),
                                            isExpanded = vpSectionExpanded["vp_audio_modes"] ?: false,
                                            onToggle = { toggleVpSection("vp_audio_modes") },
                                        ) {
                                            val modes = listOf(
                                                Triple("normal", "Clean / Standard", "Pure original audio"),
                                                Triple("bass", "Deep Bass Boost", "+11dB punch & rumble"),
                                                Triple("8d", "8D Spatial Mode", "AirPods spatial surround"),
                                                Triple("hall", "Big Cinema Hall", "Immersive hall reverb"),
                                            )
                                            modes.chunked(2).forEach { pair ->
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    pair.forEach { (mId, mTitle, mSub) ->
                                                        val sel = audioMode == mId
                                                        GlassCard(
                                                            modifier = Modifier.weight(1f),
                                                            shape = RoundedCornerShape(14.dp),
                                                            contentPadding = 10.dp,
                                                            borderColor = if (sel) PotAmber else GlassColors.GlassBorder,
                                                            onClick = {
                                                                audioMode = mId
                                                                PrefsStore.setAudioMode(mId)
                                                                showOsd("Sound Mode: ${mId.uppercase(Locale.US)}")
                                                            },
                                                        ) {
                                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(mTitle, color = if (sel) PotAmberLight else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                                Text(mSub, color = GlassColors.TextTertiary, fontSize = 9.sp)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        PlayerAccordionSection(
                                            title = "Audio Tracks",
                                            summary = if (useLibVlc) "LibVLC Audio Tracks" else "ExoPlayer Audio Tracks",
                                            isExpanded = vpSectionExpanded["vp_audio_tracks"] ?: false,
                                            onToggle = { toggleVpSection("vp_audio_tracks") },
                                        ) {
                                            if (useLibVlc) {
                                                val vlcMp = vlcHolder?.second
                                                val tracks = vlcMp?.audioTracks?.toList().orEmpty()
                                                val currentId = vlcMp?.audioTrack ?: -1
                                                if (tracks.isEmpty()) {
                                                    Text("Single Stereo / Default Track Active", color = GlassColors.TextTertiary, fontSize = 12.sp)
                                                } else {
                                                    tracks.forEach { t ->
                                                        val sel = t.id == currentId
                                                        GlassCard(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            shape = RoundedCornerShape(14.dp),
                                                            contentPadding = 10.dp,
                                                            borderColor = if (sel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                                                            onClick = {
                                                                vlcMp?.audioTrack = t.id
                                                                activeSheet = PlayerSheetMode.NONE
                                                            },
                                                        ) {
                                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                                Text(formatLanguageName(t.name).ifBlank { "Audio ${t.id}" }, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                                if (sel) Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            } else {
                                                val audioGroups = exoPlayer?.currentTracks?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO }.orEmpty()
                                                if (audioGroups.isEmpty()) {
                                                    Text("Single Stereo / Default Track Active", color = GlassColors.TextTertiary, fontSize = 12.sp)
                                                } else {
                                                    audioGroups.forEachIndexed { gIdx, group ->
                                                        for (i in 0 until group.length) {
                                                            val format = group.getTrackFormat(i)
                                                            val selected = group.isTrackSelected(i)
                                                            val rawLabel = format.label ?: format.language ?: "Track ${gIdx + 1}.${i + 1}"
                                                            val label = formatLanguageName(rawLabel)
                                                            GlassCard(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                shape = RoundedCornerShape(14.dp),
                                                                contentPadding = 10.dp,
                                                                borderColor = if (selected) GlassColors.AccentCyan else GlassColors.GlassBorder,
                                                                onClick = {
                                                                    exoPlayer?.let { player ->
                                                                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                                                            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                                                                            .build()
                                                                    }
                                                                    activeSheet = PlayerSheetMode.NONE
                                                                },
                                                            ) {
                                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                                    Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                                    if (selected) Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan, modifier = Modifier.size(16.dp))
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    "subtitles" -> {
                                        PlayerAccordionSection(
                                            title = "CC & Custom Subtitle File",
                                            summary = if (!subtitleEnabled) "OFF" else (customSubLabel ?: "Enabled"),
                                            isExpanded = vpSectionExpanded["vp_sub_cc"] ?: true,
                                            onToggle = { toggleVpSection("vp_sub_cc") },
                                        ) {
                                            GlassPillButton(
                                                onClick = { srtPickerLauncher.launch(arrayOf("*/*")) },
                                                containerColor = GlassColors.Accent.copy(alpha = 0.28f),
                                                borderColor = GlassColors.Accent,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Icon(Icons.Filled.UploadFile, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                                    Text("  Load Custom .SRT / .VTT File", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            GlassCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(14.dp),
                                                contentPadding = 10.dp,
                                                borderColor = if (!subtitleEnabled) GlassColors.Rose else GlassColors.GlassBorder,
                                                onClick = {
                                                    selectedExternalSubUrl = null
                                                    customCues = emptyList()
                                                    customSubLabel = null
                                                    subtitleEnabled = false
                                                    if (useLibVlc) vlcHolder?.second?.spuTrack = -1
                                                    else exoPlayer?.let { exo ->
                                                        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                                    }
                                                    showOsd("Subtitles: OFF")
                                                },
                                            ) {
                                                Text("Turn Subtitles OFF", color = GlassColors.Rose, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        PlayerAccordionSection(
                                            title = "Sync Delay & Font Size",
                                            summary = "Size ${subtitleSize.uppercase(Locale.US)} • Offset ${subtitleOffsetSec}s",
                                            isExpanded = vpSectionExpanded["vp_sub_style_sync"] ?: false,
                                            onToggle = { toggleVpSection("vp_sub_style_sync") },
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                GlassPillButton(
                                                    onClick = {
                                                        subtitleOffsetSec = (((subtitleOffsetSec - 0.5f) * 10f).roundToInt() / 10f).coerceIn(-5.0f, 5.0f)
                                                        showOsd("Sub Delay: ${subtitleOffsetSec}s")
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Text("-0.5s", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                                                }
                                                GlassPillButton(
                                                    onClick = {
                                                        subtitleOffsetSec = 0f
                                                        showOsd("Sub Delay: 0s")
                                                    }
                                                ) {
                                                    Text("0s Reset", color = PotAmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                                }
                                                GlassPillButton(
                                                    onClick = {
                                                        subtitleOffsetSec = (((subtitleOffsetSec + 0.5f) * 10f).roundToInt() / 10f).coerceIn(-5.0f, 5.0f)
                                                        showOsd("Sub Delay: +${subtitleOffsetSec}s")
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Text("+0.5s", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                                                }
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf("small", "normal", "large", "xl").forEach { sz ->
                                                    val sel = subtitleSize == sz
                                                    GlassPillButton(
                                                        onClick = {
                                                            subtitleSize = sz
                                                            PrefsStore.setSubtitleSize(sz)
                                                            showOsd("Sub Size: ${sz.uppercase(Locale.US)}")
                                                        },
                                                        containerColor = if (sel) PotAmber else GlassColors.GlassFill,
                                                        borderColor = if (sel) PotAmberLight else GlassColors.GlassBorder,
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        Text(
                                                            text = sz.uppercase(Locale.US),
                                                            color = if (sel) Color.Black else Color.White,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Black,
                                                            modifier = Modifier.padding(vertical = 7.dp).fillMaxWidth(),
                                                            textAlign = TextAlign.Center,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        PlayerAccordionSection(
                                            title = "Subtitle Tracks",
                                            summary = "${externalSubtitles.size} online tracks",
                                            isExpanded = vpSectionExpanded["vp_sub_tracks"] ?: false,
                                            onToggle = { toggleVpSection("vp_sub_tracks") },
                                        ) {
                                            if (useLibVlc) {
                                                val vlcMp = vlcHolder?.second
                                                val currentSpu = vlcMp?.spuTrack ?: -1
                                                vlcMp?.spuTracks?.toList().orEmpty().forEach { t ->
                                                    val sel = subtitleEnabled && customCues.isEmpty() && t.id == currentSpu
                                                    val displayName = formatLanguageName(t.name).ifBlank { "Embedded Track ${t.id}" }
                                                    GlassCard(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        shape = RoundedCornerShape(12.dp),
                                                        contentPadding = 10.dp,
                                                        borderColor = if (sel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                                                        onClick = {
                                                            selectedExternalSubUrl = null
                                                            customCues = emptyList()
                                                            subtitleEnabled = true
                                                            vlcMp?.spuTrack = t.id
                                                            showOsd("Subtitles: $displayName")
                                                            activeSheet = PlayerSheetMode.NONE
                                                        },
                                                    ) {
                                                        Text(displayName, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                    }
                                                }
                                            } else {
                                                exoPlayer?.currentTracks?.groups?.filter { it.type == C.TRACK_TYPE_TEXT }.orEmpty().forEach { group ->
                                                    for (i in 0 until group.length) {
                                                        val fmt = group.getTrackFormat(i)
                                                        val sel = subtitleEnabled && customCues.isEmpty() && group.isTrackSelected(i)
                                                        val label = formatLanguageName(fmt.label ?: fmt.language)
                                                        GlassCard(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            shape = RoundedCornerShape(12.dp),
                                                            contentPadding = 10.dp,
                                                            borderColor = if (sel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                                                            onClick = {
                                                                selectedExternalSubUrl = null
                                                                customCues = emptyList()
                                                                subtitleEnabled = true
                                                                exoPlayer?.let { ep ->
                                                                    ep.trackSelectionParameters = ep.trackSelectionParameters.buildUpon()
                                                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                                                                        .build()
                                                                }
                                                                showOsd("Subtitles: $label")
                                                                activeSheet = PlayerSheetMode.NONE
                                                            },
                                                        ) {
                                                            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                                        }
                                                    }
                                                }
                                            }
                                            externalSubtitles.forEach { sub ->
                                                val sel = selectedExternalSubUrl == sub.url && subtitleEnabled
                                                GlassCard(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(12.dp),
                                                    contentPadding = 10.dp,
                                                    borderColor = if (sel) PotAmber else GlassColors.GlassBorder,
                                                    onClick = {
                                                        selectedExternalSubUrl = sub.url
                                                        subtitleEnabled = true
                                                        coroutineScope.launch {
                                                            val txt = runCatching { HttpClients.getString(sub.url, useFastLan = false) }.getOrNull()
                                                            if (!txt.isNullOrBlank()) {
                                                                val parsed = parseSrtOrVtt(txt)
                                                                customCues = parsed
                                                                customSubLabel = "${formatLanguageName(sub.name)} (${parsed.size} cues)"
                                                                if (useLibVlc) vlcHolder?.second?.spuTrack = -1
                                                                else exoPlayer?.let { exo ->
                                                                    exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                                                }
                                                                showOsd("Subtitles: ${formatLanguageName(sub.name)}")
                                                            }
                                                        }
                                                        activeSheet = PlayerSheetMode.NONE
                                                    },
                                                ) {
                                                    Text(
                                                        "${formatLanguageName(sub.name)} (${sub.lang.uppercase(Locale.US)})",
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    "servers" -> {
                                        PlayerAccordionSection(
                                            title = "Server List (${sortedStreams.size})",
                                            summary = activeServerLabel,
                                            isExpanded = vpSectionExpanded["vp_server_list"] ?: true,
                                            onToggle = { toggleVpSection("vp_server_list") },
                                        ) {
                                            if (sortedStreams.isEmpty()) {
                                                Text("No alternate servers available.", color = GlassColors.TextSecondary, fontSize = 12.sp)
                                            } else {
                                                sortedStreams.forEach { s ->
                                                    val isCurrent = s.playableUrl == activeStreamUrl
                                                    GlassCard(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        shape = RoundedCornerShape(14.dp),
                                                        contentPadding = 11.dp,
                                                        borderColor = if (isCurrent) GlassColors.Accent else GlassColors.GlassBorder,
                                                        onClick = {
                                                            switchToStream(s)
                                                            activeSheet = PlayerSheetMode.NONE
                                                        },
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text("${s.serverLabel} (${s.qualityBadge})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                val tagText = listOfNotNull(s.sizeBadge, s.audioBadge, s.modeBadge).joinToString(" • ")
                                                                if (tagText.isNotBlank()) {
                                                                    Text(tagText, color = GlassColors.AccentCyan, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                }
                                                            }
                                                            if (isCurrent) {
                                                                Text("✓ Active", color = PotAmberLight, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        PlayerAccordionSection(
                                            title = "Use Exo / LibVLC HW",
                                            summary = if (useLibVlc) "LibVLC HW" else "ExoPlayer",
                                            isExpanded = vpSectionExpanded["vp_engine_switch"] ?: false,
                                            onToggle = { toggleVpSection("vp_engine_switch") },
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                GlassPillButton(
                                                    onClick = {
                                                        if (useLibVlc) {
                                                            isBuffering = true
                                                            playbackError = null
                                                            useLibVlc = false
                                                            showOsd("Engine: ExoPlayer")
                                                        }
                                                    },
                                                    containerColor = if (!useLibVlc) GlassColors.Accent.copy(alpha = 0.28f) else GlassColors.GlassFill,
                                                    borderColor = if (!useLibVlc) GlassColors.Accent else GlassColors.GlassBorder,
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Text("Use ExoPlayer", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 9.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                                                }
                                                GlassPillButton(
                                                    onClick = {
                                                        if (!useLibVlc) {
                                                            isBuffering = true
                                                            playbackError = null
                                                            useLibVlc = true
                                                            showOsd("Engine: LibVLC HW")
                                                        }
                                                    },
                                                    containerColor = if (useLibVlc) PotAmber.copy(alpha = 0.28f) else GlassColors.GlassFill,
                                                    borderColor = if (useLibVlc) PotAmber else GlassColors.GlassBorder,
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Text("Use LibVLC HW", color = PotAmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 9.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                                                }
                                            }
                                            GlassPillButton(
                                                onClick = launchExternalPlayer,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Text(
                                                    "Open in External Player (VLC / MX)",
                                                    color = PotAmberLight,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(vertical = 9.dp).fillMaxWidth(),
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    PlayerSheetMode.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun PlayerControlGroupCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = 13.dp,
        borderColor = GlassColors.GlassBorderBright,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(PotAmber.copy(alpha = 0.20f))
                    .padding(9.dp),
            ) {
                Icon(icon, null, tint = PotAmberLight, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = GlassColors.TextTertiary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = GlassColors.TextSecondary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PlayerAccordionSection(
    title: String,
    summary: String? = null,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        contentPadding = 12.dp,
        borderColor = if (isExpanded) PotAmber.copy(alpha = 0.45f) else GlassColors.GlassBorder,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (!summary.isNullOrBlank() && !isExpanded) {
                        Text(summary, color = PotAmberLight, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = PotAmberLight,
                )
            }
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

@Composable
private fun ServerSwitcherContent(
    streams: List<ResolvedStream>,
    activeUrl: String,
    onSelect: (ResolvedStream) -> Unit,
) {
    if (streams.isEmpty()) {
        Text("No alternate servers available for this title.", color = GlassColors.TextSecondary, fontSize = 13.sp)
        return
    }
    LazyColumn(
        modifier = Modifier.height(360.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        itemsIndexed(streams, key = { idx, s -> "${s.addonId}_${s.playableUrl}_$idx" }) { _, s ->
            val isCurrent = s.playableUrl == activeUrl
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = 12.dp,
                borderColor = if (isCurrent) GlassColors.Accent else GlassColors.GlassBorder,
                onClick = { onSelect(s) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${s.serverLabel} (${s.qualityBadge})",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val infoParts = listOfNotNull(
                            s.modeBadge.takeIf { it.isNotBlank() },
                            s.audioBadge,
                            s.languageLabel.takeIf { !it.equals("Unknown", true) },
                        ).joinToString(" • ")
                        if (infoParts.isNotBlank()) {
                            Text(infoParts, color = GlassColors.AccentCyan, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (!s.sizeBadge.isNullOrBlank()) {
                            Text(s.sizeBadge, color = GlassColors.Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        if (isCurrent) {
                            Text("✓ Active", color = PotAmberLight, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoEqualizerContent(
    eqPreset: String,
    eqIntensity: Int,
    brightness: Int,
    contrast: Int,
    saturation: Int,
    sharpness: Int,
    isComparing: Boolean,
    onToggleCompare: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onChangeIntensity: (Int) -> Unit,
    onChangeSlider: (String, Int) -> Unit,
    onReset: () -> Unit,
) {
    Column(
        modifier = Modifier
            .height(380.dp)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Color & Cinema Presets", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassPillButton(
                    onClick = { onToggleCompare(!isComparing) },
                    containerColor = if (isComparing) PotAmber else GlassColors.GlassFill,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.Visibility, null, tint = if (isComparing) Color.Black else Color.White, modifier = Modifier.size(13.dp))
                        Text(
                            if (isComparing) "Original ON" else "Compare",
                            color = if (isComparing) Color.Black else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                GlassPillButton(onClick = onReset) {
                    Text("Reset", color = PotAmberLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(EQ_PRESETS, key = { it.id }) { p ->
                val active = eqPreset == p.id
                GlassPillButton(
                    onClick = { onSelectPreset(p) },
                    containerColor = if (active) PotAmber else GlassColors.GlassFill,
                    borderColor = if (active) PotAmberLight else GlassColors.GlassBorder,
                ) {
                    Text(
                        text = p.name,
                        color = if (active) Color.Black else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        EqSliderRow(label = "Preset Intensity", value = eqIntensity, range = 0f..100f, suffix = "%") {
            onChangeIntensity(it.roundToInt())
        }
        EqSliderRow(label = "Brightness", value = brightness, range = 50f..150f, suffix = "%") {
            onChangeSlider("b", it.roundToInt())
        }
        EqSliderRow(label = "Contrast", value = contrast, range = 50f..150f, suffix = "%") {
            onChangeSlider("c", it.roundToInt())
        }
        EqSliderRow(label = "Saturation", value = saturation, range = 0f..200f, suffix = "%") {
            onChangeSlider("s", it.roundToInt())
        }
        EqSliderRow(label = "Sharpness", value = sharpness, range = 0f..50f, suffix = "%") {
            onChangeSlider("sh", it.roundToInt())
        }
    }
}

@Composable
private fun EqSliderRow(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    suffix: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("$value$suffix", color = PotAmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = PotAmber),
            modifier = Modifier.height(28.dp),
        )
    }
}

@Composable
private fun AudioControlsContent(
    useLibVlc: Boolean,
    vlcPlayer: MediaPlayer?,
    exoPlayer: ExoPlayer?,
    volumePct: Int,
    isMuted: Boolean,
    audioMode: String,
    onChangeVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onChangeAudioMode: (String) -> Unit,
    onOpenExternalPlayer: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .height(380.dp)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Master Volume / 200% Boost
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Master Volume / 200% Boost", color = GlassColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isMuted) "MUTED" else if (volumePct > 100) "$volumePct% ⚡ BOOST" else "$volumePct%",
                    color = if (volumePct > 100 && !isMuted) PotAmberLight else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                )
                GlassPillButton(onClick = onToggleMute) {
                    Text(if (isMuted) "Unmute" else "Mute", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
        }
        Slider(
            value = if (isMuted) 0f else volumePct.toFloat(),
            onValueChange = { onChangeVolume(it.roundToInt()) },
            valueRange = 0f..200f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = PotAmber),
        )

        // Sound Modes (Normal / Bass / 8D / Cinema Hall)
        Text("Sound Modes & Spatial Effects", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        val modes = listOf(
            Triple("normal", "Clean / Standard", "Pure original audio"),
            Triple("bass", "Deep Bass Boost", "+11dB punch & rumble"),
            Triple("8d", "8D Spatial Mode", "AirPods spatial surround"),
            Triple("hall", "Big Cinema Hall", "Immersive hall reverb"),
        )
        modes.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (mId, mTitle, mSub) ->
                    val sel = audioMode == mId
                    GlassCard(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = 10.dp,
                        borderColor = if (sel) PotAmber else GlassColors.GlassBorder,
                        onClick = { onChangeAudioMode(mId) },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(mTitle, color = if (sel) PotAmberLight else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(mSub, color = GlassColors.TextTertiary, fontSize = 9.sp)
                        }
                    }
                }
            }
        }

        // Audio Language Tracks
        Text("Audio Language Tracks", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        if (useLibVlc) {
            val tracks = vlcPlayer?.audioTracks?.toList().orEmpty()
            val currentId = vlcPlayer?.audioTrack ?: -1
            if (tracks.isEmpty()) {
                Text("Single Stereo / Default Track Active", color = GlassColors.TextTertiary, fontSize = 12.sp)
            } else {
                tracks.forEach { t ->
                    val sel = t.id == currentId
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = 12.dp,
                        borderColor = if (sel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                        onClick = {
                            vlcPlayer?.audioTrack = t.id
                            onClose()
                        },
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(formatLanguageName(t.name).ifBlank { "Audio ${t.id}" }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            if (sel) Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan)
                        }
                    }
                }
            }
        } else {
            val audioGroups = exoPlayer?.currentTracks?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO }.orEmpty()
            if (audioGroups.isEmpty()) {
                Text("Single Stereo / Default Track Active", color = GlassColors.TextTertiary, fontSize = 12.sp)
            } else {
                audioGroups.forEachIndexed { gIdx, group ->
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val selected = group.isTrackSelected(i)
                        val rawLabel = format.label ?: format.language ?: "Track ${gIdx + 1}.${i + 1}"
                        val label = formatLanguageName(rawLabel)
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = 12.dp,
                            borderColor = if (selected) GlassColors.AccentCyan else GlassColors.GlassBorder,
                            onClick = {
                                exoPlayer?.let { player ->
                                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, i))
                                        .build()
                                }
                                onClose()
                            },
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                if (selected) Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan)
                            }
                        }
                    }
                }
            }
        }

        GlassPillButton(
            onClick = {
                onOpenExternalPlayer()
                onClose()
            },
            containerColor = PotAmber.copy(alpha = 0.2f),
            borderColor = PotAmber.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.OpenInNew, null, tint = PotAmberLight, modifier = Modifier.size(15.dp))
                Text("  Open in External Player (Full AC3/DTS)", color = PotAmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SubtitleControlsContent(
    useLibVlc: Boolean,
    vlcPlayer: MediaPlayer?,
    exoPlayer: ExoPlayer?,
    externalSubtitles: List<SubtitleTrack>,
    selectedExternalSubUrl: String?,
    customSubLabel: String?,
    customCuesCount: Int,
    subtitleEnabled: Boolean,
    subtitleOffsetSec: Float,
    subtitleSize: String,
    onDisableAll: () -> Unit,
    onPickSrtFile: () -> Unit,
    onSelectOnlineSub: (SubtitleTrack) -> Unit,
    onSelectEmbeddedVlc: (Int, String) -> Unit,
    onSelectEmbeddedExo: (androidx.media3.common.TrackGroup, Int, String) -> Unit,
    onChangeOffset: (Float) -> Unit,
    onChangeSize: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.height(390.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "sub_upload") {
            GlassPillButton(
                onClick = onPickSrtFile,
                containerColor = GlassColors.Accent.copy(alpha = 0.28f),
                borderColor = GlassColors.Accent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.UploadFile, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text("  Load Custom .SRT / .VTT File", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!customSubLabel.isNullOrBlank()) {
                Text(
                    text = "✓ Active: $customSubLabel ($customCuesCount cues)",
                    color = GlassColors.Emerald,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        // Sync Delay Offset (-0.5s / Reset 0s / +0.5s)
        item(key = "sub_sync") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sync Delay Offset", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = if (subtitleOffsetSec > 0) "+${subtitleOffsetSec}s" else "${subtitleOffsetSec}s",
                        color = PotAmberLight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillButton(onClick = { onChangeOffset(subtitleOffsetSec - 0.5f) }, modifier = Modifier.weight(1f)) {
                        Text("-0.5s Earlier", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                    GlassPillButton(onClick = { onChangeOffset(0f) }) {
                        Text("Reset", color = PotAmberLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                    GlassPillButton(onClick = { onChangeOffset(subtitleOffsetSec + 0.5f) }, modifier = Modifier.weight(1f)) {
                        Text("+0.5s Later", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                }
            }
        }

        // Subtitle Font Size (Small / Normal / Large / XL)
        item(key = "sub_size") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Subtitle Font Size", color = GlassColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("small", "normal", "large", "xl").forEach { sz ->
                        val sel = subtitleSize == sz
                        GlassPillButton(
                            onClick = { onChangeSize(sz) },
                            containerColor = if (sel) PotAmber else GlassColors.GlassFill,
                            borderColor = if (sel) PotAmberLight else GlassColors.GlassBorder,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = sz.uppercase(Locale.US),
                                color = if (sel) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(vertical = 7.dp).fillMaxWidth(),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }

        item(key = "sub_off") {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = 12.dp,
                borderColor = if (!subtitleEnabled) GlassColors.Rose else GlassColors.GlassBorder,
                onClick = onDisableAll,
            ) {
                Text("Subtitles OFF", color = GlassColors.Rose, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (useLibVlc) {
            val spuTracks = vlcPlayer?.spuTracks?.toList().orEmpty()
            val currentSpu = vlcPlayer?.spuTrack ?: -1
            items(spuTracks, key = { "spu_${it.id}" }) { t ->
                val sel = subtitleEnabled && customCuesCount == 0 && t.id == currentSpu
                val displayName = formatLanguageName(t.name).ifBlank { "Embedded Track ${t.id}" }
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = 12.dp,
                    borderColor = if (sel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                    onClick = { onSelectEmbeddedVlc(t.id, displayName) },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(displayName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (sel) Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan)
                    }
                }
            }
        } else {
            val textGroups = exoPlayer?.currentTracks?.groups?.filter { it.type == C.TRACK_TYPE_TEXT }.orEmpty()
            textGroups.forEachIndexed { gIdx, group ->
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    val sel = subtitleEnabled && customCuesCount == 0 && group.isTrackSelected(i)
                    val label = formatLanguageName(fmt.label ?: fmt.language)
                    item(key = "exo_sub_${gIdx}_$i") {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = 12.dp,
                            borderColor = if (sel) GlassColors.AccentCyan else GlassColors.GlassBorder,
                            onClick = { onSelectEmbeddedExo(group.mediaTrackGroup, i, label) },
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                if (sel) Icon(Icons.Filled.CheckCircle, null, tint = GlassColors.AccentCyan)
                            }
                        }
                    }
                }
            }
        }

        if (externalSubtitles.isNotEmpty()) {
            item(key = "ext_subs_hdr") {
                Text(
                    "Online / MovieBox Subtitles (${externalSubtitles.size})",
                    color = PotAmberLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            items(externalSubtitles, key = { "ext_sub_${it.url}" }) { sub ->
                val sel = selectedExternalSubUrl == sub.url && subtitleEnabled
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = 12.dp,
                    borderColor = if (sel) PotAmber else GlassColors.GlassBorder,
                    onClick = { onSelectOnlineSub(sub) },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${formatLanguageName(sub.name)} (${sub.lang.uppercase(Locale.US)})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (sel) Icon(Icons.Filled.CheckCircle, null, tint = PotAmber)
                    }
                }
            }
        }
    }
}

private fun guessSubtitleMime(url: String): String {
    val lower = url.lowercase(Locale.US)
    return when {
        lower.contains(".srt") -> MimeTypes.APPLICATION_SUBRIP
        lower.contains(".ass") || lower.contains(".ssa") -> MimeTypes.TEXT_SSA
        else -> MimeTypes.TEXT_VTT
    }
}

private fun saveVodProgressIfEligible(
    isLiveTv: Boolean,
    mediaId: String?,
    mediaType: String,
    title: String,
    posterUrl: String?,
    backdropUrl: String?,
    streamUrl: String,
    rawUrl: String,
    preferLibVlc: Boolean,
    headersJson: String,
    episodeLabel: String?,
    positionMs: Long,
    durationMs: Long,
) {
    if (isLiveTv || mediaId.isNullOrBlank() || positionMs <= 5_000L) return
    PrefsStore.saveWatchProgress(
        WatchProgress(
            id = mediaId,
            type = mediaType,
            title = title,
            poster = posterUrl,
            backdrop = backdropUrl,
            streamUrl = streamUrl,
            rawUrl = rawUrl,
            preferLibVlc = preferLibVlc,
            headersJson = headersJson,
            episodeLabel = episodeLabel,
            positionMs = positionMs,
            durationMs = durationMs,
        )
    )
}

private fun parseHeadersJson(json: String): Map<String, String> {
    if (json.isBlank()) return emptyMap()
    return try {
        val type = object : TypeToken<Map<String, String>>() {}.type
        Gson().fromJson<Map<String, String>>(json, type).orEmpty()
    } catch (_: Exception) {
        emptyMap()
    }
}

private fun parseSubtitlesJson(json: String): List<SubtitleTrack> {
    if (json.isBlank()) return emptyList()
    return try {
        val type = object : TypeToken<List<SubtitleTrack>>() {}.type
        Gson().fromJson<List<SubtitleTrack>>(json, type).orEmpty()
    } catch (_: Exception) {
        emptyList()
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
