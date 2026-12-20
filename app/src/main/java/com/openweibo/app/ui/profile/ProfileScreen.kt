package com.openweibo.app.ui.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.openweibo.app.data.ProfileExtraInfo
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.VideoPreview
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.data.WeiboPost
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.components.Avatar
import com.openweibo.app.ui.components.EmptyState
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.OutlineButton
import com.openweibo.app.ui.components.PlayRefreshSoundOnComplete
import com.openweibo.app.ui.components.appPanel
import com.openweibo.app.ui.feed.PostCard
import com.openweibo.app.ui.theme.AppTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

private enum class ProfileTab {
    About,
    Posts,
    Photos,
    Featured,
    Videos
}

private enum class ProfilePostFilter(val label: String) {
    All("全部"),
    Original("原创"),
    WithImages("图片"),
    WithVideo("视频")
}

private val COVER_HEIGHT = 152.dp
private val PROFILE_AVATAR_SIZE = 84.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ProfileScreen(
    initialUser: WeiboUser,
    viewModel: ProfileViewModel,
    onClose: () -> Unit,
    onOpenImages: (String, List<WeiboImage>, Int, String) -> Unit,
    onSaveImages: (String, List<WeiboImage>) -> Unit,
    onOpenComments: (WeiboPost) -> Unit,
    onOpenReposts: (WeiboPost) -> Unit,
    onOpenVideo: (VideoPreview, String) -> Unit,
    onOpenUser: (WeiboUser) -> Unit,
    currentUid: String,
    onManagePost: (WeiboPost) -> Unit,
    onSendMessage: (WeiboUser) -> Unit,
    onOpenFollowers: (WeiboUser) -> Unit = {},
    onOpenFollowing: (WeiboUser) -> Unit = {},
    onSnackbar: (String) -> Unit,
    onLoginExpired: () -> Unit,
    hideHeaderAvatar: Boolean = false,
    onAvatarBoundsChanged: (Rect) -> Unit = {}
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val user = state.user ?: initialUser
    val listState = rememberLazyListState()
    var selectedTab by rememberSaveable { mutableStateOf(ProfileTab.Posts) }
    var postFilter by rememberSaveable { mutableStateOf(ProfilePostFilter.All) }
    var infoExpanded by rememberSaveable { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showFilterMenu by remember { mutableStateOf(false) }

    val filteredPosts = remember(state.posts, selectedTab, postFilter) {
        when (selectedTab) {
            ProfileTab.Posts -> when (postFilter) {
                ProfilePostFilter.All -> state.posts
                ProfilePostFilter.Original -> state.posts.filter { it.retweet == null }
                ProfilePostFilter.WithImages -> state.posts.filter { it.allImages.isNotEmpty() }
                ProfilePostFilter.WithVideo -> state.posts.filter {
                    it.video != null || it.retweet?.video != null
                }
            }
            ProfileTab.Featured -> state.posts
                .filter { it.retweet == null }
                .ifEmpty { state.posts }
            ProfileTab.Videos -> state.posts.filter {
                it.video != null || it.retweet?.video != null
            }
            else -> emptyList()
        }
    }

    val photoRows = remember(state.posts) {
        state.posts.flatMap { post ->
            post.allImages.mapIndexed { idx, img -> Triple(post, img, idx) }
        }.chunked(3)
    }

    val density = LocalDensity.current
    val opaqueThresholdPx = remember(density) {
        with(density) { (COVER_HEIGHT - 24.dp).roundToPx() }
    }
    val topBarOpaque by remember(opaqueThresholdPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > opaqueThresholdPx
        }
    }

    LaunchedEffect(Unit) {
        viewModel.start()
    }
    LaunchedEffect(state.authExpired) {
        if (state.authExpired) onLoginExpired()
    }
    LaunchedEffect(state.loadMoreError) {
        state.loadMoreError?.let(onSnackbar)
    }
    LaunchedEffect(state.error) {
        if (state.posts.isNotEmpty()) {
            state.error?.let(onSnackbar)
        }
    }
    LaunchedEffect(state.followMessage) {
        state.followMessage?.let { message ->
            onSnackbar(message)
            viewModel.consumeFollowMessage()
        }
    }
    LaunchedEffect(listState, state.posts.size, state.endReached, state.loadingMore, selectedTab) {
        if (selectedTab == ProfileTab.About) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                if (state.posts.isNotEmpty() &&
                    !state.endReached &&
                    !state.loadingMore &&
                    !state.refreshing
                ) {
                    viewModel.loadMore()
                }
            }
    }

    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        PlayRefreshSoundOnComplete(isRefreshing = state.refreshing)
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                item(key = "profile-banner-header", contentType = "header") {
                    ProfileHeroHeader(
                        user = user,
                        extraInfo = state.extraInfo,
                        state = state,
                        infoExpanded = infoExpanded,
                        hideHeaderAvatar = hideHeaderAvatar,
                        onToggleInfoExpanded = { infoExpanded = !infoExpanded },
                        onAvatarBoundsChanged = onAvatarBoundsChanged,
                        onAvatarClick = {
                            if (user.avatarUrl.isNotBlank()) {
                                onOpenImages(
                                    "avatar-${user.id}",
                                    listOf(
                                        WeiboImage(
                                            thumbnailUrl = user.avatarUrl,
                                            originalUrl = user.avatarUrl
                                        )
                                    ),
                                    0,
                                    user.screenName
                                )
                            }
                        },
                        onToggleFollow = { viewModel.toggleFollow() },
                        onSendMessage = { onSendMessage(user) },
                        onOpenFollowers = { onOpenFollowers(user) },
                        onOpenFollowing = { onOpenFollowing(user) },
                        onOpenMoreInfo = { selectedTab = ProfileTab.About }
                    )
                }

                stickyHeader(key = "profile-tabs", contentType = "tabs") {
                    ProfileTabBar(
                        selected = selectedTab,
                        statusesCount = user.statusesCount,
                        onSelect = { selectedTab = it }
                    )
                }

                when (selectedTab) {
                    ProfileTab.About -> {
                        item(key = "profile-about", contentType = "about") {
                            ProfileAboutSection(
                                user = user,
                                extraInfo = state.extraInfo,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }

                    ProfileTab.Photos -> {
                        if (state.initialLoading && state.posts.isEmpty()) {
                            item(key = "photos-loading") {
                                ProfileLoading("正在加载相册…", modifier = Modifier.padding(14.dp))
                            }
                        } else if (photoRows.isEmpty()) {
                            item(key = "photos-empty") {
                                Box(modifier = Modifier.padding(14.dp)) {
                                    EmptyState(
                                        icon = Icons.Outlined.PhotoLibrary,
                                        title = "暂无相册图片",
                                        body = if (state.endReached) {
                                            "已加载的微博中没有公开图片。"
                                        } else {
                                            "继续加载更多微博以浏览图片。"
                                        }
                                    )
                                }
                            }
                        } else {
                            items(
                                count = photoRows.size,
                                key = { idx -> "photo-row-$idx" },
                                contentType = { "photo-row" }
                            ) { rowIndex ->
                                val row = photoRows[rowIndex]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 12.dp,
                                            end = 12.dp,
                                            top = if (rowIndex == 0) 12.dp else 4.dp
                                        ),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    row.forEach { (post, image, idx) ->
                                        AsyncImage(
                                            model = image.thumbnailUrl.ifBlank { image.originalUrl },
                                            contentDescription = "相册图片",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(colors.surfaceAlt)
                                                .clickable {
                                                    onOpenImages(
                                                        post.id,
                                                        post.allImages,
                                                        idx,
                                                        post.user.screenName
                                                    )
                                                }
                                        )
                                    }
                                    repeat(3 - row.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    ProfileTab.Posts, ProfileTab.Featured, ProfileTab.Videos -> {
                        if (selectedTab == ProfileTab.Posts) {
                            item(key = "profile-filter-bar", contentType = "filter") {
                                ProfilePostFilterBar(
                                    filter = postFilter,
                                    onSelectFilter = { postFilter = it }
                                )
                            }
                        } else {
                            item(key = "tab-top-spacer") {
                                Spacer(Modifier.height(10.dp))
                            }
                        }

                        when {
                            state.initialLoading && state.posts.isEmpty() -> {
                                item(key = "profile-loading") {
                                    ProfileLoading(
                                        label = "正在加载主页微博…",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            state.error != null && state.posts.isEmpty() -> {
                                item(key = "profile-error") {
                                    Box(modifier = Modifier.padding(14.dp)) {
                                        EmptyState(
                                            icon = Icons.Outlined.CloudOff,
                                            title = "暂时无法加载主页",
                                            body = state.error.orEmpty(),
                                            actionLabel = "重试",
                                            onAction = { viewModel.refresh() }
                                        )
                                    }
                                }
                            }

                            filteredPosts.isEmpty() -> {
                                item(key = "profile-empty") {
                                    Box(modifier = Modifier.padding(14.dp)) {
                                        EmptyState(
                                            icon = if (selectedTab == ProfileTab.Videos) {
                                                Icons.Outlined.Videocam
                                            } else {
                                                Icons.Outlined.PersonOutline
                                            },
                                            title = when (selectedTab) {
                                                ProfileTab.Videos -> "暂无视频微博"
                                                ProfileTab.Featured -> "暂无精选微博"
                                                else -> if (postFilter != ProfilePostFilter.All) {
                                                    "当前筛选下暂无微博"
                                                } else {
                                                    "没有可见微博"
                                                }
                                            },
                                            body = if (selectedTab == ProfileTab.Posts && postFilter != ProfilePostFilter.All) {
                                                "可切换到「全部」或继续加载更多微博。"
                                            } else {
                                                "这个账号还没有公开内容，或者仅对部分人可见。"
                                            }
                                        )
                                    }
                                }
                            }

                            else -> {
                                items(
                                    items = filteredPosts,
                                    key = { "${selectedTab.name}-${it.id.ifBlank { it.bid }}" },
                                    contentType = { "post" }
                                ) { post ->
                                    Box(
                                        modifier = Modifier.padding(
                                            horizontal = 12.dp,
                                            vertical = 5.dp
                                        )
                                    ) {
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
                                }
                            }
                        }
                    }
                }

                if (selectedTab != ProfileTab.About && state.posts.isNotEmpty()) {
                    item(key = "profile-footer", contentType = "footer") {
                        ProfileFooter(
                            state = state,
                            onRetry = { viewModel.loadMore() }
                        )
                    }
                }
            }
        }

        // Collapsing overlay top bar (transparent over banner -> solid surface when scrolled)
        ProfileOverlayTopBar(
            user = user,
            opaque = topBarOpaque,
            showMoreMenu = showMoreMenu,
            onShowMoreMenu = { showMoreMenu = it },
            onClose = onClose,
            onRefresh = {
                showMoreMenu = false
                viewModel.refresh()
            },
            onCopyLink = {
                showMoreMenu = false
                val url = "https://weibo.com/u/${user.id}"
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("用户主页", url))
                onSnackbar("已复制主页链接")
            },
            onOpenInBrowser = {
                showMoreMenu = false
                val url = "https://weibo.com/u/${user.id}"
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.onFailure {
                    onSnackbar("无法打开浏览器")
                }
            }
        )

        // Bottom-right filter FAB on the Posts tab (matching reference screenshot)
        if (selectedTab == ProfileTab.Posts) {
            val scheme = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 22.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .shadow(elevation = 6.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(
                            if (colors.isDark) scheme.primaryContainer else colors.accent.copy(alpha = 0.82f)
                        )
                        .clickable { showFilterMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "筛选微博",
                        tint = if (colors.isDark) scheme.onPrimaryContainer else Color.White,
                        modifier = Modifier.size(23.dp)
                    )
                }
                DropdownMenu(
                    expanded = showFilterMenu,
                    onDismissRequest = { showFilterMenu = false },
                    containerColor = colors.surface
                ) {
                    ProfilePostFilter.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (option == postFilter) "✓ ${option.label}" else option.label,
                                    color = if (option == postFilter) colors.accent else colors.text,
                                    fontWeight = if (option == postFilter) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 14.sp
                                )
                            },
                            onClick = {
                                postFilter = option
                                showFilterMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileOverlayTopBar(
    user: WeiboUser,
    opaque: Boolean,
    showMoreMenu: Boolean,
    onShowMoreMenu: (Boolean) -> Unit,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onCopyLink: () -> Unit,
    onOpenInBrowser: () -> Unit
) {
    val colors = AppTheme.colors
    val barBg by animateColorAsState(
        targetValue = if (opaque) colors.surface else Color.Transparent,
        animationSpec = tween(180),
        label = "profileTopBarBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (opaque) colors.text else Color.White,
        animationSpec = tween(180),
        label = "profileTopBarIcon"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(barBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(52.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = iconTint,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            AnimatedVisibility(
                visible = opaque,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(
                        url = user.avatarUrl,
                        name = user.screenName,
                        size = 26.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = user.screenName,
                        color = colors.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!opaque) {
                Spacer(Modifier.weight(1f))
            }
            Box {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable { onShowMoreMenu(true) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "更多",
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { onShowMoreMenu(false) },
                    containerColor = colors.surface
                ) {
                    DropdownMenuItem(
                        text = { Text("刷新主页", color = colors.text, fontSize = 14.sp) },
                        onClick = onRefresh
                    )
                    if (user.id.isNotBlank()) {
                        DropdownMenuItem(
                            text = { Text("复制主页链接", color = colors.text, fontSize = 14.sp) },
                            onClick = onCopyLink
                        )
                        DropdownMenuItem(
                            text = { Text("在浏览器打开", color = colors.text, fontSize = 14.sp) },
                            onClick = onOpenInBrowser
                        )
                    }
                }
            }
        }
        if (opaque) {
            Hairline(color = colors.borderSoft)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeroHeader(
    user: WeiboUser,
    extraInfo: ProfileExtraInfo,
    state: ProfileUiState,
    infoExpanded: Boolean,
    hideHeaderAvatar: Boolean,
    onToggleInfoExpanded: () -> Unit,
    onAvatarBoundsChanged: (Rect) -> Unit,
    onAvatarClick: () -> Unit,
    onToggleFollow: () -> Unit,
    onSendMessage: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit,
    onOpenMoreInfo: () -> Unit
) {
    val colors = AppTheme.colors
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val statusBarHeight = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val bannerTotalHeight = statusBarHeight + COVER_HEIGHT

    val ipLocation = extraInfo.ipLocation.ifBlank { user.ipLocation }
    val birthday = extraInfo.birthday.ifBlank { user.birthday }
    val location = extraInfo.location.ifBlank { user.location }
    val tagList = remember(extraInfo.labels, extraInfo.sunshineCredit) {
        buildList {
            addAll(extraInfo.labels)
            if (extraInfo.sunshineCredit.isNotBlank()) {
                add("阳光信用 ${extraInfo.sunshineCredit}")
            }
        }.distinct()
    }
    val hasExpandableDetails = tagList.isNotEmpty() ||
        user.verifiedReason.isNotBlank() ||
        ipLocation.isNotBlank() ||
        birthday.isNotBlank() ||
        location.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        // 1. Edge-to-edge Cover Banner + Overlapping Avatar + Action Buttons
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bannerTotalHeight)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    scheme.primaryContainer,
                                    scheme.secondaryContainer,
                                    scheme.primary.copy(alpha = 0.55f)
                                )
                            )
                        )
                ) {
                    if (user.coverImageUrl.isNotBlank()) {
                        AsyncImage(
                            model = user.coverImageUrl,
                            contentDescription = "${user.screenName} 的主页封面",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // Top gradient scrim for status bar & back/more icons legibility
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(statusBarHeight + 68.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.36f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                // Action Buttons row below cover banner (Message circle + Follow pill)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 16.dp)
                ) {
                    if (!state.isSelf && user.id.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileMessageIconButton(onClick = onSendMessage)
                            ProfileFollowPillButton(
                                following = user.following,
                                mutual = user.isMutual,
                                busy = state.followBusy,
                                onToggleFollow = onToggleFollow,
                                onSendMessage = onSendMessage
                            )
                        }
                    }
                }
            }

            // Overlapping Avatar straddling the bottom-left edge of the cover banner
            Box(
                modifier = Modifier
                    .padding(start = 16.dp, top = bannerTotalHeight - PROFILE_AVATAR_SIZE / 2)
                    .size(PROFILE_AVATAR_SIZE)
                    .onGloballyPositioned { coords ->
                        onAvatarBoundsChanged(coords.boundsInRoot())
                    }
                    .alpha(if (hideHeaderAvatar) 0f else 1f)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(4.dp, colors.surface, CircleShape)
                    .clickable(onClick = onAvatarClick)
                    .padding(4.dp)
            ) {
                Avatar(
                    url = user.avatarUrl,
                    name = user.screenName,
                    size = PROFILE_AVATAR_SIZE - 8.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 3. Name, Verified V badge, Stats, Bio, Expandable Chips & Metadata
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.screenName,
                    color = colors.text,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.verified) {
                    Spacer(Modifier.width(7.dp))
                    WeiboVerifiedVBadge(verifiedType = user.verifiedType)
                }
            }

            Spacer(Modifier.height(9.dp))

            // Inline stats: 关注 1162 | 粉丝 1015万
            Row(verticalAlignment = Alignment.CenterVertically) {
                InlineProfileStat(
                    label = "关注",
                    value = TimeUtils.formatCount(user.followingCount),
                    onClick = if (user.id.isNotBlank()) onOpenFollowing else null
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(12.dp)
                        .background(colors.border)
                )
                Spacer(Modifier.width(12.dp))
                InlineProfileStat(
                    label = "粉丝",
                    value = TimeUtils.formatCount(user.followersCount),
                    onClick = if (user.id.isNotBlank()) onOpenFollowers else null
                )
            }

            if (user.description.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = user.description,
                    color = colors.textDim,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }

            if (hasExpandableDetails) {
                val metaRows = remember(user.verifiedReason, ipLocation, birthday, location) {
                    buildList {
                        if (user.verifiedReason.isNotBlank()) {
                            add(Icons.Outlined.VerifiedUser to user.verifiedReason)
                        }
                        if (ipLocation.isNotBlank()) {
                            add(Icons.Outlined.Public to "IP属地：$ipLocation")
                        }
                        if (birthday.isNotBlank()) {
                            add(Icons.Outlined.CalendarToday to birthday)
                        }
                        if (location.isNotBlank() && location != ipLocation) {
                            add(Icons.Outlined.LocationOn to location)
                        }
                    }
                }

                Spacer(Modifier.height(11.dp))

                // Summary row + collapse/expand chevron on the right
                // Default collapsed state shows upward arrow; expanded state shows downward arrow.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    if (tagList.isNotEmpty()) {
                        val visibleTags = if (infoExpanded) tagList else tagList.take(2)
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visibleTags.forEachIndexed { idx, tag ->
                                ProfileTagChip(text = tag, styleIndex = idx)
                            }
                        }
                    } else if (metaRows.isNotEmpty()) {
                        Box(modifier = Modifier.weight(1f)) {
                            ProfileMetaRow(
                                icon = metaRows.first().first,
                                text = metaRows.first().second
                            )
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleInfoExpanded),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (infoExpanded) {
                                Icons.Outlined.KeyboardArrowDown
                            } else {
                                Icons.Outlined.KeyboardArrowUp
                            },
                            contentDescription = if (infoExpanded) "收起资料" else "展开资料",
                            tint = colors.textDim,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                val extraMetaRows = if (tagList.isNotEmpty()) metaRows else metaRows.drop(1)
                AnimatedVisibility(
                    visible = infoExpanded,
                    enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        extraMetaRows.forEach { (icon, text) ->
                            ProfileMetaRow(icon = icon, text = text)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenMoreInfo)
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "更多资料",
                                color = colors.textDim,
                                fontSize = 13.5.sp
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.textFaint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeiboVerifiedVBadge(verifiedType: Int) {
    val isBlueV = verifiedType in 1..7
    val bgColor = if (isBlueV) Color(0xFF2B87F0) else Color(0xFFE65C1C)
    val ringColor = if (isBlueV) Color(0xFF8CC4FF) else Color(0xFFF7C948)
    Box(
        modifier = Modifier
            .size(19.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.5.dp, ringColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "V",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 11.sp
        )
    }
}

@Composable
private fun ProfileMessageIconButton(onClick: () -> Unit) {
    val colors = AppTheme.colors
    val scheme = MaterialTheme.colorScheme
    val bgColor = if (colors.isDark) scheme.primaryContainer else colors.accent.copy(alpha = 0.72f)
    val iconColor = if (colors.isDark) scheme.onPrimaryContainer else Color.White
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.MailOutline,
            contentDescription = "发私信",
            tint = iconColor,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun ProfileFollowPillButton(
    following: Boolean,
    mutual: Boolean,
    busy: Boolean,
    onToggleFollow: () -> Unit,
    onSendMessage: () -> Unit
) {
    val colors = AppTheme.colors
    val scheme = MaterialTheme.colorScheme
    var showMenu by remember { mutableStateOf(false) }
    val bgColor = when {
        following && colors.isDark -> scheme.primaryContainer
        following -> colors.accent.copy(alpha = 0.72f)
        else -> colors.accent
    }
    val contentColor = when {
        following && colors.isDark -> scheme.onPrimaryContainer
        else -> Color.White
    }

    Box {
        Row(
            modifier = Modifier
                .height(38.dp)
                .clip(CircleShape)
                .background(bgColor)
                .clickable(enabled = !busy) {
                    if (following) showMenu = true else onToggleFollow()
                }
                .padding(horizontal = if (following) 14.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = contentColor,
                    strokeWidth = 1.6.dp
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (following) "处理中" else "关注中",
                    color = contentColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
            } else if (following) {
                Text(
                    text = if (mutual) "互相关注" else "已关注",
                    color = contentColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(14.dp)
                        .background(contentColor.copy(alpha = 0.35f))
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "关注选项",
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "关注",
                    color = contentColor,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            containerColor = colors.surface
        ) {
            DropdownMenuItem(
                text = { Text("发送私信", color = colors.text, fontSize = 14.sp) },
                onClick = {
                    showMenu = false
                    onSendMessage()
                }
            )
            DropdownMenuItem(
                text = { Text("取消关注", color = colors.danger, fontSize = 14.sp) },
                onClick = {
                    showMenu = false
                    onToggleFollow()
                }
            )
        }
    }
}

@Composable
private fun InlineProfileStat(
    label: String,
    value: String,
    onClick: (() -> Unit)?
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colors.textFaint,
            fontSize = 14.sp
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = value,
            color = colors.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ProfileTagChip(text: String, styleIndex: Int) {
    val colors = AppTheme.colors
    val (bg, fg) = when (styleIndex % 3) {
        0 -> if (colors.isDark) {
            Color(0xFF252D3D) to Color(0xFFA8C2EA)
        } else {
            Color(0xFFEEF2F8) to Color(0xFF49648F)
        }
        1 -> if (colors.isDark) {
            Color(0xFF3A2A20) to Color(0xFFF2B386)
        } else {
            Color(0xFFFDF1EA) to Color(0xFFC26A2D)
        }
        else -> colors.surfaceAlt to colors.textDim
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileMetaRow(icon: ImageVector, text: String) {
    val colors = AppTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = colors.textDim,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        )
    }
}

@Composable
private fun ProfileTabBar(
    selected: ProfileTab,
    statusesCount: Long,
    onSelect: (ProfileTab) -> Unit
) {
    val colors = AppTheme.colors
    val tabs = remember(statusesCount) {
        listOf(
            ProfileTab.About to "关于",
            ProfileTab.Posts to if (statusesCount > 0L) "微博(${TimeUtils.formatCount(statusesCount)})" else "微博",
            ProfileTab.Photos to "相册",
            ProfileTab.Featured to "精选",
            ProfileTab.Videos to "视频"
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (tab, label) ->
                val isSelected = tab == selected
                Column(
                    modifier = Modifier
                        .weight(if (tab == ProfileTab.Posts) 1.55f else 1f)
                        .clickable { onSelect(tab) }
                        .padding(top = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) colors.text else colors.textDim,
                        fontSize = 14.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(9.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) colors.accent else Color.Transparent)
                    )
                }
            }
        }
        Hairline(color = colors.borderSoft)
    }
}

@Composable
private fun ProfilePostFilterBar(
    filter: ProfilePostFilter,
    onSelectFilter: (ProfilePostFilter) -> Unit
) {
    val colors = AppTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = filter.label,
                    color = colors.accent,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.width(5.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    contentDescription = "筛选微博",
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = colors.surface
            ) {
                ProfilePostFilter.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                color = if (option == filter) colors.accent else colors.text,
                                fontWeight = if (option == filter) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        },
                        onClick = {
                            onSelectFilter(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileAboutSection(
    user: WeiboUser,
    extraInfo: ProfileExtraInfo,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val rows = remember(user, extraInfo) {
        buildList {
            add("昵称" to user.screenName)
            if (user.verifiedReason.isNotBlank()) add("认证信息" to user.verifiedReason)
            if (user.description.isNotBlank()) add("简介" to user.description)
            val ip = extraInfo.ipLocation.ifBlank { user.ipLocation }
            if (ip.isNotBlank()) add("IP属地" to ip)
            val genderRaw = extraInfo.gender.ifBlank { user.gender }
            val genderLabel = when (genderRaw.lowercase()) {
                "m" -> "男"
                "f" -> "女"
                else -> genderRaw
            }
            if (genderLabel.isNotBlank()) add("性别" to genderLabel)
            val birthday = extraInfo.birthday.ifBlank { user.birthday }
            if (birthday.isNotBlank()) add("生日" to birthday)
            val location = extraInfo.location.ifBlank { user.location }
            if (location.isNotBlank()) add("所在地" to location)
            if (extraInfo.sunshineCredit.isNotBlank()) add("阳光信用" to extraInfo.sunshineCredit)
            if (extraInfo.createdAt.isNotBlank()) add("注册时间" to extraInfo.createdAt)
            extraInfo.infoItems.forEach { (k, v) ->
                if (none { it.first == k }) add(k to v)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .appPanel()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = "基本资料",
            color = colors.text,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        rows.forEachIndexed { index, (label, value) ->
            if (index > 0) {
                Hairline(color = colors.borderSoft)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = label,
                    color = colors.textFaint,
                    fontSize = 13.5.sp,
                    modifier = Modifier.width(82.dp)
                )
                Text(
                    text = value,
                    color = colors.text,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProfileLoading(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .appPanel()
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            color = AppTheme.colors.textFaint,
            strokeWidth = 1.5.dp
        )
        Spacer(Modifier.width(9.dp))
        MonoLabel(label, size = 10)
    }
}

@Composable
private fun ProfileFooter(state: ProfileUiState, onRetry: () -> Unit) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            state.loadingMore -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        color = colors.textFaint,
                        strokeWidth = 1.4.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    MonoLabel("正在加载更多微博…", size = 10)
                }
            }

            state.loadMoreError != null -> {
                Text(
                    text = state.loadMoreError.orEmpty(),
                    color = colors.textFaint,
                    fontSize = 11.5.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "重试",
                    color = colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            state.endReached -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .height(1.dp)
                            .width(26.dp)
                            .background(colors.borderSoft)
                    )
                    Spacer(Modifier.width(9.dp))
                    MonoLabel("没有更多微博了", size = 10)
                    Spacer(Modifier.width(9.dp))
                    Box(
                        Modifier
                            .height(1.dp)
                            .width(26.dp)
                            .background(colors.borderSoft)
                    )
                }
            }

            else -> {
                OutlineButton(label = "加载更多微博", onClick = onRetry)
            }
        }
    }
}
