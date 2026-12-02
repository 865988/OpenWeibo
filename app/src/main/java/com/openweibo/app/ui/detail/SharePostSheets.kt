package com.openweibo.app.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.openweibo.app.data.WeiboEmojiRegistry
import com.openweibo.app.ui.components.Hairline
import com.openweibo.app.ui.theme.AppTheme
import kotlinx.coroutines.delay

/**
 * Share-style centered repost menu dialog shown when tapping the repost icon.
 */
@Composable
fun ShareRepostMenuDialog(
    showViewReposts: Boolean,
    onDismiss: () -> Unit,
    onFastRepost: () -> Unit,
    onWriteRepost: () -> Unit,
    onViewReposts: () -> Unit = {},
    onShareSystem: () -> Unit
) {
    val colors = AppTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceRaised)
                .padding(vertical = 8.dp)
        ) {
            ShareDialogActionRow(label = "快转", onClick = onFastRepost)
            ShareDialogActionRow(label = "转发", onClick = onWriteRepost)
            if (showViewReposts) {
                ShareDialogActionRow(label = "查看转发列表", onClick = onViewReposts)
            }
            ShareDialogActionRow(label = "用其他应用分享", onClick = onShareSystem)
        }
    }
}

@Composable
private fun ShareDialogActionRow(
    label: String,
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
            color = colors.text,
            fontSize = 15.5.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

/**
 * Share-style bottom sheet composer for writing a comment, reply, or repost.
 * Includes a real 8-column Weibo emoji image grid and soft translucent scrim.
 */
@Composable
fun ShareComposerSheet(
    title: String,
    placeholder: String,
    dualOptionLabel: String,
    value: String,
    onValueChange: (String) -> Unit,
    dualChecked: Boolean,
    onDualCheckedChange: (Boolean) -> Unit,
    allowEmptySubmit: Boolean = false,
    submitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val colors = AppTheme.colors
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val emojiCatalog by WeiboEmojiRegistry.catalog.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    var showEmojiPanel by remember { mutableStateOf(false) }
    val canSend = !submitting && (allowEmptySubmit || value.isNotBlank())

    LaunchedEffect(Unit) {
        WeiboEmojiRegistry.ensureRemoteCatalogLoaded()
    }

    LaunchedEffect(Unit) {
        delay(80)
        runCatching { focusRequester.requestFocus() }
    }

    fun deleteLastToken() {
        if (value.isEmpty()) return
        if (value.endsWith("]")) {
            val openIdx = value.lastIndexOf('[')
            if (openIdx >= 0 && value.length - openIdx <= 16) {
                onValueChange(value.substring(0, openIdx))
                return
            }
        }
        onValueChange(value.dropLast(1))
    }

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    if (!submitting) onDismiss()
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .imePadding()
                    .navigationBarsPadding()
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(colors.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {}
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = colors.textDim,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable { expanded = !expanded },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Outlined.KeyboardArrowDown
                            } else {
                                Icons.Outlined.KeyboardArrowUp
                            },
                            contentDescription = if (expanded) "收起输入区" else "展开输入区",
                            tint = colors.textDim,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Hairline(color = colors.borderSoft)

                BasicTextField(
                    value = value,
                    onValueChange = { onValueChange(it.take(140)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(
                            min = if (expanded) 170.dp else 96.dp,
                            max = if (expanded) 260.dp else 150.dp
                        )
                        .focusRequester(focusRequester)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    textStyle = TextStyle(
                        color = colors.text,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        fontFamily = FontFamily.Default
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    decorationBox = { innerTextField ->
                        Box {
                            if (value.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    color = colors.textFaint,
                                    fontSize = 15.sp,
                                    lineHeight = 22.sp
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onDualCheckedChange(!dualChecked) }
                            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (dualChecked) colors.accent else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (dualChecked) colors.accent else colors.accent.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(4.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dualChecked) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = dualOptionLabel,
                            color = colors.textDim,
                            fontSize = 13.5.sp
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${value.length}/140",
                        color = colors.textFaint,
                        fontSize = 11.5.sp
                    )
                }

                Hairline(color = colors.borderSoft)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SheetToolbarIcon(
                        icon = Icons.Outlined.AlternateEmail,
                        contentDescription = "提及用户",
                        tint = colors.textDim,
                        onClick = {
                            if (value.length < 140) onValueChange("$value@")
                        }
                    )
                    SheetToolbarIcon(
                        icon = Icons.Outlined.Tag,
                        contentDescription = "插入话题",
                        tint = colors.textDim,
                        onClick = {
                            if (value.length + 2 <= 140) onValueChange("$value##")
                        }
                    )
                    SheetToolbarIcon(
                        icon = if (showEmojiPanel) {
                            Icons.Outlined.Keyboard
                        } else {
                            Icons.Outlined.SentimentSatisfied
                        },
                        contentDescription = if (showEmojiPanel) "切换键盘" else "微博表情",
                        tint = if (showEmojiPanel) colors.accent else colors.textDim,
                        onClick = {
                            val next = !showEmojiPanel
                            showEmojiPanel = next
                            if (next) {
                                keyboardController?.hide()
                            } else {
                                runCatching { focusRequester.requestFocus() }
                                keyboardController?.show()
                            }
                        }
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .then(
                                if (canSend) Modifier.clickable(onClick = onSubmit) else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colors.accent,
                                strokeWidth = 1.8.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "发送",
                                tint = if (canSend) colors.accent else colors.textFaint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showEmojiPanel) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                    ) {
                        Hairline(color = colors.borderSoft)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(8),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                items = emojiCatalog,
                                key = { it.phrase }
                            ) { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            if (value.length + emoji.phrase.length <= 140) {
                                                onValueChange(value + emoji.phrase)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = emoji.url,
                                        contentDescription = emoji.phrase,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                        Hairline(color = colors.borderSoft)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surfaceAlt)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "微博表情",
                                color = colors.textDim,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surface)
                                    .clickable { deleteLastToken() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                    contentDescription = "删除表情",
                                    tint = colors.textDim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetToolbarIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}
