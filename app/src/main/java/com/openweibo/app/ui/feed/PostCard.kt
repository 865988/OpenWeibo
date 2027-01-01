package com.openweibo.app.ui.feed

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.openweibo.app.data.Retweet
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.VideoPreview
import com.openweibo.app.data.WeiboImage
import com.openweibo.app.data.WeiboPost
import com.openweibo.app.data.WeiboUser
import com.openweibo.app.ui.components.Avatar
import com.openweibo.app.ui.components.MonoLabel
import com.openweibo.app.ui.components.appPanel
import com.openweibo.app.ui.theme.AppTheme
import androidx.compose.ui.text.font.FontFamily
import com.openweibo.app.ui.theme.monoStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

import androidx.compose.runtime.staticCompositionLocalOf

val LocalPostOverflowHandler = staticCompositionLocalOf<((WeiboPost) -> Unit)?> { null }
val LocalPostRepostHandler = staticCompositionLocalOf<((WeiboPost) -> Unit)?> { null }
val LocalPostLikeHandler = staticCompositionLocalOf<((WeiboPost, Boolean) -> Unit)?> { null }
val LocalPostDetailTopHandler = staticCompositionLocalOf<((WeiboPost) -> Unit)?> { null }

private val POST_HIGHLIGHT_REGEX = Regex("(#[^#\\n]{1,40}#)|(@[\\u4E00-\\u9FA5A-Za-z0-9_-]{1,30})")

