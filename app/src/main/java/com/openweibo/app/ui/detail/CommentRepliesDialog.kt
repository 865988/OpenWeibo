package com.openweibo.app.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.openweibo.app.data.AuthenticationException
import com.openweibo.app.data.CommentCursor
import com.openweibo.app.data.CommentPage
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.WeiboComment
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.components.Avatar
import com.openweibo.app.ui.components.EmptyState
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.components.IconAction
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.OutlineButton
import com.openweibo.app.ui.components.WeiboRichText
import com.openweibo.app.ui.theme.AppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun CommentRepliesDialog(
    parentComment: WeiboComment,
    postAuthorId: String,
    fetchReplies: suspend (commentId: String, cursor: CommentCursor?) -> CommentPage,
    onOpenUser: (WeiboUser) -> Unit,
    onReplyComment: (WeiboComment) -> Unit,
    onLikeComment: (commentId: String, currentLiked: Boolean) -> Unit,
    onLoginExpired: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    val scope = rememberCoroutineScope()
    var replies by remember(parentComment.id) { mutableStateOf(parentComment.replies) }
    var total by remember(parentComment.id) {
        mutableStateOf(maxOf(parentComment.replyCount, parentComment.replies.size))
    }
    var cursor by remember(parentComment.id) { mutableStateOf<CommentCursor?>(null) }
    var endReached by remember(parentComment.id) { mutableStateOf(false) }
    var loading by remember(parentComment.id) { mutableStateOf(true) }
    var loadingMore by remember(parentComment.id) { mutableStateOf(false) }
    var error by remember(parentComment.id) { mutableStateOf<String?>(null) }

    fun loadFirstPage() {
        scope.launch {
            loading = true
            error = null
            try {
                val page = fetchReplies(parentComment.id, null)
                val merged = if (page.comments.isNotEmpty()) {
                    page.comments.distinctBy { it.id }
                } else {
                    parentComment.replies
                }
                replies = merged
                if (page.total > 0) total = maxOf(page.total, merged.size)
                cursor = page.nextCursor
                endReached = !page.hasMore || page.nextCursor == null
            } catch (e: CancellationException) {
                throw e
            } catch (_: AuthenticationException) {
                onDismiss()
                onLoginExpired()
            } catch (e: Exception) {
                error = e.message ?: "回复加载失败，请重试"
            } finally {
                loading = false
            }
        }
    }

    fun loadMore() {
        val next = cursor ?: return
        if (loading || loadingMore || endReached) return
        scope.launch {
            loadingMore = true
            try {
                val page = fetchReplies(parentComment.id, next)
                val merged = (replies + page.comments).distinctBy { it.id }
                val added = merged.size - replies.size
                replies = merged
                if (page.total > 0) total = maxOf(page.total, merged.size)
                cursor = page.nextCursor
                endReached = !page.hasMore || page.nextCursor == null ||
                    page.nextCursor.maxId == next.maxId || added == 0
            } catch (e: CancellationException) {
                throw e
            } catch (_: AuthenticationException) {
                onDismiss()
                onLoginExpired()
            } catch (_: Exception) {
                // Keep existing replies visible; user can tap load more again.
            } finally {
                loadingMore = false
            }
        }
    }

    LaunchedEffect(parentComment.id) {
        loadFirstPage()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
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
                    onClick = onDismiss,
                    tint = colors.text,
                    iconSize = 22.dp
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (total > 0) "共 ${TimeUtils.formatCount(total)} 条回复" else "全部回复",
                    color = colors.text,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
            }
            Hairline(color = colors.borderSoft)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                item(key = "floor-parent") {
                    FloorCommentItem(
                        comment = parentComment,
                        postAuthorId = postAuthorId,
                        onOpenUser = onOpenUser,
                        onReply = { onReplyComment(parentComment) },
                        onLike = { onLikeComment(parentComment.id, parentComment.liked) }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .background(colors.bg)
                    )
                }

                when {
                    loading && replies.isEmpty() -> {
                        item(key = "floor-loading") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = colors.accent,
                                    strokeWidth = 1.8.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("正在加载全部回复…", color = colors.textFaint, fontSize = 13.sp)
                            }
                        }
                    }

                    error != null && replies.isEmpty() -> {
                        item(key = "floor-error") {
                            Box(modifier = Modifier.padding(16.dp)) {
                                EmptyState(
                                    icon = Icons.Outlined.CloudOff,
                                    title = "回复加载失败",
                                    body = error.orEmpty(),
                                    actionLabel = "重试",
                                    onAction = ::loadFirstPage
                                )
                            }
                        }
                    }

                    else -> {
                        items(
                            items = replies,
                            key = { it.id }
                        ) { reply ->
                            FloorCommentItem(
                                comment = reply,
                                postAuthorId = postAuthorId,
                                onOpenUser = onOpenUser,
                                onReply = { onReplyComment(reply) },
                                onLike = {
                                    val wasLiked = reply.liked
                                    replies = replies.map { item ->
                                        if (item.id == reply.id) {
                                            item.copy(
                                                liked = !wasLiked,
                                                likeCount = (item.likeCount + if (!wasLiked) 1 else -1).coerceAtLeast(0)
                                            )
                                        } else {
                                            item
                                        }
                                    }
                                    onLikeComment(reply.id, wasLiked)
                                }
                            )
                            Hairline(
                                modifier = Modifier.padding(start = 62.dp, end = 16.dp),
                                color = colors.borderSoft
                            )
                        }

                        item(key = "floor-footer") {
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

                                    endReached -> {
                                        MonoLabel("已显示全部回复", size = 10.5)
                                    }

                                    cursor != null -> {
                                        OutlineButton(label = "加载更多回复", onClick = ::loadMore)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Hairline(color = colors.borderSoft)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .clickable { onReplyComment(parentComment) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "回复评论",
                    tint = colors.textFaint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "回复 @${parentComment.user.screenName}…",
                    color = colors.textFaint,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun FloorCommentItem(
    comment: WeiboComment,
    postAuthorId: String,
    onOpenUser: (WeiboUser) -> Unit,
    onReply: () -> Unit,
    onLike: () -> Unit
) {
    val colors = AppTheme.colors
    val isAuthor = postAuthorId.isNotBlank() && comment.user.id.trim() == postAuthorId.trim()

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
                .clip(CircleShape)
                .clickable { onOpenUser(comment.user) }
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
                                .clickable { onOpenUser(comment.user) }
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
                            com.openweibo.app.ui.components.CommentBadgePill(
                                label = badge.label,
                                isAuthor = badge.isAuthor
                            )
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
                        contentDescription = "赞回复",
                        tint = if (comment.liked) colors.danger else colors.textFaint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (comment.text.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                WeiboRichText(
                    text = comment.text,
                    color = colors.text,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    accentColor = colors.accent
                )
            }
        }
    }
}
