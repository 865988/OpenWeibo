package com.openweibo.app.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.openweibo.app.data.WeiboEmojiRegistry
import com.openweibo.app.ui.theme.AppTheme

interface RichTextClickHandler {
    fun onTopicClick(topic: String)
    fun onMentionClick(screenName: String)
    fun onUrlClick(url: String)
    fun onImageUrlClick(url: String) = onUrlClick(url)
}

val LocalRichTextClickHandler = staticCompositionLocalOf<RichTextClickHandler?> { null }

private const val VIDEO_ICON_INLINE_ID = "__weibo_video_icon__"
private const val IMAGE_ICON_INLINE_ID = "__weibo_image_icon__"
private const val LINK_ICON_INLINE_ID = "__weibo_link_icon__"

private val RICH_TOKEN_REGEX = Regex(
    "(⟦[^⟦⟧|\\n]{1,40}\\|https?://[^⟦⟧\\s]+⟧)|(\\[[^\\[\\]\\n]{1,14}\\])|(#[^#\\n]{1,40}#)|(@[\\u4E00-\\u9FA5A-Za-z0-9_-]{1,30})|(https?://[A-Za-z0-9._~:/?#\\[\\]@!$&'()*+,;=%-]+)|([\\u4E00-\\u9FA5A-Za-z0-9_·-]{1,30}的微博视频|微博视频|秒拍视频)"
)

