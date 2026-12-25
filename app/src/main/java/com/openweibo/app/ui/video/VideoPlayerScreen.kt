package com.openweibo.app.ui.video

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.openweibo.app.data.ScopedCookieHttpDataSource
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.VideoPreview
import com.openweibo.app.data.VideoStream
import com.openweibo.app.data.WeiboSecurity
import com.openweibo.app.ui.components.IconAction
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.OutlineButton
import com.openweibo.app.ui.theme.AppTheme
import com.openweibo.app.ui.theme.monoStyle
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import kotlin.math.abs
import kotlin.math.roundToInt

private val PLAYBACK_SPEEDS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val PlayerGlassBg = Color(0xFF14161A).copy(alpha = 0.62f)
private val PlayerGlassBorder = Color.White.copy(alpha = 0.16f)

private enum class GestureDragMode {
    None,
    Seek,
    Brightness,
    Volume
}

private data class GestureHudState(
    val icon: ImageVector,
    val label: String,
    val detail: String = "",
    val progress: Float? = null
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    video: VideoPreview,
    title: String,
    cookies: String,
    onClose: () -> Unit,
    downloading: Boolean = false,
    downloadProgress: Float = -1f,
    inPipMode: Boolean = false,
    onDownload: (VideoStream) -> Unit = {},
    onSnackbar: (String) -> Unit = {},
    httpClient: OkHttpClient? = null,
    videoCache: SimpleCache? = null,
    userAgent: String = ""
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val effectiveUserAgent = remember(context, userAgent) {
        userAgent.ifBlank { WeiboSecurity.resolveDefaultMobileUserAgent(context) }
    }

    var streamIndex by remember(video) { mutableIntStateOf(0) }
    var retryToken by remember(video) { mutableIntStateOf(0) }
    var playing by remember(video) { mutableStateOf(false) }
    var buffering by remember(video) { mutableStateOf(true) }
    var firstFrameRendered by remember(video) { mutableStateOf(false) }
    var ended by remember(video) { mutableStateOf(false) }
    var errorMessage by remember(video) { mutableStateOf<String?>(null) }
    var controlsVisible by remember(video) { mutableStateOf(true) }
    var interactionTick by remember(video) { mutableIntStateOf(0) }
    var muted by remember(video) { mutableStateOf(false) }
    var dragging by remember(video) { mutableStateOf(false) }
    var seekPosition by remember(video) { mutableFloatStateOf(0f) }
    var positionMs by remember(video) { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember(video) { mutableLongStateOf(0L) }
    var durationMs by remember(video) { mutableLongStateOf(0L) }
    var playbackSpeed by remember(video) { mutableFloatStateOf(1.0f) }
    var longPressBoost by remember(video) { mutableStateOf(false) }
    var isLandscape by remember(video) { mutableStateOf(false) }
    var gestureHud by remember(video) { mutableStateOf<GestureHudState?>(null) }
    var showQualityPicker by remember(video) { mutableStateOf(false) }
    var showDownloadPicker by remember(video) { mutableStateOf(false) }
    var showSpeedPicker by remember(video) { mutableStateOf(false) }
    var pendingSeekMs by remember(video) { mutableLongStateOf(0L) }
    val currentStream = video.streams.getOrNull(streamIndex)

    val exoPlayer = remember(video) {
        val upstreamFactory = if (httpClient != null) {
            ScopedCookieHttpDataSource.Factory(
                userAgent = effectiveUserAgent,
                cookies = cookies,
                client = httpClient
            )
        } else {
            ScopedCookieHttpDataSource.Factory(
                userAgent = effectiveUserAgent,
                cookies = cookies
            )
        }
        val dataSourceFactory = if (videoCache != null) {
            CacheDataSource.Factory()
                .setCache(videoCache)
                .setUpstreamDataSourceFactory(upstreamFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            upstreamFactory
        }
        // Fast-start load control: start playback after 350ms buffered and recover quickly from seek/rebuffer.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 45_000,
                /* bufferForPlaybackMs = */ 350,
                /* bufferForPlaybackAfterRebufferMs = */ 900
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true
                )
            }
    }

    // Apply orientation and immersive system bar visibility when toggling landscape fullscreen.
    LaunchedEffect(isLandscape, activity) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isLandscape) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Always restore orientation, system bars, default brightness, and PiP hook when leaving the player.
    DisposableEffect(activity, video) {
        val mainActivity = activity as? com.openweibo.app.MainActivity
        mainActivity?.pipAspectProvider = {
            if (exoPlayer.isPlaying) {
                val w = if (video.width > 0) video.width else 16
                val h = if (video.height > 0) video.height else 9
                w to h
            } else {
                null
            }
        }
        onDispose {
            if (mainActivity?.pipAspectProvider != null) {
                mainActivity.pipAspectProvider = null
            }
            val act = activity ?: return@onDispose
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.show(WindowInsetsCompat.Type.systemBars())
            val lp = act.window.attributes
            if (lp.screenBrightness >= 0f) {
                lp.screenBrightness = -1f
                act.window.attributes = lp
            }
        }
    }

    // Auto-hide controls 3 seconds after last interaction while playing.
    LaunchedEffect(
        controlsVisible,
        playing,
        dragging,
        showQualityPicker,
        showDownloadPicker,
        showSpeedPicker,
        longPressBoost,
        interactionTick
    ) {
        if (controlsVisible && playing && !dragging &&
            !showQualityPicker && !showDownloadPicker && !showSpeedPicker && !longPressBoost
        ) {
            delay(3000)
            controlsVisible = false
        }
    }

    BackHandler {
        when {
            showQualityPicker -> showQualityPicker = false
            showDownloadPicker -> showDownloadPicker = false
            showSpeedPicker -> showSpeedPicker = false
            isLandscape -> isLandscape = false
            else -> onClose()
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                ended = playbackState == Player.STATE_ENDED
                if (ended) controlsVisible = true
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }

            override fun onPlayerError(error: PlaybackException) {
                if (streamIndex < video.streams.lastIndex) {
                    pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    streamIndex += 1
                } else {
                    errorMessage = error.message ?: "视频播放失败"
                    buffering = false
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, streamIndex, retryToken) {
        val stream = video.streams.getOrNull(streamIndex)
        if (stream == null || stream.url.isBlank()) {
            errorMessage = "微博没有返回可播放的视频地址"
            buffering = false
            return@LaunchedEffect
        }
        val resumeMs = pendingSeekMs
        pendingSeekMs = 0L
        errorMessage = null
        buffering = true
        ended = false
        exoPlayer.setMediaItem(MediaItem.fromUri(stream.url))
        exoPlayer.prepare()
        if (resumeMs > 0L) {
            exoPlayer.seekTo(resumeMs)
            positionMs = resumeMs
        } else {
            positionMs = 0L
        }
        exoPlayer.playbackParameters = PlaybackParameters(if (longPressBoost) 2.0f else playbackSpeed)
        exoPlayer.playWhenReady = true
        exoPlayer.volume = if (muted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, playbackSpeed, longPressBoost) {
        val target = if (longPressBoost) 2.0f else playbackSpeed
        exoPlayer.playbackParameters = PlaybackParameters(target)
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(exoPlayer, dragging) {
        while (true) {
            if (!dragging) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(positionMs)
                val playerDuration = exoPlayer.duration
                durationMs = if (playerDuration > 0L) {
                    playerDuration
                } else {
                    video.durationSeconds * 1000L
                }
            }
            delay(250)
        }
    }

    fun togglePlayPause() {
        interactionTick += 1
        if (ended) {
            exoPlayer.seekTo(0L)
            exoPlayer.play()
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
    }

    fun selectStream(index: Int) {
        if (index !in video.streams.indices) return
        showQualityPicker = false
        interactionTick += 1
        if (index == streamIndex) {
            if (errorMessage != null) retryToken += 1
            return
        }
        pendingSeekMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        streamIndex = index
        retryToken += 1
    }

    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestPositionMs by rememberUpdatedState(positionMs)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video surface
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = true
                }
            },
            update = { playerView ->
                playerView.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        // Instant cached cover overlay until first video frame renders (eliminates black-screen flash)
        if (!firstFrameRendered && video.coverUrl.isNotBlank() && errorMessage == null) {
            AsyncImage(
                model = video.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Gesture layer: single tap (toggle chrome), double tap (play/pause),
        // long press (2x speed), horizontal drag (seek), left vertical (brightness), right vertical (volume)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            interactionTick += 1
                        },
                        onDoubleTap = {
                            togglePlayPause()
                        },
                        onLongPress = {
                            if (exoPlayer.isPlaying) {
                                longPressBoost = true
                            }
                        },
                        onPress = {
                            tryAwaitRelease()
                            if (longPressBoost) {
                                longPressBoost = false
                            }
                        }
                    )
                }
                .pointerInput(activity, audioManager) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val viewWidth = size.width.coerceAtLeast(1)
                        val viewHeight = size.height.coerceAtLeast(1)
                        val isLeftSide = startX < viewWidth * 0.5f

                        var mode = GestureDragMode.None
                        var accX = 0f
                        var accY = 0f
                        var seekStartMs = latestPositionMs
                        var seekTargetMs = seekStartMs
                        val startBrightness = activity?.window?.attributes?.screenBrightness
                            ?.takeIf { it in 0f..1f } ?: 0.5f
                        var currentBrightness = startBrightness
                        val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            ?.coerceAtLeast(1) ?: 15
                        val startVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)
                            ?.toFloat() ?: (maxVol * 0.5f)
                        var currentVol = startVol

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (longPressBoost) continue

                            val delta = change.positionChange()
                            accX += delta.x
                            accY += delta.y

                            if (mode == GestureDragMode.None) {
                                val slop = viewConfiguration.touchSlop
                                if (abs(accX) > slop || abs(accY) > slop) {
                                    mode = if (abs(accX) >= abs(accY)) {
                                        GestureDragMode.Seek
                                    } else if (isLeftSide) {
                                        GestureDragMode.Brightness
                                    } else {
                                        GestureDragMode.Volume
                                    }
                                    if (mode == GestureDragMode.Seek) {
                                        seekStartMs = latestPositionMs
                                        seekTargetMs = seekStartMs
                                        dragging = true
                                    }
                                }
                            }

                            when (mode) {
                                GestureDragMode.Seek -> {
                                    change.consume()
                                    val total = latestDurationMs.coerceAtLeast(1L)
                                    val spanMs = total.coerceAtMost(120_000L).coerceAtLeast(30_000L)
                                    val deltaMs = (accX / viewWidth * spanMs).toLong()
                                    seekTargetMs = (seekStartMs + deltaMs).coerceIn(0L, total)
                                    seekPosition = seekTargetMs.toFloat()
                                    val diffSec = ((seekTargetMs - seekStartMs) / 1000L)
                                    val sign = if (diffSec >= 0) "+" else ""
                                    gestureHud = GestureHudState(
                                        icon = Icons.Outlined.FastForward,
                                        label = "${TimeUtils.formatPlaybackPosition(seekTargetMs)} / ${TimeUtils.formatPlaybackPosition(total)}",
                                        detail = "${sign}${diffSec}s"
                                    )
                                }

                                GestureDragMode.Brightness -> {
                                    change.consume()
                                    val act = activity
                                    if (act != null) {
                                        currentBrightness = (startBrightness - accY / (viewHeight * 0.7f))
                                            .coerceIn(0.02f, 1.0f)
                                        val lp = act.window.attributes
                                        lp.screenBrightness = currentBrightness
                                        act.window.attributes = lp
                                        gestureHud = GestureHudState(
                                            icon = Icons.Outlined.Brightness6,
                                            label = "亮度 ${(currentBrightness * 100).roundToInt()}%",
                                            progress = currentBrightness
                                        )
                                    }
                                }

                                GestureDragMode.Volume -> {
                                    change.consume()
                                    val am = audioManager
                                    if (am != null) {
                                        currentVol = (startVol - accY / (viewHeight * 0.7f) * maxVol)
                                            .coerceIn(0f, maxVol.toFloat())
                                        val targetInt = currentVol.roundToInt()
                                        am.setStreamVolume(AudioManager.STREAM_MUSIC, targetInt, 0)
                                        if (muted && targetInt > 0) {
                                            muted = false
                                            exoPlayer.volume = 1f
                                        }
                                        val frac = (targetInt.toFloat() / maxVol).coerceIn(0f, 1f)
                                        val pct = (frac * 100).roundToInt()
                                        gestureHud = GestureHudState(
                                            icon = if (targetInt == 0) {
                                                Icons.AutoMirrored.Outlined.VolumeOff
                                            } else {
                                                Icons.AutoMirrored.Outlined.VolumeUp
                                            },
                                            label = "音量 $pct%",
                                            progress = frac
                                        )
                                    }
                                }

                                GestureDragMode.None -> Unit
                            }
                        }

                        if (mode == GestureDragMode.Seek) {
                            exoPlayer.seekTo(seekTargetMs)
                            positionMs = seekTargetMs
                            dragging = false
                        }
                        if (mode != GestureDragMode.None) {
                            gestureHud = null
                        }
                    }
                }
        )

        // 2x long-press speed pill
        AnimatedVisibility(
            visible = longPressBoost,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.FastForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "2.0x 倍速播放中",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Gesture HUD (Seek / Brightness / Volume)
        gestureHud?.let { hud ->
            val accent = AppTheme.colors.accent
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(PlayerGlassBg)
                    .border(0.8.dp, PlayerGlassBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = hud.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = hud.label,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                hud.progress?.let { frac ->
                    Spacer(Modifier.height(9.dp))
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(frac.coerceIn(0f, 1f))
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }
                if (hud.detail.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = hud.detail,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        if (downloading) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 56.dp)
                    .clip(CircleShape)
                    .background(PlayerGlassBg)
                    .border(0.8.dp, PlayerGlassBorder, CircleShape)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    color = Color.White.copy(alpha = 0.9f),
                    strokeWidth = 1.5.dp
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (downloadProgress >= 0f) {
                        "正在下载视频 ${(downloadProgress * 100).toInt()}%"
                    } else {
                        "正在下载视频"
                    },
                    color = Color.White.copy(alpha = 0.92f),
                    style = monoStyle(9.5, letterSpacing = 0.4)
                )
            }
        }

        // Centered frosted Play/Pause button when controls are visible
        AnimatedVisibility(
            visible = controlsVisible && !buffering && errorMessage == null && gestureHud == null && !longPressBoost && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(PlayerGlassBg)
                    .border(1.dp, PlayerGlassBorder, CircleShape)
                    .clickable(onClick = ::togglePlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playing && !ended) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (playing) "暂停" else "播放",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        if (buffering && errorMessage == null && gestureHud == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(PlayerGlassBg)
                    .border(0.8.dp, PlayerGlassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color.White.copy(alpha = 0.92f),
                    strokeWidth = 2.2.dp
                )
            }
        }

        errorMessage?.let { message ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color.Black.copy(alpha = 0.82f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(13.dp))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(9.dp))
                Text(
                    text = "视频播放失败",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = message.take(160),
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 10.5.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(13.dp))
                OutlineButton(
                    label = "重新加载",
                    onClick = {
                        streamIndex = 0
                        retryToken += 1
                    }
                )
            }
        }

        // Top floating chrome
        AnimatedVisibility(
            visible = controlsVisible && !longPressBoost && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Transparent
                            )
                        )
                    )
                    .then(if (isLandscape) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                ) {
                    IconAction(
                        icon = Icons.Outlined.Close,
                        contentDescription = if (isLandscape) "退出横屏" else "关闭视频",
                        onClick = {
                            if (isLandscape) isLandscape = false else onClose()
                        },
                        tint = Color.White.copy(alpha = 0.92f)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title.ifBlank { "微博视频" },
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    MonoLabel(
                        text = "双击暂停 · 长按2倍速 · 滑动调进度/亮度/音量",
                        color = Color.White.copy(alpha = 0.52f),
                        size = 9.0
                    )
                }
                IconAction(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    contentDescription = "画中画播放",
                    onClick = {
                        interactionTick += 1
                        val mainAct = activity as? com.openweibo.app.MainActivity
                        val entered = mainAct?.enterPipMode(
                            width = if (video.width > 0) video.width else 16,
                            height = if (video.height > 0) video.height else 9
                        ) ?: false
                        if (!entered) {
                            onSnackbar("当前设备暂不支持画中画模式")
                        }
                    },
                    tint = Color.White.copy(alpha = 0.9f),
                    iconSize = 19.dp
                )
                IconAction(
                    icon = Icons.Outlined.Download,
                    contentDescription = if (downloading) "正在下载视频" else "下载视频",
                    onClick = {
                        interactionTick += 1
                        if (downloading) {
                            onSnackbar("正在下载视频，请稍候")
                        } else {
                            showQualityPicker = false
                            showSpeedPicker = false
                            showDownloadPicker = true
                        }
                    },
                    tint = Color.White.copy(alpha = if (downloading) 0.34f else 0.9f),
                    iconSize = 19.dp,
                    enabled = !downloading
                )
                IconAction(
                    icon = if (muted) {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    contentDescription = if (muted) "取消静音" else "静音",
                    onClick = {
                        interactionTick += 1
                        muted = !muted
                        exoPlayer.volume = if (muted) 0f else 1f
                    },
                    tint = Color.White.copy(alpha = 0.9f),
                    iconSize = 19.dp
                )
            }
        }

        // Bottom floating chrome
        AnimatedVisibility(
            visible = controlsVisible && !longPressBoost && !inPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
                    .then(if (isLandscape) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars))
                    .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 14.dp)
            ) {
                val accent = AppTheme.colors.accent
                val max = durationMs.coerceAtLeast(1L).toFloat()
                val current = if (dragging) {
                    seekPosition
                } else {
                    positionMs.toFloat().coerceIn(0f, max)
                }
                val bufferedFraction = (bufferedPositionMs.toFloat() / max).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Buffered progress indicator behind the interactive slider track
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(bufferedFraction)
                                .height(3.5.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.36f))
                        )
                    }
                    Slider(
                        value = current,
                        onValueChange = { value ->
                            dragging = true
                            seekPosition = value
                            interactionTick += 1
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(seekPosition.toLong())
                            positionMs = seekPosition.toLong()
                            dragging = false
                            interactionTick += 1
                        },
                        valueRange = 0f..max,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = accent,
                            inactiveTrackColor = Color.Transparent,
                            activeTickColor = Color.Transparent,
                            inactiveTickColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(PlayerGlassBg)
                            .border(0.8.dp, PlayerGlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        IconAction(
                            icon = when {
                                ended -> Icons.Outlined.PlayArrow
                                playing -> Icons.Outlined.Pause
                                else -> Icons.Outlined.PlayArrow
                            },
                            contentDescription = if (playing) "暂停" else "播放",
                            onClick = ::togglePlayPause,
                            tint = Color.White,
                            iconSize = 21.dp
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${TimeUtils.formatPlaybackPosition(current.toLong())} / ${TimeUtils.formatPlaybackPosition(durationMs)}",
                        color = Color.White.copy(alpha = 0.88f),
                        style = monoStyle(11.5, FontWeight.Medium, letterSpacing = 0.3)
                    )
                    Spacer(Modifier.weight(1f))

                    // Playback speed pill
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PlayerGlassBg)
                            .border(0.8.dp, PlayerGlassBorder, CircleShape)
                            .clickable {
                                interactionTick += 1
                                showQualityPicker = false
                                showDownloadPicker = false
                                showSpeedPicker = true
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (playbackSpeed == 1.0f) "倍速" else "${playbackSpeed}x",
                            color = Color.White.copy(alpha = 0.94f),
                            style = monoStyle(11, FontWeight.Medium, letterSpacing = 0.3)
                        )
                    }

                    if (video.streams.size > 1) {
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(PlayerGlassBg)
                                .border(0.8.dp, PlayerGlassBorder, CircleShape)
                                .clickable {
                                    interactionTick += 1
                                    showSpeedPicker = false
                                    showDownloadPicker = false
                                    showQualityPicker = true
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentStream?.displayLabel ?: "AUTO",
                                color = Color.White.copy(alpha = 0.94f),
                                style = monoStyle(11, FontWeight.Medium, letterSpacing = 0.3)
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = "选择视频分辨率",
                                tint = Color.White.copy(alpha = 0.68f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(6.dp))
                    IconAction(
                        icon = if (isLandscape) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = if (isLandscape) "退出横屏" else "横屏全屏",
                        onClick = {
                            interactionTick += 1
                            isLandscape = !isLandscape
                        },
                        tint = Color.White.copy(alpha = 0.92f),
                        iconSize = 22.dp
                    )
                }
            }
        }

        // Playback speed bottom sheet
        if (showSpeedPicker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable { showSpeedPicker = false }
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color(0xFF0C0C0E))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.1f),
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 20.dp)
            ) {
                Text(
                    text = "播放倍速",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(10.dp))
                PLAYBACK_SPEEDS.forEach { speed ->
                    val selected = playbackSpeed == speed
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable {
                                playbackSpeed = speed
                                showSpeedPicker = false
                                interactionTick += 1
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (speed == 1.0f) "1.0x（正常）" else "${speed}x",
                            color = Color.White.copy(alpha = if (selected) 0.96f else 0.78f),
                            fontSize = 13.5.sp,
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = "当前倍速",
                                tint = Color.White.copy(alpha = 0.86f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showQualityPicker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable { showQualityPicker = false }
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color(0xFF0C0C0E))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.1f),
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "选择分辨率",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.weight(1f))
                    MonoLabel(
                        text = "${video.streams.size} SOURCES",
                        color = Color.White.copy(alpha = 0.34f),
                        size = 8.5
                    )
                }
                Spacer(Modifier.height(10.dp))
                video.streams.forEachIndexed { index, stream ->
                    QualityOptionRow(
                        stream = stream,
                        selected = index == streamIndex,
                        onClick = { selectStream(index) }
                    )
                }
            }
        }

        if (showDownloadPicker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable { showDownloadPicker = false }
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(Color(0xFF0C0C0E))
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.1f),
                        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "下载视频",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.weight(1f))
                    MonoLabel(
                        text = "MOVIES/OPENWEIBO",
                        color = Color.White.copy(alpha = 0.34f),
                        size = 8.5
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "选择要保存的清晰度，MP4 视频会直接写入系统相册。",
                    color = Color.White.copy(alpha = 0.38f),
                    fontSize = 10.5.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(10.dp))
                video.streams.forEachIndexed { index, stream ->
                    DownloadOptionRow(
                        stream = stream,
                        selected = index == streamIndex,
                        onClick = {
                            showDownloadPicker = false
                            onDownload(stream)
                        }
                    )
                }
                if (video.streams.none { !it.isHls }) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "当前视频只返回了 HLS 流，暂不支持直接保存为 MP4；可以继续在应用内在线播放。",
                        color = Color.White.copy(alpha = 0.36f),
                        fontSize = 10.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun QualityOptionRow(
    stream: VideoStream,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stream.displayLabel,
                color = Color.White.copy(alpha = if (selected) 0.94f else 0.78f),
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stream.formatLabel + if (selected) " · 当前播放" else "",
                color = Color.White.copy(alpha = 0.34f),
                style = monoStyle(8.5, letterSpacing = 0.4)
            )
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "当前分辨率",
                tint = Color.White.copy(alpha = 0.82f),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun DownloadOptionRow(
    stream: VideoStream,
    selected: Boolean,
    onClick: () -> Unit
) {
    val downloadable = !stream.isHls
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(shape)
            .background(if (selected) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(enabled = downloadable, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stream.displayLabel,
                color = Color.White.copy(alpha = if (downloadable) 0.9f else 0.36f),
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when {
                    stream.isHls -> "HLS · 暂不支持离线保存"
                    stream.formatLabel == "MP4" -> "MP4 · 保存到 Movies/OpenWeibo"
                    else -> "视频流 · 保存为 MP4"
                } + if (selected) " · 当前播放" else "",
                color = Color.White.copy(alpha = if (downloadable) 0.34f else 0.24f),
                style = monoStyle(8.5, letterSpacing = 0.4)
            )
        }
        Icon(
            Icons.Outlined.Download,
            contentDescription = if (downloadable) "下载此清晰度" else "此清晰度不支持下载",
            tint = Color.White.copy(alpha = if (downloadable) 0.68f else 0.2f),
            modifier = Modifier.size(17.dp)
        )
    }
}
