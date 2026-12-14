package com.openweibo.app.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.openweibo.app.data.ShareTarget
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.ui.components.IconAction
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.theme.monoStyle
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.ZoomSpec
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState
import kotlin.math.abs

/** What the long-press menu asked the host screen to do with the current image. */
sealed interface ShareAction {
    data class ToTarget(val target: ShareTarget) : ShareAction
    data object System : ShareAction
}

@Composable
fun ImageViewer(
    images: List<WeiboImage>,
    initialIndex: Int,
    title: String,
    onSaveCurrent: (WeiboImage) -> Unit,
    onSaveAll: (List<WeiboImage>) -> Unit,
    onShare: (WeiboImage, ShareAction) -> Unit,
    availableShareTargets: List<ShareTarget>,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (images.isEmpty()) return
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val safeIndex = initialIndex.coerceIn(0, images.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeIndex) { images.size }
    val current = images[pagerState.currentPage.coerceIn(0, images.lastIndex)]

    var menuOpen by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var playingLivePhotoPage by remember { mutableStateOf<Int?>(null) }
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = remember(density) { with(density) { 130.dp.toPx() } }

    // Preload adjacent full-resolution images in the background for near-instant swiping.
    LaunchedEffect(pagerState.currentPage, images) {
        if (playingLivePhotoPage != null && playingLivePhotoPage != pagerState.currentPage) {
            playingLivePhotoPage = null
        }
        val loader = SingletonImageLoader.get(context)
        listOf(pagerState.currentPage + 1, pagerState.currentPage - 1)
            .filter { it in images.indices }
            .forEach { idx ->
                val url = images[idx].originalUrl
                if (url.isNotBlank()) {
                    loader.enqueue(
                        ImageRequest.Builder(context)
                            .data(url)
                            .build()
                    )
                }
            }
    }

    BackHandler(enabled = !menuOpen, onBack = onClose)

    val dragFraction = (abs(dragOffsetY.value) / (dismissThresholdPx * 2.2f)).coerceIn(0f, 1f)
    val backdropAlpha = (1f - dragFraction * 0.72f).coerceIn(0.25f, 1f)
    val contentScale = (1f - dragFraction * 0.22f).coerceIn(0.75f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = backdropAlpha))
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = dragOffsetY.value
                    scaleX = contentScale
                    scaleY = contentScale
                },
            beyondViewportPageCount = 1
        ) { page ->
            val image = images[page]
            val zoomableState = rememberZoomableState(
                zoomSpec = ZoomSpec(maxZoomFactor = 5f)
            )
            val imageState = rememberZoomableImageState(zoomableState)
            val isAtBaseZoom = (zoomableState.zoomFraction ?: 0f) <= 0.02f

            val imageRequest = remember(image.originalUrl, image.thumbnailUrl) {
                ImageRequest.Builder(context)
                    .data(image.originalUrl)
                    .apply {
                        if (image.thumbnailUrl.isNotBlank()) {
                            placeholderMemoryCacheKey(image.thumbnailUrl)
                        }
                    }
                    .crossfade(false)
                    .build()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isAtBaseZoom, page) {
                        if (!isAtBaseZoom) return@pointerInput
                        detectVerticalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (abs(dragOffsetY.value) >= dismissThresholdPx) {
                                        onClose()
                                    } else {
                                        dragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch { dragOffsetY.animateTo(0f) }
                            },
                            onVerticalDrag = { _, dragAmount ->
                                scope.launch {
                                    dragOffsetY.snapTo(dragOffsetY.value + dragAmount)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                // Instant zero-black-screen preview using the already-cached thumbnail while
                // the full-res original / subsampled tiles decode.
                if (!imageState.isImageDisplayed && image.thumbnailUrl.isNotBlank()) {
                    AsyncImage(
                        model = image.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                ZoomableAsyncImage(
                    model = imageRequest,
                    contentDescription = title,
                    state = imageState,
                    contentScale = ContentScale.Fit,
                    onClick = { chromeVisible = !chromeVisible },
                    onLongClick = { menuOpen = true },
                    modifier = Modifier.fillMaxSize()
                )

                if (image.isLivePhoto && playingLivePhotoPage == page) {
                    LivePhotoPlayerOverlay(
                        videoUrl = image.livePhotoUrl,
                        onStop = { playingLivePhotoPage = null }
                    )
                }

                if (!imageState.isImageDisplayed) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                        strokeWidth = 2.4.dp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Top floating chrome
        AnimatedVisibility(
            visible = chromeVisible && dragFraction < 0.05f,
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
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        contentDescription = "关闭大图",
                        onClick = onClose,
                        tint = Color.White.copy(alpha = 0.92f)
                    )
                }
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    MonoLabel(
                        text = when {
                            current.isLivePhoto -> "实况图 · 点击 LIVE 播放动态"
                            current.isGif -> "GIF 动图 · 双指缩放 · 下拉关闭"
                            else -> "原图 · 双指缩放 · 下拉关闭"
                        },
                        color = Color.White.copy(alpha = 0.55f),
                        size = 9.5
                    )
                }
                if (current.isLivePhoto) {
                    val isPlayingLive = playingLivePhotoPage == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isPlayingLive) Color(0xFFFFB74D).copy(alpha = 0.88f)
                                else Color.White.copy(alpha = 0.16f)
                            )
                            .border(
                                1.dp,
                                if (isPlayingLive) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.28f),
                                CircleShape
                            )
                            .clickable {
                                playingLivePhotoPage = if (isPlayingLive) null else pagerState.currentPage
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isPlayingLive) "LIVE 播放中" else "LIVE",
                            color = if (isPlayingLive) Color.Black else Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                ) {
                    IconAction(
                        icon = Icons.Outlined.Download,
                        contentDescription = "保存这张原图",
                        onClick = { onSaveCurrent(current) },
                        tint = Color.White.copy(alpha = 0.94f),
                        iconSize = 19.dp
                    )
                }
            }
        }

        // Bottom floating chrome
        AnimatedVisibility(
            visible = chromeVisible && dragFraction < 0.05f,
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
                                Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        images.forEachIndexed { index, _ ->
                            Box(
                                modifier = Modifier
                                    .size(if (index == pagerState.currentPage) 15.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (index == pagerState.currentPage) {
                                            Color.White.copy(alpha = 0.92f)
                                        } else {
                                            Color.White.copy(alpha = 0.28f)
                                        }
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${pagerState.currentPage + 1} / ${images.size}",
                        color = Color.White.copy(alpha = 0.8f),
                        style = monoStyle(10.5, letterSpacing = 0.7)
                    )
                    Spacer(Modifier.size(14.dp))
                    Text(
                        text = imageSizeLabel(current),
                        color = Color.White.copy(alpha = 0.55f),
                        style = monoStyle(9.5, letterSpacing = 0.5)
                    )
                }
                Spacer(Modifier.size(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.45f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.size(7.dp))
                    Text(
                        text = "高清原图直出 · 长按可保存或分享",
                        color = Color.White.copy(alpha = 0.52f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    if (menuOpen) {
        ShareSheet(
            image = current,
            imageCount = images.size,
            targets = availableShareTargets,
            onSaveCurrent = {
                menuOpen = false
                onSaveCurrent(current)
            },
            onSaveAll = {
                menuOpen = false
                onSaveAll(images)
            },
            onShare = { action ->
                menuOpen = false
                onShare(current, action)
            },
            onDismiss = { menuOpen = false }
        )
    }
}

@Composable
private fun ShareSheet(
    image: WeiboImage,
    imageCount: Int,
    targets: List<ShareTarget>,
    onSaveCurrent: () -> Unit,
    onSaveAll: () -> Unit,
    onShare: (ShareAction) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF141416))
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = if (image.isGif) "GIF 动图" else "原图",
                color = Color.White.copy(alpha = 0.42f),
                style = monoStyle(8.5, letterSpacing = 0.8),
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
            )

            SheetItem(label = "保存此图片", onClick = onSaveCurrent)
            if (imageCount > 1) {
                SheetItem(label = "保存所有图片（共 $imageCount 张）", onClick = onSaveAll)
            }

            if (targets.isNotEmpty()) {
                Spacer(Modifier.size(6.dp))
                Box(
                    Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "分享图片",
                    color = Color.White.copy(alpha = 0.42f),
                    style = monoStyle(8.5, letterSpacing = 0.8),
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
                )
                targets.forEach { target ->
                    SheetItem(
                        label = "分享至${target.label}",
                        onClick = { onShare(ShareAction.ToTarget(target)) }
                    )
                }
            }

            Spacer(Modifier.size(6.dp))
            Box(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )
            SheetItem(label = "更多分享…", onClick = { onShare(ShareAction.System) })
        }
    }
}

@Composable
private fun SheetItem(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 14.5.sp,
            lineHeight = 19.sp
        )
    }
}

private fun imageSizeLabel(image: WeiboImage): String {
    return if (image.width > 0 && image.height > 0) {
        "${image.width} × ${image.height}"
    } else {
        "原图"
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun LivePhotoPlayerOverlay(
    videoUrl: String,
    onStop: () -> Unit
) {
    val context = LocalContext.current
    val player = remember(videoUrl) {
        val dataSourceFactory = com.openweibo.app.data.ScopedCookieHttpDataSource.Factory(
            cookies = "",
            userAgent = "Mozilla/5.0 (Linux; Android 16; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Mobile Safari/537.36"
        )
        androidx.media3.exoplayer.ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSourceFactory)
            )
            .build()
            .apply {
                repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
                setMediaItem(androidx.media3.common.MediaItem.fromUri(videoUrl))
                prepare()
                playWhenReady = true
            }
    }

    androidx.compose.runtime.DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onStop)
    ) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx ->
                androidx.media3.ui.PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

