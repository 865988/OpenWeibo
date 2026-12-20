package com.openweibo.app.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.VideoPreview
import com.openweibo.app.data.WeiboComment
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.data.WeiboLike
import com.openweibo.app.data.WeiboPost
import com.openweibo.app.data.WeiboRepost
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.components.Avatar
import com.openweibo.app.ui.components.EmptyState
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.IconAction
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.OutlineButton
import com.openweibo.app.ui.feed.LocalPostOverflowHandler
import com.openweibo.app.ui.feed.PostCard
import com.openweibo.app.ui.theme.AppTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** Horizontal drag distance that counts as a deliberate tab swipe. */
private const val HORIZONTAL_SWIPE_THRESHOLD_PX = 120f
private val COMMENT_HIGHLIGHT_REGEX = Regex("(#[^#\\n]{1,40}#)|(@[\\u4E00-\\u9FA5A-Za-z0-9_-]{1,30})")

private sealed interface ActiveSheet {
    data class Comment(val replyTo: WeiboComment? = null) : ActiveSheet
    data object Repost : ActiveSheet
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    post: WeiboPost,
    viewModel: PostDetailViewModel,
    initialTab: DetailTab,
    scrollToSection: Boolean = false,
    onClose: () -> Unit,
    onOpenImages: (String, List<WeiboImage>, Int, String) -> Unit,
    onSaveImages: (String, List<WeiboImage>) -> Unit,
    onOpenVideo: (VideoPreview, String) -> Unit,
    onOpenUser: (WeiboUser) -> Unit,
    onOpenPost: (WeiboPost) -> Unit,
    currentUid: String,
    onManagePost: (WeiboPost) -> Unit,
    onSnackbar: (String) -> Unit,
    onLoginExpired: () -> Unit
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val overflowHandler = LocalPostOverflowHandler.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var commentDraft by rememberSaveable(post.id) { mutableStateOf(viewModel.loadCommentDraft()) }
    var repostDraft by rememberSaveable { mutableStateOf("") }
    var dualChecked by rememberSaveable { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }
    var showRepostMenu by remember { mutableStateOf(false) }
    var commentMenuTarget by remember { mutableStateOf<WeiboComment?>(null) }
    var floorRepliesTarget by remember { mutableStateOf<WeiboComment?>(null) }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = if (scrollToSection) 1 else 0
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.start(initialTab)
        if (scrollToSection) {
            listState.scrollToItem(1)
        }
    }
    LaunchedEffect(state.authExpired) {
        if (state.authExpired) onLoginExpired()
    }
    LaunchedEffect(state.feedback) {
        state.feedback?.let { message ->
            onSnackbar(message)
            viewModel.consumeFeedback()
        }
    }
    LaunchedEffect(state.commentResetToken) {
        if (state.commentResetToken > 0) {
            commentDraft = ""
            viewModel.clearCommentDraft()
            dualChecked = false
            activeSheet = null
        }
    }

    fun sharePostSystem() {
        val shareBody = buildString {
            append("@").append(post.user.screenName).append("：")
            append(com.openweibo.app.data.WeiboText.displayPlain(post.text).take(180))
            if (post.webUrl.isNotBlank()) {
                append("\n").append(post.webUrl)
            }
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(sendIntent, "分享微博")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            onSnackbar("无法打开分享面板")
        }
    }

    val displayedComments = remember(state.comments.items, state.sortCommentsByTime) {
        if (state.sortCommentsByTime) {
            state.comments.items.sortedByDescending { it.createdAtMillis }
        } else {
            state.comments.items
        }
    }

    val activeCount = when (state.tab) {
        DetailTab.Comments -> state.comments.items.size
        DetailTab.Reposts -> state.reposts.items.size
        DetailTab.Likes -> state.likes.items.size
    }
    LaunchedEffect(listState, state.tab, activeCount) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
            .distinctUntilChanged()
            .filter { it }
            .collect {
                val canLoad = when (state.tab) {
                    DetailTab.Comments -> !state.comments.loading &&
                        !state.comments.loadingMore &&
                        !state.comments.endReached &&
                        state.comments.loadMoreError == null

                    DetailTab.Reposts -> !state.reposts.loading &&
                        !state.reposts.loadingMore &&
                        !state.reposts.endReached &&
                        state.reposts.loadMoreError == null

                    DetailTab.Likes -> !state.likes.loading &&
                        !state.likes.loadingMore &&
                        !state.likes.endReached &&
                        state.likes.loadMoreError == null
                }
                if (canLoad && activeCount > 0) viewModel.loadMore()
            }
    }

    fun selectTab(tab: DetailTab) {
        if (state.tab == tab) return
        viewModel.selectTab(tab)
    }

    BackHandler(
        enabled = activeSheet == null &&
            !showRepostMenu &&
            commentMenuTarget == null &&
            floorRepliesTarget == null,
        onBack = onClose
    )

    val currentTab by rememberUpdatedState(state.tab)
    val swipeModifier = Modifier.pointerInput(Unit) {
        var accumulated = 0f
        val tabOrder = listOf(DetailTab.Reposts, DetailTab.Comments, DetailTab.Likes)
        detectHorizontalDragGestures(
            onDragStart = { accumulated = 0f },
            onDragEnd = {
                if (kotlin.math.abs(accumulated) > HORIZONTAL_SWIPE_THRESHOLD_PX) {
                    val idx = tabOrder.indexOf(currentTab)
                    val targetIdx = if (accumulated < 0f) idx + 1 else idx - 1
                    tabOrder.getOrNull(targetIdx)?.let(::selectTab)
                }
            },
            onHorizontalDrag = { _, dragAmount ->
                accumulated += dragAmount
            }
        )
    }

    val commentCount = if (state.comments.total > 0) state.comments.total else post.commentsCount
    val repostCount = if (state.reposts.total > 0) state.reposts.total else post.repostsCount
    val likeBaseCount = if (state.likes.total > 0) state.likes.total else post.likesCount
    val likeCount = (likeBaseCount + state.postLikeDelta).coerceAtLeast(0)

    Box(modifier = Modifier.fillMaxSize().background(colors.surface)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            ShareDetailTopBar(
                onClose = onClose,
                onShare = ::sharePostSystem,
                onMore = {
                    val handler = overflowHandler
                    if (handler != null) handler(post) else onManagePost(post)
                }
            )
            Hairline(color = colors.borderSoft)

            val isRefreshing = when (state.tab) {
                DetailTab.Comments -> state.comments.refreshing
                DetailTab.Reposts -> state.reposts.refreshing
                DetailTab.Likes -> state.likes.refreshing
            }
            com.openweibo.app.ui.components.PlayRefreshSoundOnComplete(isRefreshing = isRefreshing)

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { viewModel.refresh(fromPull = true) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                item(key = "detail-post", contentType = "post") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PostCard(
                            post = post,
                            onOpenImages = onOpenImages,
                            onSaveImages = onSaveImages,
                            onSnackbar = onSnackbar,
                            onOpenComments = { _ -> },
                            onOpenReposts = { _ -> selectTab(DetailTab.Reposts) },
                            onOpenVideo = onOpenVideo,
                            onOpenUser = onOpenUser,
                            onOpenOriginal = onOpenPost,
                            currentUid = currentUid,
                            onManagePost = onManagePost,
                            detailMode = true
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(colors.bg)
                        )
                    }
                }

                stickyHeader(key = "detail-tabs", contentType = "tabs") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .then(swipeModifier)
                    ) {
                        ShareDetailTabs(
                            selected = state.tab,
                            repostCount = repostCount,
                            commentCount = commentCount,
                            likeCount = likeCount,
                            onSelect = ::selectTab
                        )
                        Hairline(color = colors.borderSoft)
                    }
                }

                when (state.tab) {
                    DetailTab.Comments -> {
                        if (displayedComments.isNotEmpty()) {
                            item(key = "comments-sort", contentType = "sort") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.bg)
                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { viewModel.toggleCommentSort() }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (state.sortCommentsByTime) "按时间" else "按热度",
                                            color = colors.accent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                                            contentDescription = "切换排序",
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        commentItems(
                            state = state.comments,
                            items = displayedComments,
                            postAuthorId = post.user.id,
                            onOpenUser = onOpenUser,
                            onOpenImage = { img, author ->
                                onOpenImages("comment-${img.pid}", listOf(img), 0, author)
                            },
                            onReply = { comment ->
                                commentMenuTarget = comment
                            },
                            onLikeComment = { comment ->
                                viewModel.toggleCommentLike(comment.id)
                            },
                            onOpenReplies = { comment ->
                                floorRepliesTarget = comment
                            },
                            onRetry = { viewModel.refresh(fromPull = false) },
                            onLoadMore = { viewModel.loadMore() }
                        )
                    }

                    DetailTab.Reposts -> repostItems(
                        state = state.reposts,
                        onOpenUser = onOpenUser,
                        onRetry = { viewModel.refresh(fromPull = false) },
                        onLoadMore = { viewModel.loadMore() }
                    )

                    DetailTab.Likes -> likeItems(
                        state = state.likes,
                        onOpenUser = onOpenUser,
                        onRetry = { viewModel.refresh(fromPull = false) },
                        onLoadMore = { viewModel.loadMore() }
                    )
                }
            }
            }

            ShareDetailBottomBar(
                liked = state.postLiked,
                onOpenCommentComposer = {
                    dualChecked = false
                    activeSheet = ActiveSheet.Comment(replyTo = null)
                },
                onToggleLike = { viewModel.togglePostLike() },
                onOpenRepostMenu = { showRepostMenu = true }
            )
        }
    }

    commentMenuTarget?.let { targetComment ->
        val canDeleteComment = currentUid.isNotBlank() && (
            targetComment.user.id.trim() == currentUid.trim() ||
                post.user.id.trim() == currentUid.trim()
            )
        ShareCommentMenuDialog(
            canDelete = canDeleteComment,
            onDismiss = { commentMenuTarget = null },
            onReply = {
                commentMenuTarget = null
                dualChecked = false
                activeSheet = ActiveSheet.Comment(replyTo = targetComment)
            },
            onRepostComment = {
                commentMenuTarget = null
                repostDraft = "//@${targetComment.user.screenName}:${targetComment.text}".take(140)
                dualChecked = false
                activeSheet = ActiveSheet.Repost
            },
            onCopy = {
                commentMenuTarget = null
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("微博评论", targetComment.text))
                onSnackbar("已复制评论内容")
            },
            onDelete = {
                commentMenuTarget = null
                viewModel.deleteComment(targetComment)
            }
        )
    }

    if (showRepostMenu) {
        ShareRepostMenuDialog(
            showViewReposts = state.tab != DetailTab.Reposts,
            onDismiss = { showRepostMenu = false },
            onFastRepost = {
                showRepostMenu = false
                viewModel.submitRepost("", alsoComment = false)
            },
            onWriteRepost = {
                showRepostMenu = false
                dualChecked = false
                activeSheet = ActiveSheet.Repost
            },
            onViewReposts = {
                showRepostMenu = false
                selectTab(DetailTab.Reposts)
                scope.launch { listState.animateScrollToItem(1) }
            },
            onShareSystem = {
                showRepostMenu = false
                sharePostSystem()
            }
        )
    }

    floorRepliesTarget?.let { parentComment ->
        val latestParent = state.comments.items.firstOrNull { it.id == parentComment.id } ?: parentComment
        CommentRepliesDialog(
            parentComment = latestParent,
            postAuthorId = post.user.id,
            fetchReplies = { commentId, cursor -> viewModel.fetchCommentReplies(commentId, cursor) },
            onOpenUser = { user ->
                floorRepliesTarget = null
                onOpenUser(user)
            },
            onReplyComment = { target ->
                floorRepliesTarget = null
                dualChecked = false
                activeSheet = ActiveSheet.Comment(replyTo = target)
            },
            onLikeComment = { commentId, currentLiked ->
                viewModel.toggleCommentLike(commentId, currentLiked)
            },
            onLoginExpired = onLoginExpired,
            onDismiss = { floorRepliesTarget = null }
        )
    }

    when (val sheet = activeSheet) {
        is ActiveSheet.Comment -> {
            val replyTarget = sheet.replyTo
            ShareComposerSheet(
                title = if (replyTarget != null) "回复 @${replyTarget.user.screenName}" else "发评论",
                placeholder = "说点什么吧......",
                dualOptionLabel = "同时转发",
                value = commentDraft,
                onValueChange = {
                    commentDraft = it
                    viewModel.saveCommentDraft(it)
                },
                dualChecked = dualChecked,
                onDualCheckedChange = { dualChecked = it },
                allowEmptySubmit = false,
                submitting = state.postingComment,
                onDismiss = { activeSheet = null },
                onSubmit = {
                    viewModel.submitComment(
                        text = commentDraft,
                        alsoRepost = dualChecked,
                        replyTo = replyTarget
                    )
                }
            )
        }

        ActiveSheet.Repost -> {
            ShareComposerSheet(
                title = "转发微博",
                placeholder = "说点什么吧......（可留空直接转发）",
                dualOptionLabel = "同时评论",
                value = repostDraft,
                onValueChange = { repostDraft = it },
                dualChecked = dualChecked,
                onDualCheckedChange = { dualChecked = it },
                allowEmptySubmit = true,
                submitting = state.postingRepost,
                onDismiss = { activeSheet = null },
                onSubmit = {
                    val content = repostDraft
                    val alsoComment = dualChecked
                    repostDraft = ""
                    dualChecked = false
                    activeSheet = null
                    viewModel.submitRepost(content, alsoComment = alsoComment)
                }
            )
        }

        null -> Unit
    }
}