@Composable
fun PostCard(
    post: WeiboPost,
    onOpenImages: (String, List<WeiboImage>, Int, String) -> Unit,
    onSaveImages: (String, List<WeiboImage>) -> Unit,
    onSnackbar: (String) -> Unit,
    onOpenComments: (WeiboPost) -> Unit = {},
    onOpenReposts: (WeiboPost) -> Unit = {},
    onOpenVideo: (VideoPreview, String) -> Unit = { _, _ -> },
    onOpenUser: (WeiboUser) -> Unit = {},
    onOpenOriginal: (WeiboPost) -> Unit = {},
    currentUid: String = "",
    onManagePost: (WeiboPost) -> Unit = {},
    detailMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val shape = if (detailMode) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp)
    val canManage = currentUid.isNotBlank() && sameUid(post.user.id, currentUid)
    val overflowHandler = LocalPostOverflowHandler.current
    val repostHandler = LocalPostRepostHandler.current
    val likeHandler = LocalPostLikeHandler.current
    val detailTopHandler = LocalPostDetailTopHandler.current
    val liked = post.liked
    val displayedLikes = post.likesCount.coerceAtLeast(0)
    val cardBringIntoView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val cardScope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (detailMode) Modifier else Modifier.clip(shape))
            .background(colors.surface)
            .then(
                if (detailMode) {
                    Modifier
                } else {
                    Modifier.clickable {
                        val openTop = detailTopHandler
                        if (openTop != null) openTop(post) else onOpenComments(post)
                    }
                }
            )
            .padding(
                top = 14.dp,
                bottom = if (detailMode) 14.dp else 6.dp
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp)
        ) {
        val avatarOrigin = com.openweibo.app.ui.components.LocalAvatarLaunchOrigin.current
        var avatarBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
        Row(
            modifier = if (detailMode) {
                Modifier
            } else {
                Modifier.bringIntoViewRequester(cardBringIntoView)
            },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(
                url = post.user.avatarUrl,
                name = post.user.screenName,
                size = 40.dp,
                modifier = Modifier
                    .onGloballyPositioned { avatarBounds = it.boundsInRoot() }
                    .clip(CircleShape)
                    .clickable {
                        avatarOrigin.record(post.user, avatarBounds)
                        onOpenUser(post.user)
                    }
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = post.user.screenName,
                        color = colors.text,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                avatarOrigin.record(post.user, avatarBounds)
                                onOpenUser(post.user)
                            }
                    )
                    if (post.user.verified) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "已认证",
                            tint = colors.highlight,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = TimeUtils.relativeTime(post.createdAtMillis),
                        color = colors.textFaint,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1
                    )
                    if (post.source.isNotBlank()) {
                        Text(
                            text = "  来自 ${post.source}",
                            color = colors.textFaint,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp)
                        )
                    }
                }
            }
            if (canManage && !detailMode) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onManagePost(post) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "管理微博",
                        tint = colors.textFaint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (post.text.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            ExpandablePostText(
                text = post.text,
                isLongText = post.isLongText,
                statusId = post.id,
                color = colors.text,
                fontSize = 15.5.sp,
                lineHeight = 24.sp,
                collapsedMaxLines = if (detailMode) Int.MAX_VALUE else 12,
                compact = false,
                autoExpand = detailMode,
                onVideoLinkClick = post.video?.let { video ->
                    { onOpenVideo(video, post.user.screenName) }
                },
                onCollapsed = {
                    cardScope.launch { cardBringIntoView.bringIntoView() }
                },
                onSnackbar = onSnackbar
            )
        }

        if (post.images.isNotEmpty()) {
            Spacer(Modifier.height(11.dp))
            ImageGrid(
                images = post.images,
                onOpen = { index ->
                    onOpenImages(post.id, post.images, index, post.user.screenName)
                }
            )
        } else if (post.video != null) {
            Spacer(Modifier.height(11.dp))
            VideoCard(
                video = post.video,
                onOpen = { onOpenVideo(post.video, post.user.screenName) }
            )
        }

        post.location?.let { loc ->
            val richTextHandler = com.openweibo.app.ui.components.LocalRichTextClickHandler.current
            Spacer(Modifier.height(10.dp))
            LocationPill(
                location = loc,
                onClick = { richTextHandler?.onTopicClick(loc.searchQuery) }
            )
        }
        }

        post.retweet?.let { retweet ->
            Spacer(Modifier.height(10.dp))
            RetweetCard(
                retweet = retweet,
                onOpenImages = { index ->
                    onOpenImages(post.id, retweet.images, index, retweet.user.screenName)
                },
                onOpenVideo = {
                    retweet.video?.let { video ->
                        onOpenVideo(video, retweet.user.screenName)
                    }
                },
                onOpenUser = onOpenUser,
                onOpenOriginal = {
                    if (retweet.id.isNotBlank()) {
                        val originalPost = retweet.asPost()
                        val openTop = detailTopHandler
                        if (openTop != null) openTop(originalPost) else onOpenOriginal(originalPost)
                    } else {
                        onSnackbar("原微博暂时无法打开")
                    }
                },
                onCollapsed = {
                    cardScope.launch { cardBringIntoView.bringIntoView() }
                },
                onSnackbar = onSnackbar
            )
        }

        if (!detailMode) {
            if (post.retweet == null) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp)
                        .height(0.5.dp)
                        .background(colors.borderSoft)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 15.dp)
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShareFooterAction(
                    icon = Icons.Outlined.Repeat,
                    count = post.repostsCount,
                    contentDescription = "转发",
                    onClick = {
                        val handler = repostHandler
                        if (handler != null) handler(post) else onOpenReposts(post)
                    },
                    modifier = Modifier.weight(1f)
                )
                ShareFooterAction(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    count = post.commentsCount,
                    contentDescription = "评论",
                    onClick = { onOpenComments(post) },
                    modifier = Modifier.weight(1f)
                )
                ShareFooterAction(
                    icon = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    count = displayedLikes,
                    contentDescription = if (liked) "取消点赞" else "点赞",
                    tint = if (liked) colors.danger else colors.textDim,
                    onClick = {
                        likeHandler?.invoke(post, !liked)
                    },
                    modifier = Modifier.weight(1f)
                )
                ShareFooterAction(
                    icon = Icons.Outlined.MoreHoriz,
                    count = 0,
                    contentDescription = "更多操作",
                    onClick = {
                        val handler = overflowHandler
                        if (handler != null) {
                            handler(post)
                        } else if (canManage) {
                            onManagePost(post)
                        } else {
                            onOpenComments(post)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ShareFooterAction(
    icon: ImageVector,
    count: Int,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = AppTheme.colors.textDim,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        if (count > 0) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = TimeUtils.formatCount(count),
                style = monoStyle(12.5, FontWeight.Medium, 0.1),
                color = tint,
                maxLines = 1
            )
        }
    }
}

private const val FULLTEXT_LOADING_INLINE_ID = "__fulltext_loading__"
private val TRAILING_FULL_TEXT_REGEX = Regex("(?:\\s*(?:\\.\\.\\.|…))?\\s*全文\\s*$")

