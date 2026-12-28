package com.openweibo.app.ui.viewer

import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.openweibo.app.data.ShareTarget
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.data.WeiboSecurity
import com.openweibo.app.ui.theme.AppTheme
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
private val ViewerCloseEasing = CubicBezierEasing(0.32f, 0.0f, 0.15f, 1.0f)

@Composable
fun ImageViewer(
    images: List<WeiboImage>,
    initialIndex: Int,
    title: String,
    originBounds: Map<Int, Rect> = emptyMap(),
    onSaveCurrent: (WeiboImage) -> Unit,
    onSaveOriginal: (WeiboImage) -> Unit,
    onSaveAll: (List<WeiboImage>) -> Unit,
    onEdit: (WeiboImage) -> Unit,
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
    var isClosing by remember { mutableStateOf(false) }
    var playingLivePhotoPage by remember { mutableStateOf<Int?>(null) }
    val originalRequestedPages = remember(images) { mutableStateMapOf<Int, Boolean>() }
    val openProgress = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = remember(density) { with(density) { 128.dp.toPx() } }
    val sourceCornerPx = remember(density) { with(density) { 8.dp.toPx() } }

    fun requestClose() {
        if (isClosing) return
        menuOpen = false
        isClosing = true
        scope.launch {
            openProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = ViewerCloseEasing)
            )
            onClose()
        }
    }

    LaunchedEffect(Unit) {
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.88f,
                stiffness = 460f
            )
        )
    }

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

    Dialog(
        onDismissRequest = {
            if (menuOpen) {
                menuOpen = false
            } else {
                requestClose()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        val dialogView = LocalView.current
        val dialogWindow = remember(dialogView) {
            (dialogView.parent as? DialogWindowProvider)?.window
        }

        SideEffect {
            dialogWindow?.let { window ->
                window.setDimAmount(0f)
                window.setWindowAnimations(0)
                window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                window.setLayout(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            }
        }

        val dragFraction = (abs(dragOffsetY.value) / (dismissThresholdPx * 2.2f)).coerceIn(0f, 1f)
        val p = openProgress.value.coerceIn(0f, 1f)
        val backdropAlpha = (p * (1f - dragFraction * 0.78f)).coerceIn(0f, 1f)
        val dragScale = (1f - dragFraction * 0.22f).coerceIn(0.74f, 1f)
        val dragCornerPx = with(density) { (24f * dragFraction).dp.toPx() }
        val activeOriginRect = originBounds[currentPageIndex] ?: originBounds.values.firstOrNull()
        val isDarkBackdrop = backdropAlpha > 0.35f
        val themeIsDark = AppTheme.colors.isDark

        // Keep the status bar permanently visible (never hides/flickers); switch icons to
        // white while the black viewer backdrop sits behind it.
        LaunchedEffect(isDarkBackdrop, themeIsDark, dialogWindow) {
            val controller = dialogWindow?.let { WindowCompat.getInsetsController(it, dialogView) }
                ?: return@LaunchedEffect
            controller.isAppearanceLightStatusBars = if (isDarkBackdrop) false else !themeIsDark
        }

        val statusBarTopPx = WindowInsets.statusBars.getTop(density)

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha))
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                val viewportWidthPx = constraints.maxWidth
                val viewportHeightPx = constraints.maxHeight

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val animP = openProgress.value.coerceIn(0f, 1f)
                            if (activeOriginRect != null && !activeOriginRect.isEmpty &&
                                viewportWidthPx > 0 && viewportHeightPx > 0
                            ) {
                                val startScale =
                                    (activeOriginRect.width / viewportWidthPx.toFloat())
                                        .coerceIn(0.18f, 1f)
                                val s = lerp(startScale, 1f, animP) * dragScale
                                val startOffsetX =
                                    activeOriginRect.center.x - viewportWidthPx / 2f
                                val startOffsetY =
                                    activeOriginRect.center.y - (statusBarTopPx + viewportHeightPx / 2f)
                                scaleX = s
                                scaleY = s
                                translationX = lerp(startOffsetX, 0f, animP)
                                translationY = lerp(startOffsetY, dragOffsetY.value, animP)
                                alpha = (animP * 3.5f).coerceIn(0f, 1f)
                                val corner = lerp(sourceCornerPx, 0f, animP).coerceAtLeast(dragCornerPx)
                                if (corner > 0.5f) {
                                    shape = RoundedCornerShape(corner)
                                    clip = true
                                } else {
                                    clip = false
                                }
                            } else {
                                val s = lerp(0.86f, 1f, animP) * dragScale
                                scaleX = s
                                scaleY = s
                                translationY = dragOffsetY.value
                                alpha = animP
                                if (dragFraction > 0.01f) {
                                    shape = RoundedCornerShape(dragCornerPx)
                                    clip = true
                                } else {
                                    clip = false
                                }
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

                var measuredSize by remember(activeUrl) {
                    mutableStateOf(
                        if (image.width > 0 && image.height > 0) {
                            image.width to image.height
                        } else {
                            0 to 0
                        }
                    )
                }
                val isTallImage = remember(measuredSize, viewportWidthPx, viewportHeightPx) {
                    isTallForViewport(
                        imageWidth = measuredSize.first,
                        imageHeight = measuredSize.second,
                        viewportWidth = viewportWidthPx,
                        viewportHeight = viewportHeightPx
                    )
                }
                val imageContentScale =
                    if (isTallImage) ContentScale.FillWidth else ContentScale.Fit
                val imageAlignment = if (isTallImage) Alignment.TopCenter else Alignment.Center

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
                        .listener(
                            onSuccess = { _, result ->
                                val w = result.image.width
                                val h = result.image.height
                                if (w > 0 && h > 0) {
                                    measuredSize = w to h
                                }
                            }
                        )
                        .crossfade(false)
                        .build()
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(isAtBaseZoom, isTallImage, page) {
                            if (!isAtBaseZoom || isTallImage) return@pointerInput
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (abs(dragOffsetY.value) >= dismissThresholdPx) {
                                        requestClose()
                                    } else {
                                        scope.launch {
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
                    contentAlignment = imageAlignment
                ) {
                    // Instant zero-black-screen preview using cached thumbnail/HD image while target loads.
                    if (!imageState.isImageDisplayed && previewPlaceholderUrl.isNotBlank()) {
                        AsyncImage(
                            model = previewPlaceholderUrl,
                            contentDescription = null,
                            contentScale = imageContentScale,
                            alignment = imageAlignment,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ZoomableAsyncImage(
                        model = imageRequest,
                        contentDescription = title,
                        state = imageState,
                        contentScale = imageContentScale,
                        alignment = imageAlignment,
                        onClick = { requestClose() },
                        onLongClick = { if (!isClosing) menuOpen = true },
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
                        visible = !imageState.isImageDisplayed && !isClosing && p > 0.6f,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 44.dp)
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

            // Minimal LIVE toggle pill (only shown on Live Photos)
            if (current.isLivePhoto && !isClosing && p > 0.8f && dragFraction < 0.05f) {
                val isPlayingLive = playingLivePhotoPage == currentPageIndex
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp, bottom = 24.dp)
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
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isPlayingLive) "LIVE 播放中" else "LIVE",
                        color = if (isPlayingLive) Color.Black else Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Subtle multi-image page indicator at the bottom (hidden for single images)
            if (images.size > 1 && !isClosing && p > 0.8f && dragFraction < 0.05f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 22.dp)
                ) {
                    if (images.size <= 9) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            images.indices.forEach { index ->
                                val dotWidth by animateDpAsState(
                                    targetValue = if (index == currentPageIndex) 14.dp else 5.dp,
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
                                                Color.White.copy(alpha = 0.92f)
                                            } else {
                                                Color.White.copy(alpha = 0.32f)
                                            }
                                        )
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "${currentPageIndex + 1} / ${images.size}",
                            color = Color.White.copy(alpha = 0.92f),
                            style = monoStyle(12.0, FontWeight.SemiBold, letterSpacing = 0.5),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(GlassSurface)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            }
        }

        if (menuOpen) {
            val viewingOriginal = originalRequestedPages[currentPageIndex] == true
            ShareSheet(
                image = current,
                imageCount = images.size,
                viewingOriginal = viewingOriginal,
                targets = availableShareTargets,
                onViewOriginal = {
                    menuOpen = false
                    originalRequestedPages[currentPageIndex] = true
                },
                onEdit = {
                    menuOpen = false
                    onEdit(current)
                },
                onSaveCurrent = {
                    menuOpen = false
                    onSaveCurrent(current)
                },
                onSaveOriginal = {
                    menuOpen = false
                    onSaveOriginal(current)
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
}

@Composable
private fun ShareSheet(
    image: WeiboImage,
    imageCount: Int,
    viewingOriginal: Boolean,
    targets: List<ShareTarget>,
    onViewOriginal: () -> Unit,
    onEdit: () -> Unit,
    onSaveCurrent: () -> Unit,
    onSaveOriginal: () -> Unit,
    onSaveAll: () -> Unit,
    onShare: (ShareAction) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(0.6.dp, colors.border.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(vertical = 8.dp)
        ) {
            if (image.hasDistinctOriginal && !viewingOriginal) {
                SheetItem(label = "查看原图", onClick = onViewOriginal)
            }

            SheetItem(label = "编辑图片", onClick = onEdit)
            SheetItem(label = "分享图片", onClick = { onShare(ShareAction.System) })

            targets.forEach { target ->
                val label = when (target) {
                    ShareTarget.WECHAT -> "发送给微信好友"
                    ShareTarget.QQ -> "发送给 QQ 好友"
                    ShareTarget.WEIBO -> "分享至微博好友"
                }
                SheetItem(
                    label = label,
                    onClick = { onShare(ShareAction.ToTarget(target)) }
                )
            }

            SheetItem(label = "保存到手机", onClick = onSaveCurrent)
            if (image.hasDistinctOriginal) {
                SheetItem(label = "保存原图到手机", onClick = onSaveOriginal)
            }
            if (imageCount > 1) {
                SheetItem(label = "保存全部图片（共 $imageCount 张）", onClick = onSaveAll)
            }
        }
    }
}

@Composable
private fun SheetItem(label: String, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(
            text = label,
            color = colors.text,
            fontSize = 16.sp,
            lineHeight = 22.sp
        )
    }
}

private fun isTallForViewport(
    imageWidth: Int,
    imageHeight: Int,
    viewportWidth: Int,
    viewportHeight: Int
): Boolean {
    if (imageWidth <= 0 || imageHeight <= 0 || viewportWidth <= 0 || viewportHeight <= 0) {
        return false
    }
    val imageRatio = imageHeight.toFloat() / imageWidth.toFloat()
    val viewportRatio = viewportHeight.toFloat() / viewportWidth.toFloat()
    return imageRatio > viewportRatio * 1.02f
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