@Composable
private fun ShareDetailTopBar(
    onClose: () -> Unit,
    onShare: () -> Unit,
    onMore: () -> Unit
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconAction(
            icon = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "返回",
            onClick = onClose,
            tint = colors.text,
            iconSize = 22.dp
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "微博正文",
            color = colors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        IconAction(
            icon = Icons.Outlined.Share,
            contentDescription = "分享",
            onClick = onShare,
            tint = colors.text,
            iconSize = 21.dp
        )
        IconAction(
            icon = Icons.Outlined.MoreVert,
            contentDescription = "更多操作",
            onClick = onMore,
            tint = colors.text,
            iconSize = 21.dp
        )
    }
}

@Composable
private fun ShareDetailTabs(
    selected: DetailTab,
    repostCount: Int,
    commentCount: Int,
    likeCount: Int,
    onSelect: (DetailTab) -> Unit
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShareTabItem(
            label = "转发 (${TimeUtils.formatCount(repostCount)})",
            active = selected == DetailTab.Reposts,
            onClick = { onSelect(DetailTab.Reposts) }
        )
        Spacer(Modifier.width(12.dp))
        ShareTabItem(
            label = "评论 (${TimeUtils.formatCount(commentCount)})",
            active = selected == DetailTab.Comments,
            onClick = { onSelect(DetailTab.Comments) }
        )
        Spacer(Modifier.width(12.dp))
        ShareTabItem(
            label = "赞 (${TimeUtils.formatCount(likeCount)})",
            active = selected == DetailTab.Likes,
            onClick = { onSelect(DetailTab.Likes) }
        )
    }
}