@Composable
private fun ExpandablePostText(
    text: String,
    isLongText: Boolean,
    statusId: String,
    color: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    collapsedMaxLines: Int,
    compact: Boolean,
    autoExpand: Boolean = false,
    onVideoLinkClick: (() -> Unit)? = null,
    onCollapsed: () -> Unit = {},
    onSnackbar: (String) -> Unit
) {
    val loader = LocalLongTextLoader.current
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable(statusId, text, collapsedMaxLines) { mutableStateOf(autoExpand) }
    var fullText by remember(statusId, text) { mutableStateOf<String?>(null) }
    var loading by remember(statusId, text) { mutableStateOf(false) }
    var visuallyClipped by remember(statusId, text) { mutableStateOf(false) }
    var loadFailed by remember(statusId, text) { mutableStateOf(false) }
    val isExpanded = autoExpand || expanded
    val displayText = if (isExpanded) (fullText ?: text) else text

    LaunchedEffect(statusId, isLongText, autoExpand) {
        if (autoExpand && isLongText && fullText == null && !loading) {
            val activeLoader = loader
            if (activeLoader != null && statusId.isNotBlank()) {
                loading = true
                try {
                    val loaded = activeLoader.load(statusId)
                    if (loaded.isNotBlank()) {
                        fullText = loaded
                        expanded = true
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // Fall back to existing text if long-text fetch fails.
                } finally {
                    loading = false
                }
            }
        }
    }

    fun toggle() {
        if (loading || autoExpand) return
        if (!expanded && isLongText && fullText == null) {
            val activeLoader = loader
            if (activeLoader == null || statusId.isBlank()) {
                expanded = true
                return
            }
            loading = true
            loadFailed = false
            scope.launch {
                try {
                    val loaded = activeLoader.load(statusId)
                    if (loaded.isNotBlank()) {
                        fullText = loaded
                        expanded = true
                    } else {
                        loadFailed = true
                        onSnackbar("没有获取到完整内容，请重试")
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    loadFailed = true
                    onSnackbar(error.message ?: "全文加载失败，请重试")
                } finally {
                    loading = false
                }
            }
        } else {
            val collapsing = expanded
            expanded = !expanded
            if (collapsing) {
                onCollapsed()
            }
        }
    }

    val hasInlineFullTextMarker = remember(displayText, isLongText, isExpanded, autoExpand) {
        !autoExpand && !isExpanded && (isLongText || TRAILING_FULL_TEXT_REGEX.containsMatchIn(displayText))
    }
    val renderedText = remember(displayText, hasInlineFullTextMarker, autoExpand) {
        if (hasInlineFullTextMarker || (autoExpand && fullText == null)) {
            displayText.replace(TRAILING_FULL_TEXT_REGEX, "").trimEnd()
        } else {
            displayText
        }
    }
    val linkColor = AppTheme.colors.accent
    val spinnerSize = remember(fontSize) { fontSize * 0.95f }
    val loadingInlineContent = remember(loading, linkColor, spinnerSize) {
        if (!loading) {
            emptyMap()
        } else {
            mapOf(
                FULLTEXT_LOADING_INLINE_ID to InlineTextContent(
                    placeholder = Placeholder(
                        width = spinnerSize,
                        height = spinnerSize,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                    )
                ) {
                    CircularProgressIndicator(
                        color = linkColor,
                        strokeWidth = 1.6.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            )
        }
    }
    val inlineSuffix = remember(autoExpand, hasInlineFullTextMarker, isExpanded, isLongText, visuallyClipped, loading, loadFailed, linkColor) {
        when {
            autoExpand -> null
            hasInlineFullTextMarker -> buildAnnotatedString {
                append("... ")
                if (loading) {
                    appendInlineContent(id = FULLTEXT_LOADING_INLINE_ID, alternateText = "…")
                    pushStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium))
                    append(" 加载中")
                    pop()
                } else {
                    pushLink(
                        androidx.compose.ui.text.LinkAnnotation.Clickable(
                            tag = "expand-fulltext",
                            styles = androidx.compose.ui.text.TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        ) { toggle() }
                    )
                    append(if (loadFailed) "重试查看全文" else "查看全文")
                    pop()
                }
            }
            isExpanded && (isLongText || visuallyClipped || fullText != null) -> buildAnnotatedString {
                append("  ")
                pushLink(
                    androidx.compose.ui.text.LinkAnnotation.Clickable(
                        tag = "collapse-fulltext",
                        styles = androidx.compose.ui.text.TextLinkStyles(
                            style = SpanStyle(
                                color = linkColor,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    ) { toggle() }
                )
                append("收起")
                pop()
            }
            else -> null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
    ) {
        com.openweibo.app.ui.components.WeiboRichText(
            text = renderedText,
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
            accentColor = linkColor,
            suffix = inlineSuffix,
            extraInlineContent = loadingInlineContent,
            onVideoLinkClick = onVideoLinkClick,
            maxLines = if (isExpanded) Int.MAX_VALUE else collapsedMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                if (!isExpanded) {
                    visuallyClipped = layout.hasVisualOverflow
                }
            }
        )

        AnimatedVisibility(
            visible = autoExpand && loading,
            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
        ) {
            Row(
                modifier = Modifier.padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    color = linkColor,
                    strokeWidth = 1.6.dp
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "正在加载全文…",
                    color = linkColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (!autoExpand && !isExpanded && visuallyClipped) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(enabled = !loading) { toggle() }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        color = linkColor,
                        strokeWidth = 1.6.dp
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = when {
                        loading -> "正在展开全文…"
                        loadFailed -> "重试查看全文"
                        else -> "查看全文"
                    },
                    color = linkColor,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

private fun Modifier.mediaFrame(
    aspectRatio: Float,
    minHeight: Dp,
    maxHeight: Dp
): Modifier = layout { measurable, constraints ->
    val width = if (constraints.hasBoundedWidth) {
        constraints.maxWidth
    } else {
        constraints.minWidth
    }
    val height = (width / aspectRatio)
        .roundToInt()
        .coerceIn(minHeight.roundToPx(), maxHeight.roundToPx())
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) {
        placeable.place(0, 0)
    }
}

@Composable
private fun RetweetCard(
    retweet: Retweet,
    onOpenImages: (Int) -> Unit,
    onOpenVideo: () -> Unit,
    onOpenUser: (WeiboUser) -> Unit,
    onOpenOriginal: () -> Unit,
    onCollapsed: () -> Unit = {},
    onSnackbar: (String) -> Unit
) {
    val colors = AppTheme.colors
    val authorPrefix = retweet.user.screenName.trim().let { name ->
        if (name.isNotEmpty()) "@$name:" else ""
    }
    val combinedText = if (authorPrefix.isNotEmpty()) {
        authorPrefix + retweet.text
    } else {
        retweet.text
    }
    val hasStats = retweet.repostsCount > 0 || retweet.commentsCount > 0 || retweet.likesCount > 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceAlt)
            .clickable(enabled = retweet.id.isNotBlank(), onClick = onOpenOriginal)
            .padding(horizontal = 15.dp, vertical = 11.dp)
    ) {
        if (combinedText.isNotBlank()) {
            ExpandablePostText(
                text = combinedText,
                isLongText = retweet.isLongText,
                statusId = retweet.id,
                color = colors.text,
                fontSize = 14.5.sp,
                lineHeight = 22.sp,
                collapsedMaxLines = 8,
                compact = true,
                onVideoLinkClick = if (retweet.video != null) onOpenVideo else null,
                onCollapsed = onCollapsed,
                onSnackbar = onSnackbar
            )
        }
        if (hasStats) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "转发${TimeUtils.formatCount(retweet.repostsCount)} | 评论${TimeUtils.formatCount(retweet.commentsCount)} | 点赞${TimeUtils.formatCount(retweet.likesCount)}",
                color = colors.textFaint,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1
            )
        }
        if (retweet.images.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            ImageGrid(
                images = retweet.images,
                onOpen = onOpenImages,
                compact = true
            )
        } else if (retweet.video != null) {
            Spacer(Modifier.height(9.dp))
            VideoCard(
                video = retweet.video,
                onOpen = onOpenVideo,
                compact = true
            )
        }

        retweet.location?.let { loc ->
            val richTextHandler = com.openweibo.app.ui.components.LocalRichTextClickHandler.current
            Spacer(Modifier.height(8.dp))
            LocationPill(
                location = loc,
                onClick = { richTextHandler?.onTopicClick(loc.searchQuery) },
                inRetweet = true
            )
        }
    }
}

@Composable
private fun LocationPill(
    location: com.openweibo.app.data.WeiboLocation,
    onClick: () -> Unit,
    inRetweet: Boolean = false
) {
    val colors = AppTheme.colors
    val pinBlue = Color(0xFF4C8BF5)
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (inRetweet) colors.surface else colors.surfaceAlt)
            .border(0.75.dp, colors.border.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(pinBlue),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = location.displayLabel,
            color = colors.text.copy(alpha = 0.74f),
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ImageGrid(
    images: List<WeiboImage>,
    onOpen: (Int) -> Unit,
    compact: Boolean = false
) {
    if (images.isEmpty()) return
    val spacing = if (compact) 3.dp else 4.dp
    val shape = RoundedCornerShape(if (compact) 3.dp else 8.dp)
    val display = images.take(9)
    val imageOriginStore = com.openweibo.app.ui.components.LocalImageLaunchOrigin.current
    val tileBounds = remember(images) { mutableMapOf<Int, androidx.compose.ui.geometry.Rect>() }

    if (display.size == 1) {
        val single = display.first()
        val maxHeight = if (compact) 210.dp else 360.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .mediaFrame(single.aspectRatio, 160.dp, maxHeight)
                .onGloballyPositioned { coords ->
                    tileBounds[0] = coords.boundsInRoot()
                }
                .clip(shape)
                .clickable {
                    imageOriginStore.record(tileBounds.toMap())
                    onOpen(0)
                }
        ) {
            NetworkImage(
                url = single.thumbnailUrl,
                modifier = Modifier.fillMaxSize()
            )
            ImageHint(
                label = when {
                    single.isLivePhoto -> "LIVE"
                    single.isGif -> "GIF"
                    else -> "原图"
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
            )
        }
        return
    }

    val columns = when {
        display.size == 2 || display.size == 4 -> 2
        else -> 3
    }
    val rows = (display.size + columns - 1) / columns
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        repeat(rows) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                repeat(columns) { column ->
                    val index = row * columns + column
                    if (index < display.size) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .onGloballyPositioned { coords ->
                                    tileBounds[index] = coords.boundsInRoot()
                                }
                                .clip(shape)
                                .clickable {
                                    imageOriginStore.record(tileBounds.toMap())
                                    onOpen(index)
                                }
                        ) {
                            NetworkImage(
                                url = display[index].thumbnailUrl,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (display[index].isLivePhoto) {
                                MediaTagBadge(
                                    label = "LIVE",
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                )
                            } else if (display[index].isGif) {
                                MediaTagBadge(
                                    label = "GIF",
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                )
                            }
                            if (index == display.lastIndex && images.size > display.size) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.48f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+${images.size - display.size}",
                                        color = Color.White,
                                        fontFamily = FontFamily.Default,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaTagBadge(label: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.92f),
            style = monoStyle(7.5, letterSpacing = 0.5)
        )
    }
}

@Composable
private fun ImageHint(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.58f))
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.ZoomIn,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(11.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.9f),
            style = monoStyle(8.5, letterSpacing = 0.4)
        )
    }
}

