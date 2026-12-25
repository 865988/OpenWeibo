package com.openweibo.app.ui.feed

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.VideoPreview
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.data.WeiboPost
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.components.EmptyState
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.IconAction
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.appPanel
import com.openweibo.app.ui.theme.AppTheme
import com.openweibo.app.ui.theme.monoStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class FeedGroupFilter(val label: String) {
    All("全部微博"),
    MyPosts("我的微博"),
    Original("原创微博"),
    Photos("仅看图片"),
    Videos("仅看视频")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FeedScreen(
    viewModel: FeedViewModel,
    onOpenImages: (String, List<WeiboImage>, Int, String) -> Unit,
    onSaveImages: (String, List<WeiboImage>) -> Unit,
    onOpenComments: (WeiboPost) -> Unit,
    onOpenReposts: (WeiboPost) -> Unit,
    onOpenVideo: (VideoPreview, String) -> Unit,
    onOpenUser: (WeiboUser) -> Unit,
    currentUid: String,
    onManagePost: (WeiboPost) -> Unit,
    onSnackbar: (String) -> Unit,
    onLoginExpired: () -> Unit,
    onCompose: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenDrawer: () -> Unit = {},
    onOpenMyPosts: () -> Unit = {},
    hasUpdate: Boolean = false,
    onRefreshSound: () -> Unit = {},
    scrollToTopToken: Int = 0,
    bottomBarVisible: Boolean = true,
    onBottomBarVisibilityChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var activeFilter by rememberSaveable { mutableStateOf(FeedGroupFilter.All) }
    var showGroupDropdown by remember { mutableStateOf(false) }

    val isMyPosts = activeFilter == FeedGroupFilter.MyPosts
    val visiblePosts = remember(state.posts, state.myPosts, activeFilter) {
        when (activeFilter) {
            FeedGroupFilter.All -> state.posts
            FeedGroupFilter.MyPosts -> state.myPosts
            FeedGroupFilter.Original -> state.posts.filter { it.retweet == null }
            FeedGroupFilter.Photos -> state.posts.filter {
                it.images.isNotEmpty() || it.retweet?.images?.isNotEmpty() == true
            }
            FeedGroupFilter.Videos -> state.posts.filter {
                it.video != null || it.retweet?.video != null
            }
        }
    }
    val activeInitialLoading = if (isMyPosts) state.myPostsInitialLoading else state.initialLoading
    val activeRefreshing = if (isMyPosts) state.myPostsRefreshing else state.refreshing
    val activeLoadingMore = if (isMyPosts) state.myPostsLoadingMore else state.loadingMore
    val activeEndReached = if (isMyPosts) state.myPostsEndReached else state.endReached
    val activeError = if (isMyPosts) state.myPostsError else state.error
    val activeLoadMoreError = if (isMyPosts) state.myPostsLoadMoreError else state.loadMoreError

    val showTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    val nestedScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -12f && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 60)) {
                    onBottomBarVisibilityChange(false)
                } else if (dy > 12f) {
                    onBottomBarVisibilityChange(true)
                }
                return Offset.Zero
            }
        }
    }

    BackHandler(enabled = showGroupDropdown) {
        showGroupDropdown = false
    }

    LaunchedEffect(Unit) {
        viewModel.start()
    }

    LaunchedEffect(activeFilter) {
        if (activeFilter == FeedGroupFilter.MyPosts) {
            viewModel.ensureMyPostsLoaded()
        }
    }

    LaunchedEffect(scrollToTopToken) {
        if (scrollToTopToken > 0) {
            listState.animateScrollToItem(0)
            onBottomBarVisibilityChange(true)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 20 }
            .distinctUntilChanged()
            .filter { it }
            .collect { onBottomBarVisibilityChange(true) }
    }

    LaunchedEffect(activeLoadMoreError) {
        activeLoadMoreError?.let(onSnackbar)
    }

    LaunchedEffect(state.refreshCount) {
        if (state.refreshCount > 0) {
            listState.scrollToItem(0)
            onBottomBarVisibilityChange(true)
        }
    }

    var showRefreshNotice by remember { mutableStateOf(false) }
    var refreshNoticeText by remember { mutableStateOf("") }
    var refreshNoticeToken by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(state.newPostNotice) {
        val notice = state.newPostNotice ?: return@LaunchedEffect
        refreshNoticeText = notice
        showRefreshNotice = true
        refreshNoticeToken += 1
        onRefreshSound()
        viewModel.consumeNewPostNotice()
    }
    LaunchedEffect(refreshNoticeToken) {
        if (refreshNoticeToken > 0 && showRefreshNotice) {
            kotlinx.coroutines.delay(1000)
            showRefreshNotice = false
        }
    }

    LaunchedEffect(listState, visiblePosts.size, activeEndReached, activeLoadingMore, isMyPosts) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .filter { index -> index >= visiblePosts.size - 3 && visiblePosts.isNotEmpty() }
            .collect {
                if (!activeEndReached && !activeLoadingMore) {
                    if (isMyPosts) viewModel.loadMoreMyPosts() else viewModel.loadMore()
                }
            }
    }

    // Predictive prefetch: warm up avatars and thumbnails for the next 3 upcoming posts.
    val prefetchContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(listState, visiblePosts) {
        val loader = coil3.SingletonImageLoader.get(prefetchContext)
        val prefetched = HashSet<String>(64)
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .distinctUntilChanged()
            .collect { lastVisible ->
                if (lastVisible < 0 || visiblePosts.isEmpty()) return@collect
                val start = (lastVisible + 1).coerceAtMost(visiblePosts.size)
                val end = (lastVisible + 4).coerceAtMost(visiblePosts.size)
                for (i in start until end) {
                    val post = visiblePosts[i]
                    val urls = buildList {
                        if (post.user.avatarUrl.isNotBlank()) add(post.user.avatarUrl)
                        post.images.take(4).forEach { img ->
                            val url = img.thumbnailUrl.ifBlank { img.viewerUrl }
                            if (url.isNotBlank()) add(url)
                        }
                        post.video?.coverUrl?.takeIf { it.isNotBlank() }?.let(::add)
                    }
                    urls.forEach { url ->
                        if (prefetched.add(url)) {
                            loader.enqueue(
                                coil3.request.ImageRequest.Builder(prefetchContext)
                                    .data(url)
                                    .build()
                            )
                        }
                    }
                }
            }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppTheme.colors.chrome)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconAction(
                        icon = Icons.Outlined.Menu,
                        contentDescription = "打开菜单",
                        onClick = {
                            showGroupDropdown = false
                            onOpenDrawer()
                        },
                        tint = AppTheme.colors.text
                    )
                    if (hasUpdate) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 7.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(AppTheme.colors.danger)
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showGroupDropdown = !showGroupDropdown }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = activeFilter.label,
                        color = AppTheme.colors.text,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(5.dp))
                    val triColor = AppTheme.colors.textDim
                    Canvas(
                        modifier = Modifier
                            .padding(bottom = 3.dp)
                            .size(7.dp)
                    ) {
                        val path = Path().apply {
                            moveTo(size.width, 0f)
                            lineTo(size.width, size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path = path, color = triColor)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconAction(
                    icon = Icons.Outlined.Search,
                    contentDescription = "搜索微博",
                    onClick = {
                        showGroupDropdown = false
                        onOpenSearch()
                    },
                    tint = AppTheme.colors.text
                )
            }
            Hairline()

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    activeInitialLoading && visiblePosts.isEmpty() -> {
                        SkeletonFeed()
                    }

                    state.authExpired && visiblePosts.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Outlined.Lock,
                            title = "登录已过期",
                            body = activeError ?: "微博会话已失效，重新登录后即可继续查看关注时间线。",
                            actionLabel = "重新登录",
                            onAction = onLoginExpired
                        )
                    }

                    activeError != null && visiblePosts.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Outlined.CloudOff,
                            title = "暂时无法加载",
                            body = activeError.orEmpty(),
                            actionLabel = "重试",
                            onAction = {
                                if (isMyPosts) viewModel.refreshMyPosts() else viewModel.refresh()
                            }
                        )
                    }

                    visiblePosts.isEmpty() -> {
                        EmptyState(
                            icon = Icons.Outlined.Forum,
                            title = when (activeFilter) {
                                FeedGroupFilter.All -> "时间线还没有内容"
                                FeedGroupFilter.MyPosts -> "还没有发过微博"
                                else -> "当前分组暂无内容"
                            },
                            body = when (activeFilter) {
                                FeedGroupFilter.All -> "关注一些账号后，这里会按发布时间展示最新微博。"
                                FeedGroupFilter.MyPosts -> "点击右下角发布你的第一条微博，或下拉刷新看看。"
                                else -> "可以切换到「全部微博」或下拉加载更多。"
                            },
                            actionLabel = if (activeFilter == FeedGroupFilter.All || isMyPosts) "刷新" else "查看全部微博",
                            onAction = {
                                when {
                                    isMyPosts -> viewModel.refreshMyPosts()
                                    activeFilter == FeedGroupFilter.All -> viewModel.refresh()
                                    else -> activeFilter = FeedGroupFilter.All
                                }
                            }
                        )
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .nestedScroll(nestedScrollConnection)
                        ) {
                            PullToRefreshBox(
                                isRefreshing = activeRefreshing,
                                onRefresh = {
                                    if (isMyPosts) viewModel.refreshMyPosts() else viewModel.refresh()
                                },
                                modifier = Modifier.fillMaxSize()
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 12.dp,
                                        end = 12.dp,
                                        top = 10.dp,
                                        bottom = 96.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (state.authExpired) {
                                        item(key = "expired", contentType = "banner") {
                                            SessionExpiredBanner(
                                                message = activeError ?: "登录已过期，请重新登录",
                                                onRelogin = onLoginExpired
                                            )
                                        }
                                    }
                                    items(
                                        items = visiblePosts,
                                        key = { "${activeFilter.name}-${it.id.ifBlank { it.bid }}" },
                                        contentType = { "post" }
                                    ) { post ->
                                        PostCard(
                                            post = post,
                                            onOpenImages = onOpenImages,
                                            onSaveImages = onSaveImages,
                                            onSnackbar = onSnackbar,
                                            onOpenComments = onOpenComments,
                                            onOpenReposts = onOpenReposts,
                                            onOpenVideo = onOpenVideo,
                                            onOpenUser = onOpenUser,
                                            onOpenOriginal = onOpenComments,
                                            currentUid = currentUid,
                                            onManagePost = onManagePost
                                        )
                                    }
                                    item(key = "footer", contentType = "footer") {
                                        FeedFooter(
                                            loadingMore = activeLoadingMore,
                                            loadMoreError = activeLoadMoreError,
                                            endReached = activeEndReached,
                                            onRetry = {
                                                if (isMyPosts) viewModel.loadMoreMyPosts() else viewModel.loadMore()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showRefreshNotice && refreshNoticeText.isNotEmpty() && !showGroupDropdown,
                    enter = expandVertically(
                        expandFrom = Alignment.Top,
                        clip = true,
                        animationSpec = androidx.compose.animation.core.tween(
                            durationMillis = 300,
                            easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                        )
                    ),
                    exit = shrinkVertically(
                        shrinkTowards = Alignment.Top,
                        clip = true,
                        animationSpec = androidx.compose.animation.core.tween(
                            durationMillis = 200,
                            easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 1f, 1f)
                        )
                    ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(AppTheme.colors.accent.copy(alpha = 0.88f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = refreshNoticeText,
                            color = AppTheme.colors.onAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showGroupDropdown,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { showGroupDropdown = false }
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showGroupDropdown,
                    enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                ) {
                    val dropdownShape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(10.dp, dropdownShape)
                            .clip(dropdownShape)
                            .background(AppTheme.colors.glassSurface)
                            .border(1.dp, AppTheme.colors.glassBorder, dropdownShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "默认分组",
                            color = AppTheme.colors.textDim,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FeedGroupFilter.entries.forEach { filter ->
                                FeedGroupPill(
                                    label = filter.label,
                                    selected = activeFilter == filter,
                                    onClick = {
                                        activeFilter = filter
                                        showGroupDropdown = false
                                        scope.launch { listState.scrollToItem(0) }
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 76.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedVisibility(
                visible = showTop && bottomBarVisible,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(AppTheme.colors.glassSurface)
                        .border(1.dp, AppTheme.colors.glassBorder, CircleShape)
                        .clickable {
                            scope.launch {
                                listState.animateScrollToItem(0)
                                onBottomBarVisibilityChange(true)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.KeyboardArrowUp,
                        contentDescription = "回到顶部",
                        tint = AppTheme.colors.textDim,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = bottomBarVisible,
                enter = fadeIn() + scaleIn(initialScale = 0.85f),
                exit = fadeOut() + scaleOut(targetScale = 0.85f)
            ) {
                FloatingActionButton(
                    onClick = onCompose,
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 3.dp,
                        pressedElevation = 6.dp
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "发布微博",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionExpiredBanner(message: String, onRelogin: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(colors.dangerSoft)
            .border(1.dp, colors.danger.copy(alpha = 0.35f), RoundedCornerShape(11.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Lock,
            contentDescription = null,
            tint = colors.danger,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = message,
            color = colors.danger,
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "重新登录",
            color = colors.text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onRelogin)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun FeedFooter(
    loadingMore: Boolean,
    loadMoreError: String?,
    endReached: Boolean,
    onRetry: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            loadingMore -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        color = colors.textFaint,
                        strokeWidth = 1.4.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    MonoLabel("LOADING OLDER POSTS", size = 8.5)
                }
            }

            loadMoreError != null -> {
                Text(
                    text = loadMoreError,
                    color = colors.textFaint,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "重试",
                    color = colors.textDim,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            endReached -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .height(1.dp)
                            .width(28.dp)
                            .background(colors.borderSoft)
                    )
                    Spacer(Modifier.width(9.dp))
                    MonoLabel("END OF TIMELINE", size = 8.5)
                    Spacer(Modifier.width(9.dp))
                    Box(
                        Modifier
                            .height(1.dp)
                            .width(28.dp)
                            .background(colors.borderSoft)
                    )
                }
            }

            else -> {
                MonoLabel("SCROLL TO LOAD OLDER", size = 8.5)
            }
        }
    }
}

@Composable
private fun SkeletonFeed() {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(4) { index ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .appPanel()
                    .padding(15.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(39.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceAlt)
                    )
                    Spacer(Modifier.width(11.dp))
                    Column {
                        Box(
                            Modifier
                                .width((92 + index * 18).dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.surfaceAlt)
                        )
                        Spacer(Modifier.height(7.dp))
                        Box(
                            Modifier
                                .width(68.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(colors.borderSoft)
                        )
                    }
                }
                Spacer(Modifier.height(15.dp))
                repeat(if (index % 2 == 0) 3 else 2) { line ->
                    Box(
                        Modifier
                            .fillMaxWidth(if (line == 2) 0.62f else 1f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.borderSoft)
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (index % 2 == 0) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) {
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(96.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(colors.surfaceAlt)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(13.dp))
                Hairline()
            }
        }
    }
}

@Composable
private fun FeedGroupPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(colors.surface)
            .then(
                if (selected) {
                    Modifier.border(1.dp, colors.accent, shape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) colors.accent else colors.text,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

