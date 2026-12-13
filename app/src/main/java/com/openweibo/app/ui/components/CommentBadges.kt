package com.openweibo.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.openweibo.app.data.WeiboComment
import com.openweibo.app.ui.theme.AppTheme

data class DisplayCommentBadge(
    val label: String,
    val picUrl: String = "",
    val isAuthor: Boolean = false
)

/**
 * Collects displayable badges for a comment:
 * - Uses Weibo's official badge image (`picUrl`) whenever provided (e.g. 钻粉3 / 金粉4 / 铁粉2 / 博主)
 * - Deduplicates `blogger` + `isAuthor` so 博主 never appears twice
 * - Never renders raw English internal keys such as `loyal_fans` or `blogger`
 */
fun resolveCommentBadges(
    comment: WeiboComment,
    postAuthorId: String
): List<DisplayCommentBadge> {
    val result = ArrayList<DisplayCommentBadge>(3)
    val seenKeys = HashSet<String>()
    val isPostAuthor = postAuthorId.isNotBlank() && comment.user.id.trim() == postAuthorId.trim()
    var hasAuthorBadge = false

    comment.badges.forEach { badge ->
        val rawName = badge.name.trim()
        val picUrl = badge.picUrl.trim()
        val isBloggerBadge = rawName.equals("blogger", ignoreCase = true) ||
            rawName == "博主" ||
            rawName == "作者"

        if (isBloggerBadge) {
            if (!hasAuthorBadge) {
                hasAuthorBadge = true
                result.add(
                    DisplayCommentBadge(
                        label = "博主",
                        picUrl = picUrl,
                        isAuthor = true
                    )
                )
            }
            return@forEach
        }

        val key = picUrl.ifBlank { rawName.lowercase() }
        if (key.isBlank() || !seenKeys.add(key)) return@forEach

        val friendly = friendlyBadgeLabel(rawName)
        if (picUrl.isNotBlank() || friendly.isNotBlank()) {
            result.add(
                DisplayCommentBadge(
                    label = friendly.ifBlank { "粉丝" },
                    picUrl = picUrl,
                    isAuthor = false
                )
            )
        }
    }

    if (isPostAuthor && !hasAuthorBadge) {
        result.add(0, DisplayCommentBadge(label = "博主", picUrl = "", isAuthor = true))
    }

    return result
}

private fun friendlyBadgeLabel(rawName: String): String {
    val trimmed = rawName.trim()
    if (trimmed.isBlank()) return ""
    return when {
        trimmed.equals("blogger", ignoreCase = true) -> "博主"
        trimmed.equals("loyal_fans", ignoreCase = true) -> "铁粉"
        trimmed.equals("diamond_fans", ignoreCase = true) -> "钻粉"
        trimmed.equals("gold_fans", ignoreCase = true) -> "金粉"
        trimmed.equals("super_fans", ignoreCase = true) -> "超粉"
        trimmed.any { it.code > 127 } -> trimmed
        else -> ""
    }
}

private enum class FanBadgeKind {
    Author,
    Diamond,
    Gold,
    Iron,
    Generic
}

private fun classifyBadge(label: String, isAuthor: Boolean): FanBadgeKind = when {
    isAuthor || label == "博主" || label == "作者" -> FanBadgeKind.Author
    label.contains("钻粉") -> FanBadgeKind.Diamond
    label.contains("金粉") -> FanBadgeKind.Gold
    label.contains("铁粉") -> FanBadgeKind.Iron
    else -> FanBadgeKind.Generic
}

/**
 * Renders a Weibo comment badge:
 * - When `badge.picUrl` is available, renders Weibo's official badge graphic (e.g. 钻粉3 / 金粉4 / 博主)
 *   so exact fan tiers and levels match Weibo web/app 1:1.
 * - Otherwise renders a matching gradient pill fallback.
 */
@Composable
fun CommentBadgePill(
    badge: DisplayCommentBadge,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp
) {
    if (badge.picUrl.isNotBlank()) {
        AsyncImage(
            model = badge.picUrl,
            contentDescription = badge.label,
            contentScale = ContentScale.FillHeight,
            modifier = modifier
                .height(height)
                .wrapContentWidth()
        )
        return
    }

    val colors = AppTheme.colors
    val kind = classifyBadge(badge.label, badge.isAuthor)
    val backgroundBrush = when (kind) {
        FanBadgeKind.Author -> Brush.horizontalGradient(
            listOf(Color(0xFFF6A723), Color(0xFFFF9818))
        )
        FanBadgeKind.Diamond -> Brush.horizontalGradient(
            listOf(Color(0xFF9E8CFF), Color(0xFFC59BFF))
        )
        FanBadgeKind.Gold -> Brush.horizontalGradient(
            listOf(Color(0xFFFFB528), Color(0xFFFFD354))
        )
        FanBadgeKind.Iron -> Brush.horizontalGradient(
            listOf(Color(0xFFFF6D4A), Color(0xFFFF965E))
        )
        FanBadgeKind.Generic -> Brush.horizontalGradient(
            listOf(colors.accent.copy(alpha = 0.85f), colors.accent)
        )
    }
    val showDiamondIcon = kind == FanBadgeKind.Diamond || kind == FanBadgeKind.Gold || kind == FanBadgeKind.Iron

    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(4.dp))
            .background(backgroundBrush)
            .padding(horizontal = if (showDiamondIcon) 4.5.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (showDiamondIcon) {
            MiniDiamondGlyph(
                color = Color.White,
                modifier = Modifier.size(9.dp)
            )
            Spacer(Modifier.width(2.5.dp))
        }
        Text(
            text = badge.label,
            color = Color.White,
            fontSize = 9.5.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun MiniDiamondGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.14f)
            lineTo(w * 0.96f, h * 0.42f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.04f, h * 0.42f)
            close()
        }
        drawPath(path = path, color = color)
    }
}
