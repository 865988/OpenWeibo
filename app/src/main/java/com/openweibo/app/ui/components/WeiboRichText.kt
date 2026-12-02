package com.openweibo.app.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.openweibo.app.data.WeiboEmojiRegistry
import com.openweibo.app.ui.theme.AppTheme

private val RICH_TOKEN_REGEX = Regex(
    "(\\[[^\\[\\]\\n]{1,14}\\])|(#[^#\\n]{1,40}#)|(@[\\u4E00-\\u9FA5A-Za-z0-9_-]{1,30})"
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
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null
) {
    val registryVersion by WeiboEmojiRegistry.version.collectAsStateWithLifecycle()
    val emojiSize = remember(fontSize) { fontSize * 1.28f }

    val (annotated, inlineContent) = remember(text, prefix, accentColor, emojiSize, registryVersion) {
        val inlineMap = LinkedHashMap<String, InlineTextContent>()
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
                if (emojiUrl != null) {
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
                } else if (token.startsWith("#") || token.startsWith("@")) {
                    pushStyle(SpanStyle(color = accentColor))
                    append(token)
                    pop()
                } else {
                    append(token)
                }
                cursor = match.range.last + 1
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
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
