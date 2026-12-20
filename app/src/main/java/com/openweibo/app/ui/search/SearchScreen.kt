package com.openweibo.app.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.openweibo.app.data.VideoPreview
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.data.WeiboPost
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.components.EmptyState
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.appPanel
import com.openweibo.app.ui.feed.PostCard
import com.openweibo.app.ui.theme.AppTheme
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    query: String,
    viewModel: SearchViewModel,
    onClose: () -> Unit,
    onOpenHotTab: () -> Unit = {},
    onOpenImages: (String, List<WeiboImage>, Int, String) -> Unit,
    onSaveImages: (String, List<WeiboImage>) -> Unit,
    onOpenComments: (WeiboPost) -> Unit,
    onOpenReposts: (WeiboPost) -> Unit,
    onOpenVideo: (VideoPreview, String) -> Unit,
    onOpenUser: (WeiboUser) -> Unit,
    currentUid: String,
    onManagePost: (WeiboPost) -> Unit,
    onSnackbar: (String) -> Unit,
    onLoginExpired: () -> Unit
) {
    val colors = AppTheme.colors
    val state by viewModel.state.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val showTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 2 }
    }

    LaunchedEffect(Unit) {
        viewModel.start()
        if (query.isBlank()) {
            delay(80)
            runCatching { focusRequester.requestFocus() }
        }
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
    LaunchedEffect(listState, state.posts.size, state.endReached, state.loadingMore) {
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

    var draftQuery by remember(query) { mutableStateOf(query) }
    var showAllUsers by remember(state.query) { mutableStateOf(false) }

    BackHandler(enabled = showAllUsers) { showAllUsers = false }
    BackHandler(enabled = !showAllUsers, onBack = onClose)

    fun executeSearch(term: String) {
        val trimmed = term.trim()
        if (trimmed.isBlank()) return
        draftQuery = trimmed
        showAllUsers = false
        keyboardController?.hide()
        viewModel.submitQuery(trimmed)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (state.query.isBlank()) colors.surface else colors.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            ShareSearchTopBar(
                input = draftQuery,
                focusRequester = focusRequester,
                busy = state.initialLoading || state.refreshing,
                onInputChange = { next ->
                    draftQuery = next
                    if (next.isBlank() && state.query.isNotBlank()) {
                        viewModel.clearActiveQuery()
                    }
                },
                onClose = {
                    if (showAllUsers) showAllUsers = false else onClose()
                },
                onSubmit = { executeSearch(draftQuery) }
            )

            when {
                state.query.isBlank() && state.posts.isEmpty() -> {
                    ShareSearchLanding(
                        history = history,
                        hotTopics = state.hotTopics,
                        onSelectQuery = ::executeSearch,
                        onRemoveHistory = { viewModel.removeHistory(it) },
                        onOpenMoreHot = {
                            keyboardController?.hide()
                            onOpenHotTab()
                        }
                    )
                }

                state.initialLoading && state.posts.isEmpty() && state.users.isEmpty() -> {
                    SearchLoading()
                }

                state.authExpired && state.posts.isEmpty() && state.users.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Outlined.Lock,
                        title = "登录已过期",
                        body = state.error ?: "微博会话已失效，重新登录后即可继续搜索。",
                        actionLabel = "重新登录",
                        onAction = onLoginExpired
                    )
                }

                state.error != null && state.posts.isEmpty() && state.users.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Outlined.CloudOff,
                        title = "搜索暂时不可用",
                        body = state.error.orEmpty(),
                        actionLabel = "重试",
                        onAction = { viewModel.refresh() }
                    )
                }

                showAllUsers -> {
                    com.openweibo.app.ui.components.PlayRefreshSoundOnComplete(isRefreshing = state.refreshing)
                    PullToRefreshBox(
                        isRefreshing = state.refreshing,
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 10.dp,
                                bottom = 26.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "all-users-header") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "全部相关用户 (${state.users.size})",
                                        color = colors.textDim,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "返回综合结果",
                                        color = colors.accent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { showAllUsers = false }
                                            .padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            items(
                                items = state.users,
                                key = { "user-${it.id.ifBlank { it.screenName }}" }
                            ) { user ->
                                SearchUserRowCard(user = user, onClick = { onOpenUser(user) })
                            }
                        }
                    }
                }

                state.posts.isEmpty() && state.users.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Outlined.Search,
                        title = "没有找到相关微博",
                        body = "换个关键词，或者稍后刷新再试。",
                        actionLabel = "刷新",
                        onAction = { viewModel.refresh() }
                    )
                }

                else -> {
                    com.openweibo.app.ui.components.PlayRefreshSoundOnComplete(isRefreshing = state.refreshing)
                    PullToRefreshBox(
                        isRefreshing = state.refreshing,
                        onRefresh = { viewModel.refresh() },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 10.dp,
                                bottom = 26.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (state.users.isNotEmpty()) {
                                item(key = "search-users-preview", contentType = "users") {
                                    SearchRelatedUsersCard(
                                        users = state.users.take(3),
                                        totalCount = state.users.size,
                                        onOpenUser = onOpenUser,
                                        onViewAll = { showAllUsers = true }
                                    )
                                }
                            }
                            items(
                                items = state.posts,
                                key = { it.id.ifBlank { it.bid } },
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
                            if (state.posts.isNotEmpty()) {
                                item(key = "search-footer", contentType = "footer") {
                                    SearchFooter(
                                        state = state,
                                        onRetry = { viewModel.loadMore() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showTop,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 22.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceRaised)
                    .border(1.dp, colors.border, CircleShape)
                    .clickable {
                        scope.launch { listState.animateScrollToItem(0) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.KeyboardArrowUp,
                    contentDescription = "回到顶部",
                    tint = colors.textDim,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ShareSearchTopBar(
    input: String,
    focusRequester: FocusRequester,
    busy: Boolean,
    onInputChange: (String) -> Unit,
    onClose: () -> Unit,
    onSubmit: () -> Unit
) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceAlt)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.textDim,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (input.isEmpty()) {
                    Text(
                        text = "搜索用户和微博",
                        color = colors.textFaint,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = onInputChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.text,
                        fontFamily = FontFamily.Default,
                        fontSize = 15.sp,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
            }
            if (busy) {
                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = colors.accent,
                        strokeWidth = 1.8.dp
                    )
                }
            } else if (input.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable { onInputChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "清空",
                        tint = colors.textFaint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareSearchLanding(
    history: List<String>,
    hotTopics: List<String>,
    onSelectQuery: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onOpenMoreHot: () -> Unit
) {
    val colors = AppTheme.colors
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        if (history.isNotEmpty()) {
            items(
                items = history,
                key = { "history-$it" }
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectQuery(item) }
                        .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = colors.textFaint,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = item,
                        color = colors.text,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable { onRemoveHistory(item) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "删除历史记录",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item(key = "hot-header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceAlt)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "热门搜索",
                    color = colors.textDim,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenMoreHot)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "更多",
                        color = colors.accent,
                        fontSize = 13.5.sp
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        if (hotTopics.isNotEmpty()) {
            val rows = hotTopics.chunked(2)
            items(
                items = rows,
                key = { row -> "hot-row-${row.joinToString("|")}" }
            ) { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = pair[0],
                        color = colors.text,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onSelectQuery(pair[0]) }
                            .padding(vertical = 2.dp)
                    )
                    if (pair.size > 1) {
                        Text(
                            text = pair[1],
                            color = colors.text,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { onSelectQuery(pair[1]) }
                                .padding(vertical = 2.dp)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSummary(query: String, postCount: Int) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appPanel()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(colors.success)
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            MonoLabel("NATIVE SEARCH / 微博正文", size = 8)
            Spacer(Modifier.height(4.dp))
            Text(
                text = query,
                color = colors.text,
                fontFamily = FontFamily.Default,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        MonoLabel("$postCount 条", size = 8.5)
    }
}

@Composable
private fun SearchFooter(state: SearchUiState, onRetry: () -> Unit) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp),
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
                    MonoLabel("LOADING SEARCH RESULTS", size = 8.5)
                }
            }

            state.loadMoreError != null -> {
                Text(
                    text = state.loadMoreError.orEmpty(),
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

            state.endReached -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .height(1.dp)
                            .width(28.dp)
                            .background(colors.borderSoft)
                    )
                    Spacer(Modifier.width(9.dp))
                    MonoLabel("END OF SEARCH", size = 8.5)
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
                MonoLabel("SCROLL TO LOAD MORE", size = 8.5)
            }
        }
    }
}

@Composable
private fun SearchLoading() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .appPanel()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = AppTheme.colors.textFaint,
                strokeWidth = 1.5.dp
            )
            Spacer(Modifier.width(10.dp))
            MonoLabel("SEARCHING WEIBO", size = 9)
        }
    }
}

@Composable
private fun SearchRelatedUsersCard(
    users: List<WeiboUser>,
    totalCount: Int,
    onOpenUser: (WeiboUser) -> Unit,
    onViewAll: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .padding(vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "相关用户",
                color = colors.textDim,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (totalCount > users.size) {
                Text(
                    text = "查看全部 ($totalCount) >",
                    color = colors.accent,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onViewAll)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        users.forEachIndexed { index, user ->
            SearchUserItemContent(
                user = user,
                onClick = { onOpenUser(user) },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
            if (index < users.lastIndex) {
                Hairline(
                    modifier = Modifier.padding(start = 66.dp, end = 14.dp),
                    color = colors.borderSoft
                )
            }
        }
    }
}

@Composable
private fun SearchUserRowCard(
    user: WeiboUser,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    SearchUserItemContent(
        user = user,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    )
}

@Composable
private fun SearchUserItemContent(
    user: WeiboUser,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val avatarOrigin = com.openweibo.app.ui.components.LocalAvatarLaunchOrigin.current
    var avatarBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                avatarOrigin.record(user, avatarBounds)
                onClick()
            }
            .then(modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        com.openweibo.app.ui.components.Avatar(
            url = user.avatarUrl,
            name = user.screenName,
            size = 42.dp,
            modifier = Modifier.onGloballyPositioned { avatarBounds = it.boundsInRoot() }
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.screenName,
                    color = colors.text,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.verified) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Filled.CheckCircle,
                        contentDescription = "已认证",
                        tint = colors.highlight,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            val sub = user.verifiedReason.ifBlank { user.description }
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sub,
                    color = colors.textFaint,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (user.followersCount > 0L) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "粉丝 ${com.openweibo.app.data.TimeUtils.formatCount(user.followersCount)}",
                    color = colors.textFaint,
                    fontSize = 11.5.sp
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textFaint,
            modifier = Modifier.size(18.dp)
        )
    }
}