@Composable
private fun VideoCard(
    video: VideoPreview,
    onOpen: () -> Unit,
    compact: Boolean = false
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(if (compact) 7.dp else 10.dp)
    val duration = TimeUtils.formatDuration(video.durationSeconds)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 170.dp else 210.dp)
            .clip(shape)
            .clickable(onClick = onOpen)
    ) {
        if (video.coverUrl.isNotBlank()) {
            NetworkImage(
                url = video.coverUrl,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surfaceAlt)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.16f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(if (compact) 38.dp else 46.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = "播放视频",
                tint = Color.White,
                modifier = Modifier.size(if (compact) 22.dp else 26.dp)
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "VIDEO",
                color = Color.White.copy(alpha = 0.75f),
                style = monoStyle(7.5, letterSpacing = 0.6)
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.58f))
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(colors.danger)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (duration.isBlank()) "视频 · 应用内播放" else "视频 · $duration",
                color = Color.White.copy(alpha = 0.9f),
                style = monoStyle(8.5, letterSpacing = 0.4)
            )
        }
    }
}

@Composable
fun NetworkImage(
    url: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    showProgress: Boolean = false,
    placeholderColor: Color? = null
) {
    val colors = AppTheme.colors
    val placeholder = placeholderColor ?: colors.surfaceAlt
    var failed by remember(url) { mutableStateOf(false) }
    var loading by remember(url) { mutableStateOf(showProgress) }

    Box(
        modifier = modifier.background(placeholder),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = url,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
            onLoading = if (showProgress) {
                { loading = true }
            } else {
                null
            },
            onSuccess = if (showProgress) {
                { loading = false }
            } else {
                null
            },
            onError = {
                loading = false
                failed = true
            }
        )
        if (failed) {
            Icon(
                imageVector = Icons.Outlined.BrokenImage,
                contentDescription = "图片加载失败",
                tint = colors.textFaint,
                modifier = Modifier.size(20.dp)
            )
        } else if (showProgress && loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(15.dp),
                color = colors.textFaint,
                strokeWidth = 1.5.dp
            )
        }
    }
}

private fun sameUid(left: String, right: String): Boolean {
    if (left.isBlank() || right.isBlank()) return false
    fun normalize(value: String): String = value.trim().trimStart('0').ifBlank { "0" }
    return normalize(left) == normalize(right)
}
