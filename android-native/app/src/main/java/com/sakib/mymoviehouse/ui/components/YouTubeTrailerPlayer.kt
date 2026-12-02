package com.sakib.mymoviehouse.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * Inline hero backdrop trailer player:
 * - Plays direct video URL with ExoPlayer if provided
 * - Otherwise embeds the resolved YouTube videoId via IFrame Player API (no controls, no loop)
 * - Supports dynamic mute/unmute toggle without recreating the player
 * - Notifies onEnded (show backdrop again, no loop) & onFailed (silent fallback to backdrop)
 */
@OptIn(UnstableApi::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeTrailerBackdrop(
    ytId: String?,
    directUrl: String?,
    isMuted: Boolean,
    isActive: Boolean,
    onEnded: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (ytId.isNullOrBlank() && directUrl.isNullOrBlank()) return

    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val currentOnEnded by rememberUpdatedState(onEnded)
    val currentOnFailed by rememberUpdatedState(onFailed)

    if (!directUrl.isNullOrBlank()) {
        val exoPlayer = remember(directUrl) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(directUrl))
                prepare()
                playWhenReady = isActive
                repeatMode = Player.REPEAT_MODE_OFF
            }
        }

        LaunchedEffect(exoPlayer, isMuted, isActive) {
            exoPlayer.volume = if (isMuted) 0f else 1f
            exoPlayer.playWhenReady = isActive
        }

        DisposableEffect(exoPlayer) {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        currentOnEnded()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    currentOnFailed()
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
                exoPlayer.release()
            }
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view ->
                view.player = exoPlayer
            },
            modifier = modifier,
        )
    } else if (!ytId.isNullOrBlank()) {
        val html = remember(ytId) { buildYouTubeEmbedHtml(videoId = ytId, startMuted = isMuted) }
        val webViewHolder = remember(ytId) { arrayOfNulls<WebView>(1) }

        DisposableEffect(ytId) {
            onDispose {
                webViewHolder[0]?.let { wv ->
                    runCatching {
                        wv.stopLoading()
                        wv.loadUrl("about:blank")
                        wv.destroy()
                    }
                    webViewHolder[0] = null
                }
            }
        }

        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewHolder[0] = this
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setOnTouchListener { _, _ -> true } // backdrop-only non-interactive touch

                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onTrailerEnded() {
                                mainHandler.post { currentOnEnded() }
                            }

                            @JavascriptInterface
                            fun onTrailerError() {
                                mainHandler.post { currentOnFailed() }
                            }
                        },
                        "TrailerBridge",
                    )

                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) {
                                mainHandler.post { currentOnFailed() }
                            }
                        }
                    }

                    loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)
                }
            },
            update = { wv ->
                val muteJs = if (isMuted) {
                    "window.desiredMuted=true;if(window.ytPlayer && typeof window.ytPlayer.mute==='function'){window.ytPlayer.mute();}"
                } else {
                    "window.desiredMuted=false;if(window.ytPlayer && typeof window.ytPlayer.unMute==='function'){window.ytPlayer.unMute();}"
                }
                val playJs = if (isActive) {
                    "window.desiredActive=true;if(window.ytPlayer && typeof window.ytPlayer.playVideo==='function'){window.ytPlayer.playVideo();}"
                } else {
                    "window.desiredActive=false;if(window.ytPlayer && typeof window.ytPlayer.pauseVideo==='function'){window.ytPlayer.pauseVideo();}"
                }
                wv.evaluateJavascript("$muteJs $playJs", null)
            },
            modifier = modifier,
        )
    }
}

private fun buildYouTubeEmbedHtml(videoId: String, startMuted: Boolean): String {
    val muteFlag = if (startMuted) 1 else 0
    val safeId = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "")
    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no"/>
          <style>
            * { margin: 0; padding: 0; box-sizing: border-box; }
            html, body { width: 100%; height: 100%; overflow: hidden; background: #070A12; }
            #player { position: absolute; top: 50%; left: 50%; width: 130%; height: 130%; transform: translate(-50%, -50%); pointer-events: none; }
          </style>
        </head>
        <body>
          <div id="player"></div>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ytPlayer = null;
            var startMuted = $muteFlag;
            window.desiredMuted = startMuted === 1;
            window.desiredActive = true;
            function onYouTubeIframeAPIReady() {
              ytPlayer = new YT.Player('player', {
                videoId: '$safeId',
                playerVars: {
                  autoplay: 1,
                  controls: 0,
                  disablekb: 1,
                  fs: 0,
                  iv_load_policy: 3,
                  loop: 0,
                  modestbranding: 1,
                  playsinline: 1,
                  rel: 0,
                  mute: startMuted,
                  origin: 'https://www.youtube.com'
                },
                events: {
                  onReady: function(e) {
                    if (window.desiredMuted) { e.target.mute(); } else { e.target.unMute(); }
                    if (window.desiredActive) { e.target.playVideo(); } else { e.target.pauseVideo(); }
                  },
                  onStateChange: function(e) {
                    if (e.data === 0 && window.TrailerBridge) {
                      window.TrailerBridge.onTrailerEnded();
                    }
                  },
                  onError: function(e) {
                    if (window.TrailerBridge) {
                      window.TrailerBridge.onTrailerError();
                    }
                  }
                }
              });
            }
            setTimeout(function() {
              if (!window.YT && window.TrailerBridge) {
                window.TrailerBridge.onTrailerError();
              }
            }, 7500);
          </script>
        </body>
        </html>
    """.trimIndent()
}