@Composable
private fun ShareTabItem(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = if (active) colors.text else colors.textFaint,
            fontSize = 14.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        Box(
            modifier = Modifier
                .width(if (active) 56.dp else 0.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (active) colors.accent else Color.Transparent)
        )
    }
}

@Composable
private fun ShareDetailBottomBar(
    liked: Boolean,
    onOpenCommentComposer: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenRepostMenu: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
    ) {
        Hairline(color = colors.borderSoft)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCommentComposer)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "写评论",
                    tint = colors.textFaint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "说点什么吧......",
                    color = colors.textFaint,
                    fontSize = 14.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleLike),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (liked) "取消点赞" else "点赞",
                    tint = if (liked) colors.danger else colors.textDim,
                    modifier = Modifier.size(22.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenRepostMenu),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Repeat,
                    contentDescription = "转发",
                    tint = colors.textDim,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

private fun LazyListScope.commentItems(
    state: CommentListState,
    items: List<WeiboComment>,
    postAuthorId: String,
    onOpenUser: (WeiboUser) -> Unit,
    onOpenImage: (WeiboImage, String) -> Unit,
    onReply: (WeiboComment) -> Unit,
    onLikeComment: (WeiboComment) -> Unit,
    onOpenReplies: (WeiboComment) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit
) {
    when {
        state.loading && !state.refreshing && items.isEmpty() -> {
            item(key = "comments-loading", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LoadingPanel("正在加载评论")
                }
            }
        }

        state.error != null && items.isEmpty() -> {
            item(key = "comments-error", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyState(
                        icon = Icons.Outlined.CloudOff,
                        title = "评论暂时不可用",
                        body = state.error.orEmpty(),
                        actionLabel = "重试",
                        onAction = onRetry
                    )
                }
            }
        }

        items.isEmpty() -> {
            item(key = "comments-empty", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyState(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = "还没有评论",
                        body = "点击下方「说点什么吧......」发表第一条评论。"
                    )
                }
            }
        }

        else -> {
            items(
                items = items,
                key = { it.id },
                contentType = { "comment" }
            ) { comment ->
                ShareCommentRow(
                    comment = comment,
                    postAuthorId = postAuthorId,
                    onOpenUser = onOpenUser,
                    onOpenImage = { img -> onOpenImage(img, comment.user.screenName) },
                    onReply = { onReply(comment) },
                    onLike = { onLikeComment(comment) },
                    onOpenReplies = { onOpenReplies(comment) }
                )
                Hairline(
                    modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                    color = AppTheme.colors.borderSoft
                )
            }
        }
    }

    if (items.isNotEmpty()) {
        item(key = "comments-footer", contentType = "footer") {
            Column(
                modifier = if (items.size <= 5) {
                    Modifier.fillMaxWidth().fillParentMaxHeight(0.72f)
                } else {
                    Modifier.fillMaxWidth()
                }
            ) {
                DetailFooter(
                    loadingMore = state.loadingMore,
                    loadMoreError = state.loadMoreError,
                    endReached = state.endReached,
                    endLabel = "已显示全部评论",
                    onLoadMore = onLoadMore
                )
            }
        }
    }
}

