package com.openweibo.app.ui.viewer

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.openweibo.app.data.WeiboSecurity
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

private val GlassSurface = Color(0xFF14161A).copy(alpha = 0.62f)
private val GlassBorder = Color.White.copy(alpha = 0.16f)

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
    val currentPageIndex = pagerState.currentPage.coerceIn(0, images.lastIndex)
    val current = images[currentPageIndex]

    var menuOpen by remember { mutableStateOf(false) }
    var chromeVisible by remember { mutableStateOf(true) }
    var playingLivePhotoPage by remember { mutableStateOf<Int?>(null) }
    val originalRequestedPages = remember(images) { mutableStateMapOf<Int, Boolean>() }
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = remember(density) { with(density) { 128.dp.toPx() } }

    // Preload adjacent HD images in the background for near-instant swiping.
    LaunchedEffect(pagerState.currentPage, images) {
        if (playingLivePhotoPage != null && playingLivePhotoPage != pagerState.currentPage) {
            playingLivePhotoPage = null
        }
        val loader = SingletonImageLoader.get(context)
        listOf(pagerState.currentPage + 1, pagerState.currentPage - 1)
            .filter { it in images.indices }
            .forEach { idx ->
                val url = images[idx].viewerUrl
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
    val backdropAlpha = (1f - dragFraction * 0.76f).coerceIn(0.22f, 1f)
    val contentScale = (1f - dragFraction * 0.20f).coerceIn(0.76f, 1f)
    val dragCornerPx = with(density) { (24f * dragFraction).dp.toPx() }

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
                    if (dragFraction > 0.01f) {
                        shape = RoundedCornerShape(dragCornerPx)
                        clip = true
                    } else {
                        clip = false
                    }
                },
            beyondViewportPageCount = 1
        ) { page ->
            val image = images[page]
            val showOriginal = originalRequestedPages[page] == true
            val activeUrl = if (showOriginal) image.originalUrl else image.viewerUrl
            val previewPlaceholderUrl = if (showOriginal && image.hasDistinctOriginal) {
                image.viewerUrl
            } else {
                image.thumbnailUrl
            }

            val zoomableState = rememberZoomableState(
                zoomSpec = ZoomSpec(maxZoomFactor = 5f)
            )
            val imageState = rememberZoomableImageState(zoomableState)
            val isAtBaseZoom = (zoomableState.zoomFraction ?: 0f) <= 0.02f

            val imageRequest = remember(activeUrl, previewPlaceholderUrl) {
                ImageRequest.Builder(context)
                    .data(activeUrl)
                    .apply {
                        if (previewPlaceholderUrl.isNotBlank()) {
                            placeholderMemoryCacheKey(previewPlaceholderUrl)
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
                // Instant zero-black-screen preview using cached thumbnail/HD image while target loads.
                if (!imageState.isImageDisplayed && previewPlaceholderUrl.isNotBlank()) {
                    AsyncImage(
                        model = previewPlaceholderUrl,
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

                // Unobtrusive bottom-center loading pill (never obscures the image center)
                AnimatedVisibility(
                    visible = !imageState.isImageDisplayed,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(150)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(bottom = 94.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(GlassSurface)
                            .border(0.8.dp, GlassBorder, CircleShape)
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.6.dp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = if (showOriginal) "正在加载无损原图…" else "正在加载高清图…",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Top frosted chrome
        AnimatedVisibility(
            visible = chromeVisible && dragFraction < 0.05f,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.58f),
                                Color.Transparent
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                ViewerGlassCircleButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = "关闭大图",
                    onClick = onClose,
                    modifier = Modifier.align(Alignment.CenterStart)
                )

                // Center title / page counter pill
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(GlassSurface)
                        .border(0.8.dp, GlassBorder, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (images.size > 1) {
                        Text(
                            text = "${currentPageIndex + 1} / ${images.size}",
                            color = Color.White.copy(alpha = 0.95f),
                            style = monoStyle(12.5, FontWeight.SemiBold, letterSpacing = 0.5)
                        )
                    } else {
                        Text(
                            text = title.ifBlank { "查看图片" },
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Right actions: LIVE toggle + More menu
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (current.isLivePhoto) {
                        val isPlayingLive = playingLivePhotoPage == currentPageIndex
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (isPlayingLive) Color(0xFFFFB74D).copy(alpha = 0.92f)
                                    else GlassSurface
                                )
                                .border(
                                    0.8.dp,
                                    if (isPlayingLive) Color(0xFFFFD54F) else GlassBorder,
                                    CircleShape
                                )
                                .clickable {
                                    playingLivePhotoPage = if (isPlayingLive) null else currentPageIndex
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (isPlayingLive) "LIVE 播放中" else "LIVE",
                                color = if (isPlayingLive) Color.Black else Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    ViewerGlassCircleButton(
                        icon = Icons.Outlined.MoreHoriz,
                        contentDescription = "更多操作",
                        onClick = { menuOpen = true }
                    )
                }
            }
        }

        // Bottom frosted floating bar
        AnimatedVisibility(
            visible = chromeVisible && dragFraction < 0.05f,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.68f)
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Sleek capsule dot indicators for multi-image posts
                if (images.size in 2..9) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        images.indices.forEach { index ->
                            val dotWidth by animateDpAsState(
                                targetValue = if (index == currentPageIndex) 16.dp else 5.dp,
                                animationSpec = tween(180),
                                label = "viewerDotWidth"
                            )
                            Box(
                                modifier = Modifier
                                    .width(dotWidth)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (index == currentPageIndex) {
                                            Color.White.copy(alpha = 0.94f)
                                        } else {
                                            Color.White.copy(alpha = 0.30f)
                                        }
                                    )
                            )
                        }
                    }
                }

                // Frosted pill action row
                val viewingOriginal = originalRequestedPages[currentPageIndex] == true
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (current.hasDistinctOriginal) {
                        ViewerGlassPillButton(
                            icon = Icons.Outlined.Hd,
                            label = if (viewingOriginal) imageSizeLabel(current) else "查看原图",
                            highlighted = viewingOriginal,
                            onClick = {
                                if (!viewingOriginal) {
                                    originalRequestedPages[currentPageIndex] = true
                                }
                            }
                        )
                    } else if (current.isGif) {
                        ViewerGlassPillButton(
                            icon = null,
                            label = "GIF",
                            highlighted = false,
                            onClick = {}
                        )
                    }

                    ViewerGlassPillButton(
                        icon = Icons.Outlined.Download,
                        label = "保存",
                        onClick = { onSaveCurrent(current) }
                    )

                    if (images.size > 1) {
                        ViewerGlassPillButton(
                            icon = Icons.Outlined.Collections,
                            label = "全存(${images.size})",
                            onClick = { onSaveAll(images) }
                        )
                    }

                    ViewerGlassPillButton(
                        icon = Icons.Outlined.Share,
                        label = "分享",
                        onClick = { menuOpen = true }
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
private fun ViewerGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(GlassSurface)
            .border(0.8.dp, GlassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.94f),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun ViewerGlassPillButton(
    icon: ImageVector?,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                if (highlighted) Color.White.copy(alpha = 0.24f) else GlassSurface
            )
            .border(
                0.8.dp,
                if (highlighted) Color.White.copy(alpha = 0.42f) else GlassBorder,
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.94f),
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.94f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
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
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF181B20))
                .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                .padding(vertical = 10.dp)
        ) {
            Text(
                text = if (image.isGif) "GIF 动图" else "无损原图",
                color = Color.White.copy(alpha = 0.48f),
                style = monoStyle(10, letterSpacing = 0.6),
                modifier = Modifier.padding(start = 18.dp, top = 6.dp, bottom = 6.dp)
            )

            SheetItem(label = "保存当前原图", onClick = onSaveCurrent)
            if (imageCount > 1) {
                SheetItem(label = "保存全部图片（共 $imageCount 张）", onClick = onSaveAll)
            }

            if (targets.isNotEmpty()) {
                Spacer(Modifier.size(4.dp))
                Box(
                    Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    text = "分享图片",
                    color = Color.White.copy(alpha = 0.48f),
                    style = monoStyle(10, letterSpacing = 0.6),
                    modifier = Modifier.padding(start = 18.dp, top = 4.dp, bottom = 4.dp)
                )
                targets.forEach { target ->
                    SheetItem(
                        label = "分享至${target.label}",
                        onClick = { onShare(ShareAction.ToTarget(target)) }
                    )
                }
            }

            Spacer(Modifier.size(4.dp))
            Box(
                Modifier
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .height(0.8.dp)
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
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.94f),
            fontSize = 14.5.sp,
            lineHeight = 19.sp
        )
    }
}

private fun imageSizeLabel(image: WeiboImage): String {
    return if (image.width > 0 && image.height > 0) {
        "${image.width}×${image.height}"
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
            userAgent = WeiboSecurity.resolveDefaultMobileUserAgent(context)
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
