package com.appsventory.digiapps.digitv.ui.components

import android.os.Handler
import android.view.SurfaceView
import android.app.Activity
import android.os.Build
import android.os.Looper
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.appsventory.digiapps.digitv.R
import com.appsventory.digiapps.digitv.data.StreamChecker
import com.appsventory.digiapps.digitv.data.VideoQuality
import com.appsventory.digiapps.digitv.ui.theme.AppColors
import kotlinx.coroutines.delay

private const val MAX_RETRY = 5
private val RETRY_DELAYS_MS = longArrayOf(1_000, 2_000, 4_000, 8_000, 15_000)

@OptIn(UnstableApi::class)
private fun guessMimeType(url: String): String? {
    val clean = url.substringBefore("?").lowercase()
    return when {
        clean.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
        clean.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
        clean.endsWith(".ism") || clean.endsWith(".isml") -> MimeTypes.APPLICATION_SS
        else -> null
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    posterUrl: String = "",
    posterTitle: String = "",
    muted: Boolean = false,
    rounded: Boolean = false,
    quality: VideoQuality = VideoQuality.DEFAULT,
    bufferDelaySeconds: Int = 12,
    keepScreenOn: Boolean = false,
    onError: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val playerKey = "$url|${quality.name}|$bufferDelaySeconds"
    var errorMessage by remember(playerKey) { mutableStateOf<String?>(null) }
    var isBuffering by remember(playerKey) { mutableStateOf(true) }
    var firstFrameRendered by remember(playerKey) { mutableStateOf(false) }
    var hasVideoTrack by remember(playerKey) { mutableStateOf(true) }
    var readySinceMs by remember(playerKey) { mutableStateOf(0L) }
    val retryCount = remember(playerKey) { intArrayOf(0) }
    val watchdogTriggered = remember(playerKey) { booleanArrayOf(false) }
    var retryAttemptDisplay by remember(playerKey) { mutableStateOf(0) }
    var retryMaxDisplay by remember(playerKey) { mutableStateOf(0) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(playerKey) {
        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildUponParameters().setMaxVideoSize(quality.maxWidth, quality.maxHeight).setMaxVideoBitrate(quality.maxBitrateBps).setForceHighestSupportedBitrate(false).setExceedRendererCapabilitiesIfNecessary(true).setExceedVideoConstraintsIfNecessary(true))
        }
        val maxBufferMs = ((bufferDelaySeconds + 20) * 1_000L).coerceIn(20_000L, 90_000L)
        val minBufferMs = (bufferDelaySeconds * 1_000L).coerceIn(8_000L, 30_000L)
        val loadControl = DefaultLoadControl.Builder().setBufferDurationsMs(minBufferMs.toInt(), maxBufferMs.toInt(), 1_500, 5_000).setPrioritizeTimeOverSizeThresholds(true).setBackBuffer(5_000, true).build()
        val renderersFactory = DefaultRenderersFactory(context).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON).setEnableDecoderFallback(true)
        val httpDataSourceFactory = DefaultHttpDataSource.Factory().setUserAgent(StreamChecker.USER_AGENT).setConnectTimeoutMs(8_000).setReadTimeoutMs(8_000).setAllowCrossProtocolRedirects(true)
        val mediaSourceFactory = DefaultMediaSourceFactory(context).setDataSourceFactory(httpDataSourceFactory)
        val mediaItem = MediaItem.Builder().setUri(url).apply { guessMimeType(url)?.let { setMimeType(it) } }.setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(bufferDelaySeconds * 1_000L).setMinOffsetMs((bufferDelaySeconds - 4).coerceAtLeast(3) * 1_000L).setMaxOffsetMs((bufferDelaySeconds + 8) * 1_000L).setMinPlaybackSpeed(0.97f).setMaxPlaybackSpeed(1.03f).build()).build()
        ExoPlayer.Builder(context).setRenderersFactory(renderersFactory).setMediaSourceFactory(mediaSourceFactory).setTrackSelector(trackSelector).setLoadControl(loadControl).setHandleAudioBecomingNoisy(true).setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF).build().apply {
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true
            volume = if (muted) 0f else 1f
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    firstFrameRendered = true
                    try {
                        val act = context as? Activity
                        if (act != null) {
                            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) act.display else {
                                @Suppress("DEPRECATION")
                                act.windowManager.defaultDisplay
                            }
                            val modeId = display?.mode?.modeId ?: return
                            val params = act.window.attributes
                            if (params.preferredDisplayModeId != modeId) {
                                params.preferredDisplayModeId = modeId
                                act.window.attributes = params
                            }
                        }
                    } catch (_: Exception) {}
                }
                override fun onTracksChanged(tracks: Tracks) {
                    hasVideoTrack = tracks.containsType(C.TRACK_TYPE_VIDEO)
                    if (!hasVideoTrack) firstFrameRendered = true
                }
                override fun onPlayerError(error: PlaybackException) {
                    val msg = when (error.errorCode) {
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Tidak ada koneksi internet"
                        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "Stream tidak tersedia"
                        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> "Format/codec video ini tidak didukung perangkat ini"
                        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED, PlaybackException.ERROR_CODE_DECODING_FAILED, PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "Sinyal stream sedang bermasalah"
                        else -> "Gagal memutar video"
                    }
                    val isPermanentError = error.errorCode in intArrayOf(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED)
                    val maxRetryForThis = if (isPermanentError) 1 else MAX_RETRY
                    val attempt = retryCount[0]
                    if (attempt < maxRetryForThis) {
                        retryCount[0] = attempt + 1
                        retryAttemptDisplay = attempt + 1
                        retryMaxDisplay = maxRetryForThis
                        isBuffering = true
                        val delayMs = RETRY_DELAYS_MS.getOrElse(attempt) { RETRY_DELAYS_MS.last() }
                        mainHandler.postDelayed({ seekToDefaultPosition(); prepare() }, delayMs)
                    } else {
                        errorMessage = msg
                        onError?.invoke(msg)
                    }
                }
                override fun onPlaybackStateChanged(state: Int) {
                    when (state) {
                        Player.STATE_READY -> {
                            errorMessage = null
                            isBuffering = false
                            retryCount[0] = 0
                            retryAttemptDisplay = 0
                            if (readySinceMs == 0L) readySinceMs = System.currentTimeMillis()
                        }
                        Player.STATE_BUFFERING -> {
                            isBuffering = true
                            readySinceMs = 0L
                        }
                        else -> {}
                    }
                }
            })
        }
    }

    LaunchedEffect(muted) { exoPlayer.volume = if (muted) 0f else 1f }

    LaunchedEffect(readySinceMs, hasVideoTrack) {
        if (readySinceMs > 0L && hasVideoTrack && !firstFrameRendered && !watchdogTriggered[0]) {
            delay(6_000)
            if (!firstFrameRendered && readySinceMs > 0L) {
                watchdogTriggered[0] = true
                exoPlayer.stop()
                exoPlayer.prepare()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    exoPlayer.playWhenReady = false
                }
                Lifecycle.Event.ON_RESUME -> {
                    exoPlayer.playWhenReady = true
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(playerKey) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            exoPlayer.release()
        }
    }

    val posterAlpha by animateFloatAsState(targetValue = if (firstFrameRendered) 0f else 1f, animationSpec = tween(durationMillis = 260), label = "posterFade")

    Box(modifier = modifier.then(if (rounded) Modifier.clip(RoundedCornerShape(12.dp)) else Modifier)) {
        Box(modifier = Modifier.fillMaxSize().alpha(posterAlpha).background(AppColors.Surface)) {
            if (posterUrl.isNotBlank()) {
                AsyncImage(model = posterUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().blur(24.dp).alpha(0.5f))
                AsyncImage(model = posterUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(32.dp))
            } else {
                // No logo for this channel: show the friendly default instead of a black screen while it buffers.
                DefaultChannelLogo(name = posterTitle, modifier = Modifier.fillMaxSize(), compact = false)
            }
        }
        AndroidView(
            factory = { ctx ->
                val playerView = LayoutInflater.from(ctx).inflate(R.layout.player_view, null) as PlayerView
                playerView.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                // Jangan biarkan PlayerView/SurfaceView mengambil fokus D-pad/remote —
                // kalau fokus pindah ke View native, onPreviewKeyEvent di Compose tidak
                // pernah menerima CH+/CH− maupun angka.
                playerView.isFocusable = false
                playerView.isFocusableInTouchMode = false
                playerView.isClickable = false
                playerView.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                try {
                    val metrics = ctx.resources.displayMetrics
                    val w = metrics.widthPixels.coerceAtLeast(1)
                    val h = metrics.heightPixels.coerceAtLeast(1)
                    val surface = playerView.videoSurfaceView
                    if (surface is SurfaceView) {
                        surface.isFocusable = false
                        surface.isFocusableInTouchMode = false
                        surface.isClickable = false
                        surface.holder.setFixedSize(w, h)
                        surface.setZOrderOnTop(false)
                        surface.setZOrderMediaOverlay(false)
                    }
                } catch (_: Exception) {}
                playerView.player = exoPlayer
                playerView.keepScreenOn = keepScreenOn
                playerView
            }, update = { view ->
                if (view.player != exoPlayer) view.player = exoPlayer
                view.keepScreenOn = keepScreenOn
                view.isFocusable = false
                view.isFocusableInTouchMode = false
            }, modifier = Modifier.fillMaxSize()
        )
        if (isBuffering && errorMessage == null) {
            val infiniteTransition = rememberInfiniteTransition(label = "bufferSpin")
            val rotation by infiniteTransition.animateFloat(initialValue = 0f, targetValue = 360f, animationSpec = infiniteRepeatable(animation = tween(900, easing = LinearEasing), repeatMode = RepeatMode.Restart), label = "bufferSpinAngle")
            Column(modifier = Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(modifier = Modifier.size(32.dp).graphicsLayer { rotationZ = rotation }) {
                    Box(modifier = Modifier.size(8.dp).align(Alignment.TopCenter).background(Color.White.copy(alpha = 0.9f), CircleShape))
                    Box(modifier = Modifier.size(8.dp).align(Alignment.BottomCenter).background(Color.White.copy(alpha = 0.3f), CircleShape))
                }
                if (retryAttemptDisplay > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Mencoba ulang... ($retryAttemptDisplay/$retryMaxDisplay)", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                }
            }
        }
        if (errorMessage != null) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = errorMessage ?: "", color = Color.White)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "Sudah dicoba ulang beberapa kali", color = Color.Gray, fontSize = 11.sp)
                }
            }
        }
    }
}