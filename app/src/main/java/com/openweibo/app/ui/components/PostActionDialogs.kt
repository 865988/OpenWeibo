package com.openweibo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.openweibo.app.data.WeiboPost
import com.openweibo.app.ui.theme.AppTheme

@Composable
fun SharePostOverflowDialog(
    post: WeiboPost,
    isOwnPost: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onFreeSelectText: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onSaveImages: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onUnfollow: () -> Unit,
    onMuteAuthor: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .padding(vertical = 8.dp)
        ) {
            OverflowMenuItem(label = "复制全文", onClick = onCopy)
            if (post.text.isNotBlank() || !post.retweet?.text.isNullOrBlank()) {
                OverflowMenuItem(label = "自由选择文字", onClick = onFreeSelectText)
            }
            OverflowMenuItem(
                label = if (post.favorited) "取消收藏" else "收藏微博",
                onClick = onToggleFavorite
            )
            OverflowMenuItem(label = "分享", onClick = onShare)
            if (post.allImages.isNotEmpty()) {
                OverflowMenuItem(
                    label = "保存全部原图（${post.allImages.size} 张）",
                    onClick = onSaveImages
                )
            }
            if (post.webUrl.startsWith("https://")) {
                OverflowMenuItem(label = "在浏览器中打开", onClick = onOpenInBrowser)
            }
            if (isOwnPost) {
                OverflowMenuItem(label = "编辑微博", onClick = onEdit)
                OverflowMenuItem(label = "删除微博", danger = true, onClick = onDelete)
            } else {
                OverflowMenuItem(label = "取消关注", onClick = onUnfollow)
                OverflowMenuItem(
                    label = "屏蔽 @${post.user.screenName} 的微博",
                    onClick = onMuteAuthor
                )
            }
        }
    }
}

@Composable
fun FreeSelectTextDialog(
    text: String,
    onCopyAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(0.5.dp, colors.border, RoundedCornerShape(18.dp))
                .padding(18.dp)
        ) {
            Text(
                text = "长按拖动可自由选择文字",
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 80.dp, max = 360.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceAlt)
                    .padding(12.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SelectionContainer {
                    Text(
                        text = text,
                        color = colors.text,
                        fontSize = 14.5.sp,
                        lineHeight = 22.sp
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlineButton(
                    label = "复制全部",
                    onClick = onCopyAll,
                    modifier = Modifier.weight(1f)
                )
                OutlineButton(
                    label = "关闭",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OverflowMenuItem(
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 15.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            color = if (danger) colors.danger else colors.text,
            fontSize = 15.5.sp,
            lineHeight = 22.sp
        )
    }
}