private fun LazyListScope.repostItems(
    state: RepostListState,
    onOpenUser: (WeiboUser) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit
) {
    when {
        state.loading && !state.refreshing && state.items.isEmpty() -> {
            item(key = "reposts-loading", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LoadingPanel("正在加载转发")
                }
            }
        }

        state.error != null && state.items.isEmpty() -> {
            item(key = "reposts-error", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyState(
                        icon = Icons.Outlined.CloudOff,
                        title = "转发列表暂时不可用",
                        body = state.error.orEmpty(),
                        actionLabel = "重试",
                        onAction = onRetry
                    )
                }
            }
        }

        state.items.isEmpty() -> {
            item(key = "reposts-empty", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyState(
                        icon = Icons.Outlined.Repeat,
                        title = "还没有人转发",
                        body = "成为第一个转发这条微博的人。"
                    )
                }
            }
        }

        else -> {
            items(
                items = state.items,
                key = { it.id },
                contentType = { "repost" }
            ) { repost ->
                RepostRow(repost = repost, onOpenUser = onOpenUser)
                Hairline(
                    modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                    color = AppTheme.colors.borderSoft
                )
            }
        }
    }

    if (state.items.isNotEmpty()) {
        item(key = "reposts-footer", contentType = "footer") {
            Column(
                modifier = if (state.items.size <= 5) {
                    Modifier.fillMaxWidth().fillParentMaxHeight(0.72f)
                } else {
                    Modifier.fillMaxWidth()
                }
            ) {
                DetailFooter(
                    loadingMore = state.loadingMore,
                    loadMoreError = state.loadMoreError,
                    endReached = state.endReached,
                    endLabel = "已显示全部转发",
                    onLoadMore = onLoadMore
                )
            }
        }
    }
}

