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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openweibo.app.data.WeiboComment
import com.openweibo.app.ui.theme.AppTheme

data class DisplayCommentBadge(
    val label: String,
    val isAuthor: Boolean = false
)

/**
 * Collects displayable badges for a comment (author pill + Weibo fan/comment badges such as 钻粉/金粉/铁粉).
 */
fun resolveCommentBadges(
    comment: WeiboComment,
    postAuthorId: String
): List<DisplayCommentBadge> {
    val result = ArrayList<DisplayCommentBadge>(3)
    val seen = HashSet<String>()
    val isAuthor = postAuthorId.isNotBlank() && comment.user.id.trim() == postAuthorId.trim()
    if (isAuthor) {
        seen.add("博主")
        result.add(DisplayCommentBadge(label = "博主", isAuthor = true))
    }
    comment.badges.forEach { badge ->
        val label = badge.name.trim()
        if (label.isNotBlank() && seen.add(label)) {
            result.add(
                DisplayCommentBadge(
                    label = label,
                    isAuthor = label == "博主"
                )
            )
        }
    }
    return result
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
 * Weibo-style compact gradient badge pill for 博主 / 钻粉 / 金粉 / 铁粉.
 */
@Composable
fun CommentBadgePill(
    label: String,
    isAuthor: Boolean = false,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp
) {
    val colors = AppTheme.colors
    val kind = classifyBadge(label, isAuthor)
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
            text = label,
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
            // Faceted gem silhouette: flat top crown + pointed bottom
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
