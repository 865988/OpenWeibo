package com.openweibo.app.data

import org.jsoup.Jsoup
import org.jsoup.nodes.TextNode
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object WeiboText {

    val INLINE_LINK_REGEX = Regex("⟦([^⟦⟧|\\n]{1,40})\\|(https?://[^⟦⟧\\s]+)⟧")

    private val IMAGE_EXT_REGEX = Regex("\\.(?:jpe?g|png|gif|webp|bmp)(?:\\?.*)?$", RegexOption.IGNORE_CASE)
    private val HORIZONTAL_WHITESPACE_REGEX = Regex("[\\t ]+")
    private val NEWLINE_INDENT_REGEX = Regex("\\n[ \\t]+")
    private val EXCESS_NEWLINES_REGEX = Regex("\\n{3,}")
    private val TRAILING_EXPAND_REGEX = Regex("\\s*展开全文\\s*$")
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val MULTI_WHITESPACE_REGEX = Regex("\\s+")

    data class ParsedPostText(
        val text: String,
        val location: WeiboLocation? = null
    )

    private val LOCATION_CONTAINER_REGEX = Regex("containerid=(100101[A-Za-z0-9_]+)", RegexOption.IGNORE_CASE)

    fun plain(html: String?): String = parsePostHtml(html).text

    fun parsePostHtml(html: String?): ParsedPostText {
        if (html.isNullOrBlank()) return ParsedPostText("")
        return try {
            val doc = Jsoup.parse(html)
            doc.select("script, style, noscript").remove()
            var extractedLocation: WeiboLocation? = null
            doc.select("a").forEach { anchor ->
                val imgs = anchor.select("img")
                val hasLocationIcon = imgs.any { img ->
                    val src = img.attr("src")
                    src.contains("timeline_card_small_location", ignoreCase = true) ||
                        src.contains("location_default", ignoreCase = true)
                }
                val href = anchor.attr("href")
                val dataUrl = anchor.attr("data-url")
                val containerMatch = LOCATION_CONTAINER_REGEX.find(href)
                    ?: LOCATION_CONTAINER_REGEX.find(dataUrl)
                val label = anchor.text().trim()
                val isLocationAnchor = (hasLocationIcon || containerMatch != null) && label.isNotBlank()
                if (isLocationAnchor) {
                    if (extractedLocation == null) {
                        extractedLocation = WeiboLocation(
                            name = label,
                            containerId = containerMatch?.groupValues?.getOrNull(1).orEmpty()
                        )
                    }
                    anchor.remove()
                    return@forEach
                }

                val hasPhotoIcon = imgs.any { img ->
                    img.attr("src").contains("photo_default", ignoreCase = true)
                }
                val isImageLink = label == "查看图片" || label == "评论配图" || hasPhotoIcon
                val isWebLink = label == "网页链接"
                if (isImageLink || isWebLink) {
                    val resolved = extractAnchorUrl(
                        href = href,
                        dataUrl = dataUrl
                    )
                    if (resolved.isNotBlank()) {
                        val displayLabel = when {
                            label.isNotBlank() -> label
                            isImageLink -> "查看图片"
                            else -> "网页链接"
                        }
                        anchor.replaceWith(TextNode("⟦$displayLabel|$resolved⟧"))
                    }
                }
            }
            doc.select("img").forEach { image ->
                val alt = image.attr("alt").trim()
                val src = image.attr("src").trim()
                val isEmoji = alt.startsWith("[") && alt.endsWith("]")
                if (isEmoji && src.isNotBlank()) {
                    WeiboEmojiRegistry.register(alt, src)
                }
                if (alt.isNotEmpty()) {
                    val parent = image.parent()
                    if (isEmoji && parent != null && parent.tagName() == "span" &&
                        (parent.hasClass("url-icon") || parent.hasClass("iconimg")) &&
                        parent.childrenSize() == 1
                    ) {
                        parent.replaceWith(TextNode(alt))
                    } else {
                        image.replaceWith(TextNode(alt))
                    }
                } else {
                    image.remove()
                }
            }
            doc.select("span.iconimg, span.url-icon, i, svg").forEach { el ->
                if (el.text().trim().isEmpty()) {
                    el.remove()
                }
            }
            doc.select("br").forEach { it.replaceWith(TextNode("\n")) }
            val cleaned = doc.body().wholeText()
                .replace("\u200b", "")
                .replace("\u00a0", " ")
                .replace(HORIZONTAL_WHITESPACE_REGEX, " ")
                .replace(NEWLINE_INDENT_REGEX, "\n")
                .replace(EXCESS_NEWLINES_REGEX, "\n\n")
                .replace(TRAILING_EXPAND_REGEX, "")
                .trim()
            ParsedPostText(text = cleaned, location = extractedLocation)
        } catch (_: Exception) {
            val fallback = html.replace(HTML_TAG_REGEX, " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace(MULTI_WHITESPACE_REGEX, " ")
                .trim()
            ParsedPostText(text = fallback, location = null)
        }
    }

    /** Removes a duplicated trailing check-in place name from plain text_raw content. */
    fun stripTrailingLocation(text: String, location: WeiboLocation?): String {
        if (location == null || text.isBlank()) return text
        var result = text.trimEnd()
        val candidates = listOf(location.name.trim(), location.searchQuery)
            .filter { it.isNotBlank() }
            .distinct()
        for (candidate in candidates) {
            if (result.endsWith(candidate)) {
                val before = result.dropLast(candidate.length)
                if (before.isEmpty() || before.last().isWhitespace() || before.last() == ']') {
                    result = before.trimEnd()
                    break
                }
            }
        }
        return result
    }

    /** Strips internal inline-link markers for clipboard copy, share, or plain-text selection. */
    fun displayPlain(text: String, includeUrl: Boolean = false): String {
        if (!text.contains('⟦')) return text
        return INLINE_LINK_REGEX.replace(text) { match ->
            val label = match.groupValues[1]
            val url = match.groupValues[2]
            if (includeUrl) "$label $url" else label
        }
    }

    fun isLikelyImageUrl(url: String): Boolean {
        val clean = url.trim().lowercase()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return false
        val withoutQuery = clean.substringBefore('?')
        if (IMAGE_EXT_REGEX.containsMatchIn(withoutQuery)) return true
        return clean.contains("sinaimg.cn/") && !clean.contains("timeline_card_small")
    }

    private fun extractAnchorUrl(href: String, dataUrl: String): String {
        val rawHref = normalizeHttpUrl(href)
        val rawDataUrl = normalizeHttpUrl(dataUrl)
        val candidate = when {
            rawHref.isNotBlank() -> unwrapSinaUrl(rawHref)
            rawDataUrl.isNotBlank() -> unwrapSinaUrl(rawDataUrl)
            else -> ""
        }
        if (candidate.isNotBlank()) return candidate
        return rawDataUrl
    }

    private fun unwrapSinaUrl(url: String): String {
        val lower = url.lowercase()
        if (!lower.contains("sinaurl")) return url
        val query = url.substringAfter('?', "")
        if (query.isBlank()) return url
        for (part in query.split('&')) {
            val key = part.substringBefore('=').lowercase()
            if (key == "u" || key == "toasturl") {
                val encoded = part.substringAfter('=', "")
                val decoded = runCatching {
                    URLDecoder.decode(encoded, StandardCharsets.UTF_8.name())
                }.getOrDefault(encoded)
                val normalized = normalizeHttpUrl(decoded)
                if (normalized.isNotBlank()) return normalized
            }
        }
        return url
    }

    private fun normalizeHttpUrl(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) ->
                "https://" + trimmed.substring(7)
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> ""
        }
    }

    fun sourceLabel(source: String?): String {
        val plain = displayPlain(plain(source))
            .removePrefix("来自")
            .removePrefix("来自 ")
            .trim()
        return plain.ifBlank { "微博" }
    }
}