private fun LazyListScope.likeItems(
    state: LikeListState,
    onOpenUser: (WeiboUser) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit
) {
    when {
        state.loading && !state.refreshing && state.items.isEmpty() -> {
            item(key = "likes-loading", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LoadingPanel("正在加载点赞")
                }
            }
        }

        state.error != null && state.items.isEmpty() -> {
            item(key = "likes-error", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyState(
                        icon = Icons.Outlined.CloudOff,
                        title = "点赞列表暂时不可用",
                        body = state.error.orEmpty(),
                        actionLabel = "重试",
                        onAction = onRetry
                    )
                }
            }
        }

        state.items.isEmpty() -> {
            item(key = "likes-empty", contentType = "state") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillParentMaxHeight()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyState(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = "还没有人点赞",
                        body = "成为第一个赞这条微博的人。"
                    )
                }
            }
        }

        else -> {
            items(
                items = state.items,
                key = { "like-${it.user.id.ifBlank { it.id }}" },
                contentType = { "like" }
            ) { like ->
                LikeRow(like = like, onOpenUser = onOpenUser)
                Hairline(
                    modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                    color = AppTheme.colors.borderSoft
                )
            }
        }
    }

    if (state.items.isNotEmpty()) {
        item(key = "likes-footer", contentType = "footer") {
            Column(
                modifier = if (state.items.size <= 5) {
                    Modifier.fillMaxWidth().fillParentMaxHeight(0.72f)
                } else {
                    Modifier.fillMaxWidth()
                }
            ) {
                DetailFooter(
                    loadingMore = state.loadingMore,
                    loadMoreError = state.loadMoreError,
                    endReached = state.endReached,
                    endLabel = "已显示全部点赞",
                    onLoadMore = onLoadMore
                )
            }
        }
    }
}