@Composable
fun WeiboRichText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier,
    accentColor: Color = AppTheme.colors.accent,
    prefix: AnnotatedString? = null,
    suffix: AnnotatedString? = null,
    extraInlineContent: Map<String, InlineTextContent> = emptyMap(),
    onVideoLinkClick: (() -> Unit)? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null
) {
    val registryVersion by WeiboEmojiRegistry.version.collectAsStateWithLifecycle()
    val clickHandler = LocalRichTextClickHandler.current
    val emojiSize = remember(fontSize) { fontSize * 1.28f }
    val videoIconSize = remember(fontSize) { fontSize * 1.15f }

    val (annotated, inlineContent) = remember(
        text,
        prefix,
        suffix,
        extraInlineContent,
        accentColor,
        emojiSize,
        videoIconSize,
        registryVersion,
        clickHandler,
        onVideoLinkClick
    ) {
        val inlineMap = LinkedHashMap<String, InlineTextContent>()
        if (extraInlineContent.isNotEmpty()) {
            inlineMap.putAll(extraInlineContent)
        }
        val linkStyles = TextLinkStyles(style = SpanStyle(color = accentColor))
        val urlStyles = TextLinkStyles(
            style = SpanStyle(
                color = accentColor,
                textDecoration = TextDecoration.Underline
            )
        )
        val built = buildAnnotatedString {
            if (prefix != null) append(prefix)
            var cursor = 0
            RICH_TOKEN_REGEX.findAll(text).forEach { match ->
                if (match.range.first > cursor) {
                    append(text.substring(cursor, match.range.first))
                }
                val token = match.value
                val emojiUrl = if (token.startsWith("[") && token.endsWith("]")) {
                    WeiboEmojiRegistry.urlFor(token)
                } else {
                    null
                }
                if (token.startsWith("⟦") && token.endsWith("⟧")) {
                    val inner = token.substring(1, token.length - 1)
                    val sep = inner.indexOf('|')
                    val label = if (sep > 0) inner.substring(0, sep) else "查看图片"
                    val url = if (sep > 0) inner.substring(sep + 1) else ""
                    val isPhoto = label == "查看图片" || label == "评论配图"
                    val iconId = if (isPhoto) IMAGE_ICON_INLINE_ID else LINK_ICON_INLINE_ID
                    if (!inlineMap.containsKey(iconId)) {
                        inlineMap[iconId] = InlineTextContent(
                            placeholder = Placeholder(
                                width = videoIconSize,
                                height = videoIconSize,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                            )
                        ) {
                            Icon(
                                imageVector = if (isPhoto) Icons.Outlined.Image else Icons.Outlined.Link,
                                contentDescription = label,
                                tint = accentColor,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (clickHandler != null && url.isNotBlank()) {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = if (isPhoto) "imgurl:$url" else "url:$url",
                                styles = linkStyles
                            ) {
                                if (isPhoto) clickHandler.onImageUrlClick(url)
                                else clickHandler.onUrlClick(url)
                            }
                        ) {
                            appendInlineContent(id = iconId, alternateText = "[$label]")
                            append(" ")
                            append(label)
                        }
                    } else {
                        pushStyle(SpanStyle(color = accentColor))
                        appendInlineContent(id = iconId, alternateText = "[$label]")
                        append(" ")
                        append(label)
                        pop()
                    }
                } else if (emojiUrl != null) {
                    appendInlineContent(id = token, alternateText = token)
                    if (!inlineMap.containsKey(token)) {
                        inlineMap[token] = InlineTextContent(
                            placeholder = Placeholder(
                                width = emojiSize,
                                height = emojiSize,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                            )
                        ) {
                            AsyncImage(
                                model = emojiUrl,
                                contentDescription = token,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                } else if (token.startsWith("#") && token.endsWith("#") && token.length > 2) {
                    val topic = token.substring(1, token.length - 1).trim()
                    if (clickHandler != null && topic.isNotEmpty()) {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = "topic:$topic",
                                styles = linkStyles
                            ) { clickHandler.onTopicClick(topic) }
                        ) {
                            append(token)
                        }
                    } else {
                        pushStyle(SpanStyle(color = accentColor))
                        append(token)
                        pop()
                    }
                } else if (token.startsWith("@") && token.length > 1) {
                    val screenName = token.substring(1)
                    if (clickHandler != null) {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = "mention:$screenName",
                                styles = linkStyles
                            ) { clickHandler.onMentionClick(screenName) }
                        ) {
                            append(token)
                        }
                    } else {
                        pushStyle(SpanStyle(color = accentColor))
                        append(token)
                        pop()
                    }
                } else if (token.startsWith("http://") || token.startsWith("https://")) {
                    val trimmedUrl = token.trimEnd('.', ',', ';', '!', '?', ')')
                    val trailing = token.substring(trimmedUrl.length)
                    if (clickHandler != null && trimmedUrl.isNotBlank()) {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = "url:$trimmedUrl",
                                styles = urlStyles
                            ) { clickHandler.onUrlClick(trimmedUrl) }
                        ) {
                            append(trimmedUrl)
                        }
                        if (trailing.isNotEmpty()) append(trailing)
                    } else {
                        pushStyle(SpanStyle(color = accentColor))
                        append(token)
                        pop()
                    }
                } else if (token.endsWith("微博视频") || token == "秒拍视频") {
                    if (!inlineMap.containsKey(VIDEO_ICON_INLINE_ID)) {
                        inlineMap[VIDEO_ICON_INLINE_ID] = InlineTextContent(
                            placeholder = Placeholder(
                                width = videoIconSize,
                                height = videoIconSize,
                                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = "视频",
                                tint = accentColor,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (onVideoLinkClick != null) {
                        withLink(
                            LinkAnnotation.Clickable(
                                tag = "video:$token",
                                styles = linkStyles
                            ) { onVideoLinkClick() }
                        ) {
                            appendInlineContent(id = VIDEO_ICON_INLINE_ID, alternateText = "[视频]")
                            append(" ")
                            append(token)
                        }
                    } else {
                        pushStyle(SpanStyle(color = accentColor))
                        appendInlineContent(id = VIDEO_ICON_INLINE_ID, alternateText = "[视频]")
                        append(" ")
                        append(token)
                        pop()
                    }
                } else {
                    append(token)
                }
                cursor = match.range.last + 1
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
            if (suffix != null) append(suffix)
        }
        built to inlineMap
    }

    Text(
        text = annotated,
        inlineContent = inlineContent,
        color = color,
        fontFamily = FontFamily.Default,
        fontSize = fontSize,
        lineHeight = lineHeight,
        maxLines = maxLines,
        overflow = overflow,
        onTextLayout = onTextLayout ?: {},
        modifier = modifier
    )
}