@Composable
private fun ShareCommentRow(
    comment: WeiboComment,
    postAuthorId: String,
    onOpenUser: (WeiboUser) -> Unit,
    onOpenImage: (WeiboImage) -> Unit,
    onReply: () -> Unit,
    onLike: () -> Unit,
    onOpenReplies: () -> Unit
) {
    val colors = AppTheme.colors
    val avatarOrigin = com.openweibo.app.ui.components.LocalAvatarLaunchOrigin.current
    var avatarBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onReply)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Avatar(
            url = comment.user.avatarUrl,
            name = comment.user.screenName,
            size = 36.dp,
            modifier = Modifier
                .onGloballyPositioned { avatarBounds = it.boundsInRoot() }
                .clip(CircleShape)
                .clickable {
                    avatarOrigin.record(comment.user, avatarBounds)
                    onOpenUser(comment.user)
                }
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = comment.user.screenName,
                            color = colors.textDim,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(3.dp))
                                .clickable {
                                    avatarOrigin.record(comment.user, avatarBounds)
                                    onOpenUser(comment.user)
                                }
                        )
                        if (comment.user.verified) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = "已认证",
                                tint = colors.highlight,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        val badges = remember(comment, postAuthorId) {
                            com.openweibo.app.ui.components.resolveCommentBadges(comment, postAuthorId)
                        }
                        badges.forEach { badge ->
                            Spacer(Modifier.width(5.dp))
                            com.openweibo.app.ui.components.CommentBadgePill(badge = badge)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    val meta = buildString {
                        append(TimeUtils.relativeTime(comment.createdAtMillis))
                        if (comment.source.isNotBlank()) {
                            append("  ").append(comment.source)
                        }
                    }
                    Text(
                        text = meta,
                        color = colors.textFaint,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onLike)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (comment.likeCount > 0) {
                        Text(
                            text = TimeUtils.formatCount(comment.likeCount),
                            color = if (comment.liked) colors.danger else colors.textFaint,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Icon(
                        imageVector = if (comment.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "赞评论",
                        tint = if (comment.liked) colors.danger else colors.textFaint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (comment.text.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                com.openweibo.app.ui.components.WeiboRichText(
                    text = comment.text,
                    color = colors.text,
                    fontSize = 14.5.sp,
                    lineHeight = 22.sp,
                    accentColor = colors.accent
                )
            }

            comment.pic?.let { pic ->
                Spacer(Modifier.height(8.dp))
                AsyncImage(
                    model = pic.thumbnailUrl,
                    contentDescription = "评论图片",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceAlt)
                        .clickable { onOpenImage(pic) }
                )
            }

            if (comment.replies.isNotEmpty() || comment.replyCount > 0) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surfaceAlt)
                        .clickable(onClick = onOpenReplies)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    comment.replies.forEach { reply ->
                        val replyBadges = remember(reply, postAuthorId) {
                            com.openweibo.app.ui.components.resolveCommentBadges(reply, postAuthorId)
                        }
                        val badgeInlineMap = remember(replyBadges) {
                            buildMap {
                                replyBadges.forEachIndexed { idx, badge ->
                                    val key = "__badge_${idx}_${badge.label}__"
                                    val widthSp = if (badge.isAuthor) 30.sp else 43.sp
                                    put(
                                        key,
                                        androidx.compose.foundation.text.InlineTextContent(
                                            placeholder = androidx.compose.ui.text.Placeholder(
                                                width = widthSp,
                                                height = 15.sp,
                                                placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter
                                            )
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                com.openweibo.app.ui.components.CommentBadgePill(
                                                    badge = badge,
                                                    height = 15.dp
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        val prefix = buildAnnotatedString {
                            pushStyle(
                                SpanStyle(
                                    color = colors.accent,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            append(reply.user.screenName)
                            pop()
                            replyBadges.forEachIndexed { idx, badge ->
                                append(" ")
                                appendInlineContent(
                                    id = "__badge_${idx}_${badge.label}__",
                                    alternateText = "[${badge.label}]"
                                )
                            }
                            append("：")
                        }
                        val parentName = comment.user.screenName.trim()
                        val displayReplyText = if (parentName.isNotEmpty()) {
                            reply.text
                                .removePrefix("回复@$parentName:")
                                .removePrefix("回复@$parentName：")
                                .trimStart()
                        } else {
                            reply.text
                        }
                        com.openweibo.app.ui.components.WeiboRichText(
                            text = displayReplyText,
                            prefix = prefix,
                            extraInlineContent = badgeInlineMap,
                            color = colors.text,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            accentColor = colors.accent
                        )
                    }
                    if (comment.replyCount > comment.replies.size || comment.replyCount > 1) {
                        Text(
                            text = "共 ${TimeUtils.formatCount(maxOf(comment.replyCount, comment.replies.size))} 条回复 >",
                            color = colors.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepostRow(repost: WeiboRepost, onOpenUser: (WeiboUser) -> Unit) {
    val colors = AppTheme.colors
    val avatarOrigin = com.openweibo.app.ui.components.LocalAvatarLaunchOrigin.current
    var avatarBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Avatar(
            url = repost.user.avatarUrl,
            name = repost.user.screenName,
            size = 36.dp,
            modifier = Modifier
                .onGloballyPositioned { avatarBounds = it.boundsInRoot() }
                .clip(CircleShape)
                .clickable {
                    avatarOrigin.record(repost.user, avatarBounds)
                    onOpenUser(repost.user)
                }
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = repost.user.screenName,
                    color = colors.textDim,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(3.dp))
                        .clickable {
                            avatarOrigin.record(repost.user, avatarBounds)
                            onOpenUser(repost.user)
                        }
                )
                if (repost.user.verified) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "已认证",
                        tint = colors.highlight,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = TimeUtils.relativeTime(repost.createdAtMillis),
                    color = colors.textFaint,
                    fontSize = 11.5.sp
                )
            }
            Spacer(Modifier.height(5.dp))
            com.openweibo.app.ui.components.WeiboRichText(
                text = repost.text.ifBlank { "转发微博" },
                color = if (repost.text.isBlank()) colors.textFaint else colors.text,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                accentColor = colors.accent
            )
            if (repost.source.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "来自 ${repost.source}",
                    color = colors.textFaint,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
private fun LikeRow(like: WeiboLike, onOpenUser: (WeiboUser) -> Unit) {
    val colors = AppTheme.colors
    val avatarOrigin = com.openweibo.app.ui.components.LocalAvatarLaunchOrigin.current
    var avatarBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                avatarOrigin.record(like.user, avatarBounds)
                onOpenUser(like.user)
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(
            url = like.user.avatarUrl,
            name = like.user.screenName,
            size = 38.dp,
            modifier = Modifier.onGloballyPositioned { avatarBounds = it.boundsInRoot() }
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = like.user.screenName,
                    color = colors.text,
                    fontSize = 14.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (like.user.verified) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = "已认证",
                        tint = colors.highlight,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            if (like.user.description.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = like.user.description,
                    color = colors.textFaint,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (like.createdAtMillis > 0L) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = TimeUtils.relativeTime(like.createdAtMillis),
                color = colors.textFaint,
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
private fun LoadingPanel(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            color = AppTheme.colors.accent,
            strokeWidth = 1.8.dp
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = AppTheme.colors.textFaint,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun DetailFooter(
    loadingMore: Boolean,
    loadMoreError: String?,
    endReached: Boolean,
    endLabel: String,
    onLoadMore: () -> Unit
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when {
            loadingMore -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = colors.accent,
                        strokeWidth = 1.6.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("加载中…", color = colors.textFaint, fontSize = 12.5.sp)
                }
            }

            loadMoreError != null -> {
                Text(
                    text = loadMoreError,
                    color = colors.textFaint,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "重试",
                    color = colors.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onLoadMore)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            endReached -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .height(0.5.dp)
                            .width(28.dp)
                            .background(colors.borderSoft)
                    )
                    Spacer(Modifier.width(10.dp))
                    MonoLabel(endLabel, size = 10.5)
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier
                            .height(0.5.dp)
                            .width(28.dp)
                            .background(colors.borderSoft)
                    )
                }
            }

            else -> {
                OutlineButton(label = "加载更多", onClick = onLoadMore)
            }
        }
    }
}
